'use strict';
// E8.5: runs the AI evaluation and prints the result tables.
//
//   node scripts/ai-evaluate.cjs search      LIVE: 50 requests through the real parseSearchRequest
//   node scripts/ai-evaluate.cjs contracts   LIVE: the 10 sample agreements through the real checkContract
//   node scripts/ai-evaluate.cjs reasons     LIVE: 10 match explanations through the real explainMatch
//   node scripts/ai-evaluate.cjs report      no calls: scores the saved answers and prints the tables
//   node scripts/ai-evaluate.cjs ratings     no calls: the mean rating from match-reason-ratings.csv
//
// Run from backend/. Each answer is saved to docs/research/ai-evaluation/<name>.jsonl as soon as it
// arrives. Starting again sends only what is not saved yet, so a stopped run wastes no quota and a
// saved answer can never be replaced by a luckier one.
// The key is read from backend/worker/.dev.vars, or from the file named in GEMINI_KEY_FILE.
// It is never printed. Only fictional fixture data is sent (ADR-0011).
const fs = require('node:fs');
const path = require('node:path');
const {parseSearchRequest} = require('../functions/src/search-request');
const {checkContract, splitClauses} = require('../functions/src/contract-check');
const {explainMatch} = require('../functions/src/match-reasons');
const {rankMatches} = require('../functions/src/match');
const {scoreSearch, scoreContracts, scoreRatings} = require('./ai-evaluation-score.cjs');

const MODEL = 'gemini-3.5-flash-lite';
const MS_PER_CALL = 4100; // Under the free 15 calls a minute, as in gemini-measure.cjs.
const FIXTURES = path.join(__dirname, '..', 'functions', 'fixtures');
const OUTPUT = path.join(__dirname, '..', '..', 'docs', 'research', 'ai-evaluation');

const readJson = (...parts) => JSON.parse(fs.readFileSync(path.join(FIXTURES, ...parts), 'utf8'));
const searchRequests = () => readJson('search-evaluation-requests.json').requests;
const references = () => readJson('contracts', 'references.json').agreements;
const agreementText = id => fs.readFileSync(path.join(FIXTURES, 'contracts', `${id}.txt`), 'utf8');

/** The scored match of one fictional pair, from the real match.js. */
function ratingMatch({item, you, other}) {
  const {config} = readJson('match-scenarios.json');
  return rankMatches({subject: {id: 'you', answers: you},
    candidates: [{id: `student-${item}`, answers: other}], config}).matches[0];
}

/** What each evaluation sends: [{id, run(settings)}]. */
function jobsFor(name) {
  if (name === 'search') {
    return searchRequests().map(({id, text, language}) => (
      {id, run: settings => parseSearchRequest({text, language, ...settings})}));
  }
  if (name === 'contracts') {
    const ids = Object.keys(references());
    const sampleTexts = ids.map(agreementText);
    return ids.map((id, index) => (
      {id, run: settings => checkContract({text: sampleTexts[index], sampleTexts, ...settings})}));
  }
  return readJson('match-rating-pairs.json').pairs.map(pair => (
    {id: pair.item, run: settings => explainMatch({match: ratingMatch(pair), language: pair.language, ...settings})}));
}

function readKey() {
  const file = process.env.GEMINI_KEY_FILE || path.join(__dirname, '..', 'worker', '.dev.vars');
  if (!fs.existsSync(file)) return '';
  const line = fs.readFileSync(file, 'utf8').split(/\r?\n/).find(text => text.startsWith('GEMINI_API_KEY='));
  return line ? line.slice('GEMINI_API_KEY='.length).trim() : '';
}

function readAnswers(name) {
  const file = path.join(OUTPUT, `${name}.jsonl`);
  if (!fs.existsSync(file)) return [];
  return fs.readFileSync(file, 'utf8').split(/\r?\n/).filter(Boolean).map(line => JSON.parse(line));
}

