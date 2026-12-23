'use strict';
// E8.5: the evaluation data is well formed and the scoring counts as documented.
// No live call and no key.
const {requests} = require('../fixtures/search-evaluation-requests.json');
const samples = require('../fixtures/search-sample-requests.json');
const {pairs} = require('../fixtures/match-rating-pairs.json');
const {normalizeFilters, emptyFilters, MAX_TEXT_LENGTH} = require('../src/search-request');
const {safeBreakdown} = require('../src/match-reasons');
const {scoreSearch, scoreContracts, scoreRatings} = require('../../scripts/ai-evaluation-score.cjs');
const {jobsFor, ratingMatch} = require('../../scripts/ai-evaluate.cjs');

const right = request => ({id: request.id,
  result: {ok: true, filters: {...emptyFilters(), ...request.expected}}});

test('there are 50 different requests: 20 English, 20 Malay, 10 mixed', () => {
  expect(requests.map(request => request.id)).toEqual(Array.from({length: 50}, (_, index) => index + 1));
  const count = group => requests.filter(request => request.group === group).length;
  expect([count('en'), count('ms'), count('mixed')]).toEqual([20, 20, 10]);
  const texts = [...requests, ...samples.requests].map(request => request.text.toLowerCase());
  expect(new Set(texts).size).toBe(70); // no overlap with the 20 E8.1 requests
  for (const request of requests) {
    expect(['en', 'ms']).toContain(request.language);
    expect(request.text.length).toBeLessThanOrEqual(MAX_TEXT_LENGTH);
  }
});

test.each(requests)('expected answer $id is one the search can return', ({expected}) => {
  const rm = sen => (sen === undefined ? undefined : sen / 100);
  const {filters} = normalizeFilters({...expected,
    minBudgetRm: rm(expected.minBudgetSen), maxBudgetRm: rm(expected.maxBudgetSen)});
  expect(filters).toEqual({...emptyFilters(), ...expected});
});

test('search: one wrong filter makes a request wrong; failed and unsent requests stay in the total', () => {
  const answers = requests.slice(0, 49).map(right);
  answers[0].result.filters.maxTravelMinutes = 30;
  answers[20].result = {ok: false, reason: 'timeout'};
  const {rows, totals} = scoreSearch(requests, answers);
  expect(totals.en).toEqual({requests: 20, correct: 19, wrong: 1, failed: 0, notRun: 0, percent: 95});
  expect(totals.ms).toEqual({requests: 20, correct: 19, wrong: 0, failed: 1, notRun: 0, percent: 95});
  expect(totals.mixed).toEqual({requests: 10, correct: 9, wrong: 0, failed: 0, notRun: 1, percent: 90});
  expect(totals.all).toEqual({requests: 50, correct: 47, wrong: 1, failed: 1, notRun: 1, percent: 94});
  expect(rows[0]).toMatchObject({status: 'wrong', wrong: ['maxTravelMinutes'], got: {maxTravelMinutes: 30}});
});

test('contracts: found, false alarm, level mismatch and failure are counted as documented', () => {
  const references = {a: [{clause: 1, level: 'red_flag'}, {clause: 2, level: 'check'}, {clause: 3, level: 'check'}],
    b: [{clause: 1, level: 'check'}]};
  const flag = (clause, level) => ({clause: `${clause}. Heading`, level, text: 'x'});
  const answers = [
    {id: 'a', result: {ok: true, flags: [flag(1, 'check'), flag(2, 'check'), flag(3, 'ok'), flag(4, 'red_flag'), flag(5, 'ok')]}},
    {id: 'b', result: {ok: false, reason: 'timeout'}}];
  const {rows, all, answered} = scoreContracts(references, {a: 5, b: 3}, answers);
  expect(rows[0]).toMatchObject({status: 'answered', risky: 3, found: 2, levelMismatches: 1, falseAlarms: 1});
  expect(rows[0].details).toHaveLength(3);
  expect(rows[1]).toMatchObject({status: 'failed', reason: 'timeout', found: 0, falseAlarms: 0});
  expect(all).toMatchObject({risky: 4, safe: 4, found: 2, foundPercent: 50, falseAlarms: 1, falseAlarmPercent: 25});
  expect(answered).toMatchObject({agreements: 1, risky: 3, safe: 2, foundPercent: 66.7, falseAlarmPercent: 50});
});

test('contracts: a perfect answer finds every reference clause with no false alarm', () => {
  const {agreements} = require('../fixtures/contracts/references.json');
  const answers = Object.entries(agreements).map(([id, list]) => ({id,
    result: {ok: true, flags: list.map(item => ({clause: `${item.clause}. X`, level: item.level, text: 'x'}))}}));
  const counts = Object.fromEntries(Object.keys(agreements).map(id => [id, 10]));
  expect(scoreContracts(agreements, counts, answers).all)
    .toMatchObject({foundPercent: 100, falseAlarms: 0, levelMismatches: 0});
});

const HEADER = 'rater,1,2,3,4,5,6,7,8,9,10';
test('ratings: no mean until 5 students answered everything', () => {
  expect(scoreRatings(`${HEADER}\n`, [1, 2]).mean).toBeNull();
  const row = code => `${code},5,3,1,1,1,1,1,1,1,1`;
  const four = [HEADER, row('R1'), row('R2'), row('R3'), row('R4')].join('\n');
  expect(scoreRatings(`${four}\nR5,5,,1,1,1,1,1,1,1,1`, [1, 2]))
    .toEqual({raters: 4, incompleteRows: 1, ratings: 8, mean: null});
  // Only the AI-written items (here 1 and 2) are in the mean.
  expect(scoreRatings(`${four}\n${row('R5')}`, [1, 2]))
    .toEqual({raters: 5, incompleteRows: 0, ratings: 10, mean: 4});
  expect(() => scoreRatings('name,1', [1])).toThrow('first line');
  expect(() => scoreRatings(`${four}\n${row('R4')}`, [1])).toThrow('twice');
});

