'use strict';
const {RequestError, fail, json, boundedBytes, firebaseGateway, claimedUid, readDocuments} = require('./http');
const {pdfText} = require('./contract-pdf');
const {checkContract, contractCheckFields} = require('../functions/src/contract-check');

const CONTRACT_PATH = '/contract-checks';
const MAX_SAMPLE_BYTES = 64 * 1024; // A sample PDF has about 2 KB; anything larger is not one and is not read further.
const MAX_PHOTO_TEXT_BYTES = 8 * 1024; // A sample has about 2 KB of text; the limit keeps the comparison well inside 10 ms.
const KEEP_MS = 30 * 24 * 60 * 60 * 1000;
const flat = text => text.replace(/\s+/g, ' ').trim();
const string = value => ({stringValue: value});
const MIN_LIKENESS = 0.9; // The two most alike samples share 0.79 of their words.
const EXACT = /^(\d+|not?|never|without)$/; // One of these read wrongly changes what a clause says.

/** Counts the words, and lists the ones that must match exactly. Linear, because the text comes from outside. */
function profile(text) {
  // Photos give accents ("notíce") and the letter O before a digit ("O5").
  const plain = text.toLowerCase().normalize('NFKD').replace(/\p{M}/gu, '').replace(/\bo(?=\d)/g, '0');
  const words = plain.match(/[a-z]+|\d+/g) || [];
  const counts = new Map();
  for (const word of words) counts.set(word, (counts.get(word) || 0) + 1);
  return {total: words.length, counts, exact: words.filter(word => EXACT.test(word)).sort().join(' ')};
}

/** Finds the sample that a phone read from a photo. Letters may be misread; numbers and negations may not. */
function createSampleFinder(sampleTexts) {
  const samples = sampleTexts.map(text => ({text, ...profile(text)}));
  return read => {
    const seen = profile(read);
    const match = samples.find(sample => {
      if (sample.exact !== seen.exact) return false;
      let shared = 0;
      for (const [word, count] of sample.counts) shared += Math.min(count, seen.counts.get(word) || 0);
      return 2 * shared / (sample.total + seen.total) >= MIN_LIKENESS;
    });
    return match ? match.text : null;
  };
}

/**
 * E8.2 (FR6.2, ADR-0005, ADR-0011): POST /contract-checks takes a sample agreement, as PDF bytes or as the
 * text that the phone read from a photo (the photo itself never leaves the phone), checks its clauses and saves only the result, with the student's own token, in contractChecks. The file is never stored or logged, and
 * nothing except the team's fictional samples can reach Gemini.
 */
function createContractWorker({sampleTexts, fetchImpl = (...args) => globalThis.fetch(...args), now = Date.now}) {
  const samples = new Map(sampleTexts.map(text => [flat(text), text]));

  const findSample = createSampleFinder(sampleTexts);

  /** The sample that this PDF or photo text holds, or why there is none. Line breaks may differ. */
  async function readSample(request) {
    const type = (request.headers.get('content-type') || '').toLowerCase().replace(/\s/g, '');
    const fromPhoto = type === 'text/plain;charset=utf-8';
    if (!fromPhoto && type !== 'application/pdf') return {reason: 'invalid-input'};
    let bytes;
    try {
      bytes = await boundedBytes(request.body, fromPhoto ? MAX_PHOTO_TEXT_BYTES : MAX_SAMPLE_BYTES, AbortSignal.timeout(10000));
    } catch (error) {
      if (error.status === 413) return {reason: 'not-a-sample'};
      throw error;
    }
    if (fromPhoto) {
      const text = findSample(new TextDecoder().decode(bytes));
      return text ? {text} : {reason: 'not-a-sample'};
    }
    const text = pdfText(bytes);
    if (text === null) return {reason: 'invalid-input'};
    return samples.has(flat(text)) ? {text: samples.get(flat(text))} : {reason: 'not-a-sample'};
  }

  async function save(gateway, uid, result) {
    const checkId = crypto.randomUUID();
    const {summary, flags, aiGenerated} = contractCheckFields(result);
    let response;
    try {
      response = await fetchImpl(`${gateway.base}:commit`, {method: 'POST', redirect: 'manual', signal: AbortSignal.timeout(10000),
        headers: {authorization: gateway.authorization, 'content-type': 'application/json'},
        body: JSON.stringify({writes: [{update: {name: `${gateway.root}/contractChecks/${checkId}`, fields: {
          checkId: string(checkId), uid: string(uid), summary: string(summary), aiGenerated: {booleanValue: aiGenerated},
          flags: {arrayValue: {values: flags.map(({level, clause, text}) => (
            {mapValue: {fields: {level: string(level), clause: string(clause), text: string(text)}}}))}},
          deleteAfter: {timestampValue: new Date(now() + KEEP_MS).toISOString()}}},
        updateTransforms: [{fieldPath: 'createdAt', setToServerValue: 'REQUEST_TIME'}], currentDocument: {exists: false}}]})});
    } catch { fail(503, 'database-unavailable'); }
    void response.body?.cancel().catch(() => {});
    if (!response.ok) fail(503, 'database-unavailable');
    return checkId;
  }

  return {async fetch(request, env) {
    try {
      const url = new URL(request.url);
      if (url.pathname !== CONTRACT_PATH || url.search) fail(404, 'not-found');
      if (request.method !== 'POST') fail(405, 'method-not-allowed');
      const gateway = firebaseGateway(request, env);
      const uid = claimedUid(gateway.authorization);
      await readDocuments(gateway, [`users/${uid}/private/profile`], fetchImpl); // Only the verified owner may read this.
      if (!env.AI_LIMITER) { if (!gateway.local) fail(503, 'service-unavailable'); }
      else if ((await env.AI_LIMITER.limit({key: uid})).success !== true) fail(429, 'too-many-requests');
      const sample = await readSample(request);
      if (sample.reason) return json({ok: false, reason: sample.reason, notLegalAdvice: true});
      const result = await checkContract({text: sample.text, sampleTexts, apiKey: env.GEMINI_API_KEY, model: env.GEMINI_MODEL, fetchImpl});
      return json(result.ok ? {checkId: await save(gateway, uid, result), ...result} : result);
    } catch (error) {
      if (error instanceof RequestError) return json({error: error.message}, error.status);
      return json({error: 'service-unavailable'}, 503);
    }
  }};
}
module.exports = {createContractWorker, createSampleFinder, CONTRACT_PATH};
