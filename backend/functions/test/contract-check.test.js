'use strict';
// E8.2: tests use a fake fetch, so they need no key and send nothing to Google.
const fs = require('fs');
const path = require('path');
const {checkContract, isSampleAgreement, splitClauses, checkAiResult, buildPrompt,
  buildResponseSchema, contractCheckFields, compareWithReference, LEVELS} = require('../src/contract-check');

const FOLDER = path.join(__dirname, '..', 'fixtures', 'contracts');
const IDS = Array.from({length: 10}, (_, index) => `agreement-${String(index + 1).padStart(2, '0')}`);
const SAMPLES = Object.fromEntries(IDS.map(id => [id, fs.readFileSync(path.join(FOLDER, `${id}.txt`), 'utf8')]));
const SAMPLE_TEXTS = Object.values(SAMPLES);
const REFERENCES = JSON.parse(fs.readFileSync(path.join(FOLDER, 'references.json'), 'utf8')).agreements;
const SETTINGS = {apiKey: 'test-key-not-real', model: 'gemini-test-model'};

const geminiReply = data => new Response(JSON.stringify({
  candidates: [{content: {parts: [{text: JSON.stringify(data)}]}}]}), {status: 200});

/** A well-formed AI answer for one sample: the reference levels, ok elsewhere. */
function answerFor(id) {
  const levels = new Map(REFERENCES[id].map(item => [item.clause, item.level]));
  return {
    summary: 'A room agreement for a student. Some clauses need a closer look before signing.',
    flags: splitClauses(SAMPLES[id]).map(clause => ({clause: clause.number,
      level: levels.get(clause.number) || 'ok', text: `This clause is about ${clause.heading.toLowerCase()}.`})),
  };
}

function run(id, data, extra = {}) {
  const fetchImpl = jest.fn(async () => geminiReply(data));
  return {fetchImpl, result: checkContract({text: SAMPLES[id], sampleTexts: SAMPLE_TEXTS, fetchImpl,
    ...SETTINGS, ...extra})};
}

describe('sample agreements and reference answers', () => {
  test.each(IDS)('%s splits into numbered clauses and its reference clauses exist', id => {
    const clauses = splitClauses(SAMPLES[id]);
    expect(clauses.length).toBeGreaterThanOrEqual(8);
    expect(clauses.map(clause => clause.number)).toEqual(clauses.map((_, index) => index + 1));
    expect(clauses.every(clause => clause.body.length > 0)).toBe(true);
    const numbers = clauses.map(clause => clause.number);
    for (const item of REFERENCES[id]) {
      expect(numbers).toContain(item.clause);
      expect(['red_flag', 'check']).toContain(item.level);
      expect(item.why.length).toBeGreaterThan(0);
    }
  });

  test('every agreement is marked fictional and has a reference entry', () => {
    expect(Object.keys(REFERENCES).sort()).toEqual(IDS);
    for (const text of SAMPLE_TEXTS) expect(text).toMatch(/^FICTIONAL SAMPLE AGREEMENT/);
  });

  test('no sample holds a phone number, email or IC-like number (PDPA 2010)', () => {
    for (const text of SAMPLE_TEXTS) {
      expect(text).not.toMatch(/@/);
      expect(text).not.toMatch(/\d{2,3}-\d{6,8}/);
      expect(text).not.toMatch(/\d{6}-\d{2}-\d{4}/);
    }
  });
});

describe('only sample agreements are sent to Gemini (ADR-0011)', () => {
  test('a sample matches even with other line endings and blank lines', () => {
    const changed = SAMPLES['agreement-01'].replace(/\n/g, '\r\n\r\n');
    expect(isSampleAgreement(changed, SAMPLE_TEXTS)).toBe(true);
  });

  test.each([
    ['an edited sample', `${SAMPLES['agreement-01']}\n10. Extra\nA clause the team did not write.`],
    ['any other text', '1. Parties\nA real landlord and a real tenant.'],
  ])('%s is not-a-sample and makes no request', async (_name, text) => {
    const fetchImpl = jest.fn();
    const result = await checkContract({text, sampleTexts: SAMPLE_TEXTS, fetchImpl, ...SETTINGS});
    expect(result).toEqual({ok: false, reason: 'not-a-sample', notLegalAdvice: true});
    expect(fetchImpl).not.toHaveBeenCalled();
  });

  test('without the sample list nothing is allowed', async () => {
    const fetchImpl = jest.fn();
    const result = await checkContract({text: SAMPLES['agreement-01'], fetchImpl, ...SETTINGS});
    expect(result.reason).toBe('not-a-sample');
    expect(fetchImpl).not.toHaveBeenCalled();
  });
});

describe('splitClauses', () => {
  test('drops the preamble and joins body lines', () => {
    expect(splitClauses('Title\n1. Rent\nRM 10 a month.\nPaid monthly.\n2. Notice\nOne month.')).toEqual([
      {number: 1, heading: 'Rent', body: 'RM 10 a month. Paid monthly.'},
      {number: 2, heading: 'Notice', body: 'One month.'},
    ]);
  });

  test.each([
    ['no numbered clause', 'Just a paragraph.'],
    ['the same number twice', '1. Rent\nA\n1. Rent\nB'],
    ['empty text', ''],
    ['not a string', 42],
  ])('%s gives null', (_name, text) => {
    expect(splitClauses(text)).toBeNull();
  });
});