test.each(['', '   '])('ratings: missing rater code %p counts as incomplete', code => {
  const row = code => `${code},5,3,1,1,1,1,1,1,1,1`;
  const csv = [HEADER, row('R1'), row('R2'), row('R3'), row('R4'), row(code)].join('\n');
  expect(scoreRatings(csv, [1, 2])).toEqual({raters: 4, incompleteRows: 1, ratings: 8, mean: null});
});

test('the 10 rating pairs are scored by match.js and cover every code', () => {
  expect(pairs.map(pair => pair.item)).toEqual([1, 2, 3, 4, 5, 6, 7, 8, 9, 10]);
  const codes = pairs.flatMap(pair => safeBreakdown(ratingMatch(pair)).map(item => item.code));
  expect(new Set(codes)).toEqual(new Set(['similar', 'partial_overlap', 'different']));
});

test('every evaluation has its jobs, and they fall back without a key', async () => {
  expect([jobsFor('search').length, jobsFor('contracts').length, jobsFor('reasons').length]).toEqual([50, 10, 10]);
  for (const name of ['search', 'contracts', 'reasons']) {
    const result = await jobsFor(name)[0].run({apiKey: '', model: 'gemini-test-model'});
    expect(result.reason).toBe('not-configured');
  }
});

test('the rating sheet shows both profiles and the reasons, marks rule-written items and asks for no name', () => {
  const {buildSheet} = require('../../scripts/rating-sheet.cjs');
  const sheet = buildSheet(pairs, new Map(pairs.map(pair => [pair.item, 
    {reasons: [`Reason for ${pair.item}.`], aiGenerated: pair.item !== 10}])));
  expect(sheet.match(/### Item /g)).toHaveLength(10);
  expect(sheet).toContain('| Usual sleep time | 23:00 | 22:30 |');
  expect(sheet).toContain('| Monthly Room budget | RM400 to RM600 | RM400 to RM600 |');
  expect(sheet).toContain('- Reason for 10.');
  expect(sheet).toContain('do not write your name');
  expect(sheet.match(/\(AI-generated\)/g)).toHaveLength(9);
  expect(sheet.match(/written by fixed rules, not AI/g)).toHaveLength(1);
});

describe('Section 5 tables from the original 22 Dec 2026 run', () => {
  const fs = require('node:fs');
  const path = require('node:path');
  const read = file => fs.readFileSync(path.join(__dirname, file), 'utf8');
  const report = read('../../../docs/team/ilham/e8.5-report.md').split(/\r?\n/);
  function saved(name, ids) {
    const lines = read(`../../../docs/research/ai-evaluation/${name}.jsonl`).trim().split(/\r?\n/);
    const answers = lines.map(line => JSON.parse(line));
    expect(answers.map(answer => answer.id).sort()).toEqual([...ids].sort());
    for (const answer of answers) {
      expect(answer.model).toBe('gemini-3.5-flash-lite');
      expect(answer.at).toMatch(/^2026-12-22T/);
    }
    return answers;
  }

  test('search includes timeouts and counts retried requests once', () => {
    const answers = saved('search', requests.map(request => request.id));
    const calls = answers.flatMap(answer => answer.calls);
    expect(calls).toHaveLength(61);
    expect(calls.filter(call => call.status === 503)).toHaveLength(11);
    const {rows, totals} = scoreSearch(requests, answers);
    expect(rows.filter(row => row.reason === 'timeout').map(row => row.id)).toEqual([35, 50]);
    const labels = {en: 'English', ms: 'Malay', mixed: 'Mixed', all: 'All'};
    for (const [group, label] of Object.entries(labels)) {
      const {requests: count, correct, percent, wrong, failed, notRun} = totals[group];
      expect(notRun).toBe(0);
      expect(report).toContain(`| ${label} | ${count} | ${correct} | ${percent}% | ${wrong} | ${failed} |`);
    }
  });

  test('each agreement and both denominators match the saved flags', () => {
    const {agreements} = require('../fixtures/contracts/references.json');
    const {splitClauses} = require('../src/contract-check');
    const ids = Object.keys(agreements);
    const answers = saved('contracts', ids);
    const counts = Object.fromEntries(ids.map(id =>
      [id, splitClauses(read(`../fixtures/contracts/${id}.txt`)).length]));
    const {rows, all, answered} = scoreContracts(agreements, counts, answers);
    for (const {id, found, risky, falseAlarms, clauses, levelMismatches, status} of rows) {
      const response = status === 'answered' ? 'Answered' : 'HTTP 503';
      if (status === 'failed') expect(answers.find(a => a.id === id).calls).toEqual([{status: 503}]);
      expect(report).toContain(`| ${id.slice(-2)} | ${found}/${risky} | ${falseAlarms}/${clauses - risky} | ${levelMismatches} | ${response} |`);
    }
    for (const [label, total] of [['All', all], ['Answered only', answered]]) {
      const found = `${total.found}/${total.risky} (${total.foundPercent}%)`;
      const alarms = `${total.falseAlarms}/${total.safe} (${total.falseAlarmPercent}%)`;
      expect(report).toContain(`| ${label} | ${found} | ${alarms} | ${total.levelMismatches} | ${answered.agreements}/${total.agreements} |`);
    }
  });

  test('only item 9 used rule-written reasons', () => {
    const answers = saved('reasons', pairs.map(pair => pair.item));
    expect(answers.filter(a => !a.result.aiGenerated)).toMatchObject([
      {id: 9, calls: [{status: 503}], result: {fallbackUsed: true}}
    ]);
  });
});
