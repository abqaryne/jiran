'use strict';
// E6.3: tests use a fake fetch, so they need no key and send nothing to Google.
// The matches come from the real rankMatches() on the fictional fixture profiles.
const {rankMatches} = require('../src/match');
const fixture = require('../fixtures/match-scenarios.json');
const {explainMatch, safeBreakdown, ruleReasons, checkAiReasons, buildPrompt, buildSystemText,
  matchReasonFields, REASONS_TIMEOUT_MS} = require('../src/match-reasons');

function ranked(name) {
  return rankMatches({subject: fixture.subject, candidates: fixture.scenarios[name],
    config: fixture.config}).matches;
}
// sample-b: different answers on cleanliness and smoking, close on noise and budget.
const mixed = () => ranked('ranked').find(match => match.candidateId === 'sample-b');
const alike = () => ranked('ranked').find(match => match.candidateId === 'sample-a');
const incomplete = () => ranked('missing-answers')[0];

const reply = data => new Response(JSON.stringify({
  candidates: [{content: {parts: [{text: JSON.stringify(data)}]}}]}), {status: 200});
const settings = {apiKey: 'test-key-not-real', model: 'gemini-test-model'};
async function explain(match, language, fetchReply) {
  const fetchImpl = jest.fn(fetchReply);
  const result = await explainMatch({match, language, ...settings, fetchImpl});
  return {result, fetchImpl};
}
const goodEnglish = {reasons: [
  'You both keep similar hours and cook about the same amount.',
  'Smoking, cleanliness and noise are differences to talk about before you move in.']};

test('the fixture gives the mixed breakdown these tests expect', () => {
  expect(safeBreakdown(mixed())).toEqual([
    {factor: 'sleep', code: 'similar'}, {factor: 'cleanliness', code: 'different'},
    {factor: 'noise', code: 'partial_overlap'}, {factor: 'cooking', code: 'similar'},
    {factor: 'smoking', code: 'different'}, {factor: 'pets', code: 'similar'},
    {factor: 'budget', code: 'partial_overlap'}]);
});

test('safe breakdown keeps only known factor/code pairs and drops every other field', () => {
  const match = {...alike(), name: 'Private Person', phone: '0123456789',
    reasons: [{factor: 'sleep', code: 'similar', note: 'secret'}, {factor: 'classDays', code: 'similar'},
      {factor: 'noise', code: 'great'}, {factor: 'sleep', code: 'different'}, null]};
  expect(safeBreakdown(match)).toEqual([{factor: 'sleep', code: 'similar'}]);
});

test('a match without a score has no breakdown', () => {
  expect(incomplete().status).toBe('insufficient_data');
  expect(safeBreakdown(incomplete())).toBeNull();
  expect(safeBreakdown(null)).toBeNull();
  expect(safeBreakdown({status: 'scored', reasons: []})).toBeNull();
});

test('the prompt holds only the language and factor codes: no score, ids, answers or class days', () => {
  const match = {...mixed(), name: 'Private Person', email: 'private@example.com'};
  const prompt = buildPrompt(safeBreakdown(match), 'en');
  expect(prompt).toBe([
    'Language: en', 'Factors:', '- sleep time: similar', '- cleanliness: different',
    '- noise: partial_overlap', '- cooking: similar', '- smoking: different', '- pets: similar',
    '- budget: partial_overlap'].join('\n'));
  expect(prompt).not.toMatch(/\d|sample-|Private|example\.com|score|class/i);
});

test('sends the breakdown prompt to Gemini with the schema and a 6 s limit', async () => {
  const {result, fetchImpl} = await explain(mixed(), 'en', () => reply(goodEnglish));
  expect(result).toEqual({reasons: goodEnglish.reasons, aiGenerated: true, fallbackUsed: false});
  const [, init] = fetchImpl.mock.calls[0];
  const body = JSON.parse(init.body);
  expect(body.contents[0].parts[0].text).toBe(buildPrompt(safeBreakdown(mixed()), 'en'));
  expect(body.systemInstruction.parts[0].text).toBe(buildSystemText());
  expect(body.generationConfig.responseJsonSchema.properties.reasons.maxItems).toBe(3);
  expect(REASONS_TIMEOUT_MS).toBe(6000);
  expect(init.body).not.toMatch(/sample-|scoreBasisPoints|"score"|classDays|overlappingClassDays/);
});

test('rule reasons state a different factor plainly, in English and Malay', () => {
  const breakdown = safeBreakdown(mixed());
  expect(ruleReasons(breakdown, 'en')).toEqual([
    'You are alike on sleep time, cooking and pets.',
    'You are close on noise and budget.',
    'You differ on cleanliness and smoking, so talk about it before you move in.']);
  expect(ruleReasons(breakdown, 'ms')).toEqual([
    'Anda serupa dari segi waktu tidur, memasak dan haiwan peliharaan.',
    'Anda hampir sama dari segi bunyi dan bajet.',
    'Anda berbeza dari segi kebersihan dan merokok, jadi bincangkan sebelum berpindah masuk.']);
});

