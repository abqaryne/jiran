'use strict';
// E3.5: tests use a fake fetch, so they need no key and send nothing to Google.
// Requests are fictional and hold no personal data.
const {parseSearchRequest, normalizeFilters, emptyFilters, buildResponseSchema,
  DEFAULT_VOCABULARY, MAX_TEXT_LENGTH, SEARCH_TIMEOUT_MS} = require('../src/search-request');

const aiReply = data => () => new Response(JSON.stringify({
  candidates: [{content: {parts: [{text: JSON.stringify(data)}]}}]}), {status: 200});
const base = {apiKey: 'test-key-not-real', model: 'gemini-test-model'};

function run(text, language, fetchReply) {
  const fetchImpl = jest.fn(fetchReply);
  return {fetchImpl, result: parseSearchRequest({...base, text, language, fetchImpl})};
}

test('English request becomes filters in sen and minutes, labelled and needing confirmation', async () => {
  const {result} = run('master room in Kerinchi under RM550 with wifi, 20 min to faculty', 'en',
    aiReply({maxBudgetRm: 550, roomTypes: ['master'], areaIds: ['kerinchi'], amenities: ['wifi'],
      maxTravelMinutes: 20, unmatched: []}));
  expect(await result).toEqual({ok: true, requiresConfirmation: true, aiGenerated: true,
    unmatched: [], filters: {...emptyFilters(), maxBudgetSen: 55000, roomTypes: ['master'],
      areaIds: ['kerinchi'], amenities: ['wifi'], maxTravelMinutes: 20}});
});

test('Malay request is sent as typed with its language, and the schema limits the values', async () => {
  const {fetchImpl, result} = run('bilik sederhana untuk perempuan bawah RM450', 'ms',
    aiReply({maxBudgetRm: 450, roomTypes: ['medium'], genderFilter: 'female'}));
  const answer = await result;
  expect(answer.filters).toMatchObject({maxBudgetSen: 45000, roomTypes: ['medium'], genderFilter: 'female'});
  const body = JSON.parse(fetchImpl.mock.calls[0][1].body);
  expect(body.contents[0].parts[0].text)
    .toBe('Language: ms\nRequest: bilik sederhana untuk perempuan bawah RM450');
  const schema = body.generationConfig.responseJsonSchema;
  expect(schema.properties.areaIds.items.enum).toEqual(DEFAULT_VOCABULARY.areas.map(a => a.areaId));
  expect(schema.properties.roomTypes.items.enum).toEqual(['master', 'medium', 'small']);
});

test.each([
  [5, ['cheap', 'quiet', 'near UM']],
  [15, ['murah', 'tenang', 'dekat UM']],
])('provider sample %i keeps unsupported phrases separate from empty filters', async (id, words) => {
  const {requests} = require('../fixtures/search-sample-requests.json');
  const {text, language, expected} = requests.find(item => item.id === id);
  expect(expected).toEqual({});
  const {fetchImpl, result} = run(text, language, aiReply({unmatched: words}));
  expect(await result).toMatchObject({filters: emptyFilters(), unmatched: words, requiresConfirmation: true});
  const body = JSON.parse(fetchImpl.mock.calls[0][1].body);
  expect(body.systemInstruction.parts[0].text).toContain('Do not infer rent or travel time');
});

test('words that fit no filter come back as unmatched instead of a guessed value', async () => {
  const {result} = run('quiet room near UM', 'en', aiReply({unmatched: ['quiet', 'near UM']}));
  expect(await result).toMatchObject({ok: true, filters: emptyFilters(),
    unmatched: ['quiet', 'near UM']});
});

describe('normalizeFilters drops what it cannot trust', () => {
  test('unknown areas, amenities and room types are dropped; duplicates kept once', () => {
    const {filters} = normalizeFilters({areaIds: ['kerinchi', 'atlantis', 'kerinchi'],
      amenities: ['wifi', 'pool', 7], roomTypes: ['studio', 'small']});
    expect(filters).toMatchObject({areaIds: ['kerinchi'], amenities: ['wifi'], roomTypes: ['small']});
  });

  test.each([
    ['negative', -500], ['zero', 0], ['decimal', 499.5], ['text', '500'], ['huge', 2 ** 60],
  ])('%s rent is dropped', (_name, value) => {
    expect(normalizeFilters({maxBudgetRm: value}).filters.maxBudgetSen).toBeNull();
  });

  test('minimum above maximum drops both instead of guessing', () => {
    expect(normalizeFilters({minBudgetRm: 700, maxBudgetRm: 500}).filters)
      .toMatchObject({minBudgetSen: null, maxBudgetSen: null});
    expect(normalizeFilters({minBudgetRm: 300, maxBudgetRm: 500}).filters)
      .toMatchObject({minBudgetSen: 30000, maxBudgetSen: 50000});
  });

  test('unknown gender value stays any; bad travel time is dropped', () => {
    expect(normalizeFilters({genderFilter: 'male_only', maxTravelMinutes: -5}).filters)
      .toMatchObject({genderFilter: 'any', maxTravelMinutes: null});
  });

  test('unmatched keeps only short trimmed strings, at most ten', () => {
    const many = Array.from({length: 12}, (_v, i) => `word${i}`);
    expect(normalizeFilters({unmatched: ['  quiet ', '', 3, ...many]}).unmatched)
      .toEqual(['quiet', ...many.slice(0, 9)]);
    expect(normalizeFilters({unmatched: ['x'.repeat(200)]}).unmatched[0]).toHaveLength(80);
  });

  test.each([[null], [[]], ['text'], [undefined]])('non-object answer %p gives empty filters', data => {
    expect(normalizeFilters(data)).toEqual({filters: emptyFilters(), unmatched: []});
  });
});

