'use strict';
// E8.1: tests use a fake fetch, so they need no key and send nothing to Google.
const {generateJson, buildBody} = require('../src/gemini-client');

const reply = (text, extra = {}) => new Response(JSON.stringify({
  candidates: [{content: {parts: [{text}]}}], ...extra}), {status: 200});
const base = {apiKey: 'test-key-not-real', model: 'gemini-test-model',
  system: 'Turn the request into filters.', prompt: 'room near FSKTM under RM500'};
function call(fetchReply, options = {}) {
  const fetchImpl = jest.fn(fetchReply);
  return {fetchImpl, result: generateJson({...base, fetchImpl, ...options})};
}

test('returns parsed JSON labelled aiGenerated on success', async () => {
  const {result} = call(() => reply('{"maxRoomPriceSen":50000}'));
  expect(await result).toEqual({ok: true, data: {maxRoomPriceSen: 50000}, aiGenerated: true});
});

test('sends the key in a header, never in the URL, and asks for JSON', async () => {
  const {fetchImpl, result} = call(() => reply('{}'));
  await result;
  const [url, init] = fetchImpl.mock.calls[0];
  expect(url).toBe('https://generativelanguage.googleapis.com/v1beta/models/gemini-test-model:generateContent');
  expect(url).not.toContain('test-key-not-real');
  expect(init.headers['x-goog-api-key']).toBe('test-key-not-real');
  expect(init.method).toBe('POST');
  expect(init.signal).toBeInstanceOf(AbortSignal);
  const body = JSON.parse(init.body);
  expect(body.generationConfig.responseMimeType).toBe('application/json');
  expect(body.systemInstruction.parts[0].text).toBe(base.system);
  expect(body.contents[0].parts[0].text).toBe(base.prompt);
});

test('adds a response schema only when one is given', () => {
  expect(buildBody(base).generationConfig).not.toHaveProperty('responseJsonSchema');
  const schema = {type: 'object', properties: {areaId: {type: 'string'}}};
  expect(buildBody({...base, schema}).generationConfig.responseJsonSchema).toEqual(schema);
});

test.each([
  ['missing key', {apiKey: ''}],
  ['missing model', {model: undefined}],
  ['model that could change the URL path', {model: '../files'}],
])('%s is not-configured and makes no request', async (_name, options) => {
  const {fetchImpl, result} = call(() => reply('{}'), options);
  expect(await result).toEqual({ok: false, reason: 'not-configured'});
  expect(fetchImpl).not.toHaveBeenCalled();
});

test('empty prompt is invalid-input and makes no request', async () => {
  const {fetchImpl, result} = call(() => reply('{}'), {prompt: ''});
  expect(await result).toEqual({ok: false, reason: 'invalid-input'});
  expect(fetchImpl).not.toHaveBeenCalled();
});

test.each([
  [429, 'quota'],
  [403, 'not-configured'],
  [500, 'provider-error'],
  [503, 'provider-error'],
])('HTTP %i becomes %s and keeps the status', async (status, reason) => {
  const {result} = call(() => new Response('{}', {status}));
  expect(await result).toEqual({ok: false, reason, status});
});

test('no retry unless asked: one 503 is one request', async () => {
  const {fetchImpl, result} = call(() => new Response('{}', {status: 503}));
  await result;
  expect(fetchImpl).toHaveBeenCalledTimes(1);
});

test('with retries: 1, a 503 then a good reply succeeds after two requests', async () => {
  const replies = [new Response('{}', {status: 503}), reply('{"ok":1}')];
  const {fetchImpl, result} = call(() => replies.shift(), {retries: 1});
  expect(await result).toEqual({ok: true, data: {ok: 1}, aiGenerated: true});
  expect(fetchImpl).toHaveBeenCalledTimes(2);
});

test('with retries: 1, two 503s stop after two requests and report the status', async () => {
  const {fetchImpl, result} = call(() => new Response('{}', {status: 503}), {retries: 1});
  expect(await result).toEqual({ok: false, reason: 'provider-error', status: 503});
  expect(fetchImpl).toHaveBeenCalledTimes(2);
});

test.each([
  ['429 (quota is used up)', () => new Response('{}', {status: 429})],
  ['500', () => new Response('{}', {status: 500})],
  ['a timeout', () => Promise.reject(Object.assign(new Error('t'), {name: 'TimeoutError'}))],
])('%s is never retried', async (_name, fetchReply) => {
  const {fetchImpl, result} = call(fetchReply, {retries: 1});
  await result;
  expect(fetchImpl).toHaveBeenCalledTimes(1);
});

test('retries above one are capped at one', async () => {
  const {fetchImpl, result} = call(() => new Response('{}', {status: 503}), {retries: 5});
  await result;
  expect(fetchImpl).toHaveBeenCalledTimes(2);
});

test('network failure becomes provider-error, timeout becomes timeout', async () => {
  expect(await call(() => Promise.reject(new TypeError('fetch failed'))).result)
    .toEqual({ok: false, reason: 'provider-error'});
  const timeout = Object.assign(new Error('timed out'), {name: 'TimeoutError'});
  expect(await call(() => Promise.reject(timeout)).result).toEqual({ok: false, reason: 'timeout'});
});

test.each([
  ['text that is not JSON', () => reply('Sure! Here are your filters')],
  ['a JSON array instead of an object', () => reply('[1,2]')],
  ['no candidates', () => new Response('{"candidates":[]}', {status: 200})],
  ['a body that is not JSON', () => new Response('<html>', {status: 200})],
])('%s becomes bad-output', async (_name, fetchReply) => {
  expect(await call(fetchReply).result).toEqual({ok: false, reason: 'bad-output'});
});

test('a blocked prompt becomes blocked', async () => {
  const {result} = call(() => new Response(JSON.stringify({promptFeedback: {blockReason: 'SAFETY'}}),
    {status: 200}));
  expect(await result).toEqual({ok: false, reason: 'blocked'});
});

test('uses redirect "manual", the only safe value Cloudflare accepts, and treats a redirect as a failure', async () => {
  const {fetchImpl, result} = call(() => new Response(null, {status: 302, headers: {location: 'https://example.com'}}));
  expect(await result).toEqual({ok: false, reason: 'provider-error', status: 302});
  expect(fetchImpl.mock.calls[0][1].redirect).toBe('manual');
  expect(fetchImpl).toHaveBeenCalledTimes(1);
});
