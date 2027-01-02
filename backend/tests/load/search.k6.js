// T2.2, NFR1: one Rooms search as the app does it (FirestoreRoomsRepository, then WorkerCommuteLookup).
// Local emulators only; the addresses are fixed. Start it with backend/scripts/run-search-load.cjs (see README.md).
import http from 'k6/http';
import {check, sleep} from 'k6';
import {SharedArray} from 'k6/data';
import {Counter, Trend} from 'k6/metrics';
import exec from 'k6/execution';
import {searchOptions, searchAccounts, groupsOf, queryIds, cardsComplete, LISTINGS, ROOM_TYPES, IN_LIMIT,
  CARD_LIMIT} from './search-contract.mjs';

const seconds = Number(__ENV.PHASE_SECONDS || 60);
export const options = searchOptions(seconds);
const accounts = new SharedArray('local accounts', () => searchAccounts(
  JSON.parse(open(__ENV.TOKEN_FILE)), Date.now(), 2 * seconds + 180));
const documents = 'http://127.0.0.1:8080/v1/projects/demo-jiran/databases/(default)/documents';
const worker = 'http://127.0.0.1:8787/commute/cards';
const page = new Trend('search_page_ms'), rooms = new Trend('rooms_ms'), commute = new Trend('commute_ms');
const completed = new Counter('completed_users');

const body = response => { try { return response.json(); } catch { return null; } };
const equals = (field, value) => ({fieldFilter: {field: {fieldPath: field}, op: 'EQUAL', value: {stringValue: value}}});
const query = (collectionId, where) => JSON.stringify({structuredQuery: {from: [{collectionId}], ...(where ? {where} : {})}});

export function searchPage() {
  const user = accounts[(exec.vu.idInTest - 1) % accounts.length];
  if (exec.vu.iterationInScenario === 0) sleep(Math.random()); // Students do not all press the button in one instant.
  const params = {headers: {'Content-Type': 'application/json', Authorization: `Bearer ${user.token}`},
    timeout: '30s', redirects: 0};
  const start = Date.now();
  const [profile, saved, areas, active] = http.batch([
    ['GET', `${documents}/users/${user.uid}`, null, params],
    ['POST', `${documents}/users/${user.uid}:runQuery`, query('savedRooms'), params],
    ['POST', `${documents}:runQuery`, query('areas'), params],
    ['POST', `${documents}:runQuery`, query('listings', equals('status', 'active')), params],
  ]);
  const listingIds = queryIds(active.status, body(active)) || [];
  const found = http.batch(groupsOf(listingIds, IN_LIMIT).map(ids => ['POST', `${documents}:runQuery`,
    query('rooms', {compositeFilter: {op: 'AND', filters: [equals('status', 'vacant'), {fieldFilter: {
      field: {fieldPath: 'listingId'}, op: 'IN', value: {arrayValue: {values: ids.map(id => ({stringValue: id}))}}}}]}}), params]));
  const roomCount = found.reduce((sum, response) => sum + (queryIds(response.status, body(response)) || []).length, 0);
  const listed = Date.now();
  // The app asks for the groups one after the other.
  const cards = groupsOf(listingIds, CARD_LIMIT).map(ids => {
    const response = http.post(worker, JSON.stringify({listingIds: ids}), params);
    return cardsComplete(response.status, body(response), ids);
  });
  const end = Date.now();
  // Failed pages are timed too, so an error cannot make the result look faster.
  rooms.add(listed - start); commute.add(end - listed); page.add(end - start);
  check(null, {
    'profile, saved Rooms and Areas loaded': () => profile.status === 200
      && queryIds(saved.status, body(saved))?.length === 1 && queryIds(areas.status, body(areas))?.length === 4,
    'every active Listing and vacant Room loaded': () => listingIds.length === LISTINGS
      && roomCount === LISTINGS * ROOM_TYPES.length,
    'every Listing has a commute estimate': () => cards.length === 2 && cards.every(Boolean),
  });
  if (exec.vu.iterationInScenario === 0) completed.add(1);
  sleep(1);
}
