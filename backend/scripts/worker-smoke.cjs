'use strict';
/**
 * The Worker's routes against the real Security Rules and Auth emulator. Only the routing provider is replaced.
 * Run from backend: firebase emulators:exec --project demo-jiran --only auth,firestore "node scripts/worker-smoke.cjs"
 * With --runtime the bundled Worker runs in the Cloudflare runtime (wrangler dev) without a routing key: every refusal is
 * the same, and a valid student gets past sign-in and the Rules and is told that routing is not configured.
 */
const assert = require('node:assert/strict');
const {spawn, execFileSync} = require('node:child_process');
const path = require('node:path');
const {createChatPhotoWorker, CHAT_PHOTO_PATH} = require('../worker/chat-photos');
const {createCommuteWorker} = require('../worker/commute');
const {createConnectionWorker} = require('../worker/connections');
const {createScheduledCleanup} = require('../worker/scheduled');
const {createMatchWorker, MATCHES_PATH} = require('../worker/matches');
const fs = require('node:fs');
const {createContractWorker} = require('../worker/contracts');
const {createNotifyWorker, NOTIFY_PATH} = require('../worker/notify');
const {createPublishWorker, PUBLISH_PATH} = require('../worker/publish');

const project = process.env.GCLOUD_PROJECT || 'demo-jiran';
const authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST || '127.0.0.1:9099';
assert.equal(project, 'demo-jiran', 'Local project only');
assert.equal(authHost, '127.0.0.1:9099', 'Local emulator only');
const base = `http://127.0.0.1:8080/v1/projects/${project}/databases/(default)/documents`;
const field = value => typeof value === 'string' ? {stringValue: value}
  : typeof value === 'boolean' ? {booleanValue: value} : typeof value === 'object' ? value : {doubleValue: value};

async function post(url, body, token) {
  const response = await fetch(url, {method: 'POST', signal: AbortSignal.timeout(10000),
    headers: {'Content-Type': 'application/json', ...(token ? {Authorization: `Bearer ${token}`} : {})}, body: JSON.stringify(body)});
  return response.json();
}
async function seed(path, data) {
  const response = await fetch(`${base}/${path}`, {method: 'PATCH', signal: AbortSignal.timeout(10000),
    headers: {Authorization: 'Bearer owner', 'Content-Type': 'application/json'},
    body: JSON.stringify({fields: Object.fromEntries(Object.entries(data).map(([key, value]) => [key, field(value)]))})});
  assert.equal(response.status, 200, `seed ${path}`);
}
async function account(verify) {
  const auth = `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts`;
  const email = `worker-${verify}-${Date.now()}@siswa.um.edu.my`, password = 'local-test-only-1';
  const {idToken, localId} = await post(`${auth}:signUp?key=demo-key`, {email, password, returnSecureToken: true});
  if (!verify) return {token: idToken, uid: localId};
  await post(`${auth}:update?key=demo-key`, {localId, emailVerified: true}, 'owner');
  const login = await post(`${auth}:signInWithPassword?key=demo-key`, {email, password, returnSecureToken: true});
  return {token: login.idToken, uid: localId};
}

/** Starts the bundled Worker in the Cloudflare runtime and returns its address and how to stop it. */
async function startRuntime() {
  const windows = process.platform === 'win32';
  const child = spawn('npx --yes wrangler@4.153.0 dev --ip 127.0.0.1 --port 8787',
    {cwd: path.join(__dirname, '../worker'), shell: true, detached: !windows, stdio: 'ignore'});
  const stop = () => {
    try {
      if (windows) execFileSync('taskkill', ['/pid', String(child.pid), '/T', '/F'], {stdio: 'ignore'});
      else process.kill(-child.pid);
    } catch { /* already stopped */ }
  };
  for (let attempt = 0; attempt < 90; attempt++) {
    try {
      await fetch('http://127.0.0.1:8787/', {signal: AbortSignal.timeout(1000)});
      return stop;
    } catch { await new Promise(resolve => setTimeout(resolve, 500)); }
  }
  stop();
  throw new Error('wrangler dev did not start');
}

async function main() {
  const runtime = process.argv.includes('--runtime');
  const stop = runtime ? await startRuntime() : () => {};
  try { await check(runtime); } finally { stop(); }
}

