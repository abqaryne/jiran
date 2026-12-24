'use strict';
const assert = require('node:assert/strict');
const {createAuthUser, makeClient} = require('./product-rules-smoke.cjs');
const {handle} = require('../worker/house-rules.js');

async function smoke() {
  const env = {MODE: 'local', FIREBASE_PROJECT_ID: 'demo-jiran'};
  const auth = 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1';
  const db = 'http://127.0.0.1:8080/v1/projects/demo-jiran/databases/(default)/documents';
  const client = token => makeClient(db, token, 'demo-jiran');
  const admin = client('owner');
  const id = 'rules-' + Date.now();
  const path = 'households/' + id;
  const [a, b, former, outsider, unverified] = await Promise.all([1, 2, 3, 4, 5].map(i =>
    createAuthUser(auth, id + i + '@siswa.um.edu.my', 'fixture-only', i !== 5)));
  const home = {householdId: id, status: 'active', memberUids: [a.uid, b.uid, former.uid, unverified.uid],
    hostUid: a.uid, name: 'Demo Household', rules: [], createdAt: new Date(), updatedAt: new Date()};
  const add = {action: 'add', text: 'Quiet'};
  const accept = {action: 'accept', index: 0, expected: add.text};
  const edit = {...accept, action: 'edit', text: 'Clean'};
  const remove = {...accept, action: 'remove'};
  async function check(actor, data, status) {
    const body = JSON.stringify(data);
    const headers = {'content-type': 'application/json', 'content-length': String(Buffer.byteLength(body))};
    if (actor.token) headers.authorization = 'Bearer ' + actor.token;
    const response = await handle(new Request('http://localhost/' + path + '/rules',
      {method: 'POST', headers, body}), env);
    assert.equal(response.status, status, data.action + ' expected ' + status + ', saw ' + response.status);
  }
  async function denied(actor, readable = false) {
    assert.equal((await client(actor.token).get(path)).ok, readable);
    for (const command of [add, accept, edit, remove]) await check(actor, command, actor.token ? 403 : 401);
  }
  async function rules() {
    return (await (await admin.get(path)).json()).fields.rules.arrayValue.values || [];
  }
  await denied(a);
  assert.ok((await admin.set(path, home)).ok);
  await check(a, add, 200);
  await check(former, accept, 200);
  assert.ok((await admin.set(path, {memberUids: [a.uid, b.uid, unverified.uid]}, ['memberUids'])).ok);
  for (const actor of [former, outsider, unverified, {}]) await denied(actor);
  assert.equal((await client(a.token).set(path, {rules: []}, ['rules'])).status, 403);
  await check(a, {...accept, acceptedBy: [b.uid]}, 400);
  await check(a, accept, 200);
  await check(a, accept, 200);
  await check(b, accept, 200);
  const votes = async () => (await rules())[0].mapValue.fields.acceptedBy.arrayValue.values || [];
  assert.deepEqual((await votes()).map(v => v.stringValue), [a.uid, b.uid]);
  await check(b, {...edit, text: '😀'.repeat(201)}, 400);
  await check(b, {...add, text: 'a'.repeat(201)}, 400);
  env.HOUSE_RULES_LIMITER = {limit: async ({key}) => ({success: key !== 'change:' + b.uid})};
  await check(b, edit, 429);
  await check(b, accept, 200);
  assert.equal((await votes()).length, 2);
  delete env.HOUSE_RULES_LIMITER;
  await check(b, edit, 200);
  assert.deepEqual(await votes(), []);
  await check(a, accept, 409);
  const inbox = await client(a.token).query('notifications', [['recipientUid', a.uid]]);
  assert.ok(inbox.ok);
  const notes = await inbox.json();
  assert.equal(notes.length, 1);
  const note = notes[0].document;
  assert.equal(note.fields.type.stringValue, 'rule_change');
  assert.equal((await client(b.token).get(note.name.split('/documents/')[1])).status, 403);
  await check(a, {...remove, expected: edit.text}, 200);
  assert.deepEqual(await rules(), []);
  await check(a, {...add, text: '😀'.repeat(200)}, 200);
  assert.ok((await admin.set(path, {status: 'closed'}, ['status'])).ok);
  await denied(b, true);
  for (const actor of [former, outsider, unverified, {}]) await denied(actor);
  console.log('PASS House rules access, reset, votes, stale edits, notifications and removal');
}
smoke().catch(error => {console.error(error); process.exitCode = 1;});
