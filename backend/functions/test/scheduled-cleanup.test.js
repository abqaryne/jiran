'use strict';
const {createHmac} = require('node:crypto');
const {createScheduledCleanup} = require('../../worker/scheduled');

const ROOT = 'projects/jiran-mad/databases/(default)/documents';
const env = {MODE: 'production', FIREBASE_PROJECT_ID: 'jiran-mad'};
const NOW = new Date('2026-12-06T18:00:00Z');

/** A small Firestore: closed Household "old" with a number of expenses. */
function database(expenses, checks = 0) {
  const household = {name: `${ROOT}/households/old`, updateTime: 'v', fields: {status: {stringValue: 'closed'},
    closedAt: {timestampValue: '2026-01-01T00:00:00Z'}, memberUids: {arrayValue: {}}}};
  const docs = new Map([[household.name, household]]);
  for (let i = 0; i < expenses; i++) docs.set(`${ROOT}/expenses/e${i}`, {name: `${ROOT}/expenses/e${i}`, updateTime: 'v'});
  for (let i = 0; i < checks; i++) docs.set(`${ROOT}/contractChecks/..\\x${i}`, {name: `${ROOT}/contractChecks/..\\x${i}`});
  const calls = [];
  const fetchImpl = async (url, options) => {
    calls.push({url, auth: options.headers.authorization, redirect: options.redirect});
    const body = options.body && JSON.parse(options.body), path = url.slice('https://firestore.googleapis.com/v1/'.length);
    if (path.endsWith(':runQuery')) {
      const {from: [{collectionId}], limit} = body.structuredQuery;
      return Response.json([...docs.values()].filter(doc => doc.name.startsWith(`${ROOT}/${collectionId}/`)).slice(0, limit).map(document => ({document})));
    }
    if (path.endsWith(':commit')) { for (const write of body.writes) docs.delete(write.delete); return Response.json({}); }
    if (path.endsWith(':listCollectionIds')) return Response.json({});
    return docs.has(path) ? Response.json(docs.get(path)) : new Response('{}', {status: 404});
  };
  return {docs, calls, fetchImpl};
}
const job = (fetchImpl, get = async () => 'admin-token') => createScheduledCleanup({fetchImpl, adminTokens: {get}});

test('deletes a Household past its retention with the server key', async () => {
  const db = database(2);
  expect(await job(db.fetchImpl).run(env, NOW)).toEqual({deletedContractChecks: 0, deletedUnitEvaluations: 0, deletedChats: 0, deletedDraftPhotos: 0, deletedDocuments: 3, deletedHouseholds: 1, incomplete: false});
  expect(db.docs.size).toBe(0);
  expect(new Set(db.calls.map(call => call.auth))).toEqual(new Set(['Bearer admin-token']));
});
test('stays under the 50 requests of a free-plan run and finishes in later runs, the Household last', async () => {
  const db = database(40), cleanup = job(db.fetchImpl);
  let runs = 0;
  while (db.docs.size && runs < 6) {
    const before = db.calls.length;
    const result = await cleanup.run(env, NOW);
    expect(db.calls.length - before).toBeLessThanOrEqual(48); // One more request may fetch the server token.
    expect(result.incomplete).toBe(db.docs.size > 0);
    if (db.docs.size) expect(db.docs.has(`${ROOT}/households/old`)).toBe(true);
    runs++;
  }
  expect(db.docs.size).toBe(0);
  expect(runs).toBeGreaterThan(1);
});
test('never asks the runtime for a redirect mode that Workers do not have', async () => {
  const db = database(1);
  await job(db.fetchImpl).run(env, NOW);
  expect(new Set(db.calls.map(call => call.redirect))).toEqual(new Set(['manual']));
});
test('a failure marks the run as failed without document names', async () => {
  const fetchImpl = async () => { throw new TypeError('https://firestore.googleapis.com/secret-id'); };
  await expect(job(fetchImpl).run(env, NOW)).rejects.toThrow(/^retention-cleanup-failed$/);
  await expect(job(fetchImpl, async () => { throw new Error('key detail'); }).run(env, NOW)).rejects.toThrow(/^retention-cleanup-failed$/);
});
test('refuses an unknown deployment before any request', async () => {
  const db = database(1);
  for (const wrong of [{}, {...env, FIREBASE_PROJECT_ID: 'demo-jiran'}, {...env, MODE: 'local'}]) {
    await expect(job(db.fetchImpl).run(wrong, NOW)).rejects.toThrow('retention-cleanup-failed');
  }
  expect(db.calls).toHaveLength(0);
});
test('deletes contract results past their date in two requests, also when the Household part fails', async () => {
  const db = database(0, 30), requests = [];
  const cleanup = job(async (url, options) => {
    const body = options.body && JSON.parse(options.body);
    if (body?.structuredQuery?.from[0].collectionId === 'households') return new Response('{}', {status: 500});
    if (!['unitEvaluations', 'connections', 'listings'].includes(body?.structuredQuery?.from[0].collectionId)) requests.push(body);
    return db.fetchImpl(url, options);
  });
  await expect(cleanup.run(env, NOW)).rejects.toThrow('retention-cleanup-failed');
  expect([...db.docs.keys()]).toEqual([`${ROOT}/households/old`]);
  expect(requests).toHaveLength(2);
  expect(requests[0].structuredQuery.where.fieldFilter).toEqual({field: {fieldPath: 'deleteAfter'}, op: 'LESS_THAN_OR_EQUAL', value: {timestampValue: NOW.toISOString()}});
});

