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
  expect(await job(db.fetchImpl).run(env, NOW)).toEqual({deletedContractChecks: 0, deletedDocuments: 3, deletedHouseholds: 1, incomplete: false});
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
    requests.push(body);
    return db.fetchImpl(url, options);
  });
  await expect(cleanup.run(env, NOW)).rejects.toThrow('retention-cleanup-failed');
  expect([...db.docs.keys()]).toEqual([`${ROOT}/households/old`]);
  expect(requests).toHaveLength(2);
  expect(requests[0].structuredQuery.where.fieldFilter).toEqual({field: {fieldPath: 'deleteAfter'}, op: 'LESS_THAN_OR_EQUAL', value: {timestampValue: NOW.toISOString()}});
});
