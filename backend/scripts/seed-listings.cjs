const assert = require('node:assert/strict');
const {buildDataset, validateDataset} = require('./seed-listings-data.cjs');
const PROJECT = 'demo-jiran';

function assertEmulator(env = process.env, args = process.argv.slice(2)) {
  assert.deepEqual(args, [], 'No target/CLI overrides are supported');
  assert.equal(env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080', 'Use local Firestore emulator');
  assert.equal(env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099', 'Use local Auth emulator');
  for (const key of ['GCLOUD_PROJECT', 'GOOGLE_CLOUD_PROJECT', 'GCP_PROJECT']) {
    assert(!env[key] || env[key] === PROJECT, `Refusing conflicting ${key}`);
  }
  if (env.FIREBASE_CONFIG) {
    const config = JSON.parse(env.FIREBASE_CONFIG);
    assert(!config.projectId || config.projectId === PROJECT, 'Refusing conflicting FIREBASE_CONFIG');
  }
}

function openEmulator() {
  assertEmulator(); // Check the actual environment before loading SDKs or creating any client.
  const fromFunctions = require('node:module').createRequire(require.resolve('../functions/package.json'));
  const {initializeApp, deleteApp} = fromFunctions('firebase-admin/app');
  const {getFirestore, Timestamp} = fromFunctions('firebase-admin/firestore');
  const {getAuth} = fromFunctions('firebase-admin/auth');
  // Admin SDK's supported emulator setup: fixed project and emulator hosts, no service-account key.
  const app = initializeApp({projectId: PROJECT}, 'e24-seed');
  return {db: getFirestore(app), auth: getAuth(app), Timestamp, close: () => deleteApp(app)};
}

async function seed({db, auth, Timestamp}, data = buildDataset(), now = new Date()) {
  assert.equal(db.projectId, PROJECT, 'Seed only demo-jiran');
  validateDataset(data);
  // Disabled, email-less synthetic accounts cannot sign in or contact a real person.
  for (const host of data.hosts) {
    let existing;
    try { existing = await auth.getUser(host.uid); } catch (error) {
      if (error.code !== 'auth/user-not-found') throw error;
    }
    if (existing) {
      assert(existing.disabled && existing.displayName === host.firstName
        && !existing.email && !existing.phoneNumber && !existing.photoURL, 'Host ID collision; no overwrite');
    } else {
      await auth.createUser({uid: host.uid, displayName: host.firstName, disabled: true});
    }
  }
  const records = [];
  const add = (path, value, timed = true) => records.push({path, value, timed});
  for (const area of data.areas) add(`areas/${area.areaId}`, area, false);
  add('config/app', data.config);
  for (const host of data.hosts) {
    const {firstName, ...profile} = host;
    add(`users/${host.uid}`, profile);
    add(`users/${host.uid}/private/contact`, {firstName}, false);
  }
  for (const listing of data.listings) add(`listings/${listing.listingId}`, listing);
  for (const room of data.rooms) add(`rooms/${room.roomId}`, room);
  const timestamp = Timestamp.fromDate(now);
  await db.runTransaction(async transaction => {
    const snapshots = await transaction.getAll(...records.map(record => db.doc(record.path)));
    for (const [index, record] of records.entries()) {
      const existing = snapshots[index].data();
      if (existing && record.path.startsWith('listings/')) {
        assert(existing.isSample === true && existing.ownerUid === record.value.ownerUid,
          'Listing ID collision; no overwrite');
      }
      if (existing && record.path.startsWith('rooms/')) {
        assert.equal(existing.listingId, record.value.listingId, 'Room ID collision; no overwrite');
      }
      const value = {...record.value};
      if (record.timed) {
        if (record.path !== 'config/app') value.createdAt = existing?.createdAt || timestamp;
        value.updatedAt = existing?.updatedAt || timestamp;
      }
      if (record.path.startsWith('listings/')) {
        // Reruns do not silently renew the 30-day sample window.
        value.expiresAt = existing?.expiresAt || Timestamp.fromMillis(now.getTime() + 30 * 86400000);
      }
      if (record.path === 'config/app') transaction.set(db.doc(record.path), value, {merge: true});
      else transaction.set(db.doc(record.path), value);
    }
  });
  return {listings: data.listings.length, rooms: data.rooms.length, documents: records.length};
}

async function main() {
  const context = openEmulator();
  try { console.log('E2.4 sample data in demo-jiran:', await seed(context)); }
  finally { await context.close(); }
}
if (require.main === module) main().catch(error => { console.error(error.message); process.exitCode = 1; });
module.exports = {assertEmulator, openEmulator, seed};