describe('unit evaluations past their 90 days', () => {
  const at = days => ({timestampValue: new Date(NOW.getTime() + days * 86400000).toISOString()});
  const evaluation = (id, expiresAt, groupId) => ({name: `${ROOT}/unitEvaluations/${id}`, updateTime: 'v',
    fields: {expiresAt, ...(groupId ? {groupId: {stringValue: groupId}} : {})}});

  const targets = count => Object.fromEntries(Array.from({length: count}, (_, i) => [`g${i}`, `kept-${i}`]));

  /** Answers the three calls of this job as Firestore does, with ordering, a cursor and preconditions. */
  function evaluations(list, groups = {}, {conflict = false} = {}) {
    const docs = new Map(list.map(doc => [doc.name, doc])), calls = [];
    let open = 0; // Transactions that still hold their locks.
    const key = doc => doc.fields.expiresAt.timestampValue + doc.name;
    const fetchImpl = async (url, options) => {
      const body = JSON.parse(options.body), query = body.structuredQuery, from = query?.from[0].collectionId;
      calls.push(from || url.split(':').pop());
      if (from === 'unitEvaluations') {
        const [stamp, name] = query.startAt?.values || [];
        const after = stamp ? stamp.timestampValue + name.referenceValue : '';
        const found = [...docs.values()].filter(doc => doc.fields.expiresAt.timestampValue <= query.where.fieldFilter.value.timestampValue)
          .sort((a, b) => (key(a) < key(b) ? -1 : 1)).filter(doc => key(doc) > after).slice(0, query.limit);
        return Response.json(found.length ? found.map(document => ({document})) : [{readTime: 'now'}]);
      }
      if (from === 'groups') {
        expect(body.newTransaction).toEqual({readWrite: {}}); // A Group that picks one of these now makes the commit fail.
        open++;
        const wanted = query.where.fieldFilter.value.arrayValue.values.map(value => value.stringValue);
        return Response.json([{transaction: 'tx'}, ...Object.entries(groups).filter(([, target]) => wanted.includes(target))
          .map(([id, target]) => ({document: {name: `${ROOT}/groups/${id}`,
            fields: {targetEvalId: {stringValue: target}, status: {stringValue: id.startsWith('ended') ? 'dissolved' : 'forming'}}}}))]);
      }
      if (from) return Response.json([]);
      expect(body.transaction).toBe('tx');
      open--;
      if (conflict) return new Response('{}', {status: 409});
      for (const write of body.writes) {
        expect(write.currentDocument).toEqual({updateTime: 'v'}); // Changed since it was read: do not delete.
        docs.delete(write.delete);
      }
      return Response.json({});
    };
    return {fetchImpl, calls, open: () => open, left: () => [...docs.keys()].map(name => name.split('/').pop())};
  }

  test('a Group that picks one during the check keeps it, and the run reports it', async () => {
    const db = evaluations([evaluation('alone', at(-1))], {}, {conflict: true});
    await expect(job(db.fetchImpl).run(env, NOW)).rejects.toThrow('retention-cleanup-failed');
    expect(db.left()).toEqual(['alone']);
  });
  test('the locks are given back when nothing is deleted', async () => {
    const db = evaluations([evaluation('target', at(-1))], {g2: 'target'});
    expect(await job(db.fetchImpl).run(env, NOW)).toMatchObject({deletedUnitEvaluations: 0});
    expect([db.left(), db.open()]).toEqual([['target'], 0]);
  });
  test('only the Target Unit of a Group is kept', async () => {
    const db = evaluations([evaluation('alone', at(-1)), evaluation('today', at(0)), evaluation('not-yet', at(1)),
      evaluation('replaced', at(-1), 'g1'), evaluation('target', at(-1), 'g2'), evaluation('of-ended', at(-1), 'ended'),
      evaluation('group-gone', at(-1), 'g9'), evaluation('bad-group', at(-1), 'a/../b')],
    {g1: 'another', g2: 'target', ended: 'of-ended'});
    expect(await job(db.fetchImpl).run(env, NOW)).toMatchObject({deletedUnitEvaluations: 6, incomplete: false});
    expect(db.left().sort()).toEqual(['not-yet', 'target']);
  });
  test('many old evaluations that are still in a Group do not block the ones behind them', async () => {
    const kept = Array.from({length: 120}, (_, i) => evaluation(`kept-${i}`, at(-9), `g${i}`));
    const db = evaluations([...kept, evaluation('last', at(-1))], targets(120));
    expect(await job(db.fetchImpl).run(env, NOW)).toMatchObject({deletedUnitEvaluations: 1});
    expect(db.left()).toHaveLength(120);
    expect(db.calls.length).toBeLessThanOrEqual(48);
  });
  test('a very long list leaves requests for the Households', async () => {
    const kept = Array.from({length: 600}, (_, i) => evaluation(`kept-${i}`, at(-9), `g${i}`));
    const db = evaluations(kept, targets(600));
    expect(await job(db.fetchImpl).run(env, NOW)).toMatchObject({deletedHouseholds: 0, incomplete: true});
    expect(db.calls).toContain('households');
  });
  test('when it fails, the Households still get their turn and the run reports it', async () => {
    const db = database(0);
    const cleanup = job(async (url, options) => (options.body?.includes('unitEvaluations')
      ? new Response('{}', {status: 500}) : db.fetchImpl(url, options)));
    await expect(cleanup.run(env, NOW)).rejects.toThrow('retention-cleanup-failed');
    expect(db.docs.size).toBe(0);
  });
});

