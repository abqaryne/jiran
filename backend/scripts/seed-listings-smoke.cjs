// Integration evidence against real local Auth + Firestore emulators, not a mocked writer.
const assert = require('node:assert/strict');
const {buildDataset} = require('./seed-listings-data.cjs');
const {openEmulator, seed} = require('./seed-listings.cjs');

async function main() {
  const context = openEmulator();
  const {db, auth} = context;
  const data = buildDataset();
  const sentinel = db.doc('listings/e24-test-unrelated');
  let createdSentinel = false;
  let readerUid;
  try {
    assert(!(await sentinel.get()).exists, 'Refusing existing test sentinel');
    await sentinel.set({isSample: false, note: 'Fictional integration sentinel'});
    createdSentinel = true;
    await seed(context, data);
    const snapshot = async () => {
      const result = {};
      for (const collection of ['areas', 'users', 'listings', 'rooms']) {
        const docs = await db.collection(collection).get();
        result[collection] = docs.docs.filter(doc => collection === 'areas'
          ? data.areas.some(area => area.areaId === doc.id) : doc.id.startsWith('sample-e24-'))
          .map(doc => [doc.id, doc.data()]).sort(([a], [b]) => a.localeCompare(b));
      }
      result.config = (await db.doc('config/app').get()).data();
      result.names = await Promise.all(data.hosts.map(async host =>
        (await db.doc(`users/${host.uid}/private/contact`).get()).data()));
      return JSON.parse(JSON.stringify(result));
    };
    const first = await snapshot();
    // A different clock must not renew/reset timestamps or create duplicates.
    await seed(context, data, new Date(Date.now() + 86400000));
    assert.deepEqual(await snapshot(), first);
    assert.equal(first.listings.length, 12);
    assert.equal(first.rooms.length, 36);
    assert.equal(first.areas.length, 4);
    assert.equal(first.users.length, 12);
    assert.deepEqual((await sentinel.get()).data(), {isSample: false, note: 'Fictional integration sentinel'});
    for (const host of data.hosts) {
      const user = await auth.getUser(host.uid);
      assert(user.disabled && user.displayName === host.firstName && !user.phoneNumber && !user.email);
    }
    // A damaged owned document is restored without duplicate IDs.
    const roomRef = db.doc(`rooms/${data.rooms[0].roomId}`);
    await roomRef.update({priceSen: 1});
    await seed(context, data);
    assert.equal((await roomRef.get()).data().priceSen, data.rooms[0].priceSen);
    // Collision protection: do not overwrite a non-sample Listing.
    const listingRef = db.doc(`listings/${data.listings[0].listingId}`);
    await listingRef.update({isSample: false});
    await assert.rejects(seed(context, data), /collision/);
    assert.equal((await listingRef.get()).data().isSample, false);
    await listingRef.update({isSample: true});
    // Read through the actual Rules as a verified fictional UM reader and as a stranger.
    const reader = await auth.createUser({email: `sample-e24-reader-${Date.now()}@siswa.um.edu.my`,
      password: 'fictional-emulator-only-password', emailVerified: true});
    readerUid = reader.uid;
    const login = await fetch('http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-key', {
      method: 'POST', headers: {'Content-Type': 'application/json'},
      body: JSON.stringify({email: reader.email, password: 'fictional-emulator-only-password', returnSecureToken: true}),
      signal: AbortSignal.timeout(10000),
    });
    assert.equal(login.status, 200);
    const {idToken} = await login.json();
    for (const path of [`listings/${data.listings[0].listingId}`, `rooms/${data.rooms[0].roomId}`,
      'areas/pantai_dalam', 'config/app', `users/${data.hosts[0].uid}`]) {
      const url = `http://127.0.0.1:8080/v1/projects/demo-jiran/databases/(default)/documents/${path}`;
      const allowed = await fetch(url, {headers: {Authorization: `Bearer ${idToken}`}, signal: AbortSignal.timeout(10000)});
      assert.equal(allowed.status, 200, `Verified reader denied ${path}`);
      const denied = await fetch(url, {signal: AbortSignal.timeout(10000)});
      assert.equal(denied.status, 403, `Anonymous read allowed ${path}`);
    }
    const contact = await fetch(`http://127.0.0.1:8080/v1/projects/demo-jiran/databases/(default)/documents/users/${data.hosts[0].uid}/private/contact`,
      {headers: {Authorization: `Bearer ${idToken}`}, signal: AbortSignal.timeout(10000)});
    assert.equal(contact.status, 403, 'Unconnected reader must not see Host name');
    console.log('PASS: 12 Listings / 36 Rooms / 4 Areas / 12 disabled Hosts; rerun equality, repair, collision, unrelated-data and Rules read checks.');
  } finally {
    // Only this test's sentinel, never a collection wipe.
    if (createdSentinel) await sentinel.delete();
    if (readerUid) await auth.deleteUser(readerUid);
    await context.close();
  }
}
main().catch(error => { console.error(error); process.exitCode = 1; });