async function check(runtime) {
  let providerCalls = 0;
  const worker = createCommuteWorker({fetchImpl: async (url, options) => {
    if (!String(url).startsWith('https://api.openrouteservice.org/') && !String(url).startsWith('https://api.heigit.org/')) return fetch(url, options);
    providerCalls++;
    const body = JSON.parse(options.body);
    if (!String(url).includes('/matrix/')) return Response.json({routes: [{summary: {duration: 1500, distance: 1900}}]});
    const grid = value => body.sources.map(() => body.destinations.map(() => value));
    return Response.json({durations: grid(300), distances: grid(400)});
  }});
  const connectionWorker = createConnectionWorker(), publishWorker = createPublishWorker(),
    chatPhotoWorker = createChatPhotoWorker(), matchWorker = createMatchWorker(),
    notifyWorker = createNotifyWorker();
  const env = {MODE: 'local', FIREBASE_PROJECT_ID: project, ORS_API_KEY: 'not-a-real-key'};
  const call = async (route, body, token) => {
    const request = new Request(`http://127.0.0.1:8787${route}`, {method: 'POST',
      headers: {'Content-Type': 'application/json', ...(token ? {Authorization: `Bearer ${token}`} : {})}, body: JSON.stringify(body)});
    const response = runtime ? await fetch(request)
      : await (CHAT_PHOTO_PATH.test(route) ? chatPhotoWorker : PUBLISH_PATH.test(route) ? publishWorker : route === '/connections' ? connectionWorker : route === NOTIFY_PATH ? notifyWorker : route === MATCHES_PATH ? matchWorker : worker).fetch(request, env);
    return {status: response.status, body: await response.json()};
  };
  const viewer = await account(true), other = await account(true), unverified = await account(false);
  const home = {lat: 3.11297, lng: 101.66673, coordinateSource: 'area_center_estimate', ownerUid: other.uid};
  await Promise.all([
    seed(`users/${viewer.uid}`, {faculty: 'fsktm'}), seed(`users/${viewer.uid}/private/profile`, {hasCar: true}),
    seed(`users/${unverified.uid}`, {faculty: 'fsktm'}), seed(`users/${other.uid}`, {}),
    seed('listings/w-active', {...home, status: 'active'}), seed('listings/w-draft', {...home, status: 'draft'}),
    seed('rooms/w-room', {listingId: 'w-active'}), seed('rooms/w-draft-room', {listingId: 'w-draft'}),
  ]);
  const one = {listingId: 'w-active', roomId: 'w-room'};
  const unitRoutes = ['/commute/unit', '/commute/unit/transit-route'];
  const household = (extra, ...uids) => ({status: 'active', memberUids: {arrayValue: {values: uids.map(field)}}, ...extra});
  await Promise.all([
    seed('areas/w-area', {lat: 3.11297, lng: 101.66673}),
    seed('unitEvaluations/w-own-eval', {createdByUid: viewer.uid, lat: 3.11297, lng: 101.66673}),
    seed('unitEvaluations/w-other-eval', {createdByUid: other.uid, groupId: 'w-other-group', lat: 3.11297, lng: 101.66673}),
    seed('unitEvaluations/w-unverified-eval', {createdByUid: unverified.uid, lat: 3.11297, lng: 101.66673}),
    seed('groups/w-other-group', {targetEvalId: 'w-other-eval', memberUids: {arrayValue: {values: [field(other.uid)]}}}),
    seed('households/w-area-home', household({areaId: 'w-area'}, viewer.uid, unverified.uid)),
    seed('households/w-listing-home', household({listingId: 'w-active'}, viewer.uid)),
    seed('households/w-no-place', household({}, viewer.uid)),
    seed('households/w-closed-home', household({areaId: 'w-area', status: 'closed'}, viewer.uid)),
    seed('households/w-other-home', household({areaId: 'w-area'}, other.uid)),
    seed('households/w-draft-home', household({listingId: 'w-draft'}, viewer.uid)),
  ]);
  // A token whose payload names another user: the emulator does not check signatures, so only the shape can be refused here.
  const denied = [
    ['no token', '/commute', one, null, 401],
    ['malformed token', '/commute', one, 'garbage', 401],
    ['unverified email', '/commute', one, unverified.token, 403],
    ['draft Listing of someone else', '/commute', {listingId: 'w-draft', roomId: 'w-draft-room'}, viewer.token, 403],
    ['Room of another Listing', '/commute', {listingId: 'w-active', roomId: 'w-draft-room'}, viewer.token, 403],
    ['unknown Listing', '/commute', {listingId: 'w-none', roomId: 'w-room'}, viewer.token, 403],
    ['no faculty', '/commute', one, other.token, 409],
    ['route page without a token', '/transit-route', one, null, 401],
    ['route page with an unverified email', '/transit-route', one, unverified.token, 403],
    ['route page of a Room of another Listing', '/transit-route', {listingId: 'w-active', roomId: 'w-draft-room'}, viewer.token, 403],
    ['cards without a token', '/commute/cards', {listingIds: ['w-active']}, null, 401],
    ['cards with an unverified email', '/commute/cards', {listingIds: ['w-active']}, unverified.token, 403],
    ['cards with one draft', '/commute/cards', {listingIds: ['w-active', 'w-draft']}, viewer.token, 403],
    ['Evaluation without a token', '/commute/evaluation', {evaluationId: 'w-own-eval'}, null, 401],
    ['Evaluation with an unverified email', '/commute/evaluation', {evaluationId: 'w-unverified-eval'}, unverified.token, 403],
    ['Evaluation of another Group', '/commute/evaluation', {evaluationId: 'w-other-eval'}, viewer.token, 403],
    ['unknown Evaluation', '/commute/evaluation', {evaluationId: 'w-none'}, viewer.token, 403],
    ['Evaluation without a faculty', '/commute/evaluation', {evaluationId: 'w-other-eval'}, other.token, 409],
    ...unitRoutes.flatMap(route => [
      ['Unit without a token', route, {householdId: 'w-area-home'}, null, 401],
      ['Unit member with an unverified email', route, {householdId: 'w-area-home'}, unverified.token, 403],
      ['Unit of another Household', route, {householdId: 'w-other-home'}, viewer.token, 403],
      ['unknown Household', route, {householdId: 'w-none'}, viewer.token, 403],
      ['closed Household', route, {householdId: 'w-closed-home'}, viewer.token, 409],
      ['Household without a place', route, {householdId: 'w-no-place'}, viewer.token, 409],
      ['Household with a draft Listing of someone else', route, {householdId: 'w-draft-home'}, viewer.token, 403],
      ['member without a faculty', route, {householdId: 'w-other-home'}, other.token, 409],
    ]),
  ];
  for (const [label, path, body, token, status] of denied) {
    const result = await call(path, body, token);
    assert.equal(result.status, status, `${label}: ${JSON.stringify(result)}`);
  }
  await checkNotifications({call, host: other, student: viewer, unverified});
  await checkConnections({call, host: other, student: viewer, unverified});
  await checkMatches({call, unverified});
  await checkPublication({call, host: other, student: viewer, unverified});
  await checkContracts({runtime, student: viewer, stranger: other, unverified});
  await checkCleanup(runtime);
  assert.equal(providerCalls, 0, 'A refused request must not reach the routing provider');

  if (runtime) {
    for (const [route, body] of [['/commute', one], ['/transit-route', one], ['/commute/cards', {listingIds: ['w-active']}],
        ...unitRoutes.map(path => [path, {householdId: 'w-area-home'}])]) {
      const result = await call(route, body, viewer.token);
      assert.deepEqual(result, {status: 503, body: {error: 'routing-not-configured'}}, route);
    }
    console.log(`PASS: in the Cloudflare runtime ${denied.length} kinds of request are refused and a verified student is accepted`);
    return;
  }

  const options = await call('/commute', one, viewer.token);
  assert.equal(options.status, 200, JSON.stringify(options.body));
  assert.equal(options.body.selectedMode, 'walking');
  assert.equal(options.body.originPrecision, 'area_center');
  const cards = await call('/commute/cards', {listingIds: ['w-active']}, viewer.token);
  assert.equal(cards.status, 200, JSON.stringify(cards.body));
  assert.equal(cards.body.cards[0].durationSeconds, 300);
  const route = await call('/transit-route', one, viewer.token);
  assert.equal(route.status, 200, JSON.stringify(route.body)); // Available or not depends on the time of day.
  assert.ok(Array.isArray(route.body.steps));
  const evaluation = await call('/commute/evaluation', {evaluationId: 'w-own-eval'}, viewer.token);
  assert.equal(evaluation.status, 200, JSON.stringify(evaluation.body));
  assert.equal(evaluation.body.originPrecision, 'area_center');
  for (const householdId of ['w-area-home', 'w-listing-home']) {
    const unit = await call(unitRoutes[0], {householdId}, viewer.token);
    assert.equal(unit.status, 200, JSON.stringify(unit.body));
    assert.equal(unit.body.selectedMode, 'walking');
    assert.equal(unit.body.originPrecision, 'area_center');
    const trip = await call(unitRoutes[1], {householdId}, viewer.token);
    assert.equal(trip.status, 200, JSON.stringify(trip.body));
    assert.deepEqual(trip.body.origin, {latitude: 3.11297, longitude: 101.66673});
  }
  console.log(`PASS: Worker refuses ${denied.length} kinds of request before routing and answers a verified student`);
}
/** E5.1: only an accepted request or Match connects two people, and only then the first name opens. */
/** E5.4: the other person, and nobody else, can read what the Worker wrote; Rules decide who may ask for it. */
async function checkNotifications({call, host, student, unverified}) {
  const stranger = await account(true);
  const pair = [host.uid, student.uid].sort().join('_');
  const id = `w-active_${student.uid}`, listing = {source: 'listingRequest', id};
  const request = status => ({listingId: 'w-active', hostUid: host.uid, requesterUid: student.uid, status});
  const chat = {source: 'message', id: pair, messageId: 'm1'};
  const read = async (path, reader) => {
    const response = await fetch(`${base}/notifications/${path}`, {headers: {Authorization: `Bearer ${reader.token}`}, signal: AbortSignal.timeout(10000)});
    return {status: response.status, fields: (await response.json()).fields};
  };
  const expectStatus = async (label, body, who, status) => {
    const result = await call('/notifications', body, who?.token);
    assert.equal(result.status, status, `notification: ${label}: ${JSON.stringify(result)}`);
  };
  await seed(`listingRequests/${id}`, request('pending'));
  await expectStatus('no token', listing, null, 401);
  await expectStatus('unverified email', listing, unverified, 403);
  await expectStatus('stranger', listing, stranger, 403);
  await expectStatus('Host of a pending request', listing, host, 409);
  await expectStatus('new request', listing, student, 200);
  await expectStatus('new request again', listing, student, 200);
  const item = await read(`connection_request_${id}`, host);
  assert.equal(item.status, 200);
  assert.deepEqual(Object.keys(item.fields).sort(), ['body', 'createdAt', 'data', 'notificationId', 'read', 'recipientUid', 'title', 'type']);
  assert.equal((await read(`connection_request_${id}`, student)).status, 403, 'only the recipient reads it');
  await seed(`listingRequests/${id}`, request('accepted'));
  await expectStatus('accepted request', listing, host, 200);
  assert.equal((await read(`request_accepted_${id}`, student)).status, 200);

  const [uidA, uidB] = pair.split('_');
  await seed(`connections/${pair}`, {pairId: pair, uidA, uidB, status: 'active'});
  await seed(`chats/${pair}`, {chatId: pair, participantUids: {arrayValue: {values: [uidA, uidB].map(field)}}});
  await seed(`chats/${pair}/messages/m1`, {senderUid: student.uid, text: 'private words', sentAt: {timestampValue: new Date().toISOString()}});
  await expectStatus('message of somebody else', chat, host, 403);
  await expectStatus('chat of others', chat, stranger, 403);
  await expectStatus('new message', chat, student, 200);
  const note = await read(`chat_${pair}_${host.uid}`, host);
  assert.equal(note.status, 200);
  assert.ok(!JSON.stringify(note.fields).includes('private words'), 'No message text in a notification');
  await seed(`connections/${pair}`, {pairId: pair, uidA, uidB, status: 'ended'});
  await expectStatus('ended Connection', chat, student, 409);
  // The next check creates this Connection itself.
  await fetch(`${base}/connections/${pair}`, {method: 'DELETE', headers: {Authorization: 'Bearer owner'}, signal: AbortSignal.timeout(10000)});
  console.log('PASS: requests, answers and messages notify only the other person, without private words');
}
async function checkConnections({call, host, student, unverified}) {
  const stranger = await account(true);
  const pair = (one, two) => [one.uid, two.uid].sort().join('_');
  const request = status => ({listingId: 'w-active', hostUid: host.uid, requesterUid: student.uid, status});
  const listing = {source: 'listingRequest', id: `w-active_${student.uid}`};
  const matchPath = `matches/${pair(student, stranger)}`, match = {source: 'match', id: pair(student, stranger)};
  const sides = (statusA, statusB) => { const [uidA, uidB] = [student.uid, stranger.uid].sort(); return {uidA, uidB, statusA, statusB}; };
  const name = async (owner, reader) => (await fetch(`${base}/users/${owner.uid}/private/contact`,
    {headers: {Authorization: `Bearer ${reader.token}`}, signal: AbortSignal.timeout(10000)})).status;
  const expectStatus = async (label, body, who, status) => {
    const result = await call('/connections', body, who?.token);
    assert.equal(result.status, status, `${label}: ${JSON.stringify(result)}`);
    return result.body;
  };
  await seed(`users/${host.uid}/private/contact`, {firstName: 'Sample'});
  await seed(`listingRequests/${listing.id}`, request('pending'));
  await seed(matchPath, sides('requested', 'none'));
  await expectStatus('no token', listing, null, 401);
  await expectStatus('unverified email', listing, unverified, 403);
  await expectStatus('pending request', listing, host, 409);
  await expectStatus('Match without an answer', match, student, 409);
  await expectStatus('unknown request', {source: 'listingRequest', id: `w-none_${student.uid}`}, student, 403);
  assert.equal(await name(host, student), 403, 'No name before the Connection');

  await seed(`listingRequests/${listing.id}`, request('accepted'));
  await expectStatus('stranger', listing, stranger, 403);
  assert.equal(await name(host, student), 403, 'Accepting alone opens no name');
  assert.deepEqual(await expectStatus('accepted request', listing, host, 200), {pairId: pair(host, student), status: 'active'});
  assert.equal(await name(host, student), 200, 'The Connection opens the first name');
  assert.equal(await name(host, stranger), 403, 'and only for that person');
  await expectStatus('asking again', listing, student, 200);
  const photo = async (label, who, status) => assert.equal(
    (await call(`/chats/${pair(host, student)}/photos`, {}, who?.token)).status, status, `chat photo: ${label}`);
  await photo('no token', null, 401);
  await photo('stranger', stranger, 403);
  await photo('unverified email', unverified, 403);
  await seed(matchPath, sides('requested', 'accepted'));
  await expectStatus('accepted Match', match, stranger, 200);

  await seed(`connections/${pair(host, student)}`, {pairId: pair(host, student), uidA: [host.uid, student.uid].sort()[0],
    uidB: [host.uid, student.uid].sort()[1], source: 'listingRequest', status: 'ended'});
  await expectStatus('ended Connection', listing, host, 409);
  await photo('ended Connection', host, 409);
  assert.equal(await name(host, student), 403, 'An ended Connection hides the name again');
  console.log('PASS: only an accepted request or Match creates a Connection; an ended one stays ended');
}
/** E6.2: the server scores students who answered; each one reads only their own Matches and nobody reads the answers. */
async function checkMatches({call, unverified}) {
  const [one, two, draft] = [await account(true), await account(true), await account(true)];
  const whole = value => ({integerValue: String(value)});
  const answers = extra => ({mapValue: {fields: {sleep: whole(0), cleanliness: whole(4), noise: whole(2), cooking: whole(2),
    smoking: field(false), pets: field(false), budget: {mapValue: {fields: {minSen: whole(40000), maxSen: whole(60000)}}}, ...extra}}});
  const save = (who, value) => seed(`matchProfiles/${who.uid}`, {uid: who.uid, answers: value, updatedAt: {timestampValue: new Date().toISOString()}});
  const idOf = (a, b) => [a.uid, b.uid].sort().join('_');
  const read = async (path, who) => {
    const response = await fetch(`${base}/${path}`, {headers: {Authorization: `Bearer ${who.token}`}, signal: AbortSignal.timeout(10000)});
    return {status: response.status, fields: (await response.json()).fields};
  };
  const refresh = async (label, who, status) => {
    const result = await call(MATCHES_PATH, {}, who?.token);
    assert.equal(result.status, status, `${label}: ${JSON.stringify(result)}`);
    return result.body;
  };
  await save(two, answers({smoking: field(true)}));
  await save(draft, {mapValue: {fields: {sleep: whole(0)}}});
  await refresh('no token', null, 401);
  await refresh('unverified email', unverified, 403);
  await refresh('no answers', one, 409);
  await refresh('a draft', draft, 409);
  await save(one, answers());
  assert.ok((await refresh('all answers', one, 200)).changed >= 2);
  const match = idOf(one, two);
  for (const who of [one, two]) assert.equal((await read(`matches/${match}`, who)).fields?.scoreBasisPoints?.integerValue, '8500');
  assert.doesNotMatch(JSON.stringify((await read(`matches/${match}`, one)).fields), /similarity/, 'Levels only, no numbers for one answer');
  assert.equal((await read(`matches/${match}`, draft)).status, 403, 'Only the two students read a Match');
  assert.equal((await read(`matchProfiles/${two.uid}`, one)).status, 403, 'and the answers stay private');
  assert.equal((await read(`matches/${idOf(one, draft)}`, one)).fields.scoreBasisPoints, undefined, 'No score for a draft');
  assert.equal((await refresh('nothing new', one, 200)).changed, 0);

  // The app's own write (E6.4) still passes the Rules, and a new score keeps the request.
  const side = one.uid < two.uid ? 'A' : 'B', name = `projects/${project}/databases/(default)/documents/matches/${match}`;
  const connect = await fetch(`${base}:commit`, {method: 'POST', signal: AbortSignal.timeout(10000),
    headers: {Authorization: `Bearer ${one.token}`, 'Content-Type': 'application/json'},
    body: JSON.stringify({writes: [{update: {name, fields: {[`status${side}`]: field('requested'), [`message${side}`]: field('Hello')}},
      updateMask: {fieldPaths: [`status${side}`, `message${side}`]}, updateTransforms: [{fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'}]}]})});
  assert.equal(connect.status, 200, `Connect: ${await connect.text()}`);
  await save(two, answers());
  await refresh('changed answers', two, 200);
  const {fields} = await read(`matches/${match}`, one);
  assert.equal(fields.scoreBasisPoints.integerValue, '10000');
  assert.deepEqual([fields[`status${side}`], fields[`message${side}`]], [field('requested'), field('Hello')]);
  const connection = status => seed(`connections/${match}`, {pairId: match, uidA: [one.uid, two.uid].sort()[0], uidB: [one.uid, two.uid].sort()[1],
    source: 'match', status});
  await connection('ended');
  await save(two, answers({pets: field(true)}));
  await refresh('after an ended Connection', two, 200);
  assert.equal((await read(`matches/${match}`, one)).fields.scoreBasisPoints.integerValue, '10000');
  await connection('active');
  // One student passes: the other one learns nothing from later answers.
  await seed(`matches/${match}`, {...fields, statusA: field('rejected')});
  await save(two, answers({pets: field(true)}));
  await refresh('after a pass', two, 200);
  assert.equal((await read(`matches/${match}`, one)).fields.scoreBasisPoints.integerValue, '10000');
  console.log('PASS: Matches are scored by the server, private to the two students, and keep a request when the score changes');
}
/** E2.2: a draft becomes public only through the Worker, and only when it is complete. */
async function checkPublication({call, host, student, unverified}) {
  const whole = value => ({integerValue: String(value)});
  const id = `w-publish-${Date.now()}`, photo = {arrayValue: {values: [field('sample-photo')]}};
  const draft = extra => seed(`listings/${id}`, {ownerUid: host.uid, status: 'draft', totalRentSen: whole(150000), photoUrls: photo, ...extra});
  const room = (name, priceSen, status) => seed(`rooms/${id}-${name}`, {listingId: id, priceSen: whole(priceSen), status});
  const read = async (path, who) => {
    const response = await fetch(`${base}/${path}`, {headers: {Authorization: `Bearer ${who.token}`}, signal: AbortSignal.timeout(10000)});
    return {status: response.status, fields: (await response.json()).fields};
  };
  const publish = async (label, who, status, error, listingId = id) => {
    const result = await call(`/listings/${listingId}/publish`, {}, who?.token);
    assert.equal(result.status, status, `${label}: ${JSON.stringify(result)}`);
    if (error) assert.equal(result.body.error, error, label);
  };
  await draft({photoUrls: {arrayValue: {}}});
  await publish('no token', null, 401);
  await publish('unverified email', unverified, 403);
  await publish('another student', student, 403);
  await publish('unknown Listing', host, 403, 'access-denied', 'w-none');
  await publish('no photo', host, 409, 'photo-required');
  await draft();
  await publish('no Rooms', host, 409, 'vacant-room-required');
  await room('master', 100000, 'occupied');
  await publish('no vacant Room', host, 409, 'vacant-room-required');
  await room('small', 50001, 'vacant');
  await publish('one sen over the rent', host, 409, 'rent-exceeded');
  await room('small', 50000, 'vacant');
  assert.equal((await read(`listings/${id}`, student)).status, 403, 'A draft stays private');
  assert.equal((await read(`rooms/${id}-small`, student)).status, 403, 'and so do its Rooms');

  await publish('complete draft', host, 200);
  const listing = await read(`listings/${id}`, student);
  assert.equal(listing.fields?.status?.stringValue, 'active', 'Every verified student can read it now');
  assert.equal((await read(`rooms/${id}-small`, student)).status, 200);
  const days = (Date.parse(listing.fields.expiresAt.timestampValue) - Date.now()) / 86400000;
  assert.ok(Math.abs(days - 30) < 0.01, `Expires after ${days} days`);
  assert.equal(listing.fields.totalRentSen.integerValue, '150000', 'Other fields are untouched');
  await publish('publishing again', host, 200);
  await publish('someone else, once public', student, 403);
  assert.equal((await read(`listings/${id}`, student)).fields.expiresAt.timestampValue, listing.fields.expiresAt.timestampValue, 'Same expiry');
  await seed(`listings/${id}`, {ownerUid: host.uid, status: 'closed', totalRentSen: whole(150000), photoUrls: photo});
  await publish('closed Listing', host, 409, 'draft-required');
  console.log('PASS: only the Host publishes, and only a draft with a photo, a priced vacant Room and prices within the rent');
}
/** E8.2: a sample agreement is checked and the result is private; without a Gemini key nothing is made up. */
async function checkContracts({runtime, student, stranger, unverified}) {
  const folder = path.join(__dirname, '../functions/fixtures/contracts');
  const text = fs.readFileSync(path.join(folder, 'agreement-01.txt'), 'utf8'), pdf = fs.readFileSync(path.join(folder, 'agreement-01.pdf'));
  const {splitClauses} = require('../functions/src/contract-check');
  const reply = {summary: 'A sample summary.', flags: splitClauses(text).map(({number}) => ({clause: number, level: 'check', text: 'Ask about this.'}))};
  const worker = createContractWorker({sampleTexts: [text], fetchImpl: (url, options) => String(url).startsWith('http://127.0.0.1:8080/')
    ? fetch(url, options) : Promise.resolve(Response.json({candidates: [{content: {parts: [{text: JSON.stringify(reply)}]}}]}))});
  const check = async (body, who, type = 'application/pdf') => {
    const request = new Request('http://127.0.0.1:8787/contract-checks', {method: 'POST', body,
      headers: {'Content-Type': type, ...(who ? {Authorization: `Bearer ${who.token}`} : {})}});
    const response = runtime ? await fetch(request)
      : await worker.fetch(request, {MODE: 'local', FIREBASE_PROJECT_ID: project, GEMINI_API_KEY: 'not-a-real-key', GEMINI_MODEL: 'gemini-3.5-flash-lite'});
    return {status: response.status, body: await response.json()};
  };
  assert.equal((await check(pdf, null)).status, 401);
  assert.equal((await check(pdf, unverified)).status, 403);
  assert.equal((await check('%PDF-1.4\n(1. Rent) Tj\n', student)).body.reason, 'not-a-sample');
  const photo = value => check(value, student, 'text/plain; charset=utf-8'); // What the phone read from a photo.
  assert.equal((await photo(text.replace('RM 1100', 'RM 1200'))).body.reason, 'not-a-sample');
  assert.equal((await photo(text.replace('wiring', 'wirlng'))).body.reason, runtime ? 'not-configured' : undefined);
  const result = await check(pdf, student);
  if (runtime) { // The sample is recognised in the bundle; the check stops at the missing key.
    assert.deepEqual(result, {status: 200, body: {ok: false, reason: 'not-configured', notLegalAdvice: true}});
    return;
  }
  assert.equal(result.body.ok, true, JSON.stringify(result));
  const read = async who => (await fetch(`${base}/contractChecks/${result.body.checkId}`,
    {headers: {Authorization: `Bearer ${who.token}`}, signal: AbortSignal.timeout(10000)})).status;
  assert.equal(await read(student), 200, 'The student reads the stored result');
  assert.equal(await read(stranger), 403, 'and only its owner reads it');
  console.log('PASS: a sample agreement is checked and its result is private');
}
/** E5.2: 31 days later the chat of an ended Connection is gone with its messages; the chat of an active one stays. */
async function checkChatCleanup(exists) {
  const id = `w${Date.now()}`;
  for (const [pair, status] of [[`${id}a_x`, 'ended'], [`${id}b_x`, 'active']]) {
    await seed(`connections/${pair}`, {pairId: pair, status});
    await seed(`chats/${pair}`, {chatId: pair});
    await Promise.all(Array.from({length: 101}, (_, i) => seed(`chats/${pair}/messages/m${i}`, {kind: 'text'})));
  }
  const env = {MODE: 'local', FIREBASE_PROJECT_ID: project, CLOUDINARY_CLOUD_NAME: 'sample', CLOUDINARY_API_KEY: 'fixture', CLOUDINARY_API_SECRET: 'fixture'};
  const fetchImpl = (url, options) => (url.startsWith('http://127.0.0.1:8080/') ? fetch(url, options) : Promise.resolve(Response.json({deleted: {}, partial: false})));
  const later = new Date(Date.now() + 31 * 86400000), run = now => createScheduledCleanup({fetchImpl}).run(env, now);
  await Promise.all(['draft', 'active'].map(status => seed(`listings/${id}-${status}`, {status, updatedAt: {timestampValue: new Date(Date.now() - 86400000).toISOString()},
    photoUrls: {arrayValue: {values: [{stringValue: `https://res.cloudinary.com/sample/image/upload/v1/listings/${id}-${status}/a.jpg`}]}}})));
  await run(new Date());
  assert.equal(await exists(`chats/${id}a_x`), true, 'Kept for 30 days');
  for (let runs = 0; runs < 6 && await exists(`chats/${id}a_x`); runs++) await run(later);
  for (const [path, kept] of [[`chats/${id}a_x`, false], [`chats/${id}a_x/messages/m0`, false], [`chats/${id}a_x/messages/m100`, false],
    [`chats/${id}b_x`, true], [`chats/${id}b_x/messages/m0`, true]]) assert.equal(await exists(path), kept, path);
  const photos = await Promise.all(['draft', 'active'].map(async status => (await (await fetch(`${base}/listings/${id}-${status}`,
    {headers: {Authorization: 'Bearer owner'}, signal: AbortSignal.timeout(10000)})).json()).fields.photoUrls.arrayValue.values?.length ?? 0));
  assert.deepEqual(photos, [0, 1], 'Only the draft loses its photo');
  console.log('PASS: a chat is deleted 30 days after its Connection ended, an active one stays, and an old draft loses its photos');
}
/** E9.1: a Group picks an old Evaluation after the job looked for Groups and before it deletes. */
async function checkEvaluationRace(exists) {
  const id = `w-race-${Date.now()}`;
  await seed(`unitEvaluations/${id}`, {expiresAt: {timestampValue: new Date(Date.now() - 86400000).toISOString()}});
  let landed = false, first = false, write;
  const fetchImpl = async (url, options) => {
    if (!write && url.endsWith(':commit') && options.body.includes(id)) {
      write = seed(`groups/${id}`, {targetEvalId: id}).then(() => { landed = true; });
      await new Promise(resolve => setTimeout(resolve, 1000));
      first = landed;
    }
    return fetch(url, options);
  };
  const failed = await createScheduledCleanup({fetchImpl}).run({MODE: 'local', FIREBASE_PROJECT_ID: project}, new Date()).then(() => false, () => true);
  assert.ok(write, 'The job tried to delete the Evaluation');
  await write;
  assert.equal(await exists(`unitEvaluations/${id}`), first, first ? 'The Group was first: the Evaluation stays' : 'The Group had to wait: the Rules now refuse this target');
  if (first) assert.ok(failed);
  console.log(`PASS: an Evaluation picked during the cleanup is never deleted under its Group (${first ? 'the job gave way' : 'the Group waited'})`);
}
/** E7.2: the nightly run deletes a Household six months after it closed, in more than one run when it is large. */
async function checkCleanup(runtime) {
  const id = `w-old-${Date.now()}`, stamp = days => ({timestampValue: new Date(Date.now() - days * 86400000).toISOString()});
  const exists = async path => (await fetch(`${base}/${path}`, {headers: {Authorization: 'Bearer owner'}, signal: AbortSignal.timeout(10000)})).status === 200;
  const household = closedAt => ({status: 'closed', closedAt, memberUids: {arrayValue: {}}});
  await Promise.all([seed(`households/${id}`, household(stamp(200))), seed(`households/${id}-recent`, household(stamp(100))),
    seed(`chores/${id}`, {householdId: id}), seed(`chores/${id}-recent`, {householdId: `${id}-recent`}),
    ...Array.from({length: 25}, (_, i) => seed(`expenses/${id}-${i}`, {householdId: id}))]);
  await Promise.all([seed(`contractChecks/${id}`, {uid: 'sample', deleteAfter: stamp(0)}),
    seed(`contractChecks/${id}-recent`, {uid: 'sample', deleteAfter: stamp(-1)}), seed(`groups/${id}-g`, {name: 'sample'}),
    seed(`groups/${id}-t`, {targetEvalId: `${id}-target`}), seed(`unitEvaluations/${id}`, {expiresAt: stamp(1)}),
    seed(`unitEvaluations/${id}-recent`, {expiresAt: stamp(-1)}), seed(`unitEvaluations/${id}-target`, {expiresAt: stamp(1)}),
    seed(`unitEvaluations/${id}-linked`, {expiresAt: stamp(1), groupId: `${id}-g`}),
    ...Array.from({length: 26}, (_, i) => seed(`unitEvaluations/${id}-old-${i}`, {expiresAt: stamp(2)})),
    ...Array.from({length: 26}, (_, i) => seed(`groups/${id}-old-${i}`, {targetEvalId: `${id}-old-${i}`}))]);
  let runs = 0;
  while (runs < 6 && await exists(`households/${id}`)) {
    if (runtime) {
      const response = await fetch('http://127.0.0.1:8787/cdn-cgi/handler/scheduled', {signal: AbortSignal.timeout(30000)});
      assert.equal(response.status, 200, `scheduled run: ${await response.text()}`);
    } else await createScheduledCleanup().run({MODE: 'local', FIREBASE_PROJECT_ID: project}, new Date());
    runs++;
  }
  assert.ok(runs > 1, 'More than one run was needed');
  for (const path of [`contractChecks/${id}`, `unitEvaluations/${id}`, `unitEvaluations/${id}-linked`, `households/${id}`, `chores/${id}`, `expenses/${id}-0`, `expenses/${id}-24`]) assert.equal(await exists(path), false, path);
  for (const path of [`contractChecks/${id}-recent`, `unitEvaluations/${id}-recent`, `unitEvaluations/${id}-target`,
    `unitEvaluations/${id}-old-25`, `households/${id}-recent`, `chores/${id}-recent`]) assert.equal(await exists(path), true, path);
  if (!runtime) await checkEvaluationRace(exists);
  if (!runtime) await checkChatCleanup(exists); // The clock of the bundled Worker cannot be moved.
  console.log(`PASS: the nightly cleanup removed an old Household in ${runs} runs and kept a recent one`);
}
main().catch(error => { console.error(error); process.exitCode = 1; });