describe('chats 30 days after their Connection ended', () => {
  const daysAgo = days => new Date(NOW.getTime() - days * 86400000).toISOString();
  const cloud = {...env, CLOUDINARY_CLOUD_NAME: 'sample', CLOUDINARY_API_KEY: 'key', CLOUDINARY_API_SECRET: 'secret'};
  const tag = chat => `chat-${createHmac('sha256', 'secret').update(`chat-photos:${chat}`).digest('hex').slice(0, 32)}`;

  /** connections: {id: days since the last change}; stored: {id: [photo URL or null for a text message]}; photos: what Cloudinary holds for each chat. */
  function chats(connections, stored, {photos = {}, removal = 200, stuck = [], page = 1000} = {}) {
    const messages = new Map(Object.entries(stored).map(([id, list]) => [id, new Map(list.map((url, index) =>
      [`${ROOT}/chats/${id}/messages/m${String(index).padStart(3, '0')}`, url]))]));
    const cloudinary = new Map(Object.entries(photos).map(([id, names]) => [tag(id), [...names]])), calls = [];
    const fetchImpl = async (url, options) => {
      calls.push(url);
      if (url.startsWith('https://api.cloudinary.com/')) {
        expect([options.method, options.redirect, options.headers.authorization]).toEqual(['DELETE', 'manual', `Basic ${btoa('key:secret')}`]);
        const [, wanted] = /^https:\/\/api\.cloudinary\.com\/v1_1\/sample\/resources\/image\/tags\/(chat-[0-9a-f]{32})\?invalidate=true$/.exec(url);
        if (removal !== 200) return new Response('{}', {status: removal});
        const held = cloudinary.get(wanted) ?? [], removed = held.slice(0, page).filter(name => !stuck.includes(name));
        const answer = Object.fromEntries(held.slice(0, page).map(name => [name, stuck.includes(name) ? 'failed' : 'deleted']));
        cloudinary.set(wanted, held.filter(name => !removed.includes(name)));
        return Response.json({deleted: answer, partial: held.length > page});
      }
      const body = JSON.parse(options.body), query = body.structuredQuery, from = query?.from[0].collectionId;
      if (from === 'connections') {
        expect(query.where.fieldFilter).toEqual({field: {fieldPath: 'status'}, op: 'EQUAL', value: {stringValue: 'ended'}});
        const after = query.startAt?.values[0].referenceValue ?? '';
        return Response.json(Object.entries(connections).map(([id, days]) => ({document: {name: `${ROOT}/connections/${id}`, updateTime: daysAgo(days)}}))
          .filter(row => row.document.name > after).sort((a, b) => (a.document.name < b.document.name ? -1 : 1)).slice(0, query.limit));
      }
      if (from === 'messages') {
        const id = /\/chats\/([^/:]+):runQuery$/.exec(url)[1];
        return Response.json([...messages.get(id).keys()].slice(0, query.limit).map(name => ({document: {name}})));
      }
      if (from) return Response.json([]);
      if (url.endsWith(':batchGet')) return Response.json(body.documents.map(name => (messages.has(name.split('/').pop()) ? {found: {name}} : {missing: name})));
      for (const {delete: name} of body.writes) {
        const [, id, , message] = /chats\/([^/]+)(\/messages\/(.+))?$/.exec(name);
        if (message) messages.get(id).delete(name);
        else { expect(messages.get(id).size).toBe(0); messages.delete(id); } // The chat goes last, so a later run can continue.
      }
      return Response.json({});
    };
    return {fetchImpl, calls, photos: () => [...cloudinary.values()].flat(), left: () => [...messages.keys()].sort()};
  }

  test('deletes the photos, then the messages, then the chat; a recent one stays', async () => {
    const db = chats({old_pair: 31, new_pair: 29, no_chat: 90}, {old_pair: [null, 'x'], new_pair: ['x'], active_pair: ['x']},
      {photos: {old_pair: ['sent', 'uploaded, never sent'], new_pair: ['new'], active_pair: ['active']}});
    expect(await job(db.fetchImpl).run(cloud, NOW)).toMatchObject({deletedChats: 1, incomplete: false});
    expect(db.left()).toEqual(['active_pair', 'new_pair']);
    expect(db.photos()).toEqual(['new', 'active']);
  });
  test('the address of a photo of another chat, posted here by a student, changes nothing', async () => {
    const db = chats({old_pair: 31}, {old_pair: ['https://res.cloudinary.com/sample/image/upload/v17/chats/other.jpg']}, {photos: {active_pair: ['chats/other']}});
    expect(await job(db.fetchImpl).run(cloud, NOW)).toMatchObject({deletedChats: 1});
    expect(db.photos()).toEqual(['chats/other']);
  });
  test('a chat that fails does not block the next one, and the run still reports it', async () => {
    const db = chats({a_pair: 31, old_pair: 31}, {a_pair: ['x'], old_pair: ['x']}, {photos: {a_pair: ['a'], old_pair: ['b']}, stuck: ['a']});
    await expect(job(db.fetchImpl).run(cloud, NOW)).rejects.toThrow(/^retention-cleanup-failed$/);
    expect(db.left()).toEqual(['a_pair']);
  });
  test('a failure is also reported when the run ends at its request limit', async () => {
    const pairs = ['a1', 'a2', 'a3', 'a4', 'a5', 'a6', 'a7'], many = Array.from({length: 293}, (_, index) => `b${String(index).padStart(3, '0')}`);
    const db = chats(Object.fromEntries([...pairs, ...many].map(id => [id, 31])), Object.fromEntries(pairs.map(id => [id, ['x']])),
      {photos: Object.fromEntries(pairs.map(id => [id, [id]])), stuck: pairs.slice(0, 6)});
    await expect(job(db.fetchImpl).run(cloud, NOW)).rejects.toThrow(/^retention-cleanup-failed$/);
    expect(db.left()).toEqual(pairs.slice(0, 6));
  });
  test('more photos than one request deletes are all deleted before the messages', async () => {
    const db = chats({old_pair: 31}, {old_pair: ['x']}, {photos: {old_pair: ['1', '2', '3', '4', '5']}, page: 2});
    expect(await job(db.fetchImpl).run(cloud, NOW)).toMatchObject({deletedChats: 1});
    expect(db.photos()).toEqual([]);
  });
  test.each([['refuses', {removal: 500}, cloud], ['leaves one photo', {stuck: ['1']}, cloud], ['has no keys', {}, env]])('when Cloudinary %s, the messages stay for the next run', async (_, options, settings) => {
    const db = chats({old_pair: 31}, {old_pair: ['x']}, {photos: {old_pair: ['1']}, ...options});
    await expect(job(db.fetchImpl).run(settings, NOW)).rejects.toThrow(/^retention-cleanup-failed$/);
    expect(db.left()).toEqual(['old_pair']);
  });
  test('a long chat is finished in later runs and the Households keep their turn', async () => {
    const db = chats({old_pair: 31}, {old_pair: Array(700).fill(null)});
    expect(await job(db.fetchImpl).run(cloud, NOW)).toMatchObject({deletedChats: 0, deletedHouseholds: 0, incomplete: true});
    expect(db.calls.length).toBeLessThanOrEqual(48);
    let runs = 1;
    while (db.left().length && runs < 6) { await job(db.fetchImpl).run(cloud, NOW); runs++; }
    expect(db.left()).toEqual([]);
  });
  test('ended Connections without a chat do not block the ones behind them', async () => {
    const many = Object.fromEntries(Array.from({length: 310}, (_, index) => [`a${String(index).padStart(3, '0')}_x`, 60]));
    const db = chats({...many, z_pair: 60}, {z_pair: [null]});
    expect(await job(db.fetchImpl).run(cloud, NOW)).toMatchObject({deletedChats: 1, incomplete: false});
  });
});

