'use strict';
// E3.5 (FR6.1): proves who is calling before the Worker spends the AI quota.
// NEEDS HUMAN REVIEW (Aaron): this is the only identity check on this route. The Listing routes pass
// the token on to Firestore, which verifies it. This route makes no Firestore call, so nothing else would.
//
// The checks follow "Verify ID tokens using a third-party JWT library":
// https://firebase.google.com/docs/auth/admin/verify-id-tokens (read 22 Dec 2026), and Aaron's
// experiments/worker-feasibility. The last check is the access rule of the Firestore Rules
// (isVerifiedUmUser): a verified UM student email.
//
// Not checked here: a token revoked in the last hour (that needs the Admin SDK).

const KEYS_URL = 'https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com';
const UM_EMAIL = /^[^@]+@siswa[.]um[.]edu[.]my$/; // the same pattern as firestore.rules
const MAX_TOKEN_LENGTH = 8192;
const MAX_KEYS_BYTES = 65536;
const MAX_KEY_AGE_MS = 6 * 60 * 60 * 1000;
const REFRESH_WAIT_MS = 30 * 1000;
const KEYS_TIMEOUT_MS = 3000;

class AuthError extends Error {
  constructor(status, code) { super(code); this.status = status; }
}
const denied = () => new AuthError(401, 'authentication-required');
const unavailable = () => new AuthError(503, 'authentication-unavailable');
const isObject = value => value !== null && typeof value === 'object' && !Array.isArray(value);

function decode(part) {
  const text = atob(part.replace(/-/g, '+').replace(/_/g, '/'));
  return Uint8Array.from(text, character => character.charCodeAt(0));
}

function readToken(authorization) {
  const match = /^Bearer ([A-Za-z0-9_-]+)\.([A-Za-z0-9_-]+)\.([A-Za-z0-9_-]*)$/.exec(authorization || '');
  if (!match || authorization.length > MAX_TOKEN_LENGTH) throw denied();
  try {
    const json = part => JSON.parse(new TextDecoder('utf-8', {fatal: true}).decode(decode(part)));
    const token = {header: json(match[1]), claims: json(match[2]), signature: decode(match[3]),
      signed: new TextEncoder().encode(`${match[1]}.${match[2]}`)};
    if (!isObject(token.header) || !isObject(token.claims)) throw denied();
    return token;
  } catch { throw denied(); }
}

/** Issuer, audience, times and subject, then the UM student rule. */
function checkClaims(claims, projectId, nowSeconds) {
  const time = name => Number.isSafeInteger(claims[name]) && claims[name] >= 0;
  if (claims.aud !== projectId || claims.iss !== `https://securetoken.google.com/${projectId}`
      || !['exp', 'iat', 'auth_time'].every(time)
      || claims.exp <= nowSeconds || claims.iat > nowSeconds || claims.auth_time > nowSeconds
      || typeof claims.sub !== 'string' || claims.sub === '' || claims.sub.length > 128
      || claims.firebase?.tenant !== undefined) throw denied();
  if (claims.email_verified !== true || typeof claims.email !== 'string' || !UM_EMAIL.test(claims.email)) {
    throw new AuthError(403, 'um-student-required');
  }
  return {uid: claims.sub};
}

/** How long Google lets us reuse its keys: Cache-Control max-age minus Age, at most six hours. */
function keyLifetimeMs(headers) {
  const maxAge = /(?:^|,)\s*max-age=(\d+)/i.exec(headers.get('cache-control') || '');
  const left = maxAge ? Number(maxAge[1]) - Number(headers.get('age') || 0) : 0;
  return left > 0 ? Math.min(left * 1000, MAX_KEY_AGE_MS) : 0;
}

/**
 * @param now milliseconds since 1970, replaceable in tests
 * Keys are cached per Worker instance. Only data is shared between requests, never a pending fetch,
 * because Cloudflare does not let one request wait for another request's network call.
 */
function createTokenVerifier({fetchImpl = globalThis.fetch, cryptoApi = globalThis.crypto,
  now = () => Date.now()} = {}) {
  let cache = {keys: [], expiresAt: 0, fetchedAt: -Infinity};

  async function loadKeys() {
    try {
      const response = await fetchImpl(KEYS_URL, {redirect: 'manual', signal: AbortSignal.timeout(KEYS_TIMEOUT_MS)});
      if (response.status !== 200) throw unavailable();
      const text = await response.text();
      const {keys} = text.length <= MAX_KEYS_BYTES ? JSON.parse(text) : {};
      if (!Array.isArray(keys) || keys.length === 0) throw unavailable();
      cache = {keys, fetchedAt: now(), expiresAt: now() + keyLifetimeMs(response.headers)};
      return keys;
    } catch { throw unavailable(); }
  }

  /** The key named in the token. An unknown name reloads the keys (Google rotates them), at most every 30 s. */
  async function findKey(kid) {
    const named = keys => keys.find(key => isObject(key) && key.kid === kid && key.kty === 'RSA');
    if (now() < cache.expiresAt) {
      const known = named(cache.keys);
      if (known) return known;
      if (now() - cache.fetchedAt < REFRESH_WAIT_MS) throw denied();
    }
    const fresh = named(await loadKeys());
    if (!fresh) throw denied();
    return fresh;
  }

  /** Production: Google's signature, then the claims. Throws AuthError; the message never holds token data. */
  async function verify(authorization, projectId) {
    const token = readToken(authorization);
    if (token.header.alg !== 'RS256' || typeof token.header.kid !== 'string' || token.header.kid === ''
        || token.header.crit !== undefined) throw denied();
    const {n, e} = await findKey(token.header.kid);
    let valid;
    try {
      const algorithm = {name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256'};
      const key = await cryptoApi.subtle.importKey('jwk', {kty: 'RSA', n, e}, algorithm, false, ['verify']);
      valid = await cryptoApi.subtle.verify(algorithm, key, token.signature, token.signed);
    } catch { throw unavailable(); }
    if (!valid) throw denied();
    return checkClaims(token.claims, projectId, Math.floor(now() / 1000));
  }

  return {verify};
}

/**
 * LOCAL ONLY. The Firebase Auth emulator does not sign its tokens (alg "none"), so there is no signature to
 * check. The project ID is fixed to demo-jiran here and is not a parameter: a token for the live project is
 * refused even if this function were called by mistake. search.js calls it only for a loopback address in
 * MODE "local".
 */
function readEmulatorToken(authorization, now = Date.now()) {
  const token = readToken(authorization);
  if (token.header.alg !== 'none' || token.signature.length !== 0) throw denied();
  return checkClaims(token.claims, 'demo-jiran', Math.floor(now / 1000));
}

module.exports = {createTokenVerifier, readEmulatorToken, AuthError, KEYS_URL};
