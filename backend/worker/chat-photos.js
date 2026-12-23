'use strict';
const {RequestError, fail, json, boundedBytes, firebaseGateway, claimedUid, readDocuments} = require('./http');
const {uploadListingPhoto} = require('../functions/src/listing-photo');

const CHAT_PHOTO_PATH = /^\/chats\/([A-Za-z0-9_-]{3,257})\/photos$/;
const MAX_BYTES = 2 * 1024 * 1024;

/**
 * The Cloudinary ID of a chat photo: a random ID and a proof, made with a server secret, of the chat it was uploaded to.
 * A student can post any address as a message, so the nightly deletion removes only the photos of the chat itself.
 */
async function chatPhotoName(pairId, id, secret, cryptoApi = globalThis.crypto) {
  const bytes = value => new TextEncoder().encode(value);
  const key = await cryptoApi.subtle.importKey('raw', bytes(secret), {name: 'HMAC', hash: 'SHA-256'}, false, ['sign']);
  const proof = new Uint8Array(await cryptoApi.subtle.sign('HMAC', key, bytes(`chat-photo:${pairId}:${id}`)));
  return `chats/${id}-${Array.from(proof.subarray(0, 16), byte => byte.toString(16).padStart(2, '0')).join('')}`;
}

/**
 * E5.2: POST /chats/{pairId}/photos takes the JPEG or PNG bytes and returns the Cloudinary URL that the app then sends as
 * a message. Reading the Connection with the caller's own token proves that they are one of the two people. The photo's
 * name does not show who chats with whom.
 */
function createChatPhotoWorker({fetchImpl = (...args) => globalThis.fetch(...args), cryptoApi = globalThis.crypto} = {}) {
  return {async fetch(request, env) {
    try {
      const url = new URL(request.url);
      const pairId = CHAT_PHOTO_PATH.exec(url.pathname)?.[1];
      if (!pairId || url.search) fail(404, 'not-found');
      if (request.method !== 'POST') fail(405, 'method-not-allowed');
      const gateway = firebaseGateway(request, env);
      const uid = claimedUid(gateway.authorization);
      const [connection] = await readDocuments(gateway, [`connections/${pairId}`], fetchImpl);
      if (![connection?.uidA?.stringValue, connection?.uidB?.stringValue].includes(uid)) fail(403, 'access-denied');
      if (connection.status?.stringValue !== 'active') fail(409, 'connection-ended');
      if (!env.PHOTO_LIMITER) { if (!gateway.local) fail(503, 'service-unavailable'); }
      else if ((await env.PHOTO_LIMITER.limit({key: uid})).success !== true) fail(429, 'too-many-requests');
      const bytes = await boundedBytes(request.body, MAX_BYTES, AbortSignal.timeout(10000));
      const photoUrl = await uploadListingPhoto({bytes, contentType: request.headers.get('content-type'),
        publicId: await chatPhotoName(pairId, cryptoApi.randomUUID(), env.CLOUDINARY_API_SECRET, cryptoApi), fetchImpl, cryptoApi,
        config: {cloudName: env.CLOUDINARY_CLOUD_NAME, apiKey: env.CLOUDINARY_API_KEY,
          apiSecret: env.CLOUDINARY_API_SECRET, uploadPreset: env.CLOUDINARY_UPLOAD_PRESET, maxBytes: MAX_BYTES}});
      return json({photoUrl});
    } catch (error) {
      if (error instanceof RequestError) return json({error: error.message}, error.status);
      if (error.code === 'invalid-photo') return json({error: 'invalid-photo'}, 400);
      return json({error: 'service-unavailable'}, 503);
    }
  }};
}
module.exports = {createChatPhotoWorker, chatPhotoName, CHAT_PHOTO_PATH};
