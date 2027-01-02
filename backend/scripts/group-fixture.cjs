'use strict';
// Disposable local fixture for GroupPersistenceTest: two fictional students with a Connection, one empty Unit, and the
// Group and Household routes on 127.0.0.1:8787. It never accepts a live target. Run from backend:
// firebase emulators:exec --project demo-jiran --only auth,firestore "node scripts/group-fixture.cjs <command for the device test>"
const assert = require('node:assert/strict');
const http = require('node:http');
const {spawn} = require('node:child_process');
assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099');
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080');
const fromFunctions = require('node:module').createRequire(require.resolve('../functions/package.json'));
const {initializeApp, deleteApp} = fromFunctions('firebase-admin/app');
const {getAuth} = fromFunctions('firebase-admin/auth');
const {getFirestore, Timestamp} = fromFunctions('firebase-admin/firestore');
const {createGroupWorker} = require('../worker/groups');
const {createHouseholdApi} = require('../worker/household-api');

async function seed(app) {
  const db = getFirestore(app), now = Timestamp.now();
  for (const [uid, initials, firstName] of [['group-amy', 'AR', 'Amy'], ['group-ben', 'BT', 'Ben']]) {
    const user = {uid, email: `${uid}@siswa.um.edu.my`, password: 'fictional-local-test-password', emailVerified: true};
    await getAuth(app).createUser(user);
    await db.doc(`users/${uid}`).set({initials, faculty: 'fsktm', year: 2});
    await db.doc(`users/${uid}/private/contact`).set({firstName});
  }
  const pairId = 'group-amy_group-ben', soon = Timestamp.fromMillis(Date.now() + 7 * 86400000);
  await db.doc(`connections/${pairId}`).set({pairId, uidA: 'group-amy', uidB: 'group-ben', status: 'active', createdAt: now});
  await db.doc('areas/fictional-area').set({areaId: 'fictional-area', name: 'Fictional area', lat: 3.11, lng: 101.66});
  const unit = (id, status) => [
    db.doc(`listings/${id}`).set({listingId: id, ownerUid: 'group-host', status: 'active', expiresAt: soon,
      buildingName: `Fictional ${id}`, totalRentSen: 150000, depositSen: 300000}),
    db.doc(`rooms/${id}-1`).set({roomId: `${id}-1`, listingId: id, type: 'master', priceSen: 90000, status: 'vacant'}),
    db.doc(`rooms/${id}-2`).set({roomId: `${id}-2`, listingId: id, type: 'small', priceSen: 60000, status}),
  ];
  await Promise.all([...unit('group-unit', 'vacant'), ...unit('group-half-full', 'occupied')]);
}

function serve() {
  const groups = createGroupWorker(), households = createHouseholdApi();
  return new Promise(ready => {
    const server = http.createServer(async (request, response) => {
      const chunks = [];
      for await (const chunk of request) chunks.push(chunk);
      const worker = request.url.startsWith('/households/') ? households : groups;
      const answer = await worker.fetch(new Request(`http://127.0.0.1:8787${request.url}`, {method: request.method,
        headers: request.headers, body: chunks.length ? Buffer.concat(chunks) : undefined}),
      {MODE: 'local', FIREBASE_PROJECT_ID: 'demo-jiran'});
      response.writeHead(answer.status, {'content-type': 'application/json'}).end(await answer.text());
    }).listen(8787, '127.0.0.1', () => ready(server));
  });
}

async function main() {
  const command = process.argv.slice(2);
  assert(command.length, 'Give the command that runs the device test');
  const app = initializeApp({projectId: 'demo-jiran'});
  await seed(app);
  const server = await serve();
  console.log('Disposable demo-jiran Group fixture ready. No live project was contacted.');
  process.exitCode = await new Promise(done => spawn(command[0], command.slice(1), {stdio: 'inherit'}).on('exit', done));
  server.close();
  await deleteApp(app);
}
main().catch(error => { console.error(error.message); process.exitCode = 1; });
