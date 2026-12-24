'use strict';
const {generateKeyPairSync, createVerify} = require('node:crypto');
const {createConnectionWorker} = require('../../worker/connections');
const {createAdminTokens} = require('../../worker/admin-token');

const part = value => Buffer.from(JSON.stringify(value)).toString('base64url');
const tokenOf = sub => `${part({alg: 'none'})}.${part({sub})}.sig`;
const ROOT = 'projects/jiran-mad/databases/(default)/documents';
const text = value => ({stringValue: value});
const request = extra => ({listingId: text('l1'), hostUid: text('host'), requesterUid: text('student'), status: text('accepted'), ...extra});
const match = (a, b) => ({uidA: text('amy'), uidB: text('ben'), statusA: text(a), statusB: text(b)});

function setup({docs = {}, readStatus = 200, commitStatus = 200, adminTokens} = {}) {
  const data = {'listingRequests/l1_student': request(), 'listings/l1': {ownerUid: text('host')}, 'matches/amy_ben': match('requested', 'accepted'), ...docs};
  const calls = {reads: [], commits: []};
  const fetchImpl = async (url, options) => {
    const body = JSON.parse(options.body), auth = options.headers.authorization;
    if (url.endsWith(':commit')) {
      calls.commits.push({body, auth});
      return Response.json(commitStatus === 200 ? {commitTime: 'x'} : {error: {message: 'secret detail'}}, {status: commitStatus});
    }
    calls.reads.push({paths: body.documents.map(name => name.slice(ROOT.length + 1)), auth});
    if (readStatus !== 200) return new Response('{}', {status: readStatus});
    return Response.json(body.documents.map(name => {
      const fields = data[name.slice(ROOT.length + 1)];
      return fields ? {found: {name, fields}} : {missing: name};
    }));
  };
  const worker = createConnectionWorker({fetchImpl, adminTokens: adminTokens ?? {get: async () => 'admin-token'}});
  const call = async (body, uid = 'host', {method = 'POST', path = '/connections', auth = `Bearer ${tokenOf(uid)}`} = {}) => {
    const response = await worker.fetch(new Request(`https://x.workers.dev${path}`, {method,
      headers: {'content-type': 'application/json', ...(auth ? {authorization: auth} : {})}, ...(method === 'POST' ? {body: JSON.stringify(body)} : {})}),
    {MODE: 'production', FIREBASE_PROJECT_ID: 'jiran-mad'});
    return {status: response.status, body: await response.json()};
  };
  return {call, calls};
}
const listing = {source: 'listingRequest', id: 'l1_student'}, pair = {source: 'match', id: 'amy_ben'};

test('an accepted request creates the Connection once, with exactly the schema fields and server time', async () => {
  const s = setup();
  expect(await s.call(listing)).toEqual({status: 200, body: {pairId: 'host_student', status: 'active'}});
  expect(s.calls.reads[0].auth).toBe(`Bearer ${tokenOf('host')}`);
  expect(s.calls.commits).toEqual([{auth: 'Bearer admin-token', body: {writes: [{
    update: {name: `${ROOT}/connections/host_student`, fields: {pairId: text('host_student'), uidA: text('host'), uidB: text('student'),
      source: text('listingRequest'), status: text('active'), listingId: text('l1'), hostUid: text('host')}},
    updateTransforms: [{fieldPath: 'createdAt', setToServerValue: 'REQUEST_TIME'}], currentDocument: {exists: false}}]}}]);
});
test('a Match where one asked and the other accepted creates the Connection without Listing fields', async () => {
  const s = setup();
  expect((await s.call(pair, 'ben')).body).toEqual({pairId: 'amy_ben', status: 'active'});
  expect(Object.keys(s.calls.commits[0].body.writes[0].update.fields)).toEqual(['pairId', 'uidA', 'uidB', 'source', 'status']);
});
test('either person may ask; a stranger may not', async () => {
  expect((await setup().call(listing, 'student')).status).toBe(200);
  const s = setup();
  expect((await s.call(listing, 'stranger')).status).toBe(403);
  expect(s.calls.commits).toHaveLength(0);
});
test.each(['pending', 'rejected', 'cancelled'])('a %s request connects nobody', async status => {
  const s = setup({docs: {'listingRequests/l1_student': request({status: text(status)})}});
  expect(await s.call(listing)).toEqual({status: 409, body: {error: 'not-accepted'}});
  expect(s.calls.commits).toHaveLength(0);
});
test.each([['none', 'none'], ['requested', 'none'], ['requested', 'requested'], ['accepted', 'none'], ['accepted', 'rejected'], ['rejected', 'requested']])(
  'a Match with sides %s and %s connects nobody', async (a, b) => {
    const s = setup({docs: {'matches/amy_ben': match(a, b)}});
    expect((await s.call(pair, 'amy')).status).toBe(409);
    expect(s.calls.commits).toHaveLength(0);
  });
