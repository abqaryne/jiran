'use strict';
const {makeListingDraft, fields} = require('../functions/src/listing-draft');
const {uploadListingPhoto, removePhoto} = require('../functions/src/listing-photo');

const {RequestError, fail, json, boundedBytes, firebaseGateway, claimedUid} = require('./http');

/** REST requests use the caller's Firebase token, so Security Rules remain authoritative. */
function createListingWorker({fetchImpl = globalThis.fetch, cryptoApi = globalThis.crypto} = {}) {
  return {async fetch(request, env) {
    try {
      const url = new URL(request.url);
      const photoMatch = /^\/listings\/([A-Za-z0-9_-]{1,128})\/photos$/.exec(url.pathname);
      if (url.search || (url.pathname !== '/listings' && !photoMatch)) fail(404, 'not-found');
      if (request.method !== 'POST') fail(405, 'method-not-allowed');
      const {authorization, root, base, local} = firebaseGateway(request, env);
      async function firestore(path, body) {
        const response = await fetchImpl(base + path, {method: body ? 'POST' : 'GET',
          headers: {authorization, 'content-type': 'application/json'}, redirect: 'manual',
          ...(body ? {body: JSON.stringify(body)} : {}), signal: AbortSignal.timeout(10000)});
        if (!response.ok) {
          const denied = [401, 403, 404].includes(response.status);
          const error = new RequestError(denied ? 403 : 503, denied ? 'listing-access-denied' : 'database-unavailable');
          error.refused = response.status < 500; // Certainly not saved. After a 5xx or a timeout nobody knows.
          throw error;
        }
        const bytes = await boundedBytes(response.body, 65536, AbortSignal.timeout(10000));
        return JSON.parse(new TextDecoder().decode(bytes));
      }
      if (!photoMatch) {
        if (request.headers.get('content-type') !== 'application/json') fail(415, 'json-required');
        const bytes = await boundedBytes(request.body, 8192, AbortSignal.timeout(10000));
        let draft;
        const listingId = cryptoApi.randomUUID();
        try {
          // This is an UNTRUSTED identity hint. Firestore verifies the token and requires
          // ownerUid == request.auth.uid before the atomic commit can succeed.
          const tokenPart = authorization.slice(7).split('.')[1];
          const claims = JSON.parse(atob(tokenPart.replace(/-/g, '+').replace(/_/g, '/')));
          draft = makeListingDraft(JSON.parse(new TextDecoder().decode(bytes)), claims.sub, listingId);
        } catch { fail(400, 'invalid-listing'); }
        await firestore(':commit', {writes: [
          {update: {name: `${root}/listings/${listingId}`, fields: fields(draft.listing)},
            currentDocument: {exists: false}, updateTransforms: [
              {fieldPath: 'createdAt', setToServerValue: 'REQUEST_TIME'},
              {fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'}]},
          {update: {name: `${root}/listings/${listingId}/private/location`, fields: fields(draft.location)},
            currentDocument: {exists: false}},
        ]});
        return json({listingId, status: 'draft'}, 201);
      }

      const listingId = photoMatch[1];
      const listing = await firestore(`/listings/${listingId}`);
      // Draft reads are Host-only. Never allow this gate to accept a public Listing.
      if (listing.fields?.status?.stringValue !== 'draft') fail(409, 'draft-required');
      if ((listing.fields?.photoUrls?.arrayValue?.values || []).length >= 5) fail(409, 'photo-limit');
      // The draft read above proved who is calling.
      if (!env.PHOTO_LIMITER) { if (!local) fail(503, 'service-unavailable'); }
      else if ((await env.PHOTO_LIMITER.limit({key: claimedUid(authorization)})).success !== true) fail(429, 'too-many-requests');
      const bytes = await boundedBytes(request.body, 2 * 1024 * 1024, AbortSignal.timeout(10000));
      const publicId = `listings/${listingId}/${cryptoApi.randomUUID()}`;
      if (typeof listing.updateTime !== 'string') fail(503, 'database-unavailable');
      const config = {cloudName: env.CLOUDINARY_CLOUD_NAME, apiKey: env.CLOUDINARY_API_KEY,
        apiSecret: env.CLOUDINARY_API_SECRET, uploadPreset: env.CLOUDINARY_UPLOAD_PRESET, maxBytes: 2 * 1024 * 1024};
      const photoUrl = await uploadListingPhoto({bytes,
        contentType: request.headers.get('content-type'), publicId, fetchImpl, cryptoApi, config});
      try {
        await firestore(':commit', {writes: [{
          update: {name: `${root}/listings/${listingId}`, fields: {}},
          updateMask: {fieldPaths: []}, currentDocument: {updateTime: listing.updateTime},
          updateTransforms: [{fieldPath: 'photoUrls', appendMissingElements: {
            values: [{stringValue: photoUrl}]}},
          {fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'}],
        }]});
      } catch (error) {
        if (error.refused) await removePhoto({publicId, config, fetchImpl, cryptoApi});
        throw error;
      }
      return json({photoUrl}, 201);
    } catch (error) {
      if (error instanceof RequestError) return json({error: error.message}, error.status);
      if (error.code === 'invalid-photo') return json({error: 'invalid-photo'}, 400);
      return json({error: 'service-unavailable'}, 503);
    }
  }};
}
module.exports = {createListingWorker};
