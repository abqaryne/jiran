'use strict';
const {fail, boundedBytes} = require('./http');

const TOKEN_URL = 'https://oauth2.googleapis.com/token';
const SCOPE = 'https://www.googleapis.com/auth/datastore';
const base64url = bytes => btoa(String.fromCharCode(...bytes)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const encode = value => base64url(new TextEncoder().encode(JSON.stringify(value)));

/**
 * Short-lived Firestore tokens from the Worker secret FIREBASE_SERVICE_ACCOUNT (the JSON key of a service account that
 * needs Cloud Datastore User and, for reminders only, permission to send FCM messages). A token made here BYPASSES Security Rules: check the caller first.
 */
function createAdminTokens({fetchImpl = (...args) => globalThis.fetch(...args), now = Date.now, messaging = false} = {}) {
  let cached = {token: null, usableUntil: 0};

  async function assertion(env) {
    try {
      const account = JSON.parse(env.FIREBASE_SERVICE_ACCOUNT);
      if (account.project_id !== env.FIREBASE_PROJECT_ID || !account.client_email) throw new Error();
      const der = Uint8Array.from(atob(account.private_key.replace(/-----[A-Z ]+-----|\s/g, '')), char => char.charCodeAt(0));
      const algorithm = {name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256'};
      const key = await crypto.subtle.importKey('pkcs8', der, algorithm, false, ['sign']);
      const issued = Math.floor(now() / 1000);
      const unsigned = `${encode({alg: 'RS256', typ: 'JWT'})}.${encode({iss: account.client_email, scope: messaging
        ? SCOPE + ' https://www.googleapis.com/auth/firebase.messaging' : SCOPE,
        aud: TOKEN_URL, iat: issued, exp: issued + 3600})}`;
      const signature = await crypto.subtle.sign(algorithm, key, new TextEncoder().encode(unsigned));
      return `${unsigned}.${base64url(new Uint8Array(signature))}`;
    } catch { return fail(503, 'server-key-not-configured'); } // Never say what was wrong with a secret.
  }

  return {async get(env) {
    if (now() < cached.usableUntil) return cached.token;
    const body = new URLSearchParams({grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: await assertion(env)});
    let reply;
    try {
      const response = await fetchImpl(TOKEN_URL, {method: 'POST', redirect: 'manual', signal: AbortSignal.timeout(5000),
        headers: {'content-type': 'application/x-www-form-urlencoded'}, body: body.toString()});
      if (!response.ok) throw new Error();
      reply = JSON.parse(new TextDecoder().decode(await boundedBytes(response.body, 16384, AbortSignal.timeout(5000))));
      if (typeof reply.access_token !== 'string' || !Number.isFinite(reply.expires_in)) throw new Error();
    } catch { return fail(503, 'server-key-refused'); }
    cached = {token: reply.access_token, usableUntil: now() + (reply.expires_in - 300) * 1000};
    return cached.token;
  }};
}
module.exports = {createAdminTokens};