test.each([
  ['the Listing has another Host now', {'listings/l1': {ownerUid: text('new-host')}}],
  ['the ID names another person', {'listingRequests/l1_student': request({requesterUid: text('other')})}],
  ['Host and requester are the same', {'listingRequests/l1_student': request({hostUid: text('student')}), 'listings/l1': {ownerUid: text('student')}}],
])('refuses when %s', async (label, docs) => {
  const s = setup({docs});
  expect((await s.call(listing, 'student')).status).toBe(403);
  expect(s.calls.commits).toHaveLength(0);
});
test('asking again returns the same Connection; an ended one is never reopened', async () => {
  const active = setup({commitStatus: 409, docs: {'connections/host_student': {status: text('active')}}});
  expect(await active.call(listing)).toEqual({status: 200, body: {pairId: 'host_student', status: 'active'}});
  const ended = setup({commitStatus: 409, docs: {'connections/host_student': {status: text('ended')}}});
  expect(await ended.call(listing)).toEqual({status: 409, body: {error: 'connection-ended'}});
  expect(ended.calls.reads.at(-1).auth).toBe(`Bearer ${tokenOf('host')}`);
});
test('a database refusal of the write is an error without detail', async () => {
  const result = await setup({commitStatus: 403}).call(listing);
  expect(result).toEqual({status: 503, body: {error: 'database-unavailable'}});
});
test.each([[401, 401], [403, 403], [500, 503]])('a read refused with %s gives %s and writes nothing', async (readStatus, status) => {
  const s = setup({readStatus});
  expect((await s.call(listing)).status).toBe(status);
  expect(s.calls.commits).toHaveLength(0);
});
test.each([{}, {id: 'l1_student'}, {...listing, uid: 'victim'}, {source: 'admin', id: 'x_y'}, {source: 'match', id: '../users'}, [], {source: 'match', id: 5}])(
  'refuses body %j before reading', async body => {
    const s = setup();
    expect((await s.call(body)).status).toBe(400);
    expect(s.calls.reads).toHaveLength(0);
  });
test('no token, wrong method, wrong path', async () => {
  const s = setup();
  expect((await s.call(listing, 'host', {auth: null})).status).toBe(401);
  expect((await s.call(listing, 'host', {method: 'GET'})).status).toBe(405);
  expect((await s.call(listing, 'host', {path: '/connections/x'})).status).toBe(404);
});

describe('server key', () => {
  const {privateKey, publicKey} = generateKeyPairSync('rsa', {modulusLength: 2048,
    privateKeyEncoding: {type: 'pkcs8', format: 'pem'}, publicKeyEncoding: {type: 'spki', format: 'pem'}});
  const secret = extra => JSON.stringify({project_id: 'jiran-mad', client_email: 'worker@example.test', private_key: privateKey, ...extra});
  const env = {MODE: 'production', FIREBASE_PROJECT_ID: 'jiran-mad', FIREBASE_SERVICE_ACCOUNT: secret()};

  test('signs a one-hour Firestore-only assertion and reuses the token until it nearly expires', async () => {
    let clock = 1_000_000_000_000;
    const fetchImpl = jest.fn(async () => Response.json({access_token: 'short-lived', expires_in: 3600}));
    const tokens = createAdminTokens({fetchImpl, now: () => clock});
    expect(await tokens.get(env)).toBe('short-lived');
    const [url, options] = fetchImpl.mock.calls[0];
    expect(url).toBe('https://oauth2.googleapis.com/token');
    const [head, claims, signature] = new URLSearchParams(options.body).get('assertion').split('.');
    expect(createVerify('RSA-SHA256').update(`${head}.${claims}`).verify(publicKey, signature, 'base64url')).toBe(true);
    expect(JSON.parse(Buffer.from(claims, 'base64url'))).toEqual({iss: 'worker@example.test', scope: 'https://www.googleapis.com/auth/datastore',
      aud: url, iat: 1_000_000_000, exp: 1_000_003_600});
    clock += 3_000_000;
    await tokens.get(env);
    expect(fetchImpl).toHaveBeenCalledTimes(1);
    clock += 600_000;
    await tokens.get(env);
    expect(fetchImpl).toHaveBeenCalledTimes(2);
  });
  test.each([undefined, 'not json', secret({project_id: 'other'}), secret({private_key: 'x'})])('an unusable secret is 503 and never quoted', async value => {
    const tokens = createAdminTokens({fetchImpl: async () => { throw new Error('must not call'); }});
    await expect(tokens.get({...env, FIREBASE_SERVICE_ACCOUNT: value})).rejects.toMatchObject({status: 503, message: 'server-key-not-configured'});
  });
  test('Google refusing the key is 503', async () => {
    const tokens = createAdminTokens({fetchImpl: async () => new Response('{"error":"private"}', {status: 400})});
    await expect(tokens.get(env)).rejects.toMatchObject({status: 503, message: 'server-key-refused'});
  });
});
