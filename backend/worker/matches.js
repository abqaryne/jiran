'use strict';
const {rankMatches} = require('../functions/src/match');
const {ruleReasons, safeBreakdown} = require('../functions/src/match-reasons');
const {version, weights} = require('../functions/config/match-weights.json');
const {RequestError, fail, json, boundedBytes, firebaseGateway, claimedUid, jsonBody, readDocuments} = require('./http');
const {createAdminTokens} = require('./admin-token');

const MATCHES_PATH = '/matches/refresh';
const MAX_CANDIDATES = 100; // The limit of rankMatches.
const MAX_ANSWER_BYTES = 1024 * 1024;
const SETTLED = [6, 9]; // Created or changed by one of the two students since it was read: leave it as it is.
const CONFIG = {version, weights};
/** Everything the score decides. The two sides, their messages and the dates belong to the students. */
const SCORE_FIELDS = ['scoreBasisPoints', 'score', 'formulaVersion', 'weightVersion', 'factors', 'reasons',
  'aiReasons', 'aiGenerated', 'fallbackUsed'];
const COMPARED = ['formulaVersion', 'weightVersion', 'scoreBasisPoints', 'factors', 'reasons', 'statusA', 'statusB'];
const ended = match => [match.statusA, match.statusB].some(side => side?.stringValue === 'rejected');

function plain(value) {
  if (value?.mapValue) return Object.fromEntries(Object.entries(value.mapValue.fields ?? {}).map(([key, item]) => [key, plain(item)]));
  if (value?.arrayValue) return (value.arrayValue.values ?? []).map(plain);
  if (value?.integerValue !== undefined) return Number(value.integerValue);
  return value?.booleanValue ?? value?.stringValue ?? value?.doubleValue ?? null;
}
function stored(value) {
  if (value === null) return {nullValue: null};
  if (Array.isArray(value)) return {arrayValue: {values: value.map(stored)}};
  if (typeof value === 'object') return {mapValue: {fields: storedFields(value)}};
  if (typeof value === 'boolean') return {booleanValue: value};
  return typeof value === 'number' ? {integerValue: String(value)} : {stringValue: value};
}
const storedFields = object => Object.fromEntries(Object.entries(object).map(([key, value]) => [key, stored(value)]));

const compare = (subject, candidates) => rankMatches({subject, candidates, config: CONFIG});
function readable(subject, candidate) {
  try { compare(subject, [candidate]); return true; } catch { return false; }
}
/** One pass for everybody: a request on the free plan has 10 ms. A profile the formula cannot read is left out. */
function rank(subject, others) {
  try { return compare(subject, others); } catch { return compare(subject, others.filter(other => readable(subject, other))); }
}
/** Whole percent: the decimals would help to work out single answers. */
const shownScore = match => match.status === 'scored' ? Math.floor((match.scoreBasisPoints + 50) / 100) * 100 : null;
/**
 * The server's part of a Match. Both students read it, so it holds a level for each factor (the reason codes) and never
 * how close the answers are in numbers. Without a score the two score fields are absent: the app shows "Not enough data".
 */
function scoreFields({formulaVersion, weightVersion}, match) {
  const score = shownScore(match);
  return {...(score === null ? {} : {scoreBasisPoints: {integerValue: String(score)}, score: {doubleValue: score / 100}}),
    ...storedFields({formulaVersion, weightVersion, factors: match.factors.map(({factor, weightBasisPoints}) => ({factor, weightBasisPoints})),
      reasons: match.reasons,
      // Rule sentences in English until E6.3 writes AI reasons; aiGenerated keeps the label honest.
      aiReasons: score === null ? [] : ruleReasons(safeBreakdown(match), 'en'), aiGenerated: false, fallbackUsed: score !== null})};
}
/** True when both students would see the same score and levels as before. */
function sameScore(before, {formulaVersion, weightVersion}, match) {
  const score = shownScore(match), levels = before.reasons?.arrayValue?.values ?? [];
  return before.formulaVersion?.stringValue === formulaVersion && before.weightVersion?.stringValue === weightVersion
    && before.scoreBasisPoints?.integerValue === (score === null ? undefined : String(score))
    // An older version stored the exact similarity, which gives an answer away: such a Match is written again.
    && !before.factors?.arrayValue?.values?.some(row => row.mapValue?.fields?.similarityBasisPoints)
    && levels.length === match.reasons.length && match.reasons.every(({factor, code}, index) => {
      const level = levels[index].mapValue?.fields ?? {};
      return level.factor?.stringValue === factor && level.code?.stringValue === code;
    });
}

/**
 * E6.2: POST /matches/refresh {} scores the caller against the other students who answered and stores the result in
 * matches/{uidA_uidB}. The caller's own answers are read with their token, so Rules prove who asks; the server key then
 * reads the other answers, which no student may see, and writes the scores. The answer holds two counts only.
 */
