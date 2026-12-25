'use strict';
const {createGroupWorker} = require('../../worker/groups');
const {AuthError} = require('../../worker/firebase-token');

const ROOT = 'projects/jiran-mad/databases/(default)/documents';
const NOW = Date.parse('2026-12-25T12:00:00Z');
const DAY = 86400000;
const encode = value => typeof value === 'string' ? {stringValue: value} : typeof value === 'number' ? {integerValue: String(value)}
  : typeof value === 'boolean' ? {booleanValue: value} : value instanceof Date ? {timestampValue: value.toISOString()}
    : Array.isArray(value) ? {arrayValue: {values: value.map(encode)}} : {mapValue: {fields: fields(value)}};
const fields = value => Object.fromEntries(Object.entries(value).map(([key, item]) => [key, encode(item)]));
const decode = value => value.arrayValue ? (value.arrayValue.values ?? []).map(decode) : value.mapValue ? plain(value.mapValue.fields)
  : value.integerValue !== undefined ? Number(value.integerValue) : Object.values(value)[0];
const plain = value => Object.fromEntries(Object.entries(value ?? {}).map(([key, item]) => [key, decode(item)]));
const group = extra => ({createdByUid: 'amy', memberUids: ['amy', 'ben'], maxMembers: 3, inviteCode: 'ABC123',
  inviteExpiresAt: new Date(NOW + DAY), joinRequests: [], roomSplit: [{memberUid: 'amy', roomType: 'master', priceSen: 90000}],
  splitOption: 'custom', memberStatus: ['amy', 'ben'].map(uid => ({uid, status: 'in', note: ''})), acceptedBy: ['amy', 'ben'],
  checklist: {contractChecked: true, signerUid: 'ben'}, status: 'forming', ...extra});
const asks = (...uids) => uids.map(uid => ({uid, requestedAt: new Date(NOW - 1000)}));

/** A small Firestore: queries and one commit per transaction. {@code lost} commits fail as if somebody else was first. */
function setup({groups = {}, lost = 0, limit = true, env = {}, codes = ['NEW001']} = {}) {
  const store = Object.fromEntries(Object.entries(groups).map(([id, value]) => [id, fields(value)]));
  const calls = {commits: 0, rollbacks: 0, pauses: [], limits: [], all: 0};
  const fetchImpl = async (url, options) => {
    calls.all++;
    expect(options.headers.authorization).toBe('Bearer admin-token');
    const body = JSON.parse(options.body), found = id => ({name: `${ROOT}/groups/${id}`, fields: store[id]});
    if (url.endsWith(':beginTransaction')) return Response.json({transaction: 't'});
    expect(body.transaction).toBe('t');
    if (url.endsWith(':rollback')) { calls.rollbacks++; return Response.json({}); }
    if (url.endsWith(':batchGet')) {
      const id = body.documents[0].split('/').at(-1);
      return Response.json([store[id] ? {found: found(id)} : {missing: body.documents[0]}]);
    }
    if (url.endsWith(':runQuery')) {
      const {field, op, value} = body.structuredQuery.where.fieldFilter;
      const ids = Object.keys(store).filter(id => op === 'EQUAL' ? store[id][field.fieldPath]?.stringValue === value.stringValue
        : (store[id][field.fieldPath].arrayValue.values ?? []).some(item => item.stringValue === value.stringValue));
      return Response.json(ids.length ? ids.map(id => ({document: found(id)})) : [{readTime: 'x'}]);
    }
    if (lost-- > 0) return new Response('{}', {status: 409});
    calls.commits++;
    for (const {update, updateMask, currentDocument} of body.writes) {
      const id = update.name.split('/').at(-1);
      expect(currentDocument.exists).toBe(Boolean(store[id]));
      store[id] = updateMask ? {...store[id], ...update.fields} : update.fields;
    }
    return Response.json({});
  };
  const verifier = {verify: async header => {
    if (header === 'Bearer staff') throw new AuthError(403, 'um-student-required');
    return {uid: header.slice(7)};
  }};
  const worker = createGroupWorker({fetchImpl, adminTokens: {get: async () => 'admin-token'}, verifier, now: () => NOW, pause: async attempt => { calls.pauses.push(attempt); },
    newCode: () => codes.length > 1 ? codes.shift() : codes[0], newId: () => 'new-group'});
  const call = async (body, uid, {method = 'POST', path = '/groups'} = {}) => {
    const response = await worker.fetch(new Request(`https://x.workers.dev${path}`, {method,
      headers: {'content-type': 'application/json', ...(uid ? {authorization: `Bearer ${uid}`} : {})},
      ...(method === 'POST' ? {body: JSON.stringify(body)} : {})}),
    {MODE: 'production', FIREBASE_PROJECT_ID: 'jiran-mad',
      GROUP_LIMITER: {limit: async ({key}) => { calls.limits.push(key); return {success: limit}; }}, ...env});
    return [response.status, await response.json()];
  };
  return {call, calls, read: id => plain(store[id])};
}
const create = {action: 'create', name: ' Unit friends ', maxMembers: 4}, join = {action: 'join', code: 'ABC123'};
const answer = (uid, accept) => ({action: 'answer', groupId: 'g1', uid, accept}), leave = {action: 'leave', groupId: 'g1'};

