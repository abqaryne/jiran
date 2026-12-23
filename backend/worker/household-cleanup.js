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

/** Admin-only service without an HTTP route; the Cron run is in scheduled.js. Parent-last deletion makes retries safe.
 * The adapter must paginate descendants (including missing intermediate documents), use write
 * preconditions and reject non-closed parents.
 */
async function cleanupClosedHouseholds(store, {now = new Date(), maxDeletes = 100} = {}) {
  if (!Number.isInteger(maxDeletes) || maxDeletes < 1 || maxDeletes > 1000) {
    throw new TypeError('maxDeletes must be 1..1000');
  }
  const cutoff = retentionCutoff(now);
  const result = {deletedDocuments: 0, deletedHouseholds: 0, incomplete: false};
  const budget = Symbol('budget');
  async function removeTree(doc) {
    for await (const child of store.children(doc.name)) await removeTree(child);
    if (doc.updateTime) {
      if (result.deletedDocuments >= maxDeletes) throw budget;
      await store.deleteDocument(doc);
      result.deletedDocuments++;
    }
  }
  async function removeHousehold(candidate) {
    const household = await store.getDocument(candidate.name);
    if (!household || household.fields?.status?.stringValue !== 'closed') return;
    const closedAt = new Date(household.fields?.closedAt?.timestampValue);
    if (!Number.isFinite(closedAt.getTime()) || closedAt > cutoff) return;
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
  let firstError;
  for (const candidate of await store.expired(cutoff, 25)) {
    try {
      await removeHousehold(candidate);
    } catch (error) {
      if (error === budget) {
        result.incomplete = true;
        break;
      }
      firstError ??= error; // One broken Household must not keep the others past their retention.
    }
  }
  if (firstError) throw firstError;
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
      ...(body ? {body: JSON.stringify(body)} : {}), redirect: 'manual', signal: AbortSignal.timeout(10000)});
    if (response.status === 404 && method === 'GET') return null;
    if (!response.ok) throw new Error(`Household cleanup Firestore HTTP ${response.status}`);
    return response.status === 204 ? {} : response.json();
  }
  function scoped(name, parent = root) {
    if (typeof name !== 'string' || !name.startsWith(parent + '/')) throw new TypeError('Unscoped document');
    return name;
  }
  // Clients choose expense and chore IDs. Unencoded, "..\\users\\x" in a URL would reach another person's data.
  const urlPath = name => root + scoped(name).slice(root.length).split('/').map(encodeURIComponent).join('/');
  async function query(collectionId, filters, limit) {
    const rows = await request(root + ':runQuery', {structuredQuery: {
      from: [{collectionId}], where: filters.length === 1 ? filters[0]
        : {compositeFilter: {op: 'AND', filters}}, limit}});
    return rows.filter(row => row.document).map(row => row.document);
  }
  const filter = (fieldPath, op, value) => ({fieldFilter: {field: {fieldPath}, op, value}});
  const store = {
    expired: (cutoff, limit) => query('households', [
      filter('status', 'EQUAL', {stringValue: 'closed'}),
      filter('closedAt', 'LESS_THAN_OR_EQUAL', {timestampValue: cutoff.toISOString()})], limit),
    linked: (collection, id, limit) => query(collection,
      [filter('householdId', 'EQUAL', {stringValue: id})], limit),
    getDocument: name => request(urlPath(name)),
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
        const collections = await request(urlPath(name) + ':listCollectionIds', {
          pageSize: 50, ...(collectionToken ? {pageToken: collectionToken} : {})});
        for (const collection of collections.collectionIds || []) {
          let pageToken;
          do {
            const page = await request(urlPath(name) + '/' + encodeURIComponent(collection)
              + '?pageSize=50&showMissing=true' + (pageToken ? '&pageToken=' + encodeURIComponent(pageToken) : ''));
            for (const doc of page?.documents || []) {
              scoped(doc.name, `${name}/${collection}`);
              yield doc;
            }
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
