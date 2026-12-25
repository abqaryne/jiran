'use strict';
const {createNotifyWorker} = require('../../worker/notify');

const part = value => Buffer.from(JSON.stringify(value)).toString('base64url');
const tokenOf = sub => `${part({alg: 'none'})}.${part({sub})}.sig`;
const ROOT = 'projects/jiran-mad/databases/(default)/documents';
const text = value => ({stringValue: value});
const NOW = Date.parse('2026-12-25T12:00:00Z');
const request = status => ({hostUid: text('host'), requesterUid: text('student'), status: text(status), message: text('private words')});
const match = (a, b) => ({uidA: text('amy'), uidB: text('ben'), ...(a ? {statusA: text(a)} : {}), ...(b ? {statusB: text(b)} : {})});
const message = (sender, sentAt = '2026-12-25T11:59:00Z') => ({senderUid: text(sender), text: text('private words'), sentAt: {timestampValue: sentAt}});
const connection = status => ({uidA: text('amy'), uidB: text('ben'), status: text(status)});

function setup({docs = {}, readStatus = 200, commitStatus = 200, limit = true, env = {}} = {}) {
  const data = {'listingRequests/l1_student': request('pending'), 'matches/amy_ben': match('requested', 'none'),
    'chats/amy_ben/messages/m1': message('amy'), 'connections/amy_ben': connection('active'), ...docs};
  const calls = {reads: [], commits: [], limits: []};
  const fetchImpl = async (url, options) => {
    const body = JSON.parse(options.body), auth = options.headers.authorization;
    if (url.endsWith(':commit')) {
      calls.commits.push({body, auth});
      return Response.json({}, {status: commitStatus});
    }
    calls.reads.push({auth});
    if (readStatus !== 200) return new Response('{}', {status: readStatus});
    return Response.json(body.documents.map(name => {
      const fields = data[name.slice(ROOT.length + 1)];
      return fields ? {found: {name, fields}} : {missing: name};
    }));
  };
  const worker = createNotifyWorker({fetchImpl, adminTokens: {get: async () => 'admin-token'}, now: () => NOW});
  const call = async (body, uid, {method = 'POST', path = '/notifications', auth = `Bearer ${tokenOf(uid)}`} = {}) => {
    const response = await worker.fetch(new Request(`https://x.workers.dev${path}`, {method,
      headers: {'content-type': 'application/json', ...(auth ? {authorization: auth} : {})},
      ...(method === 'POST' ? {body: JSON.stringify(body)} : {})}),
    {MODE: 'production', FIREBASE_PROJECT_ID: 'jiran-mad',
      NOTIFY_LIMITER: {limit: async ({key}) => { calls.limits.push(key); return {success: limit}; }}, ...env});
    return {status: response.status, body: await response.json()};
  };
  const sent = () => calls.commits.map(({body}) => {
    const {fields} = body.writes[0].update;
    return [fields.recipientUid.stringValue, fields.type.stringValue, fields.data.mapValue.fields.targetId.stringValue];
  });
  return {call, calls, sent};
}
const listing = {source: 'listingRequest', id: 'l1_student'}, pair = {source: 'match', id: 'amy_ben'};
const chat = {source: 'message', id: 'amy_ben', messageId: 'm1'};

test('a new request writes one notification for the Host with exactly the schema fields and no private words', async () => {
  const s = setup();
  expect(await s.call(listing, 'student')).toEqual({status: 200, body: {ok: true}});
  expect(s.calls.reads[0].auth).toBe(`Bearer ${tokenOf('student')}`);
  expect(s.calls.commits).toEqual([{auth: 'Bearer admin-token', body: {writes: [{
    update: {name: `${ROOT}/notifications/connection_request_l1_student`, fields: {notificationId: text('connection_request_l1_student'),
      recipientUid: text('host'), type: text('connection_request'), title: text('New connection request'),
      body: text('Someone sent you a connection request.'), read: {booleanValue: false},
      data: {mapValue: {fields: {type: text('connection_request'), targetId: text('l1_student')}}}}},
    updateTransforms: [{fieldPath: 'createdAt', setToServerValue: 'REQUEST_TIME'}], currentDocument: {exists: false}}]}}]);
  expect(JSON.stringify(s.calls.commits)).not.toContain('private words');
});
test.each([['accepted', 'request_accepted'], ['rejected', 'request_declined']])('a request %s by the Host tells the requester', async (status, type) => {
  const s = setup({docs: {'listingRequests/l1_student': request(status)}});
  expect((await s.call(listing, 'host')).status).toBe(200);
  expect(s.sent()).toEqual([['student', type, 'l1_student']]);
});
test.each([['pending', 'host'], ['accepted', 'student'], ['rejected', 'student'], ['cancelled', 'student'], ['cancelled', 'host']])(
  'a %s request sends nothing for the %s', async (status, uid) => {
    const s = setup({docs: {'listingRequests/l1_student': request(status)}});
    expect(await s.call(listing, uid)).toEqual({status: 409, body: {error: 'nothing-to-send'}});
    expect(s.calls.commits).toHaveLength(0);
  });
