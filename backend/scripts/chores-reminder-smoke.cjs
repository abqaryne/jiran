'use strict';
const assert = require('node:assert/strict');
const {createRequire} = require('node:module');
const dep = createRequire(require.resolve('../functions/package.json'));
const {initializeApp, deleteApp} = dep('firebase-admin/app');
const {getFirestore} = dep('firebase-admin/firestore');
const {runReminders} = require('../worker/chore-reminders');

async function check() {
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080');
  const project = 'demo-jiran';
  const app = initializeApp({projectId: project});
  try {
    const db = getFirestore(app);
    const home = db.collection('households').doc();
    const chore = db.collection('chores').doc();
    const now = new Date('2026-04-03T00:00:00Z');
    const run = () => runReminders({project, token: 'owner', now});
    const inbox = db.collection('notifications').where('data.targetId', '==', chore.id);
    await home.set({memberUids: ['B', 'C'], status: 'active'});
    await chore.set({choreId: chore.id, householdId: home.id, task: 'Fictional test', rotation: ['A', 'B'],
      currentUid: 'A', frequency: 'daily', dueDate: new Date('2026-04-01T16:00:00Z'), done: false});
    await run();
    const updated = (await chore.get()).data();
    assert.equal(updated.currentUid, 'B');
    assert.deepEqual(updated.rotation, ['B', 'C']);
    await run();
    const notifications = await inbox.get();
    assert.equal(notifications.size, 1);
    assert.equal(notifications.docs[0].data().recipientUid, 'B');
    await home.update({status: 'closed'});
    now.setUTCDate(4);
    assert.equal((await run()).retired, 1);
    const archived = (await chore.get()).data();
    assert.equal(archived.dueDate, undefined);
    assert.equal(archived.closedDueDate.toMillis(), updated.dueDate.toMillis());
    const requests = [];
    await runReminders({project, token: 'owner', now, request(url, init) {
      requests.push(url);
      return fetch(url, init);
    }});
    assert.ok(!requests.some(url => url.endsWith(':batchGet')));
    assert.equal((await inbox.get()).size, 1);

    const active = db.collection('households').doc();
    await active.set({memberUids: ['B', 'C'], status: 'active'});
    // Same timestamp tests document name as the cursor tie-breaker.
    for (let i = 0; i < 11; i++) {
      const id = active.id + '_' + String(i).padStart(2, '0');
      await db.doc('chores/' + id).set({...updated, householdId: active.id, choreId: id,
        frequency: i === 0 ? 'invalid' : 'daily', dueDate: new Date('2026-04-03T16:00:00Z')});
    }
    const first = await run();
    assert.equal(first.failed, 1);
    assert.equal(first.notified, 7);
    assert.equal((await run()).notified, 3);
    assert.equal((await run()).notified, 0);
    console.log('PASS: closed chore retired, invalid first chore isolated, next page resumed without duplicates');
    console.log('PASS: departed assignee skipped, one reminder across retries, none after closure');
  } finally {
    await deleteApp(app);
  }
}
check().catch(error => {console.error(error); process.exitCode = 1;});
