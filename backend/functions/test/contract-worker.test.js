'use strict';
const fs = require('node:fs');
const path = require('node:path');
const {createContractWorker} = require('../../worker/contracts');
const {pdfText} = require('../../worker/contract-pdf');
const {buildPdf} = require('../../scripts/build-sample-contracts.cjs');
const {splitClauses} = require('../src/contract-check');

const folder = path.join(__dirname, '../fixtures/contracts');
const names = fs.readdirSync(folder).filter(name => name.endsWith('.txt'));
const sampleTexts = names.map(name => fs.readFileSync(path.join(folder, name), 'utf8'));
const pdf = name => new Uint8Array(fs.readFileSync(path.join(folder, name.replace('.txt', '.pdf'))));
const flat = text => text.replace(/\s+/g, ' ').trim();
const part = value => Buffer.from(JSON.stringify(value)).toString('base64url');
const tokenOf = sub => `${part({alg: 'none'})}.${part({sub})}.sig`;
const ROOT = 'projects/jiran-mad/databases/(default)/documents';
const NOW = Date.parse('2026-12-23T04:00:00Z');

function setup({profileStatus = 200, commitStatus = 200, admitted = true, answer, adminToken = async () => 'admin-token', env = {}} = {}) {
  const calls = {gemini: [], commits: []};
  const fetchImpl = async (url, options) => {
    const body = JSON.parse(options.body);
    if (url.startsWith('https://generativelanguage.googleapis.com/')) {
      calls.gemini.push({body, redirect: options.redirect});
      const reply = answer ?? {summary: 'A sample summary.', flags: splitClauses(sampleTexts[0]).map(clause => ({clause: clause.number, level: 'ok', text: 'A usual clause.'}))};
      return Response.json({candidates: [{content: {parts: [{text: JSON.stringify(reply)}]}}]});
    }
    const auth = options.headers.authorization;
    if (url.endsWith(':commit')) { calls.commits.push({body, auth}); return Response.json({}, {status: commitStatus}); }
    expect(body.documents).toEqual([`${ROOT}/users/amy/private/profile`]);
    expect(auth).toBe(`Bearer ${tokenOf('amy')}`);
    return Response.json([{missing: body.documents[0]}], {status: profileStatus});
  };
  const worker = createContractWorker({sampleTexts, fetchImpl, adminTokens: {get: adminToken}, now: () => NOW});
  const call = async ({body = pdf(names[0]), type = 'application/pdf', method = 'POST', url = '/contract-checks', auth = `Bearer ${tokenOf('amy')}`} = {}) => {
    const response = await worker.fetch(new Request(`https://x.workers.dev${url}`, {method,
      headers: {'content-type': type, ...(auth ? {authorization: auth} : {})}, ...(method === 'POST' ? {body} : {})}),
    {MODE: 'production', FIREBASE_PROJECT_ID: 'jiran-mad', GEMINI_API_KEY: 'k', GEMINI_MODEL: 'gemini-3.5-flash-lite',
      AI_LIMITER: {limit: async () => ({success: admitted})}, ...env});
    return {status: response.status, body: await response.json()};
  };
  return {call, calls};
}