describe('photos of drafts that were not changed for 30 days', () => {
  const cloud = {...env, CLOUDINARY_CLOUD_NAME: 'sample', CLOUDINARY_API_KEY: 'key', CLOUDINARY_API_SECRET: 'secret'};
  const url = (id, file) => `https://res.cloudinary.com/sample/image/upload/v17/listings/${id}/${file}.jpg`;

  /** drafts: {id: photo URLs}. Answers the query, both writes and the deletion at Cloudinary. */
  function listings(drafts, {removal = 200, published} = {}) {
    const docs = new Map(Object.entries(drafts).map(([id, photos]) => [`${ROOT}/listings/${id}`, [...photos]])), removed = [], calls = [];
    const fetchImpl = async (address, options) => {
      calls.push(address);
      if (address.startsWith('https://api.cloudinary.com/')) {
        const {pathname, searchParams} = new URL(address), ids = searchParams.getAll('public_ids[]');
        expect([options.method, pathname]).toEqual(['DELETE', '/v1_1/sample/resources/image/upload']);
        if (removal !== 200) return new Response('{}', {status: removal});
        removed.push(...ids);
        return Response.json({deleted: Object.fromEntries(ids.map(id => [id, 'deleted'])), partial: false});
      }
      const body = JSON.parse(options.body), query = body.structuredQuery;
      if (query?.from[0].collectionId === 'listings') {
        expect(query.where.compositeFilter.filters.map(({fieldFilter: {field, op, value}}) => [field.fieldPath, op, value])).toEqual([
          ['status', 'EQUAL', {stringValue: 'draft'}], ['updatedAt', 'LESS_THAN_OR_EQUAL', {timestampValue: new Date(NOW.getTime() - 30 * 86400000).toISOString()}]]);
        const after = query.startAt?.values[1].referenceValue ?? '';
        return Response.json([...docs].filter(([name]) => name > after).slice(0, query.limit).map(([name, photos]) => ({document: {name, updateTime: 'v',
          fields: {updatedAt: {timestampValue: '2026-10-01T00:00:00Z'}, photoUrls: {arrayValue: photos.length ? {values: photos.map(stringValue => ({stringValue}))} : {}}}}})));
      }
      if (query) return Response.json([]);
      const [write] = body.writes;
      if (write.updateTransforms) { // Puts the addresses back.
        docs.get(write.update.name).push(...write.updateTransforms[0].appendMissingElements.values.map(value => value.stringValue));
        return Response.json({});
      }
      expect(write).toMatchObject({updateMask: {fieldPaths: ['photoUrls']}, currentDocument: {updateTime: 'v'}});
      if (write.update.name.endsWith(`/${published}`)) return new Response('{}', {status: 400});
      docs.set(write.update.name, []);
      return Response.json({});
    };
    return {fetchImpl, calls, removed, photos: id => docs.get(`${ROOT}/listings/${id}`)};
  }

  test('they are deleted, and the draft stays', async () => {
    const db = listings({d1: [url('d1', 'a'), url('d1', 'b')], empty: []});
    expect(await job(db.fetchImpl).run(cloud, NOW)).toMatchObject({deletedDraftPhotos: 2, incomplete: false});
    expect(db.removed).toEqual(['listings/d1/a', 'listings/d1/b']);
    expect(db.photos('d1')).toEqual([]);
  });
  test('a draft that the Host publishes or edits at that moment keeps its photos', async () => {
    const db = listings({d1: [url('d1', 'a')], d2: [url('d2', 'b')]}, {published: 'd1'});
    await expect(job(db.fetchImpl).run(cloud, NOW)).rejects.toThrow('retention-cleanup-failed');
    expect(db.photos('d1')).toEqual([url('d1', 'a')]);
    expect(db.removed).toEqual(['listings/d2/b']);
  });
  test('when Cloudinary refuses, the addresses are kept for the next run', async () => {
    const db = listings({d1: [url('d1', 'a')]}, {removal: 500});
    await expect(job(db.fetchImpl).run(cloud, NOW)).rejects.toThrow('retention-cleanup-failed');
    expect(db.photos('d1')).toEqual([url('d1', 'a')]);
  });
  test('without Cloudinary keys nothing is changed', async () => {
    const db = listings({d1: [url('d1', 'a')]});
    await expect(job(db.fetchImpl).run(env, NOW)).rejects.toThrow('retention-cleanup-failed');
    expect(db.photos('d1')).toEqual([url('d1', 'a')]);
  });
  test('an address of another Listing or site is never sent to Cloudinary', async () => {
    const db = listings({d1: [url('d2', 'x'), 'https://res.cloudinary.com/other/image/upload/v1/listings/d1/a.jpg', url('d1', 'a')]});
    await job(db.fetchImpl).run(cloud, NOW);
    expect(db.removed).toEqual(['listings/d1/a']);
  });
  test('many old drafts take several runs, and those without photos do not block the others', async () => {
    const drafts = Object.fromEntries(Array.from({length: 310}, (_, i) => [`a${String(i).padStart(3, '0')}`, []]));
    for (let i = 0; i < 7; i++) drafts[`b${i}`] = [url(`b${i}`, 'p')];
    const db = listings(drafts);
    let runs = 0;
    while (db.removed.length < 7 && runs < 6) {
      const before = db.calls.length;
      const result = await job(db.fetchImpl).run(cloud, NOW);
      expect(db.calls.length - before).toBeLessThanOrEqual(48);
      expect(result.incomplete).toBe(db.removed.length < 7);
      runs++;
    }
    expect(db.removed).toHaveLength(7);
  });
});
