'use strict';
// T2.2, NFR1 on the local emulators. Fills them with fictional data, runs the real commute Worker code on this computer
// with a FAKE routing provider, and starts k6. Never prints tokens and never contacts a live service.
//   K6_BINARY=<path to k6> npx firebase-tools emulators:exec --project demo-jiran --only auth,firestore "node scripts/run-search-load.cjs"
const assert = require('node:assert/strict');
const fs = require('node:fs');
const http = require('node:http');
const os = require('node:os');
const path = require('node:path');
const {randomBytes} = require('node:crypto');
const {spawn, execFileSync} = require('node:child_process');
const {createCommuteWorker} = require('../worker/commute');
const {faculties} = require('../functions/config/faculties.json');

const PROVIDER_DELAY_MS = 500; // A chosen delay of the fake provider, not a measurement of openrouteservice.
const PROVIDERS = ['https://api.openrouteservice.org/', 'https://api.heigit.org/'];
const documents = 'http://127.0.0.1:8080/v1/projects/demo-jiran/databases/(default)/documents';
const authApi = 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts';

const BUSY_PERCENT = 30, MIN_FREE_GB = 1.5; // Engineering bounds: other programs must not decide the result.
const processorTimes = () => os.cpus().reduce((sum, {times}) => ({idle: sum.idle + times.idle,
  total: sum.total + Object.values(times).reduce((a, b) => a + b, 0)}), {idle: 0, total: 0});
/** Processor use of the whole computer since `from`, in percent. */
function busySince(from) {
  const now = processorTimes();
  return Math.round(100 * (1 - (now.idle - from.idle) / Math.max(1, now.total - from.total)));
}
const freeGb = () => Number((os.freemem() / 2 ** 30).toFixed(1));

async function send(url, method, body, token) {
  const response = await fetch(url, {method, body: JSON.stringify(body), signal: AbortSignal.timeout(30000),
    headers: {'Content-Type': 'application/json', ...(token ? {Authorization: `Bearer ${token}`} : {})}});
  if (!response.ok) throw new Error(`Local setup request failed (${response.status})`);
  return response.json();
}
const field = value => value instanceof Date ? {timestampValue: value.toISOString()}
  : Array.isArray(value) ? {arrayValue: {values: value.map(field)}}
    : typeof value === 'string' ? {stringValue: value} : typeof value === 'boolean' ? {booleanValue: value}
      : Number.isInteger(value) ? {integerValue: String(value)} : {doubleValue: value};
const save = (name, data) => send(`${documents}/${name}`, 'PATCH',
  {fields: Object.fromEntries(Object.entries(data).map(([key, value]) => [key, field(value)]))}, 'owner');
async function inTurn(items, work, width = 8) {
  const queue = [...items.entries()];
  await Promise.all(Array.from({length: width}, async () => {
    for (let next = queue.shift(); next; next = queue.shift()) await work(next[1], next[0]);
  }));
}

async function seed({areas, listings, rooms}) {
  const createdAt = new Date(), expiresAt = new Date(Date.now() + 30 * 86400000);
  await inTurn(areas, area => save(`areas/${area.areaId}`, area));
  await inTurn(listings, item => save(`listings/${item.listingId}`, {...item, createdAt, updatedAt: createdAt, expiresAt}));
  await inTurn(rooms, room => save(`rooms/${room.roomId}`, {...room, createdAt, updatedAt: createdAt}));
  const users = Array(100), run = randomBytes(5).toString('hex'), password = randomBytes(18).toString('base64url');
  const codes = Object.keys(faculties);
  let expires = Infinity;
  await inTurn(users.fill(0), async (_, index) => {
    const credentials = {email: `load-${run}-${index}@siswa.um.edu.my`, password, returnSecureToken: true};
    const {localId: uid} = await send(`${authApi}:signUp?key=local`, 'POST', credentials);
    await send(`${authApi}:update?key=local`, 'POST', {localId: uid, emailVerified: true}, 'owner');
    const login = await send(`${authApi}:signInWithPassword?key=local`, 'POST', credentials);
    expires = Math.min(expires, Date.now() + Number(login.expiresIn) * 1000);
    await save(`users/${uid}`, {faculty: codes[index % codes.length]});
    await save(`users/${uid}/private/profile`, {hasCar: index % 4 === 0});
    const {roomId, listingId} = rooms[index];
    await save(`users/${uid}/savedRooms/${roomId}`, {roomId, listingId, savedAt: createdAt});
    users[index] = {uid, token: login.idToken};
  });
  return {users, expiresAt: expires};
}

/** The real Worker code behind a local port. Shared route facts start empty, as after a data update. */
async function startWorker() {
  const kept = new Map(), calls = {provider: 0};
  const worker = createCommuteWorker({fetchImpl: async (url, options) => {
    if (String(url).startsWith(`${documents}:`)) return fetch(url, options);
    if (!PROVIDERS.some(address => String(url).startsWith(address))) throw new Error('No other address is allowed');
    calls.provider++;
    await new Promise(resolve => setTimeout(resolve, PROVIDER_DELAY_MS));
    const {sources, destinations} = JSON.parse(options.body);
    const grid = value => sources.map(() => destinations.map(() => value));
    return Response.json({durations: grid(1500), distances: grid(1900)});
  }});
  const env = {MODE: 'local', FIREBASE_PROJECT_ID: 'demo-jiran', ORS_API_KEY: 'not-a-real-key',
    COMMUTE_CACHE: {get: async key => JSON.parse(kept.get(key) ?? 'null'), put: async (key, value) => { kept.set(key, value); }}};
  const server = http.createServer(async (incoming, outgoing) => {
    try {
      const parts = [];
      for await (const part of incoming) parts.push(part);
      const response = await worker.fetch(new Request(`http://127.0.0.1:8787${incoming.url}`, {method: incoming.method,
        headers: incoming.headers, ...(incoming.method === 'POST' ? {body: Buffer.concat(parts)} : {})}), env);
      outgoing.writeHead(response.status, Object.fromEntries(response.headers));
      outgoing.end(Buffer.from(await response.arrayBuffer()));
    } catch { outgoing.writeHead(500); outgoing.end(); }
  });
  server.keepAliveTimeout = 120000; // Node closes idle connections after 5 s, in the middle of a slow run.
  await new Promise((resolve, reject) => server.once('error', reject).listen(8787, '127.0.0.1', resolve));
  return {calls, stop: () => { server.closeAllConnections(); server.close(); }};
}

