'use strict';
// E3.5 subtask 6: the Worker route POST /search-request. Real RSA signatures with keys made in memory;
// no network, no Gemini key. The people and tokens are fictional.
const {webcrypto} = require('node:crypto');
const {createSearchWorker} = require('../../worker/search');
const {createTokenVerifier, KEYS_URL} = require('../../worker/firebase-token');

const NOW = 1800000000;
const RSA = {name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1])};
const production = {MODE: 'production', FIREBASE_PROJECT_ID: 'jiran-mad', GEMINI_API_KEY: 'test-key-not-real', GEMINI_MODEL: 'test-model',
  AI_LIMITER: {limit: async () => ({success: true})}};
const local = {...production, MODE: 'local', FIREBASE_PROJECT_ID: 'demo-jiran'};
const base64 = value => Buffer.from(typeof value === 'string' ? value : JSON.stringify(value)).toString('base64url');
const claims = (changes = {}, project = 'jiran-mad') => ({iss: `https://securetoken.google.com/${project}`, aud: project,
  sub: 'fictional-uid', iat: NOW - 60, auth_time: NOW - 120, exp: NOW + 3600,
  email: 'student@siswa.um.edu.my', email_verified: true, ...changes});
const unsigned = payload => `${base64({alg: 'none', typ: 'JWT'})}.${base64(payload)}.`;

let first; let second;
beforeAll(async () => {
  first = await webcrypto.subtle.generateKey(RSA, true, ['sign', 'verify']);
  second = await webcrypto.subtle.generateKey(RSA, true, ['sign', 'verify']);
});
beforeEach(() => jest.spyOn(Date, 'now').mockReturnValue(NOW * 1000));
afterEach(() => jest.restoreAllMocks());

async function sign(payload, {header = {alg: 'RS256', kid: 'first'}, pair = first} = {}) {
  const content = `${base64(header)}.${base64(payload)}`;
  const signature = await webcrypto.subtle.sign('RSASSA-PKCS1-v1_5', pair.privateKey, Buffer.from(content));
  return `${content}.${Buffer.from(signature).toString('base64url')}`;
}
const publicKey = async (pair, kid) => ({...await webcrypto.subtle.exportKey('jwk', pair.publicKey), kid, use: 'sig'});
const geminiReply = data => Response.json({candidates: [{content: {parts: [{text: JSON.stringify(data)}]}}]});

/** A fake network with Google's keys and Gemini; any other address fails the test. */
function network({keys = async () => [await publicKey(first, 'first')], keyStatus = 200, gemini = () => geminiReply({maxBudgetRm: 550}),
  cacheControl = 'public, max-age=3600'} = {}) {
  const calls = {keys: 0, gemini: []};
  const fetchImpl = jest.fn(async (url, init) => {
    if (url === KEYS_URL) {
      calls.keys += 1;
      return Response.json({keys: await keys()}, {status: keyStatus, headers: {'cache-control': cacheControl}});
    }
    if (url.startsWith('https://generativelanguage.googleapis.com/')) {
      calls.gemini.push(init);
      return gemini();
    }
    throw new Error(`Unexpected address ${url}`);
  });
  return {fetchImpl, calls, worker: createSearchWorker({fetchImpl})};
}
function request(token, {body = {text: 'room under RM550', language: 'en'}, url = 'https://worker.example/search-request',
  method = 'POST', type = 'application/json'} = {}) {
  const headers = {'content-type': type};
  if (token !== undefined) headers.authorization = `Bearer ${token}`;
  return new Request(url, {method, headers,
    ...(method === 'POST' ? {body: typeof body === 'string' ? body : JSON.stringify(body)} : {})});
}

test('a verified UM student gets filters to confirm, with no-store', async () => {
  const {worker, calls} = network();
  const response = await worker.fetch(request(await sign(claims())), production);
  expect(response.status).toBe(200);
  expect(response.headers.get('cache-control')).toBe('no-store');
  expect(await response.json()).toEqual({ok: true, unmatched: [], requiresConfirmation: true, aiGenerated: true,
    filters: {minBudgetSen: null, maxBudgetSen: 55000, roomTypes: [], areaIds: [], genderFilter: 'any', amenities: [],
      maxTravelMinutes: null}});
  expect(calls.gemini).toHaveLength(1);
});

test('production fails closed when the shared AI limiter is absent', async () => {
  const {worker, calls} = network();
  const response = await worker.fetch(request(await sign(claims())), {...production, AI_LIMITER: undefined});
  expect(response.status).toBe(503);
  expect(calls.gemini).toHaveLength(0);
});

test('the shared AI limiter uses the verified UID and blocks before Gemini', async () => {
  const {worker, calls} = network();
  const limiter = {limit: jest.fn(async ({key}) => ({success: key !== 'fictional-uid'}))};
  const response = await worker.fetch(request(await sign(claims())), {...production, AI_LIMITER: limiter});
  expect(response.status).toBe(429);
  expect(limiter.limit).toHaveBeenCalledWith({key: 'fictional-uid'});
  expect(calls.gemini).toHaveLength(0);
});

