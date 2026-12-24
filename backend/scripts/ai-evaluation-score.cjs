'use strict';
// E8.5: the scoring rules of the AI evaluation, as plain functions. No network, no key.
// Written and committed before the first live run; the rules in words are in
// docs/research/ai-evaluation.md. Needs human review (Ilham): this is the AI evaluation count.
const {wrongFields} = require('./gemini-measure.cjs');
const {compareWithReference} = require('../functions/src/contract-check');

const GROUPS = ['en', 'ms', 'mixed', 'all'];
const MIN_RATERS = 5; // E8.5 constraint: at least 5 UM students outside the team.
const ITEMS = 10; // E8.5 constraint: each rates 10 reasons.

function percent(part, whole) {
  return whole === 0 ? null : Math.round((part / whole) * 1000) / 10;
}

/**
 * Search: a request is correct only when every filter equals the expected answer (list order
 * does not matter). A failed call is not correct and stays in the total.
 * `answers` holds {id, result}; a request without a saved answer is counted as notRun.
 */
function scoreSearch(requests, answers) {
  const byId = new Map(answers.map(answer => [answer.id, answer.result]));
  const rows = requests.map(({id, group, text, expected}) => {
    const result = byId.get(id);
    if (!result) return {id, group, text, status: 'not-run', wrong: []};
    if (!result.ok) return {id, group, text, status: 'failed', reason: result.reason, wrong: []};
    const wrong = wrongFields(result.filters, expected);
    return {id, group, text, status: wrong.length === 0 ? 'correct' : 'wrong', wrong,
      got: Object.fromEntries(wrong.map(key => [key, result.filters[key]]))};
  });
  const totals = {};
  for (const group of GROUPS) {
    const part = rows.filter(row => group === 'all' || row.group === group);
    const count = status => part.filter(row => row.status === status).length;
    totals[group] = {requests: part.length, correct: count('correct'), wrong: count('wrong'),
      failed: count('failed'), notRun: count('not-run'), percent: percent(count('correct'), part.length)};
  }
  return {rows, totals};
}

/**
 * Contracts: a risky clause (listed in references.json) is found when the AI marks it Red flag
 * or Check; a Red flag or Check on any other clause is a false alarm. A found clause with the
 * other level is still found and is also counted as a level mismatch. For a failed agreement
 * every risky clause counts as not found, and it has no false alarms because nothing is shown.
 */
function scoreContracts(references, clauseCounts, answers) {
  const byId = new Map(answers.map(answer => [answer.id, answer.result]));
  const rows = Object.entries(references).map(([id, reference]) => {
    const row = {id, clauses: clauseCounts[id], risky: reference.length, found: 0,
      levelMismatches: 0, falseAlarms: 0, status: 'not-run', details: []};
    const result = byId.get(id);
    if (!result) return row;
    if (!result.ok) return {...row, status: 'failed', reason: result.reason};
    const counts = compareWithReference(result.flags, reference);
    const expected = new Map(reference.map(item => [item.clause, item.level]));
    const details = result.flags.map(flag => ({clause: flag.clause, got: flag.level,
      expected: expected.get(Number.parseInt(flag.clause, 10)) || 'ok'}))
      .filter(item => item.got !== item.expected);
    return {...row, status: 'answered', found: counts.found,
      levelMismatches: counts.found - counts.levelMatches, falseAlarms: counts.falseAlarms, details};
  });
  const sum = (list, key) => list.reduce((total, row) => total + row[key], 0);
  const total = list => {
    const safe = sum(list, 'clauses') - sum(list, 'risky');
    return {agreements: list.length, clauses: sum(list, 'clauses'), risky: sum(list, 'risky'), safe,
      found: sum(list, 'found'), levelMismatches: sum(list, 'levelMismatches'),
      falseAlarms: sum(list, 'falseAlarms'), foundPercent: percent(sum(list, 'found'), sum(list, 'risky')),
      falseAlarmPercent: percent(sum(list, 'falseAlarms'), safe)};
  };
  return {rows, all: total(rows), answered: total(rows.filter(row => row.status === 'answered'))};
}

/**
 * Ratings: CSV with the header "rater,1,2,...,10" and one row per student (a code such as R1,
 * never a name). A row counts only when all 10 answers are whole numbers from 1 to 5.
 * `aiItems` lists the items written by the AI: the mean uses only those. The mean stays null
 * (not recorded) until 5 complete rows exist.
 */
function scoreRatings(csv, aiItems) {
  const lines = csv.split(/\r?\n/).map(line => line.trim()).filter(Boolean);
  const header = ['rater', ...Array.from({length: ITEMS}, (_, index) => String(index + 1))];
  if (lines[0] !== header.join(',')) throw new TypeError(`The first line must be ${header.join(',')}`);
  const rows = lines.slice(1).map(line => line.split(',').map(cell => cell.trim()));
  const complete = rows.filter(row => row.length === header.length && row[0].trim().length > 0
    && row.slice(1).every(cell => /^[1-5]$/.test(cell)));
  const codes = complete.map(row => row[0]);
  if (new Set(codes).size !== codes.length) throw new TypeError('The same rater code is used twice');
  const values = complete.flatMap(row => aiItems.map(item => Number(row[item])));
  const mean = complete.length >= MIN_RATERS && values.length > 0
    ? Math.round((values.reduce((total, value) => total + value, 0) / values.length) * 100) / 100 : null;
  return {raters: complete.length, incompleteRows: rows.length - complete.length,
    ratings: values.length, mean};
}

module.exports = {scoreSearch, scoreContracts, scoreRatings, percent};
