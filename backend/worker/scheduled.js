'use strict';
const {createAdminTokens} = require('./admin-token');
const {cleanupEndedChats} = require('./chat-cleanup');
const {cleanupDraftPhotos} = require('./draft-photo-cleanup');
const {cleanupClosedHouseholds, createHouseholdCleanupStore} = require('./household-cleanup');

// The free plan allows 50 requests a run. Two stay free: one for the server token, one spare.
const MAX_REQUESTS = 48;
const EMULATOR = '127.0.0.1:8080';

const expiredQuery = (collectionId, fieldPath, now, options) => ({structuredQuery: {from: [{collectionId}],
  where: {fieldFilter: {field: {fieldPath}, op: 'LESS_THAN_OR_EQUAL', value: {timestampValue: now.toISOString()}}}, ...options}});
const documents = rows => rows.filter(row => row.document).map(row => row.document);

/** Deletes contract results past their deleteAfter (30 days, schema 2.14) in two requests. */
async function cleanupContractChecks(post, now) {
  const rows = await post('runQuery', expiredQuery('contractChecks', 'deleteAfter', now,
    {select: {fields: [{fieldPath: '__name__'}]}, limit: 300}));
  const names = documents(rows).map(doc => doc.name);
  if (names.length) await post('commit', {writes: names.map(name => ({delete: name}))});
  return names.length;
}

const EVALUATION_PAGE = 25; // Firestore compares with at most 30 values in one query.
const EVALUATION_PAGES = 5; // At most four requests each, so the Households keep their share of the run.

/**
 * The expired evaluations of one page that no Group uses: neither through their groupId nor as a Group's target. The
 * targets are read in a transaction: a Group that picks one of them before the deletion makes that deletion fail.
 */
async function withoutGroup(post, root, page) {
  const groupOf = doc => {
    const id = doc.fields?.groupId?.stringValue;
    return id && /^[A-Za-z0-9_-]{1,128}$/.test(id) ? `${root}/groups/${id}` : null; // Any other text names no Group.
  };
  const groups = [...new Set(page.map(groupOf).filter(Boolean))];
  const existing = new Set(groups.length ? (await post('batchGet', {documents: groups, mask: {fieldPaths: ['targetEvalId']}}))
    .filter(row => row.found).map(row => row.found.name) : []);
  const free = page.filter(doc => !existing.has(groupOf(doc)));
  if (!free.length) return {unused: free};
  const idOf = doc => doc.name.split('/').pop();
  const rows = await post('runQuery', {newTransaction: {readWrite: {}}, structuredQuery: {from: [{collectionId: 'groups'}],
    where: {fieldFilter: {field: {fieldPath: 'targetEvalId'}, op: 'IN', value: {arrayValue: {values: free.map(doc => ({stringValue: idOf(doc)}))}}}}}});
  if (!rows[0]?.transaction) throw new Error();
  const targets = new Set(documents(rows).map(group => group.fields.targetEvalId.stringValue));
  return {unused: free.filter(doc => !targets.has(idOf(doc))), transaction: rows[0].transaction};
}

/** Deletes unit evaluations past their expiresAt (90 days, schema 2.10) unless a Group uses them. */
async function cleanupUnitEvaluations(post, root, now) {
  let deleted = 0, cursor;
  for (let pages = 0; pages < EVALUATION_PAGES; pages++) {
    const page = documents(await post('runQuery', expiredQuery('unitEvaluations', 'expiresAt', now, {limit: EVALUATION_PAGE,
      orderBy: ['expiresAt', '__name__'].map(fieldPath => ({field: {fieldPath}, direction: 'ASCENDING'})),
      ...(cursor ? {startAt: {values: [cursor.fields.expiresAt, {referenceValue: cursor.name}], before: false}} : {})})));
    const {unused, transaction} = page.length ? await withoutGroup(post, root, page) : {unused: []};
    // The precondition keeps an evaluation that was changed, for example linked to a Group, since it was read.
    // A commit without deletions gives the locks back.
    if (transaction) await post('commit', {transaction, writes: unused.map(doc => ({delete: doc.name, currentDocument: {updateTime: doc.updateTime}}))});
    deleted += unused.length;
    if (page.length < EVALUATION_PAGE) return {deleted, complete: true};
    cursor = page[page.length - 1];
  }
  return {deleted, complete: false};
}

/**
 * E2.1, E5.2, E7.2, E8.3 and E9.1: the nightly Cron run that deletes what is past its retention: contract results after 30 days, unit
 * evaluations without a Group after 90 days, chats 30 days after their Connection ended, photos of drafts unchanged for 30 days and closed Households after six months. A run that reaches the request limit stops; a Household itself is deleted last, so the
 * next run continues where this one ended.
 */
function createScheduledCleanup({fetchImpl = (...args) => globalThis.fetch(...args),
  adminTokens = createAdminTokens({fetchImpl})} = {}) {
  return {async run(env, now) {
    const local = env.MODE === 'local' && env.FIREBASE_PROJECT_ID === 'demo-jiran';
    let requests = 0, stopped = false, failed = false;
    const limited = (...args) => {
      if (requests >= MAX_REQUESTS) { stopped = true; throw new Error(); }
      requests++;
      return fetchImpl(...args);
    };
    const counts = {deletedContractChecks: 0, deletedUnitEvaluations: 0, deletedChats: 0, deletedDraftPhotos: 0};
    try {
      if (!local && (env.MODE !== 'production' || env.FIREBASE_PROJECT_ID !== 'jiran-mad')) throw new Error();
      const projectId = env.FIREBASE_PROJECT_ID, accessToken = local ? 'owner' : await adminTokens.get(env);
      const root = `projects/${projectId}/databases/(default)/documents`;
      const post = async (action, body, parent = '') => {
        const response = await limited(`${local ? `http://${EMULATOR}` : 'https://firestore.googleapis.com'}/v1/${root}${parent}:${action}`, {
          method: 'POST', redirect: 'manual', signal: AbortSignal.timeout(10000),
          headers: {authorization: `Bearer ${accessToken}`, 'content-type': 'application/json'}, body: JSON.stringify(body)});
        if (!response.ok) throw new Error();
        return response.json();
      };
      // One part that fails does not take the turn of the next.
      try { counts.deletedContractChecks = await cleanupContractChecks(post, now); } catch { failed = true; }
      let left = false;
      try {
        const {deleted, complete} = await cleanupUnitEvaluations(post, root, now);
        counts.deletedUnitEvaluations = deleted;
        left = !complete;
      } catch { failed = true; }
      for (const [count, cleanup] of [['deletedChats', cleanupEndedChats], ['deletedDraftPhotos', cleanupDraftPhotos]]) {
        try {
          const {deleted, failed: someFailed, complete} = await cleanup({post, root, now, env, fetchImpl: limited});
          counts[count] = deleted;
          failed ||= someFailed;
          left ||= !complete;
        } catch { failed = true; }
      }
      const store = createHouseholdCleanupStore({projectId, accessToken, fetchImpl: limited, ...(local ? {emulatorHost: EMULATOR} : {})});
      Object.assign(counts, await cleanupClosedHouseholds(store, {now}));
      if (left) counts.incomplete = true;
    } catch {
      if (stopped) counts.incomplete = true;
      else failed = true;
    }
    if (failed) throw new Error('retention-cleanup-failed'); // No document names in the log.
    return counts;
  }};
}
module.exports = {createScheduledCleanup};
