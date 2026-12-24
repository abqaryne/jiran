'use strict';
const assert = require('node:assert/strict');
const {randomUUID} = require('node:crypto');
const {createAuthUser, makeClient, encodeFields} = require('./product-rules-smoke.cjs');

async function run() {
  assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099');
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080');
  const root = 'projects/demo-jiran/databases/(default)/documents';
  const client = token => makeClient('http://127.0.0.1:8080/v1/' + root, token, 'demo-jiran');
  const admin = client('owner');
  const student = verified => createAuthUser('http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1',
    randomUUID() + '@siswa.um.edu.my', 'fictional-student', verified);
  const member = await student(true);
  const former = await student(true);
  const actors = {member: client(member.token), former: client(former.token),
    outsider: client((await student(true)).token), unverified: client((await student(false)).token),
    anonymous: client(null)};
  let count = 0;
  for (const state of ['active', 'closed', 'missing']) {
    const householdId = randomUUID();
    const home = 'households/' + householdId;
    const set = async roster => assert.equal((await admin.set(home, {householdId,
      memberUids: roster, status: state})).status, 200);
    if (state !== 'missing') {
      await set([member.uid, former.uid]);
      await set([member.uid]);
    }
    const record = choreId => ({householdId, choreId, task: 'Sweep floor', dueDate: new Date(),
      frequency: 'daily', rotation: [member.uid], currentUid: member.uid, done: false});
    for (const [actor, db] of Object.entries(actors)) {
      const id = randomUUID();
      const path = 'chores/' + id;
      const now = {fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'};
      const newId = randomUUID();
      assert.equal((await admin.set(path, {...record(id), createdAt: new Date(), updatedAt: new Date()})).status, 200);
      const operations = {
        read: () => db.get(path),
        create: () => db.commit([{update: {name: root + '/chores/' + newId, fields: encodeFields(record(newId))},
          updateTransforms: [now, {fieldPath: 'createdAt', setToServerValue: 'REQUEST_TIME'}]}]),
        update: () => db.commit([{update: {name: root + '/' + path, fields: encodeFields({done: true})},
          updateMask: {fieldPaths: ['done']}, updateTransforms: [now]}]),
        delete: () => db.delete(path),
      };
      for (const [op, call] of Object.entries(operations)) {
        const allowed = actor === 'member' && (state === 'active' || (state === 'closed' && op === 'read'));
        const response = await call();
        assert.equal(response.status, allowed ? 200 : 403, [actor, state, op, response.status].join(' '));
        await response.arrayBuffer();
        count++;
      }
    }
  }
  console.log('PASS:', count, 'chore access cases');
}
run().catch(error => {console.error(error); process.exitCode = 1;});
