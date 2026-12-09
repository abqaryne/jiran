'use strict';
// E8.1 smoke test: a few LIVE calls to the Gemini API free tier through gemini-client.js.
// It checks the request format, latency and Malay/English handling. It is not the E3.5 search
// prompt and not the evaluation (E8.5).
//
// The key is read from backend/worker/.dev.vars (ignored by Git) and is never printed.
// Each run uses 3 requests per model from the 500-a-day free quota.
// The sample requests are written by the team and contain no personal data.
//
// Run from backend/:  node scripts/gemini-smoke.cjs [model ...]
// Default models: gemini-3.5-flash-lite gemini-3.8-flash
const fs = require('node:fs');
const path = require('node:path');
const {generateJson} = require('../functions/src/gemini-client');

function readKey() {
  const file = path.join(__dirname, '..', 'worker', '.dev.vars');
  if (!fs.existsSync(file)) return '';
  const line = fs.readFileSync(file, 'utf8').split(/\r?\n/)
    .find(text => text.startsWith('GEMINI_API_KEY='));
  return line ? line.slice('GEMINI_API_KEY='.length).trim() : '';
}

const SYSTEM = [
  'You read a student\'s housing request near Universiti Malaya, written in English, Malay or both.',
  'Answer with JSON only: {"area": string or null, "maxRoomPriceRm": number or null,',
  '"gender": "female", "male" or null, "roomType": "master", "medium", "small" or null}.',
  'Use null for anything the request does not say. Never guess.',
].join(' ');

const SCHEMA = {
  type: 'object',
  properties: {
    area: {type: ['string', 'null']},
    maxRoomPriceRm: {type: ['number', 'null']},
    gender: {type: ['string', 'null'], enum: ['female', 'male', null]},
    roomType: {type: ['string', 'null'], enum: ['master', 'medium', 'small', null]},
  },
  required: ['area', 'maxRoomPriceRm', 'gender', 'roomType'],
};

const SAMPLES = [
  'master room in Pantai Dalam under RM700',
  'bilik perempuan sahaja dekat Kerinchi, bajet RM450 sebulan',
  'cari room near LRT Universiti, male, max 500',
];

async function main() {
  const apiKey = readKey();
  if (!apiKey) {
    console.log('No GEMINI_API_KEY in backend/worker/.dev.vars. Nothing was sent.');
    process.exitCode = 1;
    return;
  }
  const models = process.argv.slice(2).length ? process.argv.slice(2)
    : ['gemini-3.5-flash-lite', 'gemini-3.8-flash'];
  for (const model of models) {
    console.log(`\n== ${model}`);
    for (const prompt of SAMPLES) {
      const started = Date.now();
      const result = await generateJson({apiKey, model, system: SYSTEM, prompt, schema: SCHEMA});
      const ms = Date.now() - started;
      const shown = result.ok ? JSON.stringify(result.data) : `FAILED: ${result.reason}`;
      console.log(`${String(ms).padStart(6)} ms | ${prompt}\n          -> ${shown}`);
    }
  }
}

main();
