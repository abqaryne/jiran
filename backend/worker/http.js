'use strict';
class RequestError extends Error {
  constructor(status, code) { super(code); this.status = status; }
}
const fail = (status, code) => { throw new RequestError(status, code); };
const json = (value, status = 200) => Response.json(value,
  {status, headers: {'cache-control': 'no-store'}});

async function boundedBytes(stream, max, signal) {
  if (!stream) fail(400, 'empty-body');
  const reader = stream.getReader();
  const parts = [];
  let size = 0;
  let onAbort;
  const aborted = new Promise((_, reject) => {
    onAbort = () => {
      void reader.cancel().catch(() => {});
      reject(new RequestError(408, 'request-timeout'));
    };
    signal.addEventListener('abort', onAbort, {once: true});
  });
  try {
    while (true) {
      if (signal.aborted) fail(408, 'request-timeout');
      const {value, done} = await Promise.race([reader.read(), aborted]);
      if (done) break;
      size += value.byteLength;
      if (size > max) fail(413, 'body-too-large');
      parts.push(value);
    }
    const result = new Uint8Array(size);
    let offset = 0;
    for (const part of parts) { result.set(part, offset); offset += part.length; }
    return result;
  } finally {
    signal.removeEventListener('abort', onAbort);
    void reader.cancel().catch(() => {});
  }
}

/** Checks the deployment and the header shape. Firestore verifies the token itself when it is forwarded. */
function firebaseGateway(request, env) {
  const local = env.MODE === 'local' && env.FIREBASE_PROJECT_ID === 'demo-jiran'
    && ['localhost', '127.0.0.1', '[::1]'].includes(new URL(request.url).hostname);
  if (!local && (env.MODE !== 'production' || env.FIREBASE_PROJECT_ID !== 'jiran-mad')) {
    fail(503, 'service-unavailable');
  }
  const authorization = request.headers.get('authorization') || '';
  if (!/^Bearer [A-Za-z0-9_.-]+$/.test(authorization) || authorization.length > 8192) {
    fail(401, 'authentication-required');
  }
  const root = `projects/${env.FIREBASE_PROJECT_ID}/databases/(default)/documents`;
  return {local, authorization, root, base: local ? `http://127.0.0.1:8080/v1/${root}`
    : `https://firestore.googleapis.com/v1/${root}`};
}

/** UNTRUSTED until a read of an owner-only path under this uid succeeds with the same token. */
function claimedUid(authorization) {
  try {
    const part = authorization.slice(7).split('.')[1];
    const {sub} = JSON.parse(atob(part.replace(/-/g, '+').replace(/_/g, '/')));
    if (typeof sub === 'string' && /^[A-Za-z0-9_-]{1,128}$/.test(sub)) return sub;
  } catch { /* handled below */ }
  return fail(401, 'authentication-required');
}

async function jsonBody(request, maximum) {
  if (!/^application\/json(?:\s*;.*)?$/i.test(request.headers.get('content-type') || '')) fail(415, 'json-required');
  const bytes = await boundedBytes(request.body, maximum, AbortSignal.timeout(10000));
  try { return JSON.parse(new TextDecoder().decode(bytes)); } catch { return fail(400, 'invalid-request'); }
}

/** Reads documents with the caller's own token: Security Rules decide. Missing documents are null. */
async function readDocuments({authorization, root, base}, paths, fetchImpl, signal) {
  const names = paths.map(path => `${root}/${path}`);
  let response;
  try {
    response = await fetchImpl(`${base}:batchGet`, {method: 'POST', redirect: 'manual',
      headers: {authorization, 'content-type': 'application/json'}, body: JSON.stringify({documents: names}),
      signal: signal ?? AbortSignal.timeout(10000)});
  } catch { fail(503, 'database-unavailable'); }
  if (response.status === 401) fail(401, 'authentication-required');
  if (response.status === 403) fail(403, 'access-denied');
  if (!response.ok) fail(503, 'database-unavailable');
  const rows = JSON.parse(new TextDecoder().decode(
    await boundedBytes(response.body, 512 * 1024, AbortSignal.timeout(10000))));
  const found = new Map(rows.filter(row => row.found).map(row => [row.found.name, row.found.fields ?? {}]));
  return names.map(item => found.get(item) ?? null);
}
module.exports = {RequestError, fail, json, boundedBytes, firebaseGateway, claimedUid, jsonBody, readDocuments};
