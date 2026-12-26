'use strict';
const {RequestError, fail, json, boundedBytes, firebaseGateway, jsonBody} = require('./http');
const {createAdminTokens} = require('./admin-token');
const {createTokenVerifier, readEmulatorToken, AuthError} = require('./firebase-token');
const {generateInviteCode} = require('./household-lifecycle');

const GROUPS_PATH = '/groups';
// Same limits as GroupRules in the app.
const MIN_SIZE = 2;
const MAX_SIZE = 8;
const NAME_LIMIT = 60;
const CODE_VALID_MS = 7 * 24 * 60 * 60 * 1000;
const MAX_REQUESTS = 50; // Open join requests in one Group: keeps the document small.
const ATTEMPTS = 5; // At most 6 database calls each: under the 50 of one free Worker request.
const ID = /^[A-Za-z0-9_-]{1,128}$/;
const FIELDS = {create: 'action,maxMembers,name', newCode: 'action,groupId', join: 'action,code',
  answer: 'accept,action,groupId,uid', leave: 'action,groupId'};

const text = stringValue => ({stringValue});
const list = values => ({arrayValue: {values}});
const map = fields => ({mapValue: {fields}});
const time = ms => ({timestampValue: new Date(ms).toISOString()});
const items = field => field?.arrayValue?.values ?? [];
const members = group => items(group.memberUids).map(value => value.stringValue);
const uidOf = entry => entry.mapValue?.fields?.uid?.stringValue;
const without = (field, uid) => items(field).filter(entry => uidOf(entry) !== uid);
const status = group => group.status?.stringValue;
const expired = (group, now) => !(Date.parse(group.inviteExpiresAt?.timestampValue) > now);

/** Any change of the people voids every acceptance and price; the app then starts from the default split again. */
const reset = {roomSplit: list([]), splitOption: text('room_type'), acceptedBy: list([])};

function valid(command) {
  if (command === null || typeof command !== 'object' || !Object.hasOwn(FIELDS, command.action)
      || Object.keys(command).sort().join() !== FIELDS[command.action]) return false;
  const {action, name, maxMembers, code, groupId, uid, accept} = command;
  if (action === 'create') {
    return typeof name === 'string' && name.trim().length <= NAME_LIMIT
      && Number.isInteger(maxMembers) && maxMembers >= MIN_SIZE && maxMembers <= MAX_SIZE;
  }
  if (action === 'join') return typeof code === 'string' && /^[A-Z0-9]{6}$/.test(code);
  return typeof groupId === 'string' && ID.test(groupId)
    && (action !== 'answer' || (typeof uid === 'string' && ID.test(uid) && typeof accept === 'boolean'));
}

/**
 * E9.2 (FR3.3): POST /groups {action, ...}. The server alone decides who is in a Group: Rules cannot check that a student
 * is in one Group at a time, look up a code, or reset everybody's acceptance. The caller's token is verified first; then
 * each action reads and writes in one Firestore transaction with the admin token, so two answers cannot overfill a Group.
 */
