'use strict';
// E3.5: runs the real Worker route POST /search-request on this computer with a FAKE Gemini, to try the app
// before the Worker is deployed. It needs no key and never contacts Google. Its answers are fixed and fictional:
//   "fail" in the text  -> Gemini is overloaded, so the app shows the manual filters
//   anything else       -> up to RM 550, small or medium, 30 minutes, with "quiet" left over
//
//   node scripts/search-worker-local.cjs            (in backend/, next to the Auth and Firestore emulators)
//   adb reverse tcp:8787 tcp:8787
//   ./gradlew installDebug -PlistingApiBaseUrl=http://127.0.0.1:8787
const http = require('node:http');
const {createSearchWorker} = require('../worker/search');

const PORT = 8787;
const env = {MODE: 'local', FIREBASE_PROJECT_ID: 'demo-jiran', GEMINI_API_KEY: 'fake-local-key', GEMINI_MODEL: 'fake-model'};
const ANSWER = {maxBudgetRm: 550, roomTypes: ['small', 'medium'], maxTravelMinutes: 30, unmatched: ['quiet']};

async function fakeGemini(url, init) {
  if (!url.startsWith('https://generativelanguage.googleapis.com/')) throw new Error('No other address is allowed');
  const prompt = JSON.parse(init.body).contents[0].parts[0].text;
  if (prompt.includes('fail')) return new Response('', {status: 503});
  return Response.json({candidates: [{content: {parts: [{text: JSON.stringify(ANSWER)}]}}]});
}

const worker = createSearchWorker({fetchImpl: fakeGemini});
http.createServer(async (incoming, outgoing) => {
  const parts = [];
  for await (const part of incoming) parts.push(part);
  const response = await worker.fetch(new Request(`http://127.0.0.1:${PORT}${incoming.url}`, {
    method: incoming.method, headers: incoming.headers,
    ...(incoming.method === 'POST' ? {body: Buffer.concat(parts)} : {})}), env);
  outgoing.writeHead(response.status, Object.fromEntries(response.headers));
  outgoing.end(Buffer.from(await response.arrayBuffer()));
  console.log(`${incoming.method} ${response.status}`); // never the text or the token
}).listen(PORT, '127.0.0.1', () => console.log(`Local search Worker with a fake AI on http://127.0.0.1:${PORT}`));
