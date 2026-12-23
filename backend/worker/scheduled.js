'use strict';
const {createAdminTokens} = require('./admin-token');
const {cleanupClosedHouseholds, createHouseholdCleanupStore} = require('./household-cleanup');

// The free plan allows 50 requests a run. Two stay free: one for the server token, one spare.
const MAX_REQUESTS = 48;

/**
 * E7.2: the nightly Cron run that deletes closed Households past their six months. A run that reaches the request limit
 * stops; the Household itself is deleted last, so the next run continues where this one ended.
 */
function createScheduledCleanup({fetchImpl = (...args) => globalThis.fetch(...args),
  adminTokens = createAdminTokens({fetchImpl})} = {}) {
  return {async run(env, now) {
    const local = env.MODE === 'local' && env.FIREBASE_PROJECT_ID === 'demo-jiran';
    let requests = 0, stopped = false;
    try {
      if (!local && (env.MODE !== 'production' || env.FIREBASE_PROJECT_ID !== 'jiran-mad')) throw new Error();
      const store = createHouseholdCleanupStore({projectId: env.FIREBASE_PROJECT_ID,
        accessToken: local ? 'owner' : await adminTokens.get(env), ...(local ? {emulatorHost: '127.0.0.1:8080'} : {}),
        fetchImpl: (...args) => {
          if (requests >= MAX_REQUESTS) { stopped = true; throw new Error(); }
          requests++;
          return fetchImpl(...args);
        }});
      return await cleanupClosedHouseholds(store, {now});
    } catch {
      if (stopped) return {incomplete: true};
      throw new Error('household-cleanup-failed'); // No document names in the log.
    }
  }};
}
module.exports = {createScheduledCleanup};