test('a new Group has only its creator, a code for 7 days and the schema fields', async () => {
  const s = setup();
  const code = {inviteCode: 'NEW001', inviteExpiresAt: '2027-01-01T12:00:00.000Z'};
  expect(await s.call(create, 'amy')).toEqual([200, {groupId: 'new-group', ...code}]);
  expect(s.read('new-group')).toEqual({groupId: 'new-group', createdByUid: 'amy', memberUids: ['amy'], maxMembers: 4, name: 'Unit friends',
    ...code, joinRequests: [], roomSplit: [], splitOption: 'room_type', acceptedBy: [], status: 'forming',
    memberStatus: [{uid: 'amy', status: 'not_sure', note: ''}], checklist: {contractChecked: false, depositDiscussed: false}});
});
test('a code in use is never given twice', async () => {
  const s = setup({groups: {g1: group()}, codes: ['ABC123', 'NEW002']});
  expect((await s.call(create, 'cat'))[1].inviteCode).toBe('NEW002');
});
test('one Group at a time: a member cannot create or join another; a dissolved Group does not count', async () => {
  const groups = {g1: group(), g2: group({createdByUid: 'dan', memberUids: ['dan', 'eve'], inviteCode: 'DEF456'})};
  const s = setup({groups});
  expect(await s.call(create, 'ben')).toEqual([409, {error: 'already-in-group'}]);
  expect(await s.call({...join, code: 'DEF456'}, 'ben')).toEqual([409, {error: 'already-in-group'}]);
  expect(await s.call(join, 'ben')).toEqual([409, {error: 'already-in-group'}]);
  expect(s.calls).toMatchObject({commits: 0, rollbacks: 3});
  expect((await setup({groups: {g1: group({status: 'dissolved'})}}).call(create, 'ben'))[0]).toBe(200);
});
test('an own Group of one dissolves when its code expired unused, not before and not with a request waiting', async () => {
  const solo = extra => ({g1: group({memberUids: ['amy'], inviteExpiresAt: new Date(NOW - 1), ...extra})});
  const s = setup({groups: solo()});
  expect((await s.call(create, 'amy'))[0]).toBe(200);
  expect(s.read('g1').status).toBe('dissolved');
  expect((await setup({groups: solo({inviteExpiresAt: new Date(NOW + 1)})}).call(create, 'amy'))[0]).toBe(409);
  expect((await setup({groups: solo({joinRequests: asks('cat')})}).call(create, 'amy'))[0]).toBe(409);
});
test('a code sends one join request and changes nothing else', async () => {
  const s = setup({groups: {g1: group()}});
  const before = s.read('g1');
  expect(await s.call(join, 'cat')).toEqual([200, {groupId: 'g1', createdByUid: 'amy'}]);
  expect((await s.call(join, 'cat'))[0]).toBe(200);
  expect(s.read('g1')).toEqual({...before, joinRequests: [{uid: 'cat', requestedAt: new Date(NOW).toISOString()}]});
});
test.each([['wrong-code', 404, {inviteCode: 'OTHER1'}], ['wrong-code', 404, {status: 'dissolved'}], ['wrong-code', 404, {status: 'confirmed'}],
  ['code-expired', 409, {inviteExpiresAt: new Date(NOW)}], ['group-full', 409, {maxMembers: 2}],
  ['too-many-join-requests', 409, {joinRequests: asks(...Array.from({length: 50}, (_, i) => `s${i}`))}]])(
  'joining is refused with %s (%i)', async (error, status, extra) => {
    const s = setup({groups: {g1: group(extra)}});
    expect(await s.call(join, 'cat')).toEqual([status, {error}]);
    expect(s.calls.commits).toBe(0);
  });
