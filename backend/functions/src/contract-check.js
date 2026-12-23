'use strict';
// E8.2 (FR6.2, FR6.3): the contract check. Marks each clause of a tenancy agreement Red flag,
// Check or OK with a plain-language summary. Reading legal wording is a job rules cannot do,
// so this is an allowed use of AI (PRD Section 6).
//
// How it works:
// 1. isSampleAgreement() refuses any text that is not one of the team's fictional sample
//    agreements (fixtures/contracts). The Gemini free tier lets Google use and review content,
//    so only those samples are ever sent (ADR-0011, Ary 8 Dec 2026). No real contract is sent.
// 2. splitClauses() is plain code: it cuts the text at numbered clauses ("1. Parties").
//    Code, not the AI, decides what the clauses are, so it can check none is skipped.
// 3. Gemini gets the numbered clauses and returns one level and one summary per clause.
// 4. checkAiResult() is plain code that decides whether the answer may be shown: every clause
//    exactly once, a level of red_flag / check / ok, a non-empty summary, and no number that is
//    not in the agreement. Anything else is a failure.
// 5. On any failure the result is {ok: false, reason} with no summary and no flags: the app
//    shows a message and "Try again", never a made-up result (E8.2, PRD Section 6).
// Result shape taken from docs/engineering/schema.md 2.14 (`summary`, `flags[{level, clause,
// text}]`, `aiGenerated`) plus `notLegalAdvice` from FR6.3.
// Needs human review (Ilham): checkAiResult and compareWithReference are the guards for the
// AI evaluation (E8.5).

const {generateJson} = require('./gemini-client');

const LEVELS = ['red_flag', 'check', 'ok'];
// Output and input guards, not product numbers. Proposed by the AI assistant; Ilham to confirm.
const MAX_TEXT_LENGTH = 30000;
const MAX_CLAUSES = 40;
const MAX_SUMMARY_LENGTH = 600;
const MAX_FLAG_TEXT_LENGTH = 300;
const CLAUSE_START = /^(\d{1,2})\.\s+(\S.*)$/;

function normalise(text) {
  return text.replace(/\r\n?/g, '\n').split('\n').map(line => line.trim()).filter(Boolean).join('\n');
}

/**
 * True only when the text is, apart from line endings and blank lines, one of the sample
 * agreements. The Worker passes the sample texts in; with none, nothing is allowed.
 */
function isSampleAgreement(text, sampleTexts) {
  if (typeof text !== 'string' || !Array.isArray(sampleTexts)) return false;
  const wanted = normalise(text);
  return sampleTexts.some(sample => typeof sample === 'string' && normalise(sample) === wanted);
}

/**
 * Cuts an agreement into numbered clauses. A clause starts at a line "<number>. <heading>";
 * the lines after it, up to the next clause, are its body. Text before clause 1 (title,
 * preamble) is dropped. Returns [{number, heading, body}] or null when there is no clause,
 * too many clauses, or the same number twice.
 */
function splitClauses(text) {
  if (typeof text !== 'string' || text.length === 0 || text.length > MAX_TEXT_LENGTH) return null;
  const clauses = [];
  for (const line of normalise(text).split('\n')) {
    const start = CLAUSE_START.exec(line);
    if (start) {
      clauses.push({number: Number(start[1]), heading: start[2], body: ''});
    } else if (clauses.length > 0) {
      const last = clauses[clauses.length - 1];
      last.body = last.body === '' ? line : `${last.body} ${line}`;
    }
  }
  if (clauses.length === 0 || clauses.length > MAX_CLAUSES) return null;
  const numbers = new Set(clauses.map(clause => clause.number));
  return numbers.size === clauses.length ? clauses : null;
}

/** The fixed instructions. The clauses go separately, as the prompt. */
function buildSystemText() {
  return [
    'You help a university student near Universiti Malaya read a tenancy agreement before signing.',
    'You get the clauses of one agreement, each with its number.',
    'For every clause give exactly one level:',
    '- red_flag: the clause is one-sided against the tenant or could make them lose money or rights.',
    '- check: the clause is not clearly unfair, but the tenant should ask about it or confirm it before signing.',
    '- ok: a usual clause with nothing to worry about.',
    'For every clause write one or two short sentences in plain English that say what it means for the tenant.',
    'Then write a summary of the whole agreement in two or three sentences.',
    'Rules:',
    '- Mark every clause exactly once, using its number. Do not add, merge or skip clauses.',
    '- Do not give legal advice and do not say whether a clause is legal or illegal.',
    '- Do not invent amounts, dates or facts that are not in the agreement.',
    '- Answer with JSON only, in the given schema.',
  ].join('\n');
}

/** JSON Schema sent to Gemini so the answer has a fixed shape. */
function buildResponseSchema() {
  return {
    type: 'object',
    properties: {
      summary: {type: 'string'},
      flags: {
        type: 'array',
        items: {
          type: 'object',
          properties: {
            clause: {type: 'integer'},
            level: {type: 'string', enum: LEVELS},
            text: {type: 'string'},
          },
          required: ['clause', 'level', 'text'],
        },
      },
    },
    required: ['summary', 'flags'],
  };
}