async function main() {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST === '127.0.0.1:8080' && process.env.FIREBASE_AUTH_EMULATOR_HOST === '127.0.0.1:9099'
    && (process.env.GCLOUD_PROJECT ?? 'demo-jiran') === 'demo-jiran', 'Local emulators only');
  const k6 = process.env.K6_BINARY;
  assert.ok(k6, 'Set K6_BINARY to the official k6 program');
  const seconds = Number(process.env.LOAD_PHASE_SECONDS || 60);
  const contract = await import('../tests/load/search-contract.mjs');
  contract.searchOptions(seconds);
  const idle = processorTimes();
  await new Promise(resolve => setTimeout(resolve, 5000));
  const busyAtStart = busySince(idle), freeAtStart = freeGb();
  assert.ok(busyAtStart <= BUSY_PERCENT && freeAtStart >= MIN_FREE_GB, `The computer is too busy to measure: processor `
    + `${busyAtStart}% used (limit ${BUSY_PERCENT}%), ${freeAtStart} GB memory free (at least ${MIN_FREE_GB} GB)`);
  const stamp = new Date().toISOString().replace(/[:.]/g, '-');
  const output = path.resolve(__dirname, '../.firebase', `search-load-${stamp}`);
  fs.mkdirSync(output, {recursive: true});
  const tokenFile = path.join(output, 'accounts.json');
  const git = (...args) => execFileSync('git', args, {cwd: __dirname, encoding: 'utf8'}).trim();
  const environment = Object.fromEntries(Object.entries(process.env).filter(([key]) => !key.startsWith('K6_')));
  Object.assign(environment, {K6_NO_USAGE_REPORT: 'true', HTTP_PROXY: '', HTTPS_PROXY: '', ALL_PROXY: '', NO_PROXY: '127.0.0.1'});
  const manifest = {startedAt: new Date().toISOString(), phaseSeconds: seconds, providerDelayMs: PROVIDER_DELAY_MS,
    gitHead: git('rev-parse', 'HEAD'), uncommittedChanges: git('status', '--porcelain') !== '', node: process.version,
    k6: execFileSync(k6, ['version'], {encoding: 'utf8', env: environment}).trim(),
    processors: os.cpus().length, processor: os.cpus()[0].model, memoryGb: Math.round(os.totalmem() / 2 ** 30),
    processorBusyPercentAtStart: busyAtStart, freeMemoryGbAtStart: freeAtStart};
  const samples = []; // One line every 5 s, to see whether the computer itself was the limit.
  const worker = await startWorker();
  let passed = false, sampler;
  try {
    const accounts = await seed(contract.searchDataset());
    fs.writeFileSync(tokenFile, JSON.stringify({mode: 'local-search', projectId: 'demo-jiran', ...accounts}), {mode: 0o600});
    console.log(`Ready: 50 Listings, 150 Rooms, 100 students. 50 then 100 users for ${seconds} s each.`);
    let last = processorTimes();
    const began = Date.now();
    sampler = setInterval(() => {
      samples.push({second: Math.round((Date.now() - began) / 1000), processorBusyPercent: busySince(last), freeMemoryGb: freeGb()});
      last = processorTimes();
    }, 5000);
    // Not execFileSync: the local Worker lives in this process and must keep answering.
    const child = spawn(k6, ['run', '--quiet', '--no-usage-report', '--summary-export', path.join(output, 'summary.json'),
      '-e', `TOKEN_FILE=${tokenFile}`, '-e', `PHASE_SECONDS=${seconds}`, path.resolve(__dirname, '../tests/load/search.k6.js')],
    {env: environment, stdio: ['ignore', 'pipe', 'pipe'], timeout: (seconds * 2 + 240) * 1000});
    const log = fs.createWriteStream(path.join(output, 'k6-output.txt'));
    for (const stream of [child.stdout, child.stderr]) stream.on('data', part => { process.stdout.write(part); log.write(part); });
    const code = await new Promise((resolve, reject) => child.once('error', reject).once('close', resolve));
    log.end();
    passed = code === 0;
    if (!passed) process.exitCode = 1;
    console.log(`${passed ? 'PASS' : 'FAIL'}: local search load. Files: ${output}`);
  } finally {
    clearInterval(sampler);
    worker.stop();
    fs.rmSync(tokenFile, {force: true});
    fs.writeFileSync(path.join(output, 'manifest.json'), JSON.stringify({...manifest, providerCalls: worker.calls.provider, samples,
      finishedAt: new Date().toISOString(), passed}, null, 2));
  }
}
main().catch(error => { console.error(error.message); process.exitCode = 1; });
