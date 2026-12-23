'use strict';
// E0.6: the AI examples in docs/engineering/api-contracts.md must be what the merged functions really return.
const {readFileSync} = require('node:fs');
const path = require('node:path');
const {parseSearchRequest} = require('../src/search-request');
const {explainMatch} = require('../src/match-reasons');
const {checkContract} = require('../src/contract-check');

const doc = readFileSync(path.join(__dirname, '../../../docs/engineering/api-contracts.md'), 'utf8').replace(/\r\n/g, '\n');
const example = name => {
  const found = new RegExp(`<!-- example: ${name} -->\\n\`\`\`json\\n([\\s\\S]*?)\\n\`\`\``).exec(doc);
  if (!found) throw new Error(`No example "${name}" in api-contracts.md`);
  return JSON.parse(found[1]);
};
const settings = {apiKey: 'test-key', model: 'test-model'};
const gemini = answer => async () => Response.json({candidates: [{content: {parts: [{text: JSON.stringify(answer)}]}}]});
const overQuota = async () => new Response('{}', {status: 429});

test('parseSearchRequest', async () => {
  const request = example('parseSearchRequest request');
  const answer = {maxBudgetRm: 600, areaIds: ['kerinchi'], amenities: ['wifi'], unmatched: ['quiet']};
  expect(await parseSearchRequest({...request, ...settings, fetchImpl: gemini(answer)}))
    .toEqual(example('parseSearchRequest response'));
  expect(await parseSearchRequest({...request, ...settings, fetchImpl: overQuota}))
    .toEqual(example('parseSearchRequest failure'));
});

test('explainMatch', async () => {
  const request = example('explainMatch input');
  const expected = example('explainMatch response');
  expect(await explainMatch({...request, ...settings, fetchImpl: gemini({reasons: expected.reasons})})).toEqual(expected);
  expect(await explainMatch({...request, ...settings, fetchImpl: overQuota})).toEqual(example('explainMatch fallback'));
});

test('checkContract', async () => {
  const {text} = example('checkContract input');
  const expected = example('checkContract response');
  const answer = {summary: expected.summary,
    flags: expected.flags.map(flag => ({clause: Number.parseInt(flag.clause, 10), level: flag.level, text: flag.text}))};
  expect(await checkContract({text, sampleTexts: [text], ...settings, fetchImpl: gemini(answer)})).toEqual(expected);
  expect(await checkContract({text, sampleTexts: [], ...settings})).toEqual(example('checkContract failure'));
});
