'use strict';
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
  expect(await job(db.fetchImpl).run(env, NOW)).toEqual({deletedContractChecks: 0, deletedUnitEvaluations: 0, deletedDocuments: 3, deletedHouseholds: 1, incomplete: false});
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
    if (body?.structuredQuery?.from[0].collectionId !== 'unitEvaluations') requests.push(body);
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

  /** Answers the four calls of this job as Firestore does, with ordering, a cursor and preconditions. */
  function evaluations(list, groups = {}) {
    const docs = new Map(list.map(doc => [doc.name, doc])), calls = [];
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
        const wanted = query.where.fieldFilter.value.arrayValue.values.map(value => value.stringValue);
        return Response.json(Object.entries(groups).filter(([, target]) => wanted.includes(target))
          .map(([id, target]) => ({document: {name: `${ROOT}/groups/${id}`, fields: {targetEvalId: {stringValue: target}}}})));
      }
      if (from) return Response.json([]);
      if (url.endsWith(':batchGet')) {
        return Response.json(body.documents.map(name => (name.split('/').pop() in groups ? {found: {name}} : {missing: name})));
      }
      for (const write of body.writes) {
        expect(write.currentDocument).toEqual({updateTime: 'v'}); // Changed since it was read: do not delete.
        docs.delete(write.delete);
      }
      return Response.json({});
    };
    return {fetchImpl, calls, left: () => [...docs.keys()].map(name => name.split('/').pop())};
  }

  test('only those without a Group are deleted', async () => {
    const db = evaluations([evaluation('alone', at(-1)), evaluation('today', at(0)), evaluation('not-yet', at(1)),
      evaluation('in-group', at(-1), 'g1'), evaluation('target', at(-1)), evaluation('group-gone', at(-1), 'g9'),
      evaluation('bad-group', at(-1), 'a/../b')], {g1: null, g2: 'target'});
    expect(await job(db.fetchImpl).run(env, NOW)).toMatchObject({deletedUnitEvaluations: 4, incomplete: false});
    expect(db.left().sort()).toEqual(['in-group', 'not-yet', 'target']);
  });
  test('many old evaluations that are still in a Group do not block the ones behind them', async () => {
    const kept = Array.from({length: 120}, (_, i) => evaluation(`kept-${i}`, at(-9), 'g1'));
    const db = evaluations([...kept, evaluation('last', at(-1))], {g1: null});
    expect(await job(db.fetchImpl).run(env, NOW)).toMatchObject({deletedUnitEvaluations: 1});
    expect(db.left()).toHaveLength(120);
    expect(db.calls.length).toBeLessThanOrEqual(48);
  });
  test('a very long list leaves requests for the Households', async () => {
    const kept = Array.from({length: 600}, (_, i) => evaluation(`kept-${i}`, at(-9), 'g1'));
    const db = evaluations(kept, {g1: null});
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
