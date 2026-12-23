'use strict';

/** Six UTC calendar months, clamping month-end rather than overflowing into the next month. */
function retentionCutoff(now) {
  if (!(now instanceof Date) || !Number.isFinite(now.getTime())) throw new TypeError('Invalid now');
  const cutoff = new Date(now);
  const day = cutoff.getUTCDate();
  cutoff.setUTCDate(1);
  cutoff.setUTCMonth(cutoff.getUTCMonth() - 6);
  const last = new Date(Date.UTC(cutoff.getUTCFullYear(), cutoff.getUTCMonth() + 1, 0)).getUTCDate();
  cutoff.setUTCDate(Math.min(day, last));
  return cutoff;
}

/** Admin-only service; no HTTP route or Cron is installed. Parent-last deletion makes retries safe.
 * The adapter must paginate descendants (including missing intermediate documents), use write
 * preconditions and reject non-closed parents. Cron credentials and scheduling belong to Aaron.
 */
async function cleanupClosedHouseholds(store, {now = new Date(), maxDeletes = 100} = {}) {
  if (!Number.isInteger(maxDeletes) || maxDeletes < 1 || maxDeletes > 1000) {
    throw new TypeError('maxDeletes must be 1..1000');
  }
  const cutoff = retentionCutoff(now);
  const result = {deletedDocuments: 0, deletedHouseholds: 0, deletedUnitEvaluations: 0, incomplete: false};
  const budget = Symbol('budget');
  async function removeTree(doc) {
    for await (const child of store.children(doc.name)) await removeTree(child);
    if (doc.updateTime) {
      if (result.deletedDocuments >= maxDeletes) throw budget;
      await store.deleteDocument(doc);
      result.deletedDocuments++;
    }
  }
  try {
    for (const candidate of await store.expired(cutoff, 25)) {
      const household = await store.getDocument(candidate.name);
      if (!household || household.fields?.status?.stringValue !== 'closed') continue;
      const closedAt = new Date(household.fields?.closedAt?.timestampValue);
      if (!Number.isFinite(closedAt.getTime()) || closedAt > cutoff) continue;
      const id = household.name.split('/').pop();
      for (const collection of ['expenses', 'chores']) {
        // Always query the first remaining page; deleting must not skip documents via offsets.
        for (;;) {
          const linked = await store.linked(collection, id, 50);
          if (!linked.length) break;
          for (const doc of linked) await removeTree(doc);
        }
      }
      for (const member of household.fields.memberUids?.arrayValue?.values || []) {
        if (result.deletedDocuments >= maxDeletes) throw budget;
        if (await store.clearMembership(member.stringValue, id)) result.deletedDocuments++;
      }
      await removeTree(household);
      result.deletedHouseholds++;
    }
    const evaluationPageSize = 25;
    let evaluationCursor = null;
    for (;;) {
      const candidates = await store.expiredUnitEvaluations(now, evaluationPageSize, evaluationCursor);
      for (const candidate of candidates) {
        const evaluation = await store.getDocument(candidate.name);
        if (!evaluation) continue;
        const expiresAt = new Date(evaluation.fields?.expiresAt?.timestampValue);
        if (!Number.isFinite(expiresAt.getTime()) || expiresAt > now) continue;
        const evaluationId = evaluation.name.split('/').pop();
        const groupId = evaluation.fields?.groupId?.stringValue;
        if (groupId) {
          if (!/^[A-Za-z0-9_-]{1,128}$/.test(groupId)) throw new TypeError('Invalid evaluation group id');
          if (await store.getDocument(`${store.documentRoot}/groups/${groupId}`)) continue;
        }
        if ((await store.groupsTargetingEvaluation(evaluationId, 1)).length > 0) continue;
        if (!evaluation.updateTime) continue;
        if (result.deletedDocuments >= maxDeletes) throw budget;
        await store.deleteDocument(evaluation);
        result.deletedDocuments++;
        result.deletedUnitEvaluations++;
      }
      if (candidates.length < evaluationPageSize) break;
      evaluationCursor = candidates[candidates.length - 1];
    }
  } catch (error) {
    if (error !== budget) throw error;
    result.incomplete = true;
  }
  return result;
}

/** Firestore REST adapter compatible with Cloudflare Workers; OAuth token is supplied by Cron.
 * No Admin SDK, service-account key, billing change or public cleanup endpoint is needed here.
 */