test.each(names)('the PDF of %s is up to date and gives back its text', name => {
  const text = fs.readFileSync(path.join(folder, name), 'utf8').replace(/\r\n/g, '\n');
  expect(Buffer.from(pdf(name)).toString('latin1')).toBe(buildPdf(text));
  expect(flat(pdfText(pdf(name)))).toBe(flat(text));
});
test('a sample PDF is checked and only its result is saved, by the server, for 30 days', async () => {
  const s = setup();
  const {status, body} = await s.call();
  expect(status).toBe(200);
  expect(body).toMatchObject({ok: true, summary: 'A sample summary.', aiGenerated: true, notLegalAdvice: true});
  expect(body.checkId).toMatch(/^[0-9a-f-]{36}$/);
  expect(s.calls.gemini).toHaveLength(1);
  expect(s.calls.gemini[0].redirect).toBe('manual'); // The Cloudflare runtime refuses 'error'.
  const [{body: {writes: [write]}, auth}] = s.calls.commits;
  expect(auth).toBe('Bearer admin-token'); // The Rules refuse a result written by a student.
  expect(write.update.name).toBe(`${ROOT}/contractChecks/${body.checkId}`);
  expect(Object.keys(write.update.fields).sort()).toEqual(['aiGenerated', 'checkId', 'deleteAfter', 'flags', 'summary', 'uid']);
  expect(write.update.fields).toMatchObject({uid: {stringValue: 'amy'}, deleteAfter: {timestampValue: '2027-01-22T04:00:00.000Z'}});
  expect(write.update.fields.flags.arrayValue.values[0]).toEqual({mapValue: {fields: {level: {stringValue: 'ok'}, clause: {stringValue: '1. Parties'}, text: {stringValue: 'A usual clause.'}}}});
  expect(write).toMatchObject({currentDocument: {exists: false}, updateTransforms: [{fieldPath: 'createdAt', setToServerValue: 'REQUEST_TIME'}]});
});
test.each([
  ['another agreement', {body: Buffer.from(buildPdf('1. Rent\nA private agreement.'), 'latin1')}, 'not-a-sample'],
  ['a sample with one word changed', {body: Buffer.from(buildPdf(sampleTexts[0].replace(/\r\n/g, '\n').replace('RM 550', 'RM 551')), 'latin1')}, 'not-a-sample'],
  ['a large PDF', {body: Buffer.concat([Buffer.from('%PDF-1.4\n'), Buffer.alloc(70000)])}, 'not-a-sample'],
  ['a file that is not a PDF', {body: Buffer.from('hello')}, 'invalid-input'],
  ['a photo', {type: 'image/jpeg'}, 'invalid-input'],
])('%s never reaches Gemini', async (label, request, reason) => {
  const s = setup();
  expect(await s.call(request)).toEqual({status: 200, body: {ok: false, reason, notLegalAdvice: true}});
  expect(s.calls).toEqual({gemini: [], commits: []});
});
test('an answer that fails the code checks is neither shown nor saved', async () => {
  const s = setup({answer: {summary: 'x', flags: []}});
  expect((await s.call()).body).toEqual({ok: false, reason: 'unchecked-output', notLegalAdvice: true});
  expect(s.calls.commits).toHaveLength(0);
});
test.each([
  ['no token', {}, {auth: null}, 401], ['a refused token', {profileStatus: 401}, {}, 401], ['an unverified email', {profileStatus: 403}, {}, 403],
  ['too many checks', {admitted: false}, {}, 429], ['a missing limiter', {env: {AI_LIMITER: undefined}}, {}, 503],
  ['another method', {}, {method: 'GET'}, 405], ['a query', {}, {url: '/contract-checks?url=x'}, 404],
])('%s is refused before Gemini', async (label, options, request, status) => {
  const s = setup(options);
  expect((await s.call(request)).status).toBe(status);
  expect(s.calls.gemini).toHaveLength(0);
});
test('without the server key nothing is sent to Gemini', async () => {
  const {fail} = require('../../worker/http');
  const s = setup({adminToken: async () => fail(503, 'server-key-not-configured')});
  expect(await s.call()).toEqual({status: 503, body: {error: 'server-key-not-configured'}});
  expect(s.calls).toEqual({gemini: [], commits: []});
});
test('a result that cannot be saved is an error', async () => {
  expect(await setup({commitStatus: 500}).call()).toEqual({status: 503, body: {error: 'database-unavailable'}});
});

describe('text that the phone read from a photo', () => {
  const type = 'text/plain; charset=utf-8';
  const sample = sampleTexts[0].replace(/\r\n/g, '\n');
  const send = async body => { const s = setup(); return {...await s.call({body, type}), gemini: s.calls.gemini}; };

  test('small reading mistakes are accepted, and Gemini gets our own sample text', async () => {
    const {body, gemini} = await send(sample.replace('wiring', 'wirlng').replace('Tenant).', 'Tenant ).').replace(/\n/g, ' \n').replace("month's", 'month’s'));
    expect(body.ok).toBe(true);
    const prompt = JSON.stringify(gemini[0].body);
    expect(prompt).toContain('wiring');
    expect(prompt).not.toContain('wirlng');
  });
  test('each sample is recognised as itself', () => {
    const {createSampleFinder} = require('../../worker/contracts');
    const find = createSampleFinder(sampleTexts);
    for (const text of sampleTexts) expect(find(text.replace('Landlord', 'Landlrd'))).toBe(text);
  });
  test.each([['an accent', 'notice', 'notíce'], ['the letter O for a zero', 'AGREEMENT 01', 'AGREEMENT O1'],
    ['a lost space and letter', 'one medium', 'onemedum'], ['a lost short word', 'room in a shared', 'room in shared'], ['a lost "in"', 'room in a', 'room a']])(
    'a misreading that ML Kit really makes is accepted: %s', async (label, printed, read) => {
      expect(sample).toContain(printed);
      expect((await send(sample.replace(printed, read))).body.ok).toBe(true);
    });
  test.each([
    ['swapped amounts', sample.replace('RM 550', 'RM x').replace('RM 1100', 'RM 550').replace('RM x', 'RM 1100')],
    ['swapped parties', sample.replace('The Tenant pays a deposit', 'The Landlord pays a deposit')],
    ['an added word', sample.replace('The Tenant pays a deposit', 'Only the Tenant pays a deposit')],
    ['an added clause', `${sample}\nAlso the Tenant pays for the roof.`],
    ['a lost "no"', sample.replace('No smoking', 'smoking')],
    ['a lost negation', sample.replace('is not refundable', 'is refundable')],
    ['another amount', sample.replace('RM 1100', 'RM 1200')],
    ['a missing half', sample.slice(0, sample.length / 2)],
    ['a real-looking agreement', 'TENANCY AGREEMENT\n1. Rent\nThe rent is RM 550 per month for the room.'],
    ['nothing', ' '],
    ['too much text', 'word '.repeat(20000)],
  ])('%s never reaches Gemini', async (label, text) => {
    const {body, gemini} = await send(text);
    expect(body).toEqual({ok: false, reason: 'not-a-sample', notLegalAdvice: true});
    expect(gemini).toHaveLength(0);
  });
});
