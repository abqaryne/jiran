'use strict';
const {createPublishWorker} = require('../../worker/publish');

const part = value => Buffer.from(JSON.stringify(value)).toString('base64url');
const tokenOf = sub => `${part({alg: 'none'})}.${part({sub})}.sig`;
const ROOT = 'projects/jiran-mad/databases/(default)/documents';
const BASE = `https://firestore.googleapis.com/v1/${ROOT}`;
const NOW = Date.parse('2026-12-23T04:00:00Z');
const text = value => ({stringValue: value}), whole = value => ({integerValue: String(value)});
const room = (priceSen, status = 'vacant') => ({priceSen: whole(priceSen), status: text(status)});
const photos = count => ({arrayValue: count ? {values: Array.from({length: count}, (_, i) => text(`p${i}`))} : {}});

function setup({listing = {}, rooms = [room(65000), room(50000), room(35000, 'occupied')], readStatus = 200, roomStatus = 200, commitStatus = 200} = {}) {
  const calls = {reads: [], commits: []};
  const fields = {ownerUid: text('host'), status: text('draft'), totalRentSen: whole(150000), photoUrls: photos(1), ...listing};
  const fetchImpl = async (url, options) => {
    const auth = options.headers.authorization, body = options.body && JSON.parse(options.body);
    if (url === `${BASE}:commit`) {
      calls.commits.push({auth, body});
      return Response.json({error: {message: 'secret detail'}}, {status: commitStatus});
    }
    calls.reads.push({auth, body});
    if (url === `${BASE}:runQuery`) return Response.json([...rooms.map((item, i) => ({document: {name: `r${i}`, fields: item}})), {readTime: 'x'}], {status: roomStatus});
    if (url !== `${BASE}/listings/l1`) throw new Error(`Unexpected ${url}`);
    return Response.json({fields, updateTime: '2026-12-23T03:00:00.000001Z'}, {status: readStatus});
  };
  const worker = createPublishWorker({fetchImpl, adminTokens: {get: async () => 'admin-token'}, now: () => NOW});
  const call = async ({uid = 'host', method = 'POST', path = '/listings/l1/publish', body = '{}', auth = `Bearer ${tokenOf(uid)}`} = {}) => {
    const response = await worker.fetch(new Request(`https://x.workers.dev${path}`, {method,
      headers: {'content-type': 'application/json', ...(auth ? {authorization: auth} : {})}, ...(method === 'POST' ? {body} : {})}),
    {MODE: 'production', FIREBASE_PROJECT_ID: 'jiran-mad'});
    return {status: response.status, body: await response.json()};
  };
  return {call, calls};
}

test('publishes a complete draft for 30 days, changing only status and times of the version it checked', async () => {
  const s = setup();
  expect(await s.call()).toEqual({status: 200, body: {listingId: 'l1', status: 'active'}});
  expect(s.calls.reads.map(read => read.auth)).toEqual(Array(2).fill(`Bearer ${tokenOf('host')}`));
  expect(s.calls.reads[1].body.structuredQuery.where.fieldFilter).toEqual({field: {fieldPath: 'listingId'}, op: 'EQUAL', value: text('l1')});
  expect(s.calls.commits).toEqual([{auth: 'Bearer admin-token', body: {writes: [{
    update: {name: `${ROOT}/listings/l1`, fields: {status: text('active'), expiresAt: {timestampValue: '2027-01-22T04:00:00.000Z'}}},
    updateMask: {fieldPaths: ['status', 'expiresAt']}, currentDocument: {updateTime: '2026-12-23T03:00:00.000001Z'},
    updateTransforms: [{fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'}]}]}}]);
});
test.each([
  ['no photo', {listing: {photoUrls: photos(0)}}, 'photo-required'],
  ['no Room', {rooms: []}, 'vacant-room-required'],
  ['only occupied Rooms', {rooms: [room(50000, 'occupied')]}, 'vacant-room-required'],
  ['a vacant Room without a price', {rooms: [room(0), room(50000, 'occupied')]}, 'vacant-room-required'],
  ['one sen over the rent, with an occupied Room', {rooms: [room(100000), room(50001, 'occupied')]}, 'rent-exceeded'],
  ['a sum too large for exact numbers', {listing: {totalRentSen: whole(9007199254740991)}, rooms: [room(9007199254740991), room(1)]}, 'rent-exceeded'],
  ['more Rooms than the editor allows', {rooms: Array.from({length: 101}, () => room(1))}, 'too-many-rooms'],
  ['a closed Listing', {listing: {status: text('closed')}}, 'draft-required'],
  ['an expired Listing', {listing: {status: text('expired')}}, 'draft-required'],
])('refuses %s', async (label, options, error) => {
  const s = setup(options);
  expect(await s.call()).toEqual({status: 409, body: {error}});
  expect(s.calls.commits).toHaveLength(0);
});
test('a total exactly equal to the rent is allowed', async () => {
  expect((await setup({rooms: [room(150000)]}).call()).status).toBe(200);
});
test('publishing again answers the same and does not extend the expiry', async () => {
  const s = setup({listing: {status: text('active')}});
  expect(await s.call()).toEqual({status: 200, body: {listingId: 'l1', status: 'active'}});
  expect(s.calls.commits).toHaveLength(0);
});
test('only the Host may publish, also when the Listing is already public', async () => {
  for (const status of ['draft', 'active']) {
    const s = setup({listing: {status: text(status)}});
    expect(await s.call({uid: 'other'})).toEqual({status: 403, body: {error: 'access-denied'}});
    expect(s.calls.commits).toHaveLength(0);
  }
});
test.each([[400, 409, 'listing-changed'], [409, 409, 'listing-changed'], [403, 503, 'database-unavailable'], [500, 503, 'database-unavailable']])(
  'a commit refused with %s gives %s %s', async (commitStatus, status, error) => {
    expect(await setup({commitStatus}).call()).toEqual({status, body: {error}});
  });
test.each([[401, 401], [403, 403], [404, 403], [500, 503]])('a read refused with %s gives %s', async (code, status) => {
  for (const options of [{readStatus: code}, {roomStatus: code}]) {
    const s = setup(options);
    expect((await s.call()).status).toBe(status);
    expect(s.calls.commits).toHaveLength(0);
  }
});
test('refuses a wrong request before reading', async () => {
  const s = setup();
  expect((await s.call({auth: null})).status).toBe(401);
  expect((await s.call({method: 'GET'})).status).toBe(405);
  expect((await s.call({path: '/listings/l1/publish?x=1'})).status).toBe(404);
  expect((await s.call({path: '/listings/a%2Fb/publish'})).status).toBe(404);
  for (const body of ['{"status":"active"}', '[]', 'null', 'x']) expect((await s.call({body})).status).toBe(400);
  expect(s.calls.reads).toHaveLength(0);
});
