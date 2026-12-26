// Disposable local fixture for UnitEvaluationPersistenceTest; never accepts a live target.
const assert = require('node:assert/strict');
assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099');
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080');
const fromFunctions = require('node:module').createRequire(require.resolve('../functions/package.json'));
const {initializeApp, deleteApp} = fromFunctions('firebase-admin/app');
const {getAuth} = fromFunctions('firebase-admin/auth');
const {getFirestore} = fromFunctions('firebase-admin/firestore');

async function main() {
  const app = initializeApp({projectId: 'demo-jiran'});
  try {
    const user = {uid: 'evaluation-fixture-student', email: 'evaluation-fixture@siswa.um.edu.my',
      password: 'fictional-local-test-password', emailVerified: true};
    await getAuth(app).createUser(user).catch(error => {
      if (error.code !== 'auth/uid-already-exists' && error.code !== 'auth/email-already-exists') throw error;
      return getAuth(app).updateUser(user.uid, user);
    });
    const db = getFirestore(app), batch = db.batch();
    const old = await db.collection('unitEvaluations').where('createdByUid', '==', user.uid).get();
    for (const doc of old.docs) batch.delete(doc.ref);
    batch.set(db.doc('areas/fictional-area'), {areaId: 'fictional-area', name: 'Fictional area', lat: 3.11, lng: 101.66});
    batch.set(db.doc('unitEvaluations/fixture-of-someone-else'), {evalId: 'fixture-of-someone-else',
      createdByUid: 'evaluation-fixture-other', groupId: null, buildingName: 'Fictional private building',
      totalRentSen: 100000, rooms: [{type: 'master', priceSen: 100000}]});
    await batch.commit();
    console.log('Disposable demo-jiran Evaluation fixture ready. No live project was contacted.');
  } finally {
    await deleteApp(app);
  }
}
main().catch(error => { console.error(error.message); process.exitCode = 1; });