async function runLive(name) {
  const apiKey = readKey();
  if (!apiKey) {
    console.log('No GEMINI_API_KEY found (backend/worker/.dev.vars or GEMINI_KEY_FILE). Nothing was sent.');
    process.exitCode = 1;
    return;
  }
  fs.mkdirSync(OUTPUT, {recursive: true});
  const saved = new Set(readAnswers(name).map(answer => answer.id));
  for (const {id, run} of jobsFor(name).filter(job => !saved.has(job.id))) {
    const calls = [];
    // Keeps the status and Gemini's own answer of each call, so a failure can be explained without
    // a second run. The answer is about fictional data; the request and the key are not saved.
    const fetchImpl = async (url, init) => {
      const call = {status: null};
      calls.push(call);
      const response = await fetch(url, init);
      call.status = response.status;
      if (response.ok) {
        const parts = (await response.clone().json().catch(() => null))?.candidates?.[0]?.content?.parts;
        call.answer = Array.isArray(parts) ? parts.map(part => part.text || '').join('') : null;
      }
      return response;
    };
    const started = performance.now();
    const at = new Date().toISOString();
    const result = await run({apiKey, model: MODEL, fetchImpl});
    const ms = Math.round(performance.now() - started);
    if (result.reason === 'not-configured') {
      console.log(`Stopped at ${id}: not-configured (HTTP ${calls.at(-1)?.status}). Not saved; check the key.`);
      process.exitCode = 1;
      return;
    }
    fs.appendFileSync(path.join(OUTPUT, `${name}.jsonl`), `${JSON.stringify({id, at, model: MODEL, ms, calls, result})}\n`);
    console.log(`${id}: ${result.reason || 'answered'}, ${ms} ms, ${calls.length} call(s)`);
    if (result.reason === 'quota') {
      console.log('Stopped: the free quota is used up. The failed call is saved and counts. Run again later for the rest.');
      return;
    }
    await new Promise(resolve => { setTimeout(resolve, Math.max(0, calls.length * MS_PER_CALL - ms)); });
  }
}

const show = value => (value === null ? 'not recorded' : `${value}%`);

function runLine(answers) {
  if (answers.length === 0) return 'Not run.';
  const times = answers.map(answer => answer.at).sort();
  const calls = answers.reduce((total, answer) => total + answer.calls.length, 0);
  return `Model ${[...new Set(answers.map(answer => answer.model))].join(', ')}, ${times[0]} to ${times.at(-1)}, ${calls} calls.`;
}

function report() {
  const searchAnswers = readAnswers('search');
  const search = scoreSearch(searchRequests(), searchAnswers);
  const names = {en: 'English', ms: 'Malay', mixed: 'Mixed', all: 'All'};
  console.log(`## Search\n\n${runLine(searchAnswers)}\n`);
  console.log('| Language | Requests | Correct filters | Percentage | Wrong | Failed calls | Not run |\n|---|---|---|---|---|---|---|');
  for (const [group, row] of Object.entries(search.totals)) {
    console.log(`| ${names[group]} | ${row.requests} | ${row.correct} | ${show(row.percent)} | ${row.wrong} | ${row.failed} | ${row.notRun} |`);
  }
  console.log('\n| # | Request | Result |\n|---|---|---|');
  for (const row of search.rows.filter(item => item.status !== 'correct')) {
    console.log(`| ${row.id} | ${row.text} | ${row.status} ${row.reason || JSON.stringify(row.got || {})} |`);
  }
  const contractAnswers = readAnswers('contracts');
  const clauseCounts = Object.fromEntries(Object.keys(references()).map(id => [id, splitClauses(agreementText(id)).length]));
  const contracts = scoreContracts(references(), clauseCounts, contractAnswers);
  console.log(`\n## Contracts\n\n${runLine(contractAnswers)}\n`);
  console.log('| Agreement | Clauses | Risky clauses | Flags found | False alarms | Level mismatches | Result |\n|---|---|---|---|---|---|---|');
  for (const row of contracts.rows) {
    console.log(`| ${row.id} | ${row.clauses} | ${row.risky} | ${row.found} | ${row.falseAlarms} | ${row.levelMismatches} | ${row.status} ${row.reason || ''} |`);
  }
  for (const [label, total] of [['All agreements', contracts.all], ['Answered only', contracts.answered]]) {
    console.log(`\n${label} (${total.agreements}): found ${total.found} of ${total.risky} risky clauses (${show(total.foundPercent)}); `
      + `false alarms on ${total.falseAlarms} of ${total.safe} safe clauses (${show(total.falseAlarmPercent)}); `
      + `level mismatches ${total.levelMismatches}.`);
  }
  console.log('\n| Agreement | Clause | Expected | AI |\n|---|---|---|---|');
  for (const row of contracts.rows) {
    for (const item of row.details) console.log(`| ${row.id} | ${item.clause} | ${item.expected} | ${item.got} |`);
  }
}

function ratings() {
  const aiItems = readAnswers('reasons').filter(answer => answer.result.aiGenerated).map(answer => answer.id);
  const result = scoreRatings(fs.readFileSync(path.join(OUTPUT, 'match-reason-ratings.csv'), 'utf8'), aiItems);
  console.log(`Raters with all answers: ${result.raters}; incomplete rows left out: ${result.incompleteRows}; `
    + `AI-written items: ${aiItems.length}; ratings used: ${result.ratings}; mean: ${result.mean ?? 'not recorded'}`);
}

async function main() {
  const name = process.argv[2];
  if (['search', 'contracts', 'reasons'].includes(name)) await runLive(name);
  else if (name === 'report') report();
  else if (name === 'ratings') ratings();
  else {
    console.log('Usage: node scripts/ai-evaluate.cjs search|contracts|reasons|report|ratings');
    process.exitCode = 1;
  }
}

if (require.main === module) main();

module.exports = {jobsFor, ratingMatch};
