'use strict';
// E6.3 (FR3.2): two or three short reasons that explain a Match score code already computed.
//
// How it works:
// 1. safeBreakdown() keeps only {factor, code} pairs from one scored match of rankMatches()
//    (match.js, E6.2). Nothing else leaves this file: no score, no answers, no names, no
//    contact data (Ary, 8 Dec 2026, Q2 in docs/team/ilham/2026-12-06-gemini-free-tier-questions.md).
//    There is no class timetable since 10 Nov 2026, so class days are never sent.
// 2. Gemini writes the sentences in English or Malay (explainMatch). checkAiReasons() is plain
//    code that decides whether the answer may be shown: 2 or 3 short strings, no digits (the AI
//    must not state a score or invent numbers), and every `different` factor named plainly.
// 3. On any failure, ruleReasons() writes the reasons from the codes, so every scored Match
//    still has reasons: {aiGenerated: false, fallbackUsed: true}.
// The AI never sees or changes the score (ADR-0004).
// Needs human review (Ilham): checkAiReasons is the guard for the AI evaluation (E8.5).

const {generateJson} = require('./gemini-client');

const FACTORS = ['sleep', 'cleanliness', 'noise', 'cooking', 'smoking', 'pets', 'budget'];
const CODES = ['similar', 'partial_overlap', 'different'];
const LANGUAGES = ['en', 'ms'];
// Output guards, not product numbers. Proposed by the AI assistant; accepted by Ilham, 22 Dec 2026.
const MIN_REASONS = 2;
const MAX_REASONS = 3;
const MAX_REASON_LENGTH = 160;
// A student waits on the Match profile; after 6 s the rule reasons are shown instead.
// Same value as E3.5 search. Proposed by the AI assistant; accepted by Ilham, 22 Dec 2026.
const REASONS_TIMEOUT_MS = 6000;

// Factor names as the app shows them (strings_match_list.xml). The Malay words were written
// by the AI assistant and are not checked by a Malay speaker yet.
const FACTOR_NAMES = {
  en: {sleep: 'sleep time', cleanliness: 'cleanliness', noise: 'noise', cooking: 'cooking',
    smoking: 'smoking', pets: 'pets', budget: 'budget'},
  ms: {sleep: 'waktu tidur', cleanliness: 'kebersihan', noise: 'bunyi', cooking: 'memasak',
    smoking: 'merokok', pets: 'haiwan peliharaan', budget: 'bajet'},
};
// Words that count as naming a factor in an AI sentence (lower case). Used only to check that
// a `different` factor is stated; a sentence that names it another way falls back to rules.
const FACTOR_WORDS = {
  en: {sleep: ['sleep', 'bedtime', 'bed time'], cleanliness: ['clean', 'tidy'],
    noise: ['noise', 'noisy', 'quiet'], cooking: ['cook'], smoking: ['smok'], pets: ['pet'],
    budget: ['budget', 'rent', 'spend']},
  ms: {sleep: ['tidur'], cleanliness: ['bersih', 'kemas'], noise: ['bunyi', 'bising', 'senyap'],
    cooking: ['masak'], smoking: ['rokok', 'merokok'], pets: ['haiwan', 'peliharaan'],
    budget: ['bajet', 'sewa', 'belanja']},
};
const RULE_TEXT = {
  en: {similar: names => `You are alike on ${names}.`,
    partial_overlap: names => `You are close on ${names}.`,
    different: names => `You differ on ${names}, so talk about it before you move in.`,
    and: 'and'},
  ms: {similar: names => `Anda serupa dari segi ${names}.`,
    partial_overlap: names => `Anda hampir sama dari segi ${names}.`,
    different: names => `Anda berbeza dari segi ${names}, jadi bincangkan sebelum berpindah masuk.`,
    and: 'dan'},
};

/**
 * Takes one match from rankMatches() and returns only its [{factor, code}] pairs, in match.js
 * order, or null when the match has no score (insufficient_data) or nothing usable.
 * Unknown factors, unknown codes and every other field are dropped.
 */
function safeBreakdown(match) {
  if (match === null || typeof match !== 'object' || match.status !== 'scored'
      || !Array.isArray(match.reasons)) {
    return null;
  }
  const seen = new Set();
  const pairs = [];
  for (const reason of match.reasons) {
    if (reason === null || typeof reason !== 'object') continue;
    const {factor, code} = reason;
    if (!FACTORS.includes(factor) || !CODES.includes(code) || seen.has(factor)) continue;
    seen.add(factor);
    pairs.push({factor, code});
  }
  return pairs.length === 0 ? null : pairs;
}

function joinNames(names, and) {
  if (names.length === 1) return names[0];
  return `${names.slice(0, -1).join(', ')} ${and} ${names[names.length - 1]}`;
}

/**
 * Rule-generated reasons from the codes: one sentence per code that occurs, good fit first,
 * then partial, then different, so a `different` factor is always stated. 1 to 3 sentences.
 */
