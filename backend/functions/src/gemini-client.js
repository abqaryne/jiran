'use strict';
// E8.1: the only place in Jiran that talks to the Gemini API (free tier).
// Runs in the Cloudflare Worker. The key comes from a Worker secret (env.GEMINI_API_KEY)
// and is passed in by the caller; it never ships in the Android app or the repository.
//
// Contract (E0.6): every call resolves to {ok: true, data, aiGenerated: true} or
// {ok: false, reason}. It never throws, so each AI feature can fall back
// (manual filters, rule-based reasons, "Try again").
// Needs human review (Ilham).

const ENDPOINT = 'https://generativelanguage.googleapis.com/v1beta/models/';
const MODEL_PATTERN = /^[a-z0-9][a-z0-9.-]{0,63}$/;
const DEFAULT_TIMEOUT_MS = 15000;
// E3.5 subtask 4: at most one retry, and only on HTTP 503 (Gemini "overloaded"), which the
// E8.1 smoke test hit in 3 of 9 calls. A 429 is never retried: it means the free quota is used.
const MAX_RETRIES = 1;

function isObject(value) {
  return value !== null && typeof value === 'object' && !Array.isArray(value);
}

/**
 * Builds the generateContent request body.
 * The system text holds the fixed instructions; the prompt holds the user's input.
 * responseMimeType asks Gemini to answer with JSON only; schema (optional, a plain JSON Schema)
 * fixes its shape. Field names follow the API reference read on 6 Dec 2026; systemInstruction,
 * responseMimeType and responseJsonSchema were not confirmed there and still need one live call.
 */
function buildBody({system, prompt, schema}) {
  const generationConfig = {responseMimeType: 'application/json'};
  if (schema) generationConfig.responseJsonSchema = schema;
  return {
    systemInstruction: {parts: [{text: system}]},
    contents: [{role: 'user', parts: [{text: prompt}]}],
    generationConfig,
  };
}

/** Takes the text of the first candidate and parses it as JSON, or returns null. */
function readJson(reply) {
  const parts = reply?.candidates?.[0]?.content?.parts;
  if (!Array.isArray(parts)) return null;
  const text = parts.map(part => (typeof part.text === 'string' ? part.text : '')).join('');
  try {
    const data = JSON.parse(text);
    return isObject(data) ? data : null;
  } catch {
    return null;
  }
}

function reasonForStatus(status) {
  if (status === 429) return 'quota';
  if (status === 400 || status === 401 || status === 403) return 'not-configured';
  return 'provider-error';
}

/** One HTTP attempt: {response} or a failure. */
async function sendOnce(fetchImpl, url, init, timeoutMs) {
  try {
    return {response: await fetchImpl(url, {...init, signal: AbortSignal.timeout(timeoutMs)})};
  } catch (error) {
    const timedOut = error?.name === 'TimeoutError' || error?.name === 'AbortError';
    return {failure: {ok: false, reason: timedOut ? 'timeout' : 'provider-error'}};
  }
}

/**
 * Sends a request to Gemini and returns JSON data or a failure reason.
 * Reasons: not-configured, invalid-input, timeout, quota, blocked, bad-output, provider-error.
 * An HTTP failure also carries `status` (for example 503) so the Worker can tell overload from
 * other errors. `retries` (0 or 1) repeats the request once after a 503; each attempt has its
 * own `timeoutMs`, so the longest wait is (retries + 1) x timeoutMs.
 * The key goes in the x-goog-api-key header, never in the URL (URLs end up in logs).
 * Nothing is logged here: prompts may hold private text (contract check, ADR-0005).
 */
async function generateJson({apiKey, model, system, prompt, schema,
  fetchImpl = globalThis.fetch, timeoutMs = DEFAULT_TIMEOUT_MS, retries = 0}) {
  if (typeof apiKey !== 'string' || apiKey === '' || typeof model !== 'string'
      || !MODEL_PATTERN.test(model)) {
    return {ok: false, reason: 'not-configured'};
  }
  if (typeof system !== 'string' || system === '' || typeof prompt !== 'string' || prompt === '') {
    return {ok: false, reason: 'invalid-input'};
  }
  const url = `${ENDPOINT}${model}:generateContent`;
  const init = {
    method: 'POST',
    headers: {'content-type': 'application/json', 'x-goog-api-key': apiKey},
    body: JSON.stringify(buildBody({system, prompt, schema})),
    // Cloudflare refuses redirect: 'error'. With 'manual' a redirect is not followed; it fails the ok check below.
    redirect: 'manual',
  };
  const attempts = 1 + (Number.isInteger(retries) ? Math.min(Math.max(retries, 0), MAX_RETRIES) : 0);
  let sent;
  for (let attempt = 1; attempt <= attempts; attempt += 1) {
    sent = await sendOnce(fetchImpl, url, init, timeoutMs);
    if (sent.failure || sent.response.status !== 503) break;
  }
  if (sent.failure) return sent.failure;
  const {response} = sent;
  if (!response.ok) {
    return {ok: false, reason: reasonForStatus(response.status), status: response.status};
  }
  let reply;
  try {
    reply = await response.json();
  } catch {
    return {ok: false, reason: 'bad-output'};
  }
  if (reply?.promptFeedback?.blockReason) return {ok: false, reason: 'blocked'};
  const data = readJson(reply);
  if (!data) return {ok: false, reason: 'bad-output'};
  return {ok: true, data, aiGenerated: true};
}

module.exports = {generateJson, buildBody, readJson};