describe('checkContract', () => {
  test.each(IDS)('%s: each clause gets exactly one level and a summary, labelled AI-generated', async id => {
    const {fetchImpl, result} = run(id, answerFor(id));
    const checked = await result;
    const clauses = splitClauses(SAMPLES[id]);
    expect(checked.ok).toBe(true);
    expect(checked.aiGenerated).toBe(true);
    expect(checked.notLegalAdvice).toBe(true);
    expect(checked.summary.length).toBeGreaterThan(0);
    expect(checked.flags).toHaveLength(clauses.length);
    checked.flags.forEach((flag, index) => {
      expect(Object.keys(flag).sort()).toEqual(['clause', 'level', 'text']);
      expect(LEVELS).toContain(flag.level);
      expect(flag.clause).toBe(`${clauses[index].number}. ${clauses[index].heading}`);
      expect(flag.text.length).toBeGreaterThan(0);
    });
    expect(fetchImpl).toHaveBeenCalledTimes(1);
  });

  test('sends the clauses and the response schema, without the preamble', async () => {
    const {fetchImpl, result} = run('agreement-03', answerFor('agreement-03'));
    await result;
    const body = JSON.parse(fetchImpl.mock.calls[0][1].body);
    const prompt = body.contents[0].parts[0].text;
    expect(prompt).toBe(buildPrompt(splitClauses(SAMPLES['agreement-03'])));
    expect(prompt).toContain('[6] Rent not paid:');
    expect(prompt).not.toContain('FICTIONAL SAMPLE');
    expect(body.generationConfig.responseJsonSchema).toEqual(buildResponseSchema());
  });

  test.each(['timeout', 'quota', 'provider-error'])('AI failure %s returns the reason and no result', async reason => {
    const status = {quota: 429, 'provider-error': 500}[reason];
    const fetchImpl = jest.fn(async () => {
      if (reason === 'timeout') throw Object.assign(new Error('late'), {name: 'TimeoutError'});
      return new Response('{}', {status});
    });
    const result = await checkContract({text: SAMPLES['agreement-02'], sampleTexts: SAMPLE_TEXTS,
      fetchImpl, ...SETTINGS});
    expect(result).toEqual({ok: false, reason, notLegalAdvice: true});
    expect(result).not.toHaveProperty('summary');
    expect(result).not.toHaveProperty('flags');
  });

  test('missing key is not-configured and makes no request', async () => {
    const {fetchImpl, result} = run('agreement-01', answerFor('agreement-01'), {apiKey: ''});
    expect(await result).toEqual({ok: false, reason: 'not-configured', notLegalAdvice: true});
    expect(fetchImpl).not.toHaveBeenCalled();
  });

  test('an answer that fails the checks is unchecked-output, never shown', async () => {
    const answer = answerFor('agreement-01');
    answer.flags.pop();
    const {result} = run('agreement-01', answer);
    expect(await result).toEqual({ok: false, reason: 'unchecked-output', notLegalAdvice: true});
  });
});

describe('checkAiResult (the result checks)', () => {
  const clauses = splitClauses(SAMPLES['agreement-01']);
  const good = () => answerFor('agreement-01');

  test('accepts a complete answer and returns flags in clause order', () => {
    const answer = good();
    answer.flags.reverse();
    const checked = checkAiResult(answer, clauses);
    expect(checked.flags.map(flag => flag.clause)).toEqual(clauses.map(c => `${c.number}. ${c.heading}`));
    expect(checked.flags[3].level).toBe('red_flag');
  });

  test.each([
    ['a skipped clause', a => { a.flags.pop(); }],
    ['an extra clause', a => { a.flags.push({clause: 99, level: 'ok', text: 'Extra.'}); }],
    ['a clause marked twice', a => { a.flags[1] = {...a.flags[0]}; }],
    ['an unknown level', a => { a.flags[0].level = 'danger'; }],
    ['two levels in one string', a => { a.flags[0].level = 'red_flag,check'; }],
    ['an empty clause summary', a => { a.flags[0].text = '  '; }],
    ['a clause number as text', a => { a.flags[0].clause = '1'; }],
    ['a missing overall summary', a => { delete a.summary; }],
    ['an overall summary that is too long', a => { a.summary = 'x'.repeat(601); }],
    ['an amount not in the agreement', a => { a.flags[3].text = 'You lose RM 9999 of the deposit.'; }],
    ['no flags array', a => { a.flags = {}; }],
  ])('rejects %s', (_name, change) => {
    const answer = good();
    change(answer);
    expect(checkAiResult(answer, clauses)).toBeNull();
  });

  test('allows an amount that is in the agreement', () => {
    const answer = good();
    answer.flags[3].text = 'You pay RM 1100 and never get it back.';
    expect(checkAiResult(answer, clauses)).not.toBeNull();
  });
});

describe('contractCheckFields and the E8.5 hook', () => {
  test('stores only the schema 2.14 result fields', async () => {
    const {result} = run('agreement-06', answerFor('agreement-06'));
    const fields = contractCheckFields(await result);
    expect(Object.keys(fields).sort()).toEqual(['aiGenerated', 'flags', 'summary']);
    expect(fields.aiGenerated).toBe(true);
  });

  test('counts found, missed and false alarms against a reference', () => {
    const reference = [{clause: 4, level: 'red_flag'}, {clause: 6, level: 'check'}, {clause: 7, level: 'red_flag'}];
    const flags = [
      {clause: '4. Deposit', level: 'red_flag'},
      {clause: '6. Utilities', level: 'red_flag'},
      {clause: '7. Entry by the Landlord', level: 'ok'},
      {clause: '9. House rules', level: 'check'},
      {clause: '1. Parties', level: 'ok'},
    ];
    expect(compareWithReference(flags, reference)).toEqual({found: 2, levelMatches: 1, missed: 1, falseAlarms: 1});
  });
});
