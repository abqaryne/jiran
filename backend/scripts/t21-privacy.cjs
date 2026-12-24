'use strict';
// Supplemental N02 checks for demo-jiran only. Requires the E3.1 savedRooms rules.
const assert = require('node:assert/strict');
const {randomUUID} = require('node:crypto');
const {createAuthUser, makeClient, encodeFields} = require('./product-rules-smoke.cjs');

async function run() {
  assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099');
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080');
  assert.equal(process.env.GCLOUD_PROJECT, 'demo-jiran');
  const project = 'demo-jiran';
  const root = 'projects/demo-jiran/databases/(default)/documents';
  const client = token => makeClient('http://127.0.0.1:8080/v1/' + root, token, project);
  async function student(verified = true) {
    const user = await createAuthUser('http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1',
      randomUUID() + '@siswa.um.edu.my', 'fictional-student-only', verified);
    return {uid: user.uid, db: client(user.token)};
  }
  const a = await student();
  const b = await student();
  const c = await student();
  const remaining = await student();
  const pending = await student(false);
  let allowed = 0;
  let denied = 0;
  async function expect(request, status, label) {
    const response = await request;
    assert.equal(response.status, status, label + ': got ' + response.status);
    await response.arrayBuffer();
    if (status === 200) allowed++;
    else denied++;
    console.log(status, label);
  }

  const id = randomUUID();
  const room = 'users/' + a.uid + '/savedRooms/' + id;
  const save = db => db.commit([{
    update: {name: root + '/' + room, fields: encodeFields({roomId: id, listingId: 'listing-' + id})},
    updateTransforms: [{fieldPath: 'savedAt', setToServerValue: 'REQUEST_TIME'}],
  }]);
  await expect(save(a.db), 200, 'owner saves Room');
  await expect(a.db.get(room), 200, 'owner reads saved Room');
  await expect(client(null).get(room), 403, 'signed out saved Room read');
  await expect(pending.db.get(room), 403, 'unverified saved Room read');
  await expect(b.db.get(room), 403, 'other student cannot read saved Room');
  await expect(save(b.db), 403, 'other student cannot replace saved Room');
  await expect(b.db.delete(room), 403, 'other student cannot delete saved Room');
  await expect(a.db.delete(room), 200, 'owner removes saved Room');

  const group = 'groups/' + id;
  const evaluation = 'unitEvaluations/' + id;
  const members = {createdByUid: a.uid, memberUids: [a.uid, b.uid, remaining.uid]};
  await expect(a.db.set(group, members), 403, 'creator cannot pre-enrol other members');
  await expect(a.db.set(group, {createdByUid: a.uid, memberUids: [a.uid]}), 200, 'creator starts alone');
  await expect(a.db.set(group, members), 200, 'creator adds members');
  await expect(b.db.set(group, {...members, memberUids: [b.uid]}), 403, 'non-creator cannot change roster');
  await expect(b.db.get(group), 200, 'second member reads Group');
  const data = {createdByUid: a.uid, groupId: null, evalId: id, buildingName: 'Fictional Unit'};
  await expect(a.db.set(evaluation, data), 200, 'creator saves private Evaluation');
  await expect(b.db.get(evaluation), 403, 'membership alone does not share private Evaluation');
  await expect(a.db.set(evaluation, {...data, groupId: id}), 200, 'creator shares Evaluation with Group');
  await expect(b.db.get(evaluation), 200, 'member reads shared Evaluation');
  await expect(b.db.delete(evaluation), 403, 'member cannot delete creator Evaluation');
  for (const [actor, db] of [['signed out', client(null)], ['unverified', pending.db], ['unrelated', c.db]]) {
    await expect(db.get(group), 403, actor + ' Group read');
    await expect(db.get(evaluation), 403, actor + ' shared Evaluation read');
    await expect(db.set(group, members), 403, actor + ' Group update');
    await expect(db.set(evaluation, data), 403, actor + ' Evaluation update');
  }
  await expect(a.db.set(group, {...members, memberUids: [a.uid, remaining.uid]}), 200, 'remove second member');
  await expect(b.db.get(group), 403, 'former member loses Group access');
  await expect(b.db.get(evaluation), 403, 'former member loses Evaluation access');
  await expect(a.db.get(evaluation), 200, 'creator retains access');
  await expect(a.db.delete(evaluation), 200, 'creator removes Evaluation');
  // PRD section 8 lists Household access but its NFR2 paragraph says Connection only.
  // Record the disputed case separately from the unambiguous controls.
  const admin = client('owner');
  const phone = 'users/' + a.uid + '/private/phone';
  const household = 'households/' + id;
  const roster = {householdId: id, memberUids: [a.uid, b.uid], status: 'active'};
  assert.equal((await admin.set(household, roster)).status, 200);
  for (const uid of roster.memberUids) {
    assert.equal((await admin.set('users/' + uid + '/private/membership', {householdId: id})).status, 200);
  }
  await expect(a.db.set(phone, {phoneNumber: 'fictional'}), 200, 'owner saves fictional phone');
  await expect(c.db.get(phone), 403, 'unrelated student phone read');
  const observed = await b.db.get(phone);
  assert.ok([200, 403].includes(observed.status));
  console.log('REVIEW: active Household without Connection, phone read HTTP', observed.status);
  await observed.arrayBuffer();
  assert.equal((await admin.set(household, {...roster, status: 'closed'})).status, 200);
  await expect(b.db.get(phone), 403, 'closed Household no longer grants phone access');
  console.log('PASS:', allowed, 'allowed and', denied, 'denied');
}
run().catch(error => {
  console.error(error);
  process.exitCode = 1;
});