test('Gemini gets the text only, never the token, UID or email', async () => {
  const {worker, calls} = network();
  const token = await sign(claims());
  await worker.fetch(request(token), production);
  const sent = JSON.stringify(calls.gemini[0]);
  expect(sent).toContain('room under RM550');
  for (const secret of [token, 'fictional-uid', 'siswa.um.edu.my']) expect(sent).not.toContain(secret);
});

describe('refused callers never reach Gemini', () => {
  test.each([
    ['wrong audience', {aud: 'other-project'}], ['a list of audiences', {aud: ['jiran-mad', 'other']}],
    ['wrong issuer', {iss: 'https://securetoken.google.com/other-project'}],
    ['expired', {exp: NOW}], ['no expiry', {exp: undefined}], ['expiry as text', {exp: '9999999999'}],
    ['issued in the future', {iat: NOW + 1}], ['no issued-at', {iat: undefined}],
    ['signed in in the future', {auth_time: NOW + 1}], ['no sign-in time', {auth_time: undefined}],
    ['no subject', {sub: undefined}], ['empty subject', {sub: ''}], ['long subject', {sub: 'x'.repeat(129)}],
    ['another tenant', {firebase: {tenant: 'other'}}],
  ])('claims: %s is 401', async (_, changes) => {
    const {worker, calls} = network();
    const response = await worker.fetch(request(await sign(claims(changes))), production);
    expect(response.status).toBe(401);
    expect(await response.json()).toEqual({error: 'authentication-required'});
    expect(calls.gemini).toHaveLength(0);
  });

  test.each([
    ['unverified email', {email_verified: false}], ['verified as text', {email_verified: 'true'}],
    ['no email', {email: undefined}], ['staff mail', {email: 'staff@um.edu.my'}],
    ['a look-alike domain', {email: 'a@siswa.um.edu.my.example.com'}], ['another separator', {email: 'a@siswaXum.edu.my'}],
    ['two addresses', {email: 'a@b@siswa.um.edu.my'}],
  ])('UM student rule: %s is 403', async (_, changes) => {
    const {worker, calls} = network();
    const response = await worker.fetch(request(await sign(claims(changes))), production);
    expect(response.status).toBe(403);
    expect(await response.json()).toEqual({error: 'um-student-required'});
    expect(calls.gemini).toHaveLength(0);
  });

  test('bad signatures, unsigned tokens and other algorithms are 401', async () => {
    const good = await sign(claims());
    const [header, , signature] = good.split('.');
    const tokens = [
      await sign(claims(), {pair: second}),
      `${header}.${base64(claims({sub: 'someone-else'}))}.${signature}`,
      `${header}.${base64(claims())}.`,
      unsigned(claims()),
      await sign(claims(), {header: {alg: 'none', kid: 'first'}}),
      await sign(claims(), {header: {alg: 'HS256', kid: 'first'}}),
      await sign(claims(), {header: {alg: 'RS256'}}),
      await sign(claims(), {header: {alg: 'RS256', kid: 'unknown'}}),
      await sign(claims(), {header: {alg: 'RS256', kid: 'first', crit: ['x']}}),
      'not-a-token', 'a.b.c', `${base64('null')}.${base64('null')}.`, `${good}${'x'.repeat(8192)}`, undefined,
    ];
    for (const token of tokens) {
      const {worker, calls} = network();
      expect((await worker.fetch(request(token), production)).status).toBe(401);
      expect(calls.gemini).toHaveLength(0);
    }
  });
});

describe('unsigned emulator tokens', () => {
  const emulatorToken = () => unsigned(claims({}, 'demo-jiran'));
  const loopback = 'http://127.0.0.1:8787/search-request';

  test('work on this computer in local mode, and the UM rule still applies', async () => {
    const {worker, calls} = network();
    expect((await worker.fetch(request(emulatorToken(), {url: loopback}), local)).status).toBe(200);
    const other = unsigned(claims({email: 'a@example.com'}, 'demo-jiran'));
    expect((await worker.fetch(request(other, {url: loopback}), local)).status).toBe(403);
    expect(calls.keys).toBe(0);
  });

  test.each([
    ['production mode', 'https://worker.example/search-request', production, 401],
    ['production mode on loopback', loopback, production, 401],
    ['local mode on a public address', 'https://worker.example/search-request', local, 503],
    ['local mode with the live project', loopback, {...local, FIREBASE_PROJECT_ID: 'jiran-mad'}, 503],
    ['no mode', loopback, {}, 503],
  ])('are refused in %s', async (_, url, env, status) => {
    const {worker, calls} = network();
    for (const project of ['demo-jiran', 'jiran-mad']) {
      expect((await worker.fetch(request(unsigned(claims({}, project)), {url}), env)).status).toBe(status);
    }
    expect(calls.gemini).toHaveLength(0);
  });

  test('a token for the live project is refused in local mode', async () => {
    const {worker} = network();
    expect((await worker.fetch(request(unsigned(claims()), {url: loopback}), local)).status).toBe(401);
  });
});