function createMatchWorker({fetchImpl = (...args) => globalThis.fetch(...args), adminTokens = createAdminTokens({fetchImpl})} = {}) {
  async function admin(gateway, token, action, body) {
    let response;
    try {
      response = await fetchImpl(`${gateway.base}:${action}?prettyPrint=false`, {method: 'POST', redirect: 'manual', signal: AbortSignal.timeout(10000),
        headers: {authorization: `Bearer ${token}`, 'content-type': 'application/json'}, body: JSON.stringify(body)});
    } catch { fail(503, 'database-unavailable'); }
    if (!response.ok) { void response.body?.cancel().catch(() => {}); fail(503, 'database-unavailable'); }
    return JSON.parse(new TextDecoder().decode(await boundedBytes(response.body, MAX_ANSWER_BYTES, AbortSignal.timeout(10000))));
  }

  async function refresh(gateway, env, uid) {
    const [own] = await readDocuments(gateway, [`matchProfiles/${uid}`], fetchImpl);
    const subject = {id: uid, answers: plain(own?.answers) ?? {}};
    // Compared with itself, a complete and valid profile always has a score.
    const twin = {...subject, id: `${uid.slice(0, 126)}-x`};
    if (!readable(subject, twin) || compare(subject, [twin]).matches[0].status !== 'scored') fail(409, 'answers-incomplete');
    if (!env.MATCH_LIMITER) { if (!gateway.local) fail(503, 'service-unavailable'); }
    else if ((await env.MATCH_LIMITER.limit({key: uid})).success !== true) fail(429, 'too-many-requests');

    const token = gateway.local ? 'owner' : await adminTokens.get(env);
    const rows = await admin(gateway, token, 'runQuery', {structuredQuery: {from: [{collectionId: 'matchProfiles'}],
      select: {fields: [{fieldPath: 'answers'}]}, orderBy: [{field: {fieldPath: 'updatedAt'}, direction: 'DESCENDING'}], limit: MAX_CANDIDATES + 1}});
    const others = rows.filter(row => row.document)
      .map(({document}) => ({id: document.name.split('/').pop(), answers: plain(document.fields?.answers) ?? {}}))
      .filter(other => other.id !== uid && Object.keys(other.answers).length > 0).slice(0, MAX_CANDIDATES);
    const ranked = rank(subject, others);
    const pairs = ranked.matches.map(match => ({people: [uid, match.candidateId].sort(), match}));
    if (!pairs.length) return {matches: 0, changed: 0};

    const nameOf = ({people}) => `${gateway.root}/matches/${people.join('_')}`;
    const existing = new Map((await admin(gateway, token, 'batchGet', {documents: pairs.map(nameOf), mask: {fieldPaths: COMPARED}}))
      .filter(row => row.found).map(row => [row.found.name, {updateTime: row.found.updateTime, fields: row.found.fields ?? {}}]));
    const changed = pairs.filter(pair => {
      const before = existing.get(nameOf(pair));
      return !before || !(ended(before.fields) || sameScore(before.fields, ranked, pair.match));
    });
    // A Connection that one of the two ended also ends the updates and any new Match, whichever way they had connected.
    const known = changed.map(({people}) => `${gateway.root}/connections/${people.join('_')}`);
    const closed = new Set(known.length ? (await admin(gateway, token, 'batchGet', {documents: known, mask: {fieldPaths: ['status']}}))
      .filter(row => row.found && row.found.fields?.status?.stringValue !== 'active').map(row => row.found.name.split('/').pop()) : []);
    const writes = [];
    for (const pair of changed) {
      if (closed.has(pair.people.join('_'))) continue;
      const name = nameOf(pair), before = existing.get(name), [uidA, uidB] = pair.people;
      const fields = scoreFields(ranked, pair.match);
      if (!before) {
        writes.push({update: {name, fields: {...storedFields({matchId: `${uidA}_${uidB}`, uidA, uidB, status: 'match', statusA: 'none', statusB: 'none'}), ...fields}},
          updateTransforms: ['createdAt', 'updatedAt'].map(fieldPath => ({fieldPath, setToServerValue: 'REQUEST_TIME'})), currentDocument: {exists: false}});
      } else {
        writes.push({update: {name, fields}, updateMask: {fieldPaths: SCORE_FIELDS}, currentDocument: {updateTime: before.updateTime}});
      }
    }
    if (writes.length) {
      // Each write stands alone: the other student may create the same Match at this moment.
      const {status} = await admin(gateway, token, 'batchWrite', {writes});
      if (status.some(({code}) => code && !SETTLED.includes(code))) fail(503, 'database-unavailable');
    }
    return {matches: pairs.length, changed: writes.length};
  }

  return {async fetch(request, env) {
    try {
      const url = new URL(request.url);
      if (url.pathname !== MATCHES_PATH || url.search) fail(404, 'not-found');
      if (request.method !== 'POST') fail(405, 'method-not-allowed');
      const gateway = firebaseGateway(request, env);
      const uid = claimedUid(gateway.authorization);
      const data = await jsonBody(request, 64);
      if (data === null || typeof data !== 'object' || Array.isArray(data) || Object.keys(data).length) fail(400, 'invalid-request');
      return json({status: 'ok', ...await refresh(gateway, env, uid)});
    } catch (error) {
      if (error instanceof RequestError) return json({error: error.message}, error.status);
      return json({error: 'service-unavailable'}, 503);
    }
  }};
}
module.exports = {createMatchWorker, MATCHES_PATH};
