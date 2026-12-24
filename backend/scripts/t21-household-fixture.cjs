// Disposable local members stand in for the pending invite flow.
const assert = require('node:assert/strict');
assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099');
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080');
const fromFunctions = require('node:module').createRequire(require.resolve('../functions/package.json'));
const {initializeApp, deleteApp} = fromFunctions('firebase-admin/app');
const {getAuth} = fromFunctions('firebase-admin/auth');
const {getFirestore, FieldValue} = fromFunctions('firebase-admin/firestore');

async function seed() {
  const app = initializeApp({projectId: 'demo-jiran'});
  try {
    const auth = getAuth(app);
    const db = getFirestore(app);
    const batch = db.batch();
    const householdId = 't21-household';
    const memberUids = ['t21-host', 't21-member'];
    const now = FieldValue.serverTimestamp();
    for (const uid of memberUids) {
      const account = {email: uid + '@siswa.um.edu.my', password: 'Test1234', emailVerified: true};
      await auth.createUser({uid, ...account}).catch(error => {
        if (error.code !== 'auth/uid-already-exists') throw error;
        return auth.updateUser(uid, account);
      });
      batch.set(db.doc('users/' + uid + '/private/membership'), {householdId, updatedAt: now});
    }
    batch.set(db.doc('households/' + householdId), {householdId, memberUids, hostUid: memberUids[0],
      name: 'Fictional Unit', inviteCode: 'QA1234', rules: [], status: 'active', createdAt: now, updatedAt: now});
    batch.delete(db.doc('expenses/t21-groceries'));
    batch.delete(db.doc('chores/t21-kitchen'));
    await batch.commit();
  } finally {
    await deleteApp(app);
  }
}
seed().catch(error => {
  console.error(error);
  process.exitCode = 1;
});
