import {importPKCS8, SignJWT} from 'jose';
import handler from './handler.js';

async function credential(env) {
  const endpoint = 'https://oauth2.googleapis.com/token';
  const key = await importPKCS8(env.GOOGLE_PRIVATE_KEY, 'RS256');
  const assertion = await new SignJWT({scope: 'https://www.googleapis.com/auth/datastore'})
    .setProtectedHeader({alg: 'RS256'}).setIssuer(env.GOOGLE_CLIENT_EMAIL)
    .setAudience(endpoint).setIssuedAt().setExpirationTime('10m').sign(key);
  const res = await fetch(endpoint, {method: 'POST', redirect: 'error',
    body: new URLSearchParams({grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion})});
  if (!res.ok) throw new Error('Service authentication unavailable');
  return (await res.json()).access_token;
}

export default {
  fetch(request, env) {
    return handler.handle(request, env, credential);
  },
};
