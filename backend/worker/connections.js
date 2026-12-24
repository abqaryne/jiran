'use strict';
const {RequestError, fail, json, firebaseGateway, claimedUid, jsonBody, readDocuments} = require('./http');
const {createAdminTokens} = require('./admin-token');

const CONNECTIONS_PATH = '/connections';
const COLLECTIONS = {listingRequest: 'listingRequests', match: 'matches'};
const string = field => field?.stringValue;
const pairOf = (one, two) => [one, two].sort();

/** The two people of an accepted listing request, or a refusal. */
function fromListingRequest(id, request, listing) {
  const listingId = string(request.listingId), hostUid = string(request.hostUid), requesterUid = string(request.requesterUid);
  if (!listingId || !hostUid || !requesterUid || id !== `${listingId}_${requesterUid}` || hostUid === requesterUid
      || string(listing?.ownerUid) !== hostUid) fail(403, 'access-denied');
  if (string(request.status) !== 'accepted') fail(409, 'not-accepted');
  return {people: pairOf(hostUid, requesterUid), extra: {listingId, hostUid}};
}
/** The two people of a Match where one side asked and the other accepted (schema section 1), or a refusal. */
function fromMatch(id, match) {
  const people = [string(match.uidA), string(match.uidB)];
  if (people.some(uid => !uid) || people[0] === people[1] || id !== pairOf(...people).join('_')) fail(403, 'access-denied');
  const sides = [string(match.statusA), string(match.statusB)];
  if (!sides.includes('accepted') || !sides.every(side => ['requested', 'accepted'].includes(side))) fail(409, 'not-accepted');
  return {people: pairOf(...people), extra: {}};
}

/**
 * E5.1 (ADR-0007): POST /connections {source, id} creates connections/{pairId}, the document that opens the name, the
 * phone and the chat. Every fact is read with the caller's own token, so Rules prove who they are and that they take
 * part; the admin token is used for one create that can never overwrite.
 */
function createConnectionWorker({fetchImpl = (...args) => globalThis.fetch(...args),
  adminTokens = createAdminTokens({fetchImpl})} = {}) {
  async function create(gateway, env, pairId, fields) {
    const token = gateway.local ? 'owner' : await adminTokens.get(env);
    const values = Object.fromEntries(Object.entries(fields).map(([key, value]) => [key, {stringValue: value}]));
    let response;
    try {
      response = await fetchImpl(`${gateway.base}:commit`, {method: 'POST', redirect: 'manual', signal: AbortSignal.timeout(10000),
        headers: {authorization: `Bearer ${token}`, 'content-type': 'application/json'},
        body: JSON.stringify({writes: [{update: {name: `${gateway.root}/connections/${pairId}`, fields: values},
          updateTransforms: [{fieldPath: 'createdAt', setToServerValue: 'REQUEST_TIME'}], currentDocument: {exists: false}}]})});
    } catch { fail(503, 'database-unavailable'); }
    void response.body?.cancel().catch(() => {});
    if (response.ok) return;
    if (response.status !== 409) fail(503, 'database-unavailable');
    // Somebody asked before. A Connection that a person ended must not come back by asking again.
    const [existing] = await readDocuments(gateway, [`connections/${pairId}`], fetchImpl);
    if (string(existing?.status) !== 'active') fail(409, 'connection-ended');
  }

  return {async fetch(request, env) {
    try {
      const url = new URL(request.url);
      if (url.pathname !== CONNECTIONS_PATH || url.search) fail(404, 'not-found');
      if (request.method !== 'POST') fail(405, 'method-not-allowed');
      const gateway = firebaseGateway(request, env);
      const uid = claimedUid(gateway.authorization);
      const data = await jsonBody(request, 1024);
      if (data === null || typeof data !== 'object' || Object.keys(data).sort().join() !== 'id,source'
          || !Object.hasOwn(COLLECTIONS, data.source) || typeof data.id !== 'string'
          || !/^[A-Za-z0-9_-]{3,257}$/.test(data.id)) fail(400, 'invalid-request');
      const [source] = await readDocuments(gateway, [`${COLLECTIONS[data.source]}/${data.id}`], fetchImpl);
      if (!source) fail(403, 'access-denied');
      let found;
      if (data.source === 'match') found = fromMatch(data.id, source);
      else {
        const listingId = string(source.listingId);
        if (!/^[A-Za-z0-9_-]{1,128}$/.test(listingId ?? '')) fail(403, 'access-denied');
        found = fromListingRequest(data.id, source, (await readDocuments(gateway, [`listings/${listingId}`], fetchImpl))[0]);
      }
      const [uidA, uidB] = found.people;
      if (uid !== uidA && uid !== uidB) fail(403, 'access-denied');
      const pairId = `${uidA}_${uidB}`;
      await create(gateway, env, pairId, {pairId, uidA, uidB, source: data.source, status: 'active', ...found.extra});
      return json({pairId, status: 'active'});
    } catch (error) {
      if (error instanceof RequestError) return json({error: error.message}, error.status);
      return json({error: 'service-unavailable'}, 503);
    }
  }};
}
module.exports = {createConnectionWorker, CONNECTIONS_PATH};
