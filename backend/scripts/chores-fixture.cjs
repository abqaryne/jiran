'use strict';
// Disposable seed for ChoresFlowTest, always restricted to the local Emulator Suite.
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
    const householdId = 'chores-demo';
    const memberUids = ['Maya-test', 'Rina-test', 'Aisy-test'];
    const now = FieldValue.serverTimestamp();
    const batch = db.batch();
    const existing = await db.collection('chores').where('householdId', '==', householdId).get();
    for (const doc of existing.docs) batch.delete(doc.ref);
    for (const uid of memberUids) {
      const profile = {email: uid.toLowerCase() + '@siswa.um.edu.my', password: 'fictional-chores', emailVerified: true};
      await auth.createUser({uid, ...profile}).catch(error => {
        if (error.code !== 'auth/uid-already-exists') throw error;
        return auth.updateUser(uid, profile);
      });
      batch.set(db.doc('users/' + uid + '/private/membership'), {householdId, updatedAt: now});
      batch.set(db.doc('users/' + uid), {uid, initials: uid[0]});
    }
    batch.set(db.doc('households/chores-not-a-member'), {householdId: 'chores-not-a-member',
      memberUids: ['Rina-test'], status: 'active'});
    batch.set(db.doc('households/' + householdId), {householdId, memberUids, hostUid: memberUids[0],
      name: 'Demo Household', inviteCode: 'TEST75', status: 'active', rules: [], createdAt: now, updatedAt: now});
    batch.set(db.doc('households/chores-closed'), {householdId: 'chores-closed',
      memberUids, hostUid: memberUids[0], status: 'closed', name: 'Former Household'});
    batch.set(db.doc('chores/archived-demo'), {choreId: 'archived-demo', householdId: 'chores-closed',
      task: 'Archived task', frequency: 'weekly', rotation: memberUids, currentUid: memberUids[0],
      closedDueDate: new Date('2026-04-01T16:00:00Z'), done: false, createdAt: now, updatedAt: now});
    await batch.commit();
  } finally {
    await deleteApp(app);
  }
}
seed().catch(error => {console.error(error); process.exitCode = 1;});
