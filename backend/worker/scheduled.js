'use strict';
const {createAdminTokens} = require('./admin-token');
const {cleanupClosedHouseholds, createHouseholdCleanupStore} = require('./household-cleanup');

// The free plan allows 50 requests a run. Two stay free: one for the server token, one spare.
const MAX_REQUESTS = 48;
const EMULATOR = '127.0.0.1:8080';

/** Deletes contract results past their deleteAfter (30 days, schema 2.14) in two requests. */
async function cleanupContractChecks({base, accessToken, fetchImpl, now}) {
  const post = async (action, body) => {
    const response = await fetchImpl(`${base}:${action}`, {method: 'POST', redirect: 'manual', signal: AbortSignal.timeout(10000),
      headers: {authorization: `Bearer ${accessToken}`, 'content-type': 'application/json'}, body: JSON.stringify(body)});
    if (!response.ok) throw new Error();
    return response.json();
  };
  const rows = await post('runQuery', {structuredQuery: {from: [{collectionId: 'contractChecks'}], select: {fields: [{fieldPath: '__name__'}]},
    where: {fieldFilter: {field: {fieldPath: 'deleteAfter'}, op: 'LESS_THAN_OR_EQUAL', value: {timestampValue: now.toISOString()}}}, limit: 300}});
  const names = rows.filter(row => row.document).map(row => row.document.name);
  if (names.length) await post('commit', {writes: names.map(name => ({delete: name}))});
  return names.length;
}

/**
 * E7.2 and E8.3: the nightly Cron run that deletes what is past its retention: contract results after 30 days and closed
 * Households after six months. A run that reaches the request limit stops; a Household itself is deleted last, so the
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
    const counts = {deletedContractChecks: 0};
    try {
      if (!local && (env.MODE !== 'production' || env.FIREBASE_PROJECT_ID !== 'jiran-mad')) throw new Error();
      const projectId = env.FIREBASE_PROJECT_ID, accessToken = local ? 'owner' : await adminTokens.get(env);
      const base = `${local ? `http://${EMULATOR}` : 'https://firestore.googleapis.com'}/v1/projects/${projectId}/databases/(default)/documents`;
      try {
        counts.deletedContractChecks = await cleanupContractChecks({base, accessToken, fetchImpl: limited, now});
      } catch { failed = true; } // The Households still get their turn.
      const store = createHouseholdCleanupStore({projectId, accessToken, fetchImpl: limited, ...(local ? {emulatorHost: EMULATOR} : {})});
      Object.assign(counts, await cleanupClosedHouseholds(store, {now}));
    } catch {
      if (stopped) counts.incomplete = true;
      else failed = true;
    }
    if (failed) throw new Error('retention-cleanup-failed'); // No document names in the log.
    return counts;
  }};
}
module.exports = {createScheduledCleanup};
