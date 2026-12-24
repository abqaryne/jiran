// T2.1 only. Rebuild these synthetic pairs before running the request test.
const assert = require('node:assert/strict');
assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099');
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080');
const fromFunctions = require('node:module').createRequire(require.resolve('../functions/package.json'));
const {initializeApp, deleteApp} = fromFunctions('firebase-admin/app');
const {getAuth} = fromFunctions('firebase-admin/auth');
const {getFirestore, FieldValue} = fromFunctions('firebase-admin/firestore');
const {rankMatches} = require('../functions/src/match');
const {subject, config, scenarios} = require('../functions/fixtures/match-scenarios.json');

async function seed() {
  const app = initializeApp({projectId: 'demo-jiran'});
  try {
    const db = getFirestore(app);
    const auth = getAuth(app);
    const batch = db.batch();
    const candidates = [...scenarios.ranked, ...scenarios['missing-answers']];
    const ranking = rankMatches({subject, config, candidates});
    const uid = id => 't21-' + id;
    const initials = {'sample-self': 'S.T.', 'sample-a': 'A.A.', 'sample-b': 'B.B.', 'sample-incomplete': 'C.C.'};
    for (const {id, answers} of [subject, ...candidates]) {
      const key = uid(id);
      const account = {email: key + '@siswa.um.edu.my', password: 'fictional-match-123', emailVerified: true};
      await auth.createUser({uid: key, ...account}).catch(error => {
        if (error.code !== 'auth/uid-already-exists' && error.code !== 'auth/email-already-exists') throw error;
        return auth.updateUser(key, account);
      });
      batch.set(db.doc('users/' + key), {uid: key, initials: initials[id], gender: 'female',
        faculty: id === 'sample-b' || id === subject.id ? 'fsktm' : 'engineering', year: 2, lifestyleTags: ['tidy']});
      batch.set(db.doc('users/' + key + '/private/profile'), {fullName: 'Fictional Student',
        budgetMinSen: answers.budget.minSen, budgetMaxSen: answers.budget.maxSen, hasCar: false,
        privacy: {showPhoneToConnections: false, showBudgetToConnections: false, showPhotoToHouseholdOnly: true}});
      batch.set(db.doc('users/' + key + '/private/contact'), {firstName: 'Fictional'});
      batch.set(db.doc('matchProfiles/' + key), {uid: key, updatedAt: FieldValue.serverTimestamp(),
        answers: Object.fromEntries(Object.entries(answers).filter(([, value]) => value != null))});
    }
    for (const result of ranking.matches) {
      const [uidA, uidB] = [uid(subject.id), uid(result.candidateId)].sort();
      const matchId = uidA + '_' + uidB;
      batch.set(db.doc('matches/' + matchId), {matchId, uidA, uidB, status: 'match', statusA: 'none',
        statusB: 'none', scoreBasisPoints: result.scoreBasisPoints, score: result.score, factors: result.factors,
        reasons: result.reasons, formulaVersion: ranking.formulaVersion, weightVersion: ranking.weightVersion,
        aiGenerated: false, fallbackUsed: true, isSample: true, updatedAt: FieldValue.serverTimestamp()});
    }
    // Separate incoming request so the decline test cannot change the ranked list for sample-self.
    const [a, b] = ['sample-a', 'sample-b'].map(id => candidates.find(person => person.id === id));
    const [decline] = rankMatches({subject: a, config, candidates: [b]}).matches;
    const pair = uid(a.id) + '_' + uid(b.id);
    batch.set(db.doc('matches/' + pair), {matchId: pair, uidA: uid(a.id), uidB: uid(b.id), status: 'match',
      scoreBasisPoints: decline.scoreBasisPoints, factors: decline.factors, reasons: decline.reasons,
      statusA: 'requested', messageA: 'Fictional roommate request', statusB: 'none', isSample: true,
      updatedAt: FieldValue.serverTimestamp()});
    await batch.commit();
    console.log('Local Match scores:', ranking.matches.map(m => m.scoreBasisPoints));
  } finally {
    await deleteApp(app);
  }
}
seed().catch(error => { console.error(error.message); process.exitCode = 1; });