/** The prompt: the numbered clauses, nothing else (the title and parties' preamble are dropped). */
function buildPrompt(clauses) {
  return ['Clauses:', ...clauses.map(clause => `[${clause.number}] ${clause.heading}: ${clause.body}`)]
    .join('\n');
}

function numbersIn(text) {
  return text.match(/\d+(?:[.,]\d+)*/g) || [];
}

function cleanText(value, maxLength) {
  if (typeof value !== 'string') return null;
  const trimmed = value.trim();
  return trimmed === '' || trimmed.length > maxLength ? null : trimmed;
}

/**
 * Checks the AI's answer. Returns {summary, flags} ready to show, or null when it may not be shown.
 * Code, not the AI, decides: a non-empty summary; one flag per clause, each clause exactly once
 * and no unknown clause; level red_flag, check or ok; a non-empty summary text; and every number
 * written by the AI appears somewhere in the agreement (no invented amounts).
 * Flags come back in clause order, with `clause` as "<number>. <heading>".
 * Needs human review (Ilham).
 */
function checkAiResult(data, clauses) {
  const summary = cleanText(data?.summary, MAX_SUMMARY_LENGTH);
  const flags = data?.flags;
  if (summary === null || !Array.isArray(flags) || flags.length !== clauses.length) return null;
  const byNumber = new Map();
  for (const flag of flags) {
    const number = flag?.clause;
    const text = cleanText(flag?.text, MAX_FLAG_TEXT_LENGTH);
    if (!Number.isInteger(number) || byNumber.has(number) || !LEVELS.includes(flag?.level)
        || text === null) {
      return null;
    }
    byNumber.set(number, {level: flag.level, text});
  }
  if (clauses.some(clause => !byNumber.has(clause.number))) return null;
  const agreementText = clauses.map(clause => `${clause.number} ${clause.heading} ${clause.body}`).join(' ');
  const written = [summary, ...[...byNumber.values()].map(flag => flag.text)].join(' ');
  if (numbersIn(written).some(number => !agreementText.includes(number))) return null;
  return {
    summary,
    flags: clauses.map(clause => ({
      level: byNumber.get(clause.number).level,
      clause: `${clause.number}. ${clause.heading}`,
      text: byNumber.get(clause.number).text,
    })),
  };
}

/**
 * checkContract (name from docs/engineering/api-contracts.md). Never throws.
 * Input: the agreement text, the sample agreement texts the Worker allows, and the Worker's
 * Gemini settings.
 * Success: {ok: true, summary, flags: [{level, clause, text}], aiGenerated: true, notLegalAdvice: true}.
 * Failure: {ok: false, reason, notLegalAdvice: true}: no summary and no flags, so nothing is invented.
 * Reasons: not-a-sample, invalid-input, unchecked-output, plus every reason gemini-client returns
 * (not-configured, timeout, quota, blocked, bad-output, provider-error).
 * Nothing is logged: the text is private (ADR-0005).
 */
async function checkContract({text, sampleTexts, apiKey, model, fetchImpl}) {
  const failure = reason => ({ok: false, reason, notLegalAdvice: true});
  if (!isSampleAgreement(text, sampleTexts)) return failure('not-a-sample');
  const clauses = splitClauses(text);
  if (clauses === null) return failure('invalid-input');
  const options = {apiKey, model, system: buildSystemText(), prompt: buildPrompt(clauses),
    schema: buildResponseSchema()};
  if (fetchImpl) options.fetchImpl = fetchImpl;
  const reply = await generateJson(options);
  if (!reply.ok) return failure(reply.reason);
  const checked = checkAiResult(reply.data, clauses);
  if (checked === null) return failure('unchecked-output');
  return {ok: true, ...checked, aiGenerated: true, notLegalAdvice: true};
}

/**
 * The fields a successful result sets on contractChecks/{checkId} (schema 2.14). The caller adds
 * checkId, uid, createdAt and deleteAfter; a failed check is not stored.
 */
function contractCheckFields(result) {
  return {summary: result.summary, flags: result.flags, aiGenerated: result.aiGenerated};
}

/**
 * Hook for E8.5 (not run in E8.2): compares one result's flags with the reference answers of the
 * same agreement (fixtures/contracts/references.json). A reference clause counts as found when
 * the AI marked it red_flag or check (levelMatches counts the ones with the same level); a
 * reference clause marked ok is missed; a red_flag or check on any other clause is a false alarm.
 * Needs human review (Ilham): this is the AI evaluation count.
 */
function compareWithReference(flags, reference) {
  const expected = new Map(reference.map(item => [item.clause, item.level]));
  const counts = {found: 0, levelMatches: 0, missed: 0, falseAlarms: 0};
  for (const flag of flags) {
    const number = Number.parseInt(flag.clause, 10);
    const flagged = flag.level !== 'ok';
    if (expected.has(number)) {
      if (flagged) counts.found += 1;
      else counts.missed += 1;
      if (flag.level === expected.get(number)) counts.levelMatches += 1;
    } else if (flagged) {
      counts.falseAlarms += 1;
    }
  }
  return counts;
}

module.exports = {checkContract, isSampleAgreement, splitClauses, checkAiResult, buildPrompt,
  buildSystemText, buildResponseSchema, contractCheckFields, compareWithReference, LEVELS};