function ruleReasons(breakdown, language) {
  const text = RULE_TEXT[language];
  const names = FACTOR_NAMES[language];
  return CODES
    .map(code => breakdown.filter(pair => pair.code === code).map(pair => names[pair.factor]))
    .map((group, index) => (group.length === 0 ? null : text[CODES[index]](joinNames(group, text.and))))
    .filter(sentence => sentence !== null);
}

/** The fixed instructions. The breakdown goes separately, as the prompt. */
function buildSystemText() {
  return [
    'You explain a housemate compatibility result to a university student near Universiti Malaya.',
    'A program already compared the two students\' answers. You get each factor and one code:',
    'similar (answers are alike), partial_overlap (answers are close), different (answers differ).',
    'Write 2 or 3 short, friendly sentences in the language given (en = English, ms = Malay).',
    'Rules:',
    '- Mention only the factors given. Do not invent habits, people, places or details.',
    '- Every factor with code different must be named plainly as a difference to talk about.',
    '- Do not write any numbers, percentages or scores.',
    '- Answer with JSON only, in the given schema.',
  ].join('\n');
}

/** JSON Schema sent to Gemini so the answer has a fixed shape. */
function buildResponseSchema() {
  return {
    type: 'object',
    properties: {
      reasons: {type: 'array', items: {type: 'string'}, minItems: MIN_REASONS, maxItems: MAX_REASONS},
    },
    required: ['reasons'],
  };
}

/** The prompt: the language and the factor/code pairs, nothing else. */
function buildPrompt(breakdown, language) {
  const lines = breakdown.map(pair => `- ${FACTOR_NAMES.en[pair.factor]}: ${pair.code}`);
  return [`Language: ${language}`, 'Factors:', ...lines].join('\n');
}

function namesFactor(text, factor, language) {
  const lower = text.toLowerCase();
  return FACTOR_WORDS[language][factor].some(word => lower.includes(word))
    || FACTOR_WORDS.en[factor].some(word => lower.includes(word));
}

/**
 * Checks the AI's answer. Returns the trimmed reasons, or null when they may not be shown.
 * Code, not the AI, decides: 2 or 3 non-empty strings of at most MAX_REASON_LENGTH characters,
 * no digits, and each `different` factor named somewhere in the text.
 * Needs human review (Ilham).
 */
function checkAiReasons(data, breakdown, language) {
  const reasons = data?.reasons;
  if (!Array.isArray(reasons) || reasons.length < MIN_REASONS || reasons.length > MAX_REASONS) {
    return null;
  }
  const trimmed = reasons.map(reason => (typeof reason === 'string' ? reason.trim() : ''));
  if (trimmed.some(reason => reason === '' || reason.length > MAX_REASON_LENGTH || /\d/.test(reason))) {
    return null;
  }
  const text = trimmed.join(' ');
  const differentNamed = breakdown
    .filter(pair => pair.code === 'different')
    .every(pair => namesFactor(text, pair.factor, language));
  return differentNamed ? trimmed : null;
}

/**
 * explainMatch (E0.6 contract name). Never throws.
 * Input: one match from rankMatches(), language 'en' or 'ms', and the Worker's Gemini settings.
 * AI success: {reasons, aiGenerated: true, fallbackUsed: false}.
 * AI failure: {reasons: <rule reasons>, aiGenerated: false, fallbackUsed: true, reason}.
 * No score (insufficient_data) or bad input: {reasons: [], aiGenerated: false,
 * fallbackUsed: false, reason: 'invalid-input'}; the app shows "Not enough data".
 * Reasons: invalid-input, unchecked-output, plus every reason gemini-client returns.
 * Nothing is logged.
 */
async function explainMatch({match, language, apiKey, model, fetchImpl}) {
  const breakdown = safeBreakdown(match);
  if (breakdown === null || !LANGUAGES.includes(language)) {
    return {reasons: [], aiGenerated: false, fallbackUsed: false, reason: 'invalid-input'};
  }
  const fallback = reason => ({reasons: ruleReasons(breakdown, language), aiGenerated: false,
    fallbackUsed: true, reason});
  const options = {apiKey, model, system: buildSystemText(), prompt: buildPrompt(breakdown, language),
    schema: buildResponseSchema(), timeoutMs: REASONS_TIMEOUT_MS};
  if (fetchImpl) options.fetchImpl = fetchImpl;
  const reply = await generateJson(options);
  if (!reply.ok) return fallback(reply.reason);
  const reasons = checkAiReasons(reply.data, breakdown, language);
  if (reasons === null) return fallback('unchecked-output');
  return {reasons, aiGenerated: true, fallbackUsed: false};
}

/** The fields explainMatch's result sets on matches/{matchId} (schema 2.8). */
function matchReasonFields(result) {
  return {aiReasons: result.reasons, aiGenerated: result.aiGenerated, fallbackUsed: result.fallbackUsed};
}

module.exports = {explainMatch, safeBreakdown, ruleReasons, checkAiReasons, buildPrompt,
  buildSystemText, buildResponseSchema, matchReasonFields, REASONS_TIMEOUT_MS};