test('rule reasons for identical answers have one sentence and no invented difference', () => {
  expect(ruleReasons(safeBreakdown(alike()), 'en')).toEqual([
    'You are alike on sleep time, cleanliness, noise, cooking, smoking, pets and budget.']);
});

test.each([
  ['quota', () => new Response('{}', {status: 429})],
  ['not-configured', () => new Response('{}', {status: 403})],
  ['provider-error', () => new Response('{}', {status: 500})],
  ['provider-error', () => Promise.reject(new TypeError('network down'))],
  ['timeout', () => Promise.reject(Object.assign(new Error('slow'), {name: 'TimeoutError'}))],
  ['bad-output', () => new Response(JSON.stringify({candidates: [{content: {parts: [{text: 'not json'}]}}]}))],
  ['blocked', () => new Response(JSON.stringify({promptFeedback: {blockReason: 'SAFETY'}}))],
])('an AI failure (%s) gives rule reasons, labelled not AI-generated', async (reason, fetchReply) => {
  const {result} = await explain(mixed(), 'en', fetchReply);
  expect(result).toEqual({reasons: ruleReasons(safeBreakdown(mixed()), 'en'), aiGenerated: false,
    fallbackUsed: true, reason});
});

test('with the AI disabled (no key) every scored match still gets rule reasons', async () => {
  const fetchImpl = jest.fn();
  for (const match of [mixed(), alike()]) {
    const result = await explainMatch({match, language: 'ms', apiKey: '', model: 'gemini-test-model',
      fetchImpl});
    expect(result).toMatchObject({aiGenerated: false, fallbackUsed: true, reason: 'not-configured'});
    expect(result.reasons.length).toBeGreaterThan(0);
  }
  expect(fetchImpl).not.toHaveBeenCalled();
});

test.each([
  ['one sentence only', {reasons: ['Smoking, cleanliness and noise differ.']}],
  ['four sentences', {reasons: ['a smoking', 'b noise', 'c clean', 'd']}],
  ['a number or score', {reasons: ['You match 85% overall.', 'Smoking, noise and cleanliness differ.']}],
  ['a different factor left out', {reasons: ['You keep similar hours.', 'You both cook and dislike noise.']}],
  ['an empty sentence', {reasons: ['  ', 'Smoking, noise and cleanliness differ.']}],
  ['a sentence too long', {reasons: ['x'.repeat(161), 'Smoking, noise and cleanliness differ.']}],
  ['no reasons field', {text: 'You are a good fit.'}],
])('AI text with %s is not shown; rule reasons are', async (label, data) => {
  const {result} = await explain(mixed(), 'en', () => reply(data));
  expect(result).toMatchObject({aiGenerated: false, fallbackUsed: true, reason: 'unchecked-output'});
  expect(result.reasons).toEqual(ruleReasons(safeBreakdown(mixed()), 'en'));
});

test('Malay AI text is accepted when it names each different factor', () => {
  const breakdown = safeBreakdown(mixed());
  const data = {reasons: ['Waktu tidur dan cara memasak anda serupa.',
    'Bincangkan soal merokok, kebersihan dan bunyi sebelum tinggal bersama.']};
  expect(checkAiReasons(data, breakdown, 'ms')).toEqual(data.reasons);
});

test('AI reasons are trimmed before they are stored', () => {
  const data = {reasons: ['  You both keep similar hours. ', ' Smoking, cleanliness and noise differ. ']};
  expect(checkAiReasons(data, safeBreakdown(mixed()), 'en')).toEqual([
    'You both keep similar hours.', 'Smoking, cleanliness and noise differ.']);
});

test.each([
  ['a match without a score', () => ({match: incomplete(), language: 'en'})],
  ['an unknown language', () => ({match: mixed(), language: 'fr'})],
  ['no match', () => ({match: undefined, language: 'en'})],
])('%s gives no reasons and no Gemini call', async (label, input) => {
  const fetchImpl = jest.fn();
  const result = await explainMatch({...input(), ...settings, fetchImpl});
  expect(result).toEqual({reasons: [], aiGenerated: false, fallbackUsed: false, reason: 'invalid-input'});
  expect(fetchImpl).not.toHaveBeenCalled();
});

test('the AI never changes the score: the match object is left as it was', async () => {
  const match = mixed();
  const before = JSON.stringify(match);
  await explain(match, 'en', () => reply({...goodEnglish, score: 99, scoreBasisPoints: 9900}));
  expect(JSON.stringify(match)).toBe(before);
});

test('matchReasonFields maps a result to the matches document fields', () => {
  expect(matchReasonFields({reasons: ['a', 'b'], aiGenerated: true, fallbackUsed: false, reason: 'x'}))
    .toEqual({aiReasons: ['a', 'b'], aiGenerated: true, fallbackUsed: false});
});
