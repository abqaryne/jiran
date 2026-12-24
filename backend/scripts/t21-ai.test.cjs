'use strict';
// Run from a checkout containing E3.5, E6.3 and E8.2. No real provider or student data.
const assert = require('node:assert/strict');
const {test} = require('node:test');
const {randomUUID} = require('node:crypto');
const {readFileSync} = require('node:fs');
const {join} = require('node:path');
const {parseSearchRequest} = require('../functions/src/search-request');
const {rankMatches} = require('../functions/src/match');
const {explainMatch, matchReasonFields} = require('../functions/src/match-reasons');
const {checkContract, splitClauses, contractCheckFields} = require('../functions/src/contract-check');
const profiles = require('../functions/fixtures/match-scenarios.json');
const {createAuthUser, makeClient, encodeFields} = require('./product-rules-smoke.cjs');

const project = 'demo-jiran';
const base = 'http://127.0.0.1:8080/v1/projects/' + project + '/databases/(default)/documents';
const authBase = 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1';
const student = () => createAuthUser(authBase, randomUUID() + '@siswa.um.edu.my', 'fake-test-password');

const settings = {model: 'gemini-test-model', apiKey: 'fictional-test-only'};
const reply = data => Response.json({candidates: [{content: {parts: [{text: JSON.stringify(data)}]}}]});
const quota = async () => new Response(null, {status: 429});

test('A01: English and Malay requests keep their language and require confirmation', async () => {
  for (const [language, text] of [['en', 'Room under RM500'], ['ms', 'Bilik bawah RM500']]) {
    let prompt;
    const result = await parseSearchRequest({...settings, language, text, fetchImpl: async (_, init) => {
      prompt = JSON.parse(init.body).contents[0].parts[0].text;
      return reply({maxBudgetRm: 500});
    }});
    assert.equal(prompt, 'Language: ' + language + '\nRequest: ' + text);
    assert.equal(result.ok, true);
    assert.equal(result.filters.maxBudgetSen, 50000);
    assert.equal(result.requiresConfirmation, true);
    assert.equal(result.aiGenerated, true);
  }
});

test('A01: quota failure returns no suggested filters', async () => {
  const result = await parseSearchRequest({...settings, language: 'ms', text: 'Bilik bawah RM500', fetchImpl: quota});
  assert.equal(result.ok, false);
  assert.equal(result.reason, 'quota');
  assert.equal(result.aiGenerated, false);
  assert.equal(result.filters, undefined);
});

test('A03: ranker to explanation preserves score and distinguishes AI from fallback', async () => {
  const {subject, scenarios, config} = profiles;
  const match = rankMatches({subject, candidates: scenarios.ranked, config}).matches
    .find(item => item.candidateId === 'sample-b');
  const score = match.scoreBasisPoints;
  const reasons = ['You both keep similar hours and cook about the same amount.',
    'Smoking, cleanliness and noise are differences to talk about before you move in.'];
  const input = {...settings, match, language: 'en'};
  const generated = await explainMatch({...input, fetchImpl: async () => reply({reasons})});
  assert.deepEqual(matchReasonFields(generated), {aiReasons: reasons, aiGenerated: true, fallbackUsed: false});
  const fallback = matchReasonFields(await explainMatch({...input, fetchImpl: quota}));
  assert.equal(fallback.aiGenerated, false);
  assert.equal(fallback.fallbackUsed, true);
  assert.ok(fallback.aiReasons.length > 0);
  assert.equal(match.scoreBasisPoints, score);
});

const folder = join(__dirname, '../functions/fixtures/contracts');
const text = readFileSync(join(folder, 'agreement-01.txt'), 'utf8');
const sampleTexts = [text];

test('A02: unapproved text stays local and incomplete responses produce no summary', async () => {
  let calls = 0;
  const fetchImpl = async () => {
    calls++;
    return reply({summary: 'Incomplete', flags: []});
  };
  const request = {...settings, sampleTexts, fetchImpl};
  const rejected = await checkContract({...request, text: 'Unlisted fictional agreement'});
  assert.equal(rejected.reason, 'not-a-sample');
  assert.equal(calls, 0);
  const invalid = await checkContract({...request, text});
  assert.equal(calls, 1);
  assert.equal(invalid.reason, 'unchecked-output');
  assert.equal(invalid.summary, undefined);
  assert.equal(invalid.notLegalAdvice, true);
});

test('A02/A03: fictional result keeps its labels and only the uploader can read and delete it', async () => {
  const levels = new Map([[4, 'red_flag'], [6, 'check'], [7, 'red_flag']]);
  const flags = splitClauses(text).map(({number}) => ({
    clause: number, level: levels.get(number) || 'ok', text: 'Fictional clause explanation.',
  }));
  const result = await checkContract({...settings, text, sampleTexts,
    fetchImpl: async () => reply({summary: 'Fictional sample summary.', flags})});
  assert.equal(result.ok, true);
  assert.equal(result.notLegalAdvice, true);
  assert.equal(result.aiGenerated, true);
  assert.deepEqual(result.flags.map(f => f.level), flags.map(f => f.level));

  const owner = await student();
  const a = makeClient(base, owner.token, project);
  const b = makeClient(base, (await student()).token, project);
  const checkId = randomUUID();
  const path = 'contractChecks/' + checkId;
  const record = {...contractCheckFields(result), checkId, uid: owner.uid, createdAt: new Date(),
    deleteAfter: new Date(Date.now() + 30 * 86400000)};
  // Clients cannot create their own analysis. Seed the server result only on demo-jiran.
  assert.equal((await a.set(path, record)).status, 403);
  assert.equal((await makeClient(base, 'owner', project).set(path, record)).status, 200);
  assert.equal((await b.get(path)).status, 403);
  assert.equal((await b.delete(path)).status, 403);
  assert.equal((await a.set(path, {summary: 'Changed'}, ['summary'])).status, 403);
  const stored = await a.get(path);
  assert.equal(stored.status, 200);
  assert.deepEqual((await stored.json()).fields, encodeFields(record));
  assert.equal((await a.delete(path)).status, 200);
});

test('A03: a verified student can submit but cannot read or rewrite AI feedback', async () => {
  const reporter = makeClient(base, (await student()).token, project);
  const path = 'aiReports/' + randomUUID().replaceAll('-', '').slice(0, 20);
  const submit = () => reporter.commit([{
    update: {name: 'projects/' + project + '/databases/(default)/documents/' + path,
      fields: encodeFields({feature: 'contract_check', reason: 'Incorrect label'})},
    updateTransforms: [{fieldPath: 'createdAt', setToServerValue: 'REQUEST_TIME'}],
  }]);
  assert.equal((await submit()).status, 200);
  assert.equal((await reporter.get(path)).status, 403);
  assert.equal((await submit()).status, 403);
});