test.each([['requested', 'none', 'amy', 'ben', 'connection_request'], ['requested', null, 'amy', 'ben', 'connection_request'],
  ['requested', 'accepted', 'ben', 'amy', 'request_accepted'], ['requested', 'rejected', 'ben', 'amy', 'request_declined'],
  ['accepted', 'requested', 'amy', 'ben', 'request_accepted']])('Match %s/%s by %s tells %s', async (a, b, uid, recipient, type) => {
  const s = setup({docs: {'matches/amy_ben': match(a, b)}});
  expect((await s.call(pair, uid)).status).toBe(200);
  expect(s.sent()).toEqual([[recipient, type, 'amy_ben']]);
});
test.each([['rejected', 'none', 'amy'], ['none', 'none', 'amy'], ['requested', 'rejected', 'amy'], ['requested', 'none', 'ben'],
  ['rejected', 'rejected', 'amy']])('Match %s/%s by %s sends nothing', async (a, b, uid) => {
  const s = setup({docs: {'matches/amy_ben': match(a, b)}});
  expect((await s.call(pair, uid)).status).toBe(409);
  expect(s.calls.commits).toHaveLength(0);
});
test('a message moves the one item of that chat up for the other person', async () => {
  const s = setup();
  expect((await s.call(chat, 'amy')).status).toBe(200);
  expect(s.sent()).toEqual([['ben', 'chat_message', 'amy_ben']]);
  const [write] = s.calls.commits[0].body.writes;
  expect(write.update.name).toBe(`${ROOT}/notifications/chat_amy_ben_ben`);
  expect(write.currentDocument).toBeUndefined();
  expect(JSON.stringify(write)).not.toContain('private words');
});
test.each([['somebody else wrote it', {'chats/amy_ben/messages/m1': message('ben')}, 403],
  ['the Connection ended', {'connections/amy_ben': connection('ended')}, 409],
  ['the message is old', {'chats/amy_ben/messages/m1': message('amy', '2026-12-25T11:50:00Z')}, 409],
  ['the message has no time', {'chats/amy_ben/messages/m1': {senderUid: text('amy')}}, 409],
  ['the message does not exist', {'chats/amy_ben/messages/m1': undefined}, 403]])('no chat notification when %s', async (label, docs, status) => {
  const s = setup({docs});
  expect((await s.call(chat, 'amy')).status).toBe(status);
  expect(s.calls.commits).toHaveLength(0);
});
test.each([listing, pair, chat])('a stranger cannot notify anyone with %j', async body => {
  const s = setup();
  expect((await s.call(body, 'stranger')).status).toBe(403);
  expect(s.calls.commits).toHaveLength(0);
});
test('telling twice is fine for a request; any other database refusal is an error', async () => {
  expect((await setup({commitStatus: 409}).call(listing, 'student')).status).toBe(200);
  expect(await setup({commitStatus: 403}).call(listing, 'student')).toEqual({status: 503, body: {error: 'database-unavailable'}});
  expect((await setup({commitStatus: 409}).call(chat, 'amy')).status).toBe(503);
});
test('the limit counts only a caller Firestore accepted, and a missing limiter closes the route', async () => {
  const refused = setup({readStatus: 401});
  expect((await refused.call(listing, 'student')).status).toBe(401);
  expect(refused.calls.limits).toHaveLength(0);
  const full = setup({limit: false});
  expect((await full.call(listing, 'student')).status).toBe(429);
  expect(full.calls.limits).toEqual(['student']);
  const missing = setup({env: {NOTIFY_LIMITER: undefined}});
  expect((await missing.call(listing, 'student')).status).toBe(503);
  expect([...full.calls.commits, ...missing.calls.commits]).toHaveLength(0);
});
test.each([{}, [], null, {id: 'l1_student'}, {...listing, recipientUid: 'victim'}, {...listing, messageId: 'm1'}, {source: 'message', id: 'amy_ben'},
  {source: 'users', id: 'x'}, {source: 'match', id: '../users'}, {source: 'match', id: 5}, {source: 'match', id: 'x'.repeat(91)}])(
  'refuses body %j before reading', async body => {
    const s = setup();
    expect((await s.call(body, 'student')).status).toBe(400);
    expect(s.calls.reads).toHaveLength(0);
  });
test('no token, wrong method, wrong path', async () => {
  const s = setup();
  expect((await s.call(listing, 'student', {auth: null})).status).toBe(401);
  expect((await s.call(listing, 'student', {method: 'GET'})).status).toBe(405);
  expect((await s.call(listing, 'student', {path: '/notifications/x'})).status).toBe(404);
});
