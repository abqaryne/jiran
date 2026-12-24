'use strict';
// E8.1: measures Gemini's speed and its Malay/English reading on 20 fictional sample requests,
// using the real E3.5 search code (its prompt, 6 s limit per try and one retry after a 503).
// It is not the E8.5 evaluation (50 requests written by surveyed students).
//
// LIVE calls: 20 per run, up to 40 if every call is retried, from the 500-a-day free quota.
// The key is read from backend/worker/.dev.vars (ignored by Git) and is never printed.
// Run from backend/:  node scripts/gemini-measure.cjs [model]
const fs = require('node:fs');
const path = require('node:path');
const {isDeepStrictEqual} = require('node:util');
const {parseSearchRequest, emptyFilters} = require('../functions/src/search-request');
const {requests} = require('../functions/fixtures/search-sample-requests.json');

const MS_PER_CALL = 4100; // Keeps every run under the free 15 calls a minute, retries included.

function readKey() {
  const file = path.join(__dirname, '..', 'worker', '.dev.vars');
  if (!fs.existsSync(file)) return '';
  const line = fs.readFileSync(file, 'utf8').split(/\r?\n/)
    .find(text => text.startsWith('GEMINI_API_KEY='));
  return line ? line.slice('GEMINI_API_KEY='.length).trim() : '';
}

/** Names of the filters that differ from the expected answer; list order does not matter. */
function wrongFields(filters, expected) {
  const sorted = value => (Array.isArray(value) ? [...value].sort() : value);
  const want = {...emptyFilters(), ...expected};
  return Object.keys(want).filter(key => !isDeepStrictEqual(sorted(filters[key]), sorted(want[key])));
}

function median(values) {
  const sorted = [...values].sort((a, b) => a - b);
  const middle = Math.floor(sorted.length / 2);
  return sorted.length % 2 ? sorted[middle] : Math.round((sorted[middle - 1] + sorted[middle]) / 2);
}

async function main() {
  const apiKey = readKey();
  if (!apiKey) {
    console.log('No GEMINI_API_KEY in backend/worker/.dev.vars. Nothing was sent.');
    process.exitCode = 1;
    return;
  }
  const model = process.argv[2] || 'gemini-3.5-flash-lite';
  console.log(`${model}, ${new Date().toISOString()}`);
  const rows = [];
  for (const request of requests) {
    let calls = 0;
    const fetchImpl = (url, init) => { calls += 1; return fetch(url, init); };
    const started = performance.now();
    const result = await parseSearchRequest({...request, apiKey, model, fetchImpl});
    const ms = Math.round(performance.now() - started);
    const wrong = result.ok ? wrongFields(result.filters, request.expected) : [];
    rows.push({group: request.group, ms, calls, answered: result.ok, right: result.ok && wrong.length === 0});
    let verdict = 'right';
    if (!result.ok) verdict = `FAILED ${result.reason} ${result.status ?? ''}`;
    else if (wrong.length) {
      verdict = `WRONG ${wrong.map(key => `${key}=${JSON.stringify(result.filters[key])}`).join(', ')}`;
    }
    console.log(`${String(request.id).padStart(2)} ${request.group.padEnd(5)} ${String(ms).padStart(6)} ms`
      + ` ${calls} call(s) | ${verdict} | ${request.text}`);
    const wait = Math.max(0, calls * MS_PER_CALL - ms);
    await new Promise(resolve => { setTimeout(resolve, wait); });
  }
  for (const group of ['en', 'ms', 'mixed', 'all']) {
    const part = rows.filter(row => group === 'all' || row.group === group);
    const times = part.filter(row => row.answered).map(row => row.ms);
    const speed = times.length
      ? `median ${median(times)} ms, min ${Math.min(...times)}, max ${Math.max(...times)}` : 'no answers';
    console.log(`${group}: ${part.filter(row => row.right).length} right, ${times.length} answered`
      + ` of ${part.length}; answered calls: ${speed}; retried ${part.filter(row => row.calls > 1).length}`);
  }
}

if (require.main === module) main();

module.exports = {wrongFields, median};
