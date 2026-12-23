'use strict';
/**
 * The Worker's routes against the real Security Rules and Auth emulator. Only the routing provider is replaced.
 * Run from backend: firebase emulators:exec --project demo-jiran --only auth,firestore "node scripts/worker-smoke.cjs"
 */
const assert = require('node:assert/strict');
const {createCommuteWorker} = require('../worker/commute');

const project = process.env.GCLOUD_PROJECT || 'demo-jiran';
const authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST || '127.0.0.1:9099';
assert.equal(project, 'demo-jiran', 'Local project only');
assert.equal(authHost, '127.0.0.1:9099', 'Local emulator only');
const base = `http://127.0.0.1:8080/v1/projects/${project}/databases/(default)/documents`;
const field = value => typeof value === 'string' ? {stringValue: value}
  : typeof value === 'boolean' ? {booleanValue: value} : {doubleValue: value};

async function post(url, body, token) {
  const response = await fetch(url, {method: 'POST', signal: AbortSignal.timeout(10000),
    headers: {'Content-Type': 'application/json', ...(token ? {Authorization: `Bearer ${token}`} : {})}, body: JSON.stringify(body)});
  return response.json();
}
async function seed(path, data) {
  const response = await fetch(`${base}/${path}`, {method: 'PATCH', signal: AbortSignal.timeout(10000),
    headers: {Authorization: 'Bearer owner', 'Content-Type': 'application/json'},
    body: JSON.stringify({fields: Object.fromEntries(Object.entries(data).map(([key, value]) => [key, field(value)]))})});
  assert.equal(response.status, 200, `seed ${path}`);
}
async function account(verify) {
  const auth = `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts`;
  const email = `worker-${verify}-${Date.now()}@siswa.um.edu.my`, password = 'local-test-only-1';
  const {idToken, localId} = await post(`${auth}:signUp?key=demo-key`, {email, password, returnSecureToken: true});
  if (!verify) return {token: idToken, uid: localId};
  await post(`${auth}:update?key=demo-key`, {localId, emailVerified: true}, 'owner');
  const login = await post(`${auth}:signInWithPassword?key=demo-key`, {email, password, returnSecureToken: true});
  return {token: login.idToken, uid: localId};
}

async function main() {
  let providerCalls = 0;
  const worker = createCommuteWorker({fetchImpl: async (url, options) => {
    if (!String(url).startsWith('https://api.openrouteservice.org/') && !String(url).startsWith('https://api.heigit.org/')) return fetch(url, options);
    providerCalls++;
    const body = JSON.parse(options.body);
    if (!String(url).includes('/matrix/')) return Response.json({routes: [{summary: {duration: 1500, distance: 1900}}]});
    const grid = value => body.sources.map(() => body.destinations.map(() => value));
    return Response.json({durations: grid(300), distances: grid(400)});
  }});
  const env = {MODE: 'local', FIREBASE_PROJECT_ID: project, ORS_API_KEY: 'not-a-real-key'};
  const call = async (path, body, token) => {
    const response = await worker.fetch(new Request(`http://127.0.0.1:8787${path}`, {method: 'POST',
      headers: {'Content-Type': 'application/json', ...(token ? {Authorization: `Bearer ${token}`} : {})}, body: JSON.stringify(body)}), env);
    return {status: response.status, body: await response.json()};
  };
  const viewer = await account(true), other = await account(true), unverified = await account(false);
  const home = {lat: 3.11297, lng: 101.66673, coordinateSource: 'area_center_estimate', ownerUid: other.uid};
  await Promise.all([
    seed(`users/${viewer.uid}`, {faculty: 'fsktm'}), seed(`users/${viewer.uid}/private/profile`, {hasCar: true}),
    seed(`users/${unverified.uid}`, {faculty: 'fsktm'}), seed(`users/${other.uid}`, {}),
    seed('listings/w-active', {...home, status: 'active'}), seed('listings/w-draft', {...home, status: 'draft'}),
    seed('rooms/w-room', {listingId: 'w-active'}), seed('rooms/w-draft-room', {listingId: 'w-draft'}),
  ]);
  const one = {listingId: 'w-active', roomId: 'w-room'};
  // A token whose payload names another user: the emulator does not check signatures, so only the shape can be refused here.
  const denied = [
    ['no token', '/commute', one, null, 401],
    ['malformed token', '/commute', one, 'garbage', 401],
    ['unverified email', '/commute', one, unverified.token, 403],
    ['draft Listing of someone else', '/commute', {listingId: 'w-draft', roomId: 'w-draft-room'}, viewer.token, 403],
    ['Room of another Listing', '/commute', {listingId: 'w-active', roomId: 'w-draft-room'}, viewer.token, 403],
    ['unknown Listing', '/commute', {listingId: 'w-none', roomId: 'w-room'}, viewer.token, 403],
    ['no faculty', '/commute', one, other.token, 409],
    ['route page without a token', '/transit-route', one, null, 401],
    ['route page with an unverified email', '/transit-route', one, unverified.token, 403],
    ['route page of a Room of another Listing', '/transit-route', {listingId: 'w-active', roomId: 'w-draft-room'}, viewer.token, 403],
    ['cards without a token', '/commute/cards', {listingIds: ['w-active']}, null, 401],
    ['cards with an unverified email', '/commute/cards', {listingIds: ['w-active']}, unverified.token, 403],
    ['cards with one draft', '/commute/cards', {listingIds: ['w-active', 'w-draft']}, viewer.token, 403],
  ];
  for (const [label, path, body, token, status] of denied) {
    const result = await call(path, body, token);
    assert.equal(result.status, status, `${label}: ${JSON.stringify(result)}`);
  }
  assert.equal(providerCalls, 0, 'A refused request must not reach the routing provider');

  const options = await call('/commute', one, viewer.token);
  assert.equal(options.status, 200, JSON.stringify(options.body));
  assert.equal(options.body.selectedMode, 'walking');
  assert.equal(options.body.originPrecision, 'area_center');
  const cards = await call('/commute/cards', {listingIds: ['w-active']}, viewer.token);
  assert.equal(cards.status, 200, JSON.stringify(cards.body));
  assert.equal(cards.body.cards[0].durationSeconds, 300);
  const route = await call('/transit-route', one, viewer.token);
  assert.equal(route.status, 200, JSON.stringify(route.body)); // Available or not depends on the time of day.
  assert.ok(Array.isArray(route.body.steps));
  console.log(`PASS: Worker refuses ${denied.length} kinds of request before routing and answers a verified student`);
}
main().catch(error => { console.error(error); process.exitCode = 1; });
