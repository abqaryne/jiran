'use strict';
// Disposable seed for HouseRulesFlowTest, always restricted to the local Emulator Suite.
const assert = require('node:assert/strict');
const {createRequire} = require('node:module');
const dep = createRequire(require.resolve('../functions/package.json'));
const {initializeApp, deleteApp} = dep('firebase-admin/app');
const {getAuth} = dep('firebase-admin/auth');
const {getFirestore, FieldValue} = dep('firebase-admin/firestore');

async function seed() {
  assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099');
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080');
  const app = initializeApp({projectId: 'demo-jiran'});
  try {
    const db = getFirestore(app);
    const auth = getAuth(app);
    const householdId = 'rules-demo';
    const memberUids = ['Maya-rules-test', 'Rina-rules-test', 'Aisy-rules-test'];
    const now = FieldValue.serverTimestamp();
    const batch = db.batch();
    for (const uid of memberUids) {
      const profile = {email: uid.toLowerCase() + '@siswa.um.edu.my', password: 'fictional-rules', emailVerified: true};
      await auth.createUser({uid, ...profile}).catch(error => {
        if (error.code !== 'auth/uid-already-exists') throw error;
        return auth.updateUser(uid, profile);
      });
      batch.set(db.doc('users/' + uid + '/private/membership'), {householdId, updatedAt: now});
      batch.set(db.doc('users/' + uid), {uid, initials: uid[0]});
    }
    batch.set(db.doc('households/rules-not-a-member'), {householdId: 'rules-not-a-member',
      memberUids: ['Rina-rules-test'], status: 'active'});
    batch.set(db.doc('households/' + householdId), {householdId, memberUids, hostUid: memberUids[0],
      name: 'Demo Household', inviteCode: 'TEST76', status: 'active', rules: [], createdAt: now, updatedAt: now});
    const rules = [
      {text: 'Quiet hours 11 pm to 7 am', acceptedBy: memberUids.slice(1)},
      {text: 'Guests: tell the house first', acceptedBy: memberUids},
      {text: 'Clean as you cook', acceptedBy: memberUids.slice(0, 1)},
    ];
    for (const status of ['active', 'closed']) {
      const key = 'rules-' + status;
      batch.set(db.doc('households/' + key), {householdId: key, memberUids, hostUid: memberUids[0],
        name: 'Demo Household', status, rules, createdAt: now, updatedAt: now});
    }
    await batch.commit();
  } finally {
    await deleteApp(app);
  }
}
seed().catch(error => {console.error(error); process.exitCode = 1;});