test('a caller-given vocabulary replaces the mock lists', () => {
  const vocabulary = {areas: [{areaId: 'seksyen_16', name: 'Seksyen 16'}], amenities: ['gym']};
  expect(normalizeFilters({areaIds: ['seksyen_16', 'kerinchi'], amenities: ['gym', 'wifi']},
    vocabulary).filters).toMatchObject({areaIds: ['seksyen_16'], amenities: ['gym']});
  expect(buildResponseSchema(vocabulary).properties.amenities.items.enum).toEqual(['gym']);
});

test.each([
  ['empty text', '   ', 'en'],
  ['text over the limit', 'a'.repeat(MAX_TEXT_LENGTH + 1), 'en'],
  ['unknown language', 'room in Kerinchi', 'fr'],
  ['missing text', undefined, 'en'],
])('%s is invalid-input and makes no request', async (_name, text, language) => {
  const {fetchImpl, result} = run(text, language, aiReply({}));
  expect(await result).toEqual({ok: false, reason: 'invalid-input', aiGenerated: false});
  expect(fetchImpl).not.toHaveBeenCalled();
});

test('AI failure (HTTP 429) returns quota and its status so the app shows manual filters', async () => {
  const {fetchImpl, result} = run('room in Kerinchi', 'en', () => new Response('{}', {status: 429}));
  expect(await result).toEqual({ok: false, reason: 'quota', status: 429, aiGenerated: false});
  expect(fetchImpl).toHaveBeenCalledTimes(1);
});

test('a 503 is tried once more; two 503s fall back with the status', async () => {
  const {fetchImpl, result} = run('room in Kerinchi', 'en', () => new Response('{}', {status: 503}));
  expect(await result).toEqual({ok: false, reason: 'provider-error', status: 503, aiGenerated: false});
  expect(fetchImpl).toHaveBeenCalledTimes(2);
});

test('each try has a timeout shorter than the 15 s client default', async () => {
  expect(SEARCH_TIMEOUT_MS).toBeLessThan(15000);
  const timeout = jest.spyOn(AbortSignal, 'timeout');
  await run('room in Kerinchi', 'en', aiReply({})).result;
  expect(timeout).toHaveBeenCalledWith(SEARCH_TIMEOUT_MS);
  timeout.mockRestore();
});

test('a timeout falls back without a retry', async () => {
  const {fetchImpl, result} = run('room in Kerinchi', 'en',
    () => Promise.reject(Object.assign(new Error('t'), {name: 'TimeoutError'})));
  expect(await result).toEqual({ok: false, reason: 'timeout', aiGenerated: false});
  expect(fetchImpl).toHaveBeenCalledTimes(1);
});

test('missing key is not-configured and makes no request', async () => {
  const fetchImpl = jest.fn();
  expect(await parseSearchRequest({text: 'room', language: 'en', apiKey: '', model: 'm', fetchImpl}))
    .toEqual({ok: false, reason: 'not-configured', aiGenerated: false});
  expect(fetchImpl).not.toHaveBeenCalled();
});

test.each([
  ['en', 'budget RM520 with parking', {maxBudgetRm: 520}, null, 52000],
  ['ms', 'sekurang-kurangnya RM490', {minBudgetRm: 490}, 49000, null],
  ['ms', 'RM410 hingga RM620', {minBudgetRm: 410, maxBudgetRm: 620}, 41000, 62000],
  ['en', 'exactly RM530', {minBudgetRm: 530, maxBudgetRm: 530}, 53000, 53000],
])('search sends bound guidance separately from %s input: %s', async (language, text, answer, min, max) => {
  let sent;
  const result = await parseSearchRequest({...base, text, language, fetchImpl: (_, options) => {
    sent = JSON.parse(options.body);
    return aiReply(answer)();
  }});
  const instructions = sent.systemInstruction.parts[0].text;
  expect(instructions).toContain('bajet sets maxBudgetRm only');
  expect(instructions).toContain('"sekurang-kurangnya" set minBudgetRm');
  expect(instructions).toContain('explicitly exact rent');
  expect(instructions).not.toContain(text);
  expect(sent.contents[0].parts[0].text).toContain(text);
  expect(result.filters).toMatchObject({minBudgetSen: min, maxBudgetSen: max});
  expect(result.requiresConfirmation).toBe(true);
});
