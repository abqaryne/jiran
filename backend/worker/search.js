'use strict';
// E3.5 (FR6.1): POST /search-request turns a typed request into filters for the student to confirm.
// NEEDS HUMAN REVIEW (Aaron). Prepared locally, not deployed.
// Never logs the text or the token, and never returns the key or Gemini's own reply.
const {parseSearchRequest, MAX_TEXT_LENGTH} = require('../functions/src/search-request');
const {createTokenVerifier, readEmulatorToken, AuthError} = require('./firebase-token');

const SEARCH_PATH = '/search-request';
// 300 characters written as \uXXXX are 1,800 bytes; the rest is the JSON around them.
const MAX_BODY_BYTES = 2048;
const BODY_TIMEOUT_MS = 5000;

class RequestError extends Error {
  constructor(status, code) { super(code); this.status = status; }
}
const json = (value, status = 200) => Response.json(value, {status, headers: {'cache-control': 'no-store'}});

/** Reads at most MAX_BODY_BYTES and stops waiting for a sender that never finishes. */
async function readBody(request) {
  if (!request.body) throw new RequestError(400, 'invalid-request');
  const reader = request.body.getReader();
  let timer;
  const late = new Promise((_, reject) => {
    timer = setTimeout(() => reject(new RequestError(408, 'request-timeout')), BODY_TIMEOUT_MS);
  });
  try {
    const bytes = new Uint8Array(MAX_BODY_BYTES);
    let size = 0;
    while (true) {
      const {value, done} = await Promise.race([reader.read(), late]);
      if (done) break;
      if (size + value.byteLength > MAX_BODY_BYTES) throw new RequestError(413, 'body-too-large');
      bytes.set(value, size);
      size += value.byteLength;
    }
    return new TextDecoder('utf-8', {fatal: true}).decode(bytes.subarray(0, size));
  } finally {
    clearTimeout(timer);
    void reader.cancel().catch(() => {});
  }
}

/** Only {text, language}; anything else is refused instead of ignored. */
function readRequest(body) {
  let data;
  try { data = JSON.parse(body); } catch { throw new RequestError(400, 'invalid-request'); }
  if (data === null || typeof data !== 'object' || Object.keys(data).sort().join() !== 'language,text'
      || typeof data.text !== 'string' || data.text.trim() === '' || data.text.trim().length > MAX_TEXT_LENGTH
      || !['en', 'ms'].includes(data.language)) throw new RequestError(400, 'invalid-request');
  return data;
}

function createSearchWorker({fetchImpl = globalThis.fetch, verifier = createTokenVerifier({fetchImpl})} = {}) {
  return {async fetch(request, env) {
    try {
      const url = new URL(request.url);
      if (url.pathname !== SEARCH_PATH || url.search) throw new RequestError(404, 'not-found');
      if (request.method !== 'POST') throw new RequestError(405, 'method-not-allowed');
      // The same two environments as listings.js. Anything else, such as local mode on a public address, stops here.
      const local = env.MODE === 'local' && env.FIREBASE_PROJECT_ID === 'demo-jiran'
        && ['localhost', '127.0.0.1', '[::1]'].includes(url.hostname);
      const production = env.MODE === 'production' && env.FIREBASE_PROJECT_ID === 'jiran-mad';
      if (!local && !production) throw new RequestError(503, 'service-unavailable');

      // Who is asking comes first: nothing is read or sent to Gemini for an unknown caller.
      const authorization = request.headers.get('authorization');
      const identity = production ? await verifier.verify(authorization, 'jiran-mad') : readEmulatorToken(authorization);
      // AI_LIMITER is the shared per-student Gemini guard. Production fails closed when it is absent.
      if (!env.AI_LIMITER) { if (production) throw new RequestError(503, 'service-unavailable'); }
      else if ((await env.AI_LIMITER.limit({key: identity.uid})).success !== true) {
        throw new RequestError(429, 'too-many-requests');
      }

      if (!/^application\/json(\s*;.*)?$/i.test(request.headers.get('content-type') || '')) {
        throw new RequestError(415, 'json-required');
      }
      const {text, language} = readRequest(await readBody(request));
      const result = await parseSearchRequest({text, language, fetchImpl,
        apiKey: env.GEMINI_API_KEY, model: env.GEMINI_MODEL});
      if (result.ok) return json(result);
      // The reason is one of gemini-client's fixed words. Gemini's HTTP status stays on the server.
      return json({ok: false, reason: result.reason, aiGenerated: false}, 503);
    } catch (error) {
      if (error instanceof RequestError || error instanceof AuthError) {
        return json({error: error.message}, error.status);
      }
      return json({error: 'service-unavailable'}, 503);
    }
  }};
}

module.exports = {createSearchWorker, SEARCH_PATH};