function createHouseholdCleanupStore({projectId, accessToken, fetchImpl = globalThis.fetch,
  emulatorHost} = {}) {
  if (!['demo-jiran', 'jiran-mad'].includes(projectId) || !accessToken
      || (emulatorHost && (projectId !== 'demo-jiran' || emulatorHost !== '127.0.0.1:8080'))) {
    throw new TypeError('Explicit project, admin token and safe emulator host required');
  }
  const root = `projects/${projectId}/databases/(default)/documents`;
  const origin = emulatorHost ? `http://${emulatorHost}/v1/` : 'https://firestore.googleapis.com/v1/';
  async function request(path, body, method = body ? 'POST' : 'GET') {
    const response = await fetchImpl(origin + path, {method,
      headers: {authorization: `Bearer ${accessToken}`, 'content-type': 'application/json'},
      ...(body ? {body: JSON.stringify(body)} : {}), redirect: 'error', signal: AbortSignal.timeout(10000)});
    if (response.status === 404 && method === 'GET') return null;
    if (!response.ok) throw new Error(`Household cleanup Firestore HTTP ${response.status}`);
    return response.status === 204 ? {} : response.json();
  }
  function scoped(name) {
    if (!name.startsWith(root + '/') || name.includes('?') || name.includes('#')) {
      throw new TypeError('Unscoped document');
    }
    return name;
  }
  async function query(collectionId, filters, limit, options = {}) {
    const rows = await request(root + ':runQuery', {structuredQuery: {
      from: [{collectionId}], where: filters.length === 1 ? filters[0]
        : {compositeFilter: {op: 'AND', filters}}, ...options, limit}});
    return rows.filter(row => row.document).map(row => row.document);
  }
  const filter = (fieldPath, op, value) => ({fieldFilter: {field: {fieldPath}, op, value}});
  const store = {
    documentRoot: root,
    expired: (cutoff, limit) => query('households', [
      filter('status', 'EQUAL', {stringValue: 'closed'}),
      filter('closedAt', 'LESS_THAN_OR_EQUAL', {timestampValue: cutoff.toISOString()})], limit),
    expiredUnitEvaluations: (cutoff, limit, cursor) => query('unitEvaluations', [
      filter('expiresAt', 'LESS_THAN_OR_EQUAL', {timestampValue: cutoff.toISOString()})], limit, {
      orderBy: [{field: {fieldPath: 'expiresAt'}, direction: 'ASCENDING'},
        {field: {fieldPath: '__name__'}, direction: 'ASCENDING'}],
      ...(cursor ? {startAt: {values: [cursor.fields.expiresAt, {referenceValue: cursor.name}], before: false}} : {}),
    }),
    groupsTargetingEvaluation: (evaluationId, limit) => query('groups',
      [filter('targetEvalId', 'EQUAL', {stringValue: evaluationId})], limit),
    linked: (collection, id, limit) => query(collection,
      [filter('householdId', 'EQUAL', {stringValue: id})], limit),
    getDocument: name => request(scoped(name)),
    deleteDocument: doc => request(root + ':commit', {writes: [{delete: scoped(doc.name),
      currentDocument: {updateTime: doc.updateTime}}]}),
    async clearMembership(uid, id) {
      if (typeof uid !== 'string' || !/^[A-Za-z0-9_-]{1,128}$/.test(uid)) throw new TypeError('Invalid uid');
      const doc = await store.getDocument(`${root}/users/${uid}/private/membership`);
      if (doc?.fields?.householdId?.stringValue !== id) return false;
      await store.deleteDocument(doc);
      return true;
    },
    async *children(name) {
      let collectionToken;
      do {
        const collections = await request(scoped(name) + ':listCollectionIds', {
          pageSize: 50, ...(collectionToken ? {pageToken: collectionToken} : {})});
        for (const collection of collections.collectionIds || []) {
          let pageToken;
          do {
            const page = await request(scoped(name) + '/' + encodeURIComponent(collection)
              + '?pageSize=50&showMissing=true' + (pageToken ? '&pageToken=' + encodeURIComponent(pageToken) : ''));
            for (const doc of page?.documents || []) yield doc;
            pageToken = page?.nextPageToken;
          } while (pageToken);
        }
        collectionToken = collections.nextPageToken;
      } while (collectionToken);
    },
  };
  return store;
}

module.exports = {retentionCutoff, cleanupClosedHouseholds, createHouseholdCleanupStore};