describe('Google signing keys', () => {
  const verifyWith = (net, now) => createTokenVerifier({fetchImpl: net.fetchImpl, now});

  test('are reused until max-age passes', async () => {
    let clock = NOW * 1000;
    const net = network({cacheControl: 'public, max-age=60'});
    const verifier = verifyWith(net, () => clock);
    const header = `Bearer ${await sign(claims())}`;
    await verifier.verify(header, 'jiran-mad');
    clock += 59000;
    await verifier.verify(header, 'jiran-mad');
    expect(net.calls.keys).toBe(1);
    clock += 2000;
    await verifier.verify(header, 'jiran-mad');
    expect(net.calls.keys).toBe(2);
  });

  test('a rotated key is loaded, but unknown names cannot trigger a request each time', async () => {
    let clock = NOW * 1000;
    let pairs = [await publicKey(first, 'first')];
    const net = network({keys: async () => pairs});
    const verifier = verifyWith(net, () => clock);
    await verifier.verify(`Bearer ${await sign(claims())}`, 'jiran-mad');
    pairs = [await publicKey(second, 'second')];
    const rotated = `Bearer ${await sign(claims(), {header: {alg: 'RS256', kid: 'second'}, pair: second})}`;
    await expect(verifier.verify(rotated, 'jiran-mad')).rejects.toMatchObject({status: 401});
    expect(net.calls.keys).toBe(1);
    clock += 30000;
    await expect(verifier.verify(rotated, 'jiran-mad')).resolves.toEqual({uid: 'fictional-uid'});
    expect(net.calls.keys).toBe(2);
  });

  test.each([['an error', {keyStatus: 500}], ['a redirect', {keyStatus: 302}], ['no keys', {keys: async () => []}]])(
    'with %s nobody is let in: 503', async (_, options) => {
      const {worker, calls} = network(options);
      const response = await worker.fetch(request(await sign(claims())), production);
      expect(response.status).toBe(503);
      expect(await response.json()).toEqual({error: 'authentication-unavailable'});
      expect(calls.gemini).toHaveLength(0);
    });
});

describe('request limits', () => {
  test.each([
    ['not JSON', '{', 400], ['null', 'null', 400], ['empty text', {text: '  ', language: 'en'}, 400],
    ['301 characters', {text: 'a'.repeat(301), language: 'en'}, 400], ['text as number', {text: 5, language: 'en'}, 400],
    ['another language', {text: 'room', language: 'fr'}, 400], ['no language', {text: 'room'}, 400],
    ['an extra field', {text: 'room', language: 'en', uid: 'x'}, 400], ['too many bytes', 'x'.repeat(2049), 413],
  ])('%s', async (_, body, status) => {
    const {worker, calls} = network();
    const response = await worker.fetch(request(await sign(claims()), {body}), production);
    expect(response.status).toBe(status);
    expect(calls.gemini).toHaveLength(0);
  });

  test('300 escaped characters still fit', async () => {
    const {worker} = network();
    const body = `{"text":"${'\\u00e9'.repeat(300)}","language":"ms"}`;
    expect((await worker.fetch(request(await sign(claims()), {body}), production)).status).toBe(200);
  });

  test('other paths, methods, query strings and content types', async () => {
    const {worker} = network();
    const token = await sign(claims());
    const status = async options => (await worker.fetch(request(token, options), production)).status;
    expect(await status({url: 'https://worker.example/other'})).toBe(404);
    expect(await status({url: 'https://worker.example/search-request?text=room'})).toBe(404);
    expect(await status({method: 'GET'})).toBe(405);
    expect(await status({type: 'text/plain'})).toBe(415);
  });
});

describe('when the AI fails', () => {
  test.each([
    ['quota used up', () => Response.json({error: 'private provider text'}, {status: 429}), 'quota'],
    ['bad key', () => Response.json({error: 'private provider text'}, {status: 403}), 'not-configured'],
    ['not JSON', () => new Response('private provider text'), 'bad-output'],
    ['no connection', () => { throw new Error('private provider text'); }, 'provider-error'],
  ])('%s: 503 with a fixed reason and nothing from the provider', async (_, gemini, reason) => {
    const {worker} = network({gemini});
    const response = await worker.fetch(request(await sign(claims())), production);
    expect(response.status).toBe(503);
    const text = await response.text();
    expect(JSON.parse(text)).toEqual({ok: false, reason, aiGenerated: false});
    expect(text).not.toMatch(/private|test-key/);
  });

  test('no key set yet: 503 and nothing is sent', async () => {
    const {worker, calls} = network();
    const response = await worker.fetch(request(await sign(claims())), {...production, GEMINI_API_KEY: undefined});
    expect(response.status).toBe(503);
    expect(await response.json()).toEqual({ok: false, reason: 'not-configured', aiGenerated: false});
    expect(calls.gemini).toHaveLength(0);
  });
});

test('nothing is logged', async () => {
  const logs = ['log', 'info', 'warn', 'error', 'debug'].map(name => jest.spyOn(console, name).mockImplementation(() => {}));
  const {worker} = network({gemini: () => new Response('', {status: 500})});
  await worker.fetch(request(await sign(claims())), production);
  await worker.fetch(request('bad'), production);
  for (const log of logs) expect(log).not.toHaveBeenCalled();
});
