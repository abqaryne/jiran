import {test} from 'node:test';
import assert from 'node:assert/strict';
import {spawnSync} from 'node:child_process';
import {readFileSync} from 'node:fs';
import {fileURLToPath} from 'node:url';
import {searchOptions, searchDataset, groupsOf, queryIds, cardsComplete, searchAccounts, IN_LIMIT, CARD_LIMIT} from './search-contract.mjs';

const read = path => readFileSync(new URL(path, import.meta.url), 'utf8');
test('50 and then 100 users are held to the 3 second target of NFR1, without overlap', () => {
  const {scenarios, thresholds} = searchOptions(60);
  assert.deepEqual([scenarios.users50.vus, scenarios.users100.vus], [50, 100]);
  assert.deepEqual(thresholds['search_page_ms{phase:users50}'], ['p(95)<3000']);
  assert.deepEqual(thresholds['search_page_ms{phase:users100}'], ['p(95)<3000']);
  const end = phase => parseInt(phase.startTime) + parseInt(phase.duration) + parseInt(phase.gracefulStop);
  assert.ok(end(scenarios.warmup) <= parseInt(scenarios.users50.startTime));
  assert.ok(end(scenarios.users50) <= parseInt(scenarios.users100.startTime));
  for (const value of [0, 1.5, 301, NaN]) assert.throws(() => searchOptions(value));
});
test('the data is 50 fictional Listings with three Rooms each', () => {
  const {listings, rooms} = searchDataset();
  assert.equal(new Set(listings.map(item => item.listingId)).size, 50);
  assert.equal(new Set(listings.map(item => `${item.lat.toFixed(4)},${item.lng.toFixed(4)}`)).size, 50);
  assert.equal(new Set(rooms.map(item => item.roomId)).size, 150);
  assert.ok(listings.every(item => item.isSample && item.buildingName.startsWith('Fictional')));
});
test('the group sizes are the ones the app uses', () => {
  const app = '../../../android/app/src/main/java/com/jiran/app/data/';
  assert.match(read(`${app}FirestoreRoomsRepository.java`), new RegExp(`WHERE_IN_LIMIT = ${IN_LIMIT};`));
  assert.match(read(`${app}CommuteCards.java`), new RegExp(`MAX_LISTINGS = ${CARD_LIMIT};`));
  assert.deepEqual(groupsOf([1, 2, 3], 2), [[1, 2], [3]]);
  assert.deepEqual(groupsOf([], 2), []);
});
test('refused or incomplete answers do not count as a loaded page', () => {
  assert.deepEqual(queryIds(200, [{document: {name: 'a/b/c'}}, {readTime: 'x'}]), ['c']);
  assert.equal(queryIds(403, [{error: {}}]), null);
  const card = {listingId: 'a', status: 'available', durationSeconds: 60};
  assert.equal(cardsComplete(200, {dataSource: 'estimate', cards: [card]}, ['a']), true);
  assert.equal(cardsComplete(200, {dataSource: 'estimate', cards: [{...card, status: 'unavailable'}]}, ['a']), false);
  assert.equal(cardsComplete(200, {dataSource: 'estimate', cards: [card]}, ['b']), false);
  assert.equal(cardsComplete(429, {error: 'limit-reached'}, ['a']), false);
});
test('100 different local accounts that stay signed in for the whole run are required', () => {
  const value = {mode: 'local-search', projectId: 'demo-jiran', expiresAt: 400000,
    users: Array.from({length: 100}, (_, index) => ({uid: `u${index}`, token: `t${index}`}))};
  assert.equal(searchAccounts(value, 0, 300).length, 100);
  assert.throws(() => searchAccounts(value, 0, 500));
  assert.throws(() => searchAccounts({...value, projectId: 'jiran-mad'}, 0, 300));
  assert.throws(() => searchAccounts({...value, users: value.users.slice(1)}, 0, 300));
});
test('the runner refuses anything but the local emulators', () => {
  for (const change of [{FIRESTORE_EMULATOR_HOST: 'firestore.example.test'}, {GCLOUD_PROJECT: 'jiran-mad'}]) {
    const result = spawnSync(process.execPath, [fileURLToPath(new URL('../../scripts/run-search-load.cjs', import.meta.url))],
      {encoding: 'utf8', env: {...process.env, FIRESTORE_EMULATOR_HOST: '127.0.0.1:8080',
        FIREBASE_AUTH_EMULATOR_HOST: '127.0.0.1:9099', GCLOUD_PROJECT: 'demo-jiran', ...change}});
    assert.equal(result.status, 1);
    assert.match(result.stderr, /Local emulators only/);
  }
});