test('accepting adds the student and voids every acceptance and price; the others keep their status', async () => {
  const s = setup({groups: {g1: group({joinRequests: asks('cat', 'dan')})}});
  expect(await s.call(answer('cat', true), 'amy')).toEqual([200, {groupId: 'g1'}]);
  expect(s.read('g1')).toMatchObject({memberUids: ['amy', 'ben', 'cat'], acceptedBy: [], roomSplit: [], splitOption: 'room_type',
    joinRequests: [{uid: 'dan'}], memberStatus: [{uid: 'amy', status: 'in'}, {uid: 'ben', status: 'in'}, {uid: 'cat', status: 'not_sure'}]});
  expect(await s.call(answer('dan', true), 'amy')).toEqual([409, {error: 'group-full'}]);
});
test('declining only removes the request', async () => {
  const s = setup({groups: {g1: group({joinRequests: asks('cat')})}});
  const before = s.read('g1');
  await s.call(answer('cat', false), 'amy');
  expect(s.read('g1')).toEqual({...before, joinRequests: []});
});
test('a student who joined another Group meanwhile cannot be accepted', async () => {
  const s = setup({groups: {g1: group({joinRequests: asks('cat')}), g2: group({memberUids: ['dan', 'cat'], inviteCode: 'DEF456'})}});
  expect(await s.call(answer('cat', true), 'amy')).toEqual([409, {error: 'already-in-group'}]);
});
test.each([[answer('cat', true), 'ben', 403], [{action: 'newCode', groupId: 'g1'}, 'ben', 403], [answer('cat', true), 'cat', 403],
  [leave, 'cat', 403], [{...leave, groupId: 'none'}, 'amy', 403], [answer('eve', true), 'amy', 409]])('refuses %j by %s with %i', async (body, uid, status) => {
  const s = setup({groups: {g1: group({joinRequests: asks('cat')})}});
  expect((await s.call(body, uid))[0]).toBe(status);
  expect(s.calls.commits).toBe(0);
});
test('a confirmed Group takes no new people, and must agree again after somebody leaves', async () => {
  const s = setup({groups: {g1: group({status: 'confirmed', memberUids: ['amy', 'ben', 'cat'], joinRequests: asks('dan')})}});
  expect(await s.call(answer('dan', true), 'amy')).toEqual([409, {error: 'group-confirmed'}]);
  expect(await s.call(leave, 'cat')).toEqual([200, {groupId: 'g1', dissolved: false}]);
  expect(s.read('g1')).toMatchObject({status: 'forming', memberUids: ['amy', 'ben'], acceptedBy: [], roomSplit: []});
});
test('when the creator leaves, the member who joined first takes over; a signer who leaves is cleared', async () => {
  const s = setup({groups: {g1: group({memberUids: ['amy', 'ben', 'cat'], checklist: {contractChecked: true, signerUid: 'amy'}})}});
  await s.call(leave, 'amy');
  expect(s.read('g1')).toMatchObject({createdByUid: 'ben', memberUids: ['ben', 'cat'], checklist: {contractChecked: true}});
  expect(s.read('g1').checklist.signerUid).toBeUndefined();
  expect(s.read('g1').memberStatus.map(entry => entry.uid)).toEqual(['ben']);
});
test('a Group left with one person dissolves', async () => {
  const s = setup({groups: {g1: group()}});
  expect(await s.call(leave, 'ben')).toEqual([200, {groupId: 'g1', dissolved: true}]);
  expect(s.read('g1')).toMatchObject({status: 'dissolved', memberUids: ['amy'], acceptedBy: []});
  expect((await s.call(leave, 'amy'))[0]).toBe(403);
});
test('a new code replaces the old one', async () => {
  const s = setup({groups: {g1: group()}});
  expect((await s.call({action: 'newCode', groupId: 'g1'}, 'amy'))[1]).toMatchObject({inviteCode: 'NEW001'});
  expect((await s.call(join, 'cat'))[1]).toEqual({error: 'wrong-code'});
});
test('a change that lost a race is tried again, five times at most, after a longer wait each time', async () => {
  const s = setup({groups: {g1: group()}, lost: 4});
  expect((await s.call(join, 'cat'))[0]).toBe(200);
  expect(s.calls.pauses).toEqual([1, 2, 3, 4]);
  const never = setup({groups: {g1: group()}, lost: 9});
  expect(await never.call(join, 'cat')).toEqual([409, {error: 'try-again'}]);
});
test('code attempts have their own limit; no limiter or no room in it means no database call', async () => {
  const s = setup({limit: false});
  expect((await s.call(join, 'cat'))[0]).toBe(429);
  expect((await s.call(leave, 'cat'))[0]).toBe(429);
  expect(s.calls).toMatchObject({limits: ['join:cat', 'change:cat'], all: 0});
  expect((await setup({env: {GROUP_LIMITER: undefined}}).call(join, 'cat'))[0]).toBe(503);
});
test.each([null, [], {}, {action: 'constructor'}, {...create, maxMembers: 1}, {...create, maxMembers: 9}, {...create, maxMembers: 2.5},
  {...create, name: 'x'.repeat(61)}, {...create, memberUids: ['victim']}, {...join, code: 'abc123'}, {...join, code: 'ABC12'},
  {...leave, uid: 'ben'}, {...leave, groupId: '../users'}, {...answer('cat', true), accept: 'yes'}])('refuses body %j', async body => {
  const s = setup();
  expect(await s.call(body, 'amy')).toEqual([400, {error: 'invalid-request'}]);
  expect(s.calls.all).toBe(0);
});
test('no token, not a UM student, wrong method, wrong path', async () => {
  const s = setup();
  expect((await s.call(create, null))[0]).toBe(401);
  expect(await s.call(create, 'staff')).toEqual([403, {error: 'um-student-required'}]);
  expect((await s.call(create, 'amy', {method: 'GET'}))[0]).toBe(405);
  expect((await s.call(create, 'amy', {path: '/groups/x'}))[0]).toBe(404);
});
