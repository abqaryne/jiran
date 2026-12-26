'use strict';
/**
 * E9.2: the Group route against the Auth and Firestore emulators, with real transactions and the real Security Rules.
 * Run from backend: firebase emulators:exec --project demo-jiran --only auth,firestore "node scripts/group-smoke.cjs"
 */
const assert = require('node:assert/strict');
const {createGroupWorker} = require('../worker/groups');

const env = {MODE: 'local', FIREBASE_PROJECT_ID: 'demo-jiran'};
assert.equal(process.env.GCLOUD_PROJECT || 'demo-jiran', 'demo-jiran', 'Local project only');
const auth = 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts';
const documents = 'http://127.0.0.1:8080/v1/projects/demo-jiran/databases/(default)/documents';
const worker = createGroupWorker();
let count = 0;

async function post(url, body, token) {
  const response = await fetch(url, {method: 'POST', signal: AbortSignal.timeout(10000),
    headers: {'Content-Type': 'application/json', ...(token ? {Authorization: `Bearer ${token}`} : {})}, body: JSON.stringify(body)});
  return response.json();
}
async function student(verified = true, domain = 'siswa.um.edu.my') {
  const email = `group-${Date.now()}-${count++}@${domain}`, password = 'local-test-only-1';
  const {localId, idToken} = await post(`${auth}:signUp?key=demo-key`, {email, password, returnSecureToken: true});
  if (!verified) return {uid: localId, token: idToken};
  await post(`${auth}:update?key=demo-key`, {localId, emailVerified: true}, 'owner');
  return {uid: localId, token: (await post(`${auth}:signInWithPassword?key=demo-key`, {email, password, returnSecureToken: true})).idToken};
}
async function call(who, body) {
  const response = await worker.fetch(new Request('http://127.0.0.1:8787/groups', {method: 'POST',
    headers: {'content-type': 'application/json', ...(who ? {authorization: `Bearer ${who.token}`} : {})}, body: JSON.stringify(body)}), env);
  return {status: response.status, ...await response.json()};
}
const read = async (who, id) => {
  const response = await fetch(`${documents}/groups/${id}`, {headers: {Authorization: `Bearer ${who?.token ?? 'owner'}`}, signal: AbortSignal.timeout(10000)});
  return {status: response.status, fields: (await response.json()).fields};
};
const roster = ({fields}) => fields.memberUids.arrayValue.values.map(value => value.stringValue);
const answer = (groupId, who, accept = true) => ({action: 'answer', groupId, uid: who.uid, accept});

async function main() {
  const [amy, ben, cat, dan, eve, unverified, staff] = await Promise.all(
    [student(), student(), student(), student(), student(), student(false), student(true, 'um.edu.my')]);
  const create = {action: 'create', name: '', maxMembers: 3};
  assert.equal((await call(null, create)).status, 401);
  assert.equal((await call(unverified, create)).status, 403);
  assert.equal((await call(staff, create)).status, 403);

  // Pressing Create twice at the same moment must not make two Groups.
  const twice = await Promise.all([call(amy, create), call(amy, create)]);
  assert.deepEqual(twice.map(result => result.status).sort(), [200, 409], JSON.stringify(twice));
  const {groupId, inviteCode} = twice.find(result => result.status === 200);
  assert.match(inviteCode, /^[A-Z0-9]{6}$/);
  const join = {action: 'join', code: inviteCode};

  assert.equal((await call(ben, {...join, code: inviteCode === 'AAAAAA' ? 'BBBBBB' : 'AAAAAA'})).error, 'wrong-code');
  assert.equal((await call(ben, join)).createdByUid, amy.uid);
  assert.equal((await read(ben, groupId)).status, 403, 'A join request opens nothing');
  assert.equal((await call(cat, answer(groupId, ben))).status, 403, 'Only the creator answers');
  assert.equal((await call(amy, answer(groupId, ben))).status, 200);
  assert.equal((await read(ben, groupId)).status, 200, 'A member reads the Group');
  assert.equal((await call(ben, answer(groupId, ben))).status, 403);

  // Three people ask at the same moment, then two are accepted at the same moment for the last spot.
  const asked = await Promise.all([cat, dan, eve].map(who => call(who, join)));
  assert.deepEqual(asked.map(result => result.status), [200, 200, 200], JSON.stringify(asked));
  assert.equal((await read(amy, groupId)).fields.joinRequests.arrayValue.values.length, 3, 'No request was lost');
  const race = await Promise.all([call(amy, answer(groupId, cat)), call(amy, answer(groupId, dan))]);
  assert.deepEqual(race.map(result => result.status).sort(), [200, 409], JSON.stringify(race));
  assert.equal(roster(await read(amy, groupId)).length, 3, 'Never more than the maximum');

  assert.deepEqual(await call(amy, {action: 'leave', groupId}), {status: 200, groupId, dissolved: false});
  assert.equal((await read(amy, groupId)).status, 403, 'Who left reads nothing');
  assert.equal((await read(ben, groupId)).fields.createdByUid.stringValue, ben.uid, 'The next member answers requests');
  const third = roster(await read(ben, groupId)).find(uid => uid !== ben.uid) === cat.uid ? cat : dan;
  assert.equal((await call(third, {action: 'leave', groupId})).dissolved, true);
  assert.equal((await read(ben, groupId)).fields.status.stringValue, 'dissolved');
  assert.equal((await call(ben, create)).status, 200, 'After that, a new Group is possible');
  console.log('PASS: Group create, code, join, accept, leave and two races');
}
main().catch(error => { console.error(error); process.exitCode = 1; });