function createGroupWorker({fetchImpl = (...args) => globalThis.fetch(...args),
  adminTokens = createAdminTokens({fetchImpl}), verifier = createTokenVerifier({fetchImpl}), now = Date.now,
  // A random wait, longer each time, so that people who met once do not meet again.
  pause = attempt => new Promise(done => setTimeout(done, attempt * (50 + Math.random() * 200))),
  newCode = generateInviteCode, newId = () => crypto.randomUUID().replaceAll('-', '')} = {}) {

  function database({base, root}, token) {
    async function call(path, body) {
      let response;
      try {
        response = await fetchImpl(base + path, {method: 'POST', redirect: 'manual', signal: AbortSignal.timeout(10000),
          headers: {authorization: `Bearer ${token}`, 'content-type': 'application/json'}, body: JSON.stringify(body)});
      } catch { fail(503, 'database-unavailable'); }
      if (response.status === 409) return null; // Another change was first: the transaction is over.
      if (!response.ok) fail(503, 'database-unavailable');
      return JSON.parse(new TextDecoder().decode(await boundedBytes(response.body, 512 * 1024, AbortSignal.timeout(10000))));
    }
    class Lost extends Error {}
    const must = value => { if (value === null) throw new Lost(); return value; };

    return async work => {
      for (let attempt = 0; attempt < ATTEMPTS; attempt++) {
        if (attempt) await pause(attempt);
        const {transaction} = must(await call(':beginTransaction', {options: {readWrite: {}}}));
        const writes = [];
        const find = async (fieldPath, op, value) => must(await call(':runQuery', {transaction, structuredQuery: {
          from: [{collectionId: 'groups'}], where: {fieldFilter: {field: {fieldPath}, op, value: text(value)}}, limit: 200}}))
          .filter(row => row.document).map(({document}) => ({id: document.name.split('/').at(-1), ...document.fields}));
        try {
          const answer = await work({
            withMember: uid => find('memberUids', 'ARRAY_CONTAINS', uid),
            withCode: code => find('inviteCode', 'EQUAL', code),
            get: async id => {
              const [row] = must(await call(':batchGet', {transaction, documents: [`${root}/groups/${id}`]}));
              return row.found?.fields ?? null;
            },
            create: (id, fields) => writes.push({update: {name: `${root}/groups/${id}`, fields}, currentDocument: {exists: false},
              updateTransforms: ['createdAt', 'updatedAt'].map(fieldPath => ({fieldPath, setToServerValue: 'REQUEST_TIME'}))}),
            update: (id, fields) => writes.push({update: {name: `${root}/groups/${id}`, fields},
              updateMask: {fieldPaths: Object.keys(fields)}, currentDocument: {exists: true},
              updateTransforms: [{fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'}]}),
          });
          must(await call(':commit', {transaction, writes}));
          return answer;
        } catch (error) {
          if (error instanceof Lost) continue;
          await call(':rollback', {transaction}).catch(() => {}); // Frees the documents for the next caller.
          throw error;
        }
      }
      return fail(409, 'try-again');
    };
  }

  /** Refuses a student who is in a Group. Their own Group of one with an unused, expired code dissolves (E9.2). */
  async function mustBeFree(db, uid) {
    for (const {id, ...group} of await db.withMember(uid)) {
      if (status(group) === 'dissolved') continue;
      if (members(group).length > 1 || !expired(group, now()) || items(group.joinRequests).length) fail(409, 'already-in-group');
      db.update(id, {status: text('dissolved')});
    }
  }
  async function freshCode(db) {
    for (let attempt = 0; attempt < 5; attempt++) {
      const code = newCode();
      if (!(await db.withCode(code)).length) return {inviteCode: code, inviteExpiresAt: new Date(now() + CODE_VALID_MS).toISOString()};
    }
    return fail(503, 'service-unavailable');
  }
  const stored = code => ({inviteCode: text(code.inviteCode), inviteExpiresAt: {timestampValue: code.inviteExpiresAt}});
  /** A Group the caller is in, or a refusal that does not say whether it exists. */
  async function own(db, groupId, uid) {
    const group = await db.get(groupId);
    if (!group || !members(group).includes(uid) || status(group) === 'dissolved') fail(403, 'access-denied');
    return group;
  }
  async function asCreator(db, groupId, uid) {
    const group = await own(db, groupId, uid);
    if (group.createdByUid?.stringValue !== uid) fail(403, 'access-denied');
    if (status(group) !== 'forming') fail(409, 'group-confirmed');
    return group;
  }

  const actions = {
    async create(db, uid, {name, maxMembers}) {
      await mustBeFree(db, uid);
      const groupId = newId(), code = await freshCode(db);
      db.create(groupId, {groupId: text(groupId), createdByUid: text(uid), memberUids: list([text(uid)]),
        maxMembers: {integerValue: String(maxMembers)}, ...(name.trim() ? {name: text(name.trim())} : {}), ...stored(code),
        joinRequests: list([]), ...reset, memberStatus: list([map({uid: text(uid), status: text('not_sure'), note: text('')})]),
        checklist: map({contractChecked: {booleanValue: false}, depositDiscussed: {booleanValue: false}}), status: text('forming')});
      return {groupId, ...code};
    },
    async newCode(db, uid, {groupId}) {
      await asCreator(db, groupId, uid);
      const code = await freshCode(db);
      db.update(groupId, stored(code));
      return {groupId, ...code};
    },
    async join(db, uid, {code}) {
      const found = (await db.withCode(code)).filter(group => status(group) === 'forming');
      if (!found.length) fail(404, 'wrong-code');
      const {id, ...group} = found.find(candidate => !expired(candidate, now())) ?? fail(409, 'code-expired');
      if (members(group).includes(uid)) fail(409, 'already-in-group');
      await mustBeFree(db, uid);
      if (members(group).length >= Number(group.maxMembers?.integerValue)) fail(409, 'group-full');
      const answer = {groupId: id, createdByUid: group.createdByUid?.stringValue};
      const requests = items(group.joinRequests);
      if (requests.some(entry => uidOf(entry) === uid)) return answer;
      if (requests.length >= MAX_REQUESTS) fail(409, 'too-many-join-requests');
      db.update(id, {joinRequests: list([...requests, map({uid: text(uid), requestedAt: time(now())})])});
      return answer;
    },
    async answer(db, uid, {groupId, uid: student, accept}) {
      const group = await asCreator(db, groupId, uid);
      if (!items(group.joinRequests).some(entry => uidOf(entry) === student)) fail(409, 'no-such-request');
      const people = members(group);
      const change = {joinRequests: list(without(group.joinRequests, student))};
      if (accept) {
        if (people.length >= Number(group.maxMembers?.integerValue)) fail(409, 'group-full');
        await mustBeFree(db, student);
        Object.assign(change, reset, {memberUids: list([...people, student].map(text)), memberStatus: list([
          ...without(group.memberStatus, student), map({uid: text(student), status: text('not_sure'), note: text('')})])});
      }
      db.update(groupId, change);
      return {groupId};
    },
    async leave(db, uid, {groupId}) {
      const group = await own(db, groupId, uid);
      const left = members(group).filter(member => member !== uid);
      const checklist = {...group.checklist?.mapValue?.fields};
      if (checklist.signerUid?.stringValue === uid) delete checklist.signerUid;
      const dissolved = left.length < MIN_SIZE;
      db.update(groupId, {...reset, memberUids: list(left.map(text)), memberStatus: list(without(group.memberStatus, uid)),
        checklist: map(checklist), status: text(dissolved ? 'dissolved' : 'forming'),
        // The member who joined first answers the join requests from now on.
        ...(left.length && group.createdByUid?.stringValue === uid ? {createdByUid: text(left[0])} : {})});
      return {groupId, dissolved};
    },
  };

  return {async fetch(request, env) {
    try {
      const url = new URL(request.url);
      if (url.pathname !== GROUPS_PATH || url.search) fail(404, 'not-found');
      if (request.method !== 'POST') fail(405, 'method-not-allowed');
      const gateway = firebaseGateway(request, env);
      const {uid} = gateway.local ? readEmulatorToken(gateway.authorization)
        : await verifier.verify(gateway.authorization, env.FIREBASE_PROJECT_ID);
      const command = await jsonBody(request, 1024);
      if (!valid(command)) fail(400, 'invalid-request');
      if (!gateway.local) {
        if (!env.GROUP_LIMITER) fail(503, 'service-unavailable');
        // Guessing codes has its own limit, so it cannot block the other actions.
        const key = `${command.action === 'join' ? 'join' : 'change'}:${uid}`;
        if ((await env.GROUP_LIMITER.limit({key})).success !== true) fail(429, 'too-many-requests');
      }
      const run = database(gateway, gateway.local ? 'owner' : await adminTokens.get(env));
      return json(await run(db => actions[command.action](db, uid, command)));
    } catch (error) {
      if (error instanceof RequestError || error instanceof AuthError) return json({error: error.message}, error.status);
      return json({error: 'service-unavailable'}, 503);
    }
  }};
}
module.exports = {createGroupWorker, GROUPS_PATH};
