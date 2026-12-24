'use strict';
const {RequestError, fail, json, boundedBytes, firebaseGateway, claimedUid, jsonBody} = require('./http');
const {createAdminTokens} = require('./admin-token');

const PUBLISH_PATH = /^\/listings\/([A-Za-z0-9_-]{1,128})\/publish$/;
const MAX_ROOMS = 100; // Same bound as RoomRepository.MAX_ROOMS in the app.
const LIFETIME_MS = 30 * 24 * 60 * 60 * 1000;

/** Why this draft may not be published (PRD Module 2), or null. Occupied Rooms count in the total. */
function refusal(listing, rooms) {
  if (!listing.photoUrls?.arrayValue?.values?.length) return 'photo-required';
  if (rooms.length > MAX_ROOMS) return 'too-many-rooms';
  const price = room => BigInt(room.priceSen?.integerValue ?? 0);
  if (!rooms.some(room => room.status?.stringValue === 'vacant' && price(room) > 0n)) return 'vacant-room-required';
  const total = rooms.reduce((sum, room) => sum + price(room), 0n);
  return total > BigInt(listing.totalRentSen?.integerValue ?? 0) ? 'rent-exceeded' : null;
}

/**
 * E2.2: POST /listings/{id}/publish {} makes a draft public for 30 days. Rules cannot add up Rooms, so they never let a
 * client publish. The Listing and its Rooms are read with the Host's own token; the admin token is used for one write
 * that fails when the Listing changed after the check.
 */
function createPublishWorker({fetchImpl = (...args) => globalThis.fetch(...args),
  adminTokens = createAdminTokens({fetchImpl}), now = Date.now} = {}) {
  async function send(url, authorization, body) {
    try {
      return await fetchImpl(url, {method: body ? 'POST' : 'GET', redirect: 'manual', signal: AbortSignal.timeout(10000),
        headers: {authorization, 'content-type': 'application/json'}, ...(body ? {body: JSON.stringify(body)} : {})});
    } catch { return fail(503, 'database-unavailable'); }
  }
  async function read(gateway, path, body) {
    const response = await send(gateway.base + path, gateway.authorization, body);
    if (response.status === 401) fail(401, 'authentication-required');
    if (response.status === 403 || response.status === 404) fail(403, 'access-denied');
    if (!response.ok) fail(503, 'database-unavailable');
    return JSON.parse(new TextDecoder().decode(await boundedBytes(response.body, 512 * 1024, AbortSignal.timeout(10000))));
  }

  return {async fetch(request, env) {
    try {
      const url = new URL(request.url);
      const listingId = PUBLISH_PATH.exec(url.pathname)?.[1];
      if (!listingId || url.search) fail(404, 'not-found');
      if (request.method !== 'POST') fail(405, 'method-not-allowed');
      const gateway = firebaseGateway(request, env);
      const uid = claimedUid(gateway.authorization);
      const data = await jsonBody(request, 1024);
      if (data === null || typeof data !== 'object' || Array.isArray(data) || Object.keys(data).length) fail(400, 'invalid-request');
      const {fields = {}, updateTime} = await read(gateway, `/listings/${listingId}`);
      if (fields.ownerUid?.stringValue !== uid) fail(403, 'access-denied');
      const answer = {listingId, status: 'active'};
      if (fields.status?.stringValue === 'active') return json(answer);
      if (fields.status?.stringValue !== 'draft') fail(409, 'draft-required');
      const rows = await read(gateway, ':runQuery', {structuredQuery: {from: [{collectionId: 'rooms'}], limit: MAX_ROOMS + 1,
        where: {fieldFilter: {field: {fieldPath: 'listingId'}, op: 'EQUAL', value: {stringValue: listingId}}}}});
      const problem = refusal(fields, rows.filter(row => row.document).map(row => row.document.fields ?? {}));
      if (problem) fail(409, problem);
      const token = gateway.local ? 'owner' : await adminTokens.get(env);
      const response = await send(`${gateway.base}:commit`, `Bearer ${token}`, {writes: [{
        update: {name: `${gateway.root}/listings/${listingId}`, fields: {status: {stringValue: 'active'},
          expiresAt: {timestampValue: new Date(now() + LIFETIME_MS).toISOString()}}},
        updateMask: {fieldPaths: ['status', 'expiresAt']}, currentDocument: {updateTime},
        updateTransforms: [{fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'}]}]});
      void response.body?.cancel().catch(() => {});
      if (response.status === 400 || response.status === 409) fail(409, 'listing-changed');
      if (!response.ok) fail(503, 'database-unavailable');
      return json(answer);
    } catch (error) {
      if (error instanceof RequestError) return json({error: error.message}, error.status);
      return json({error: 'service-unavailable'}, 503);
    }
  }};
}
module.exports = {createPublishWorker, PUBLISH_PATH};
