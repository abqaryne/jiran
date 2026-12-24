'use strict';
const {createAdminTokens} = require('./admin-token');
const {createTokenVerifier, readEmulatorToken, AuthError} = require('./firebase-token');
const {firebaseGateway, jsonBody, RequestError} = require('./http');
const tokens = createAdminTokens();
const verifier = createTokenVerifier();
const RULES_PATH = /^\/households\/([A-Za-z0-9_-]{1,128})\/rules$/;

const response = status => Response.json({ok: status === 200}, {status, headers: {'cache-control': 'no-store'}});
const str = stringValue => ({stringValue});
const values = field => field.arrayValue.values || [];
const strings = field => values(field).map(v => v.stringValue);
const stamp = fieldPath => ({fieldPath, setToServerValue: 'REQUEST_TIME'});

function apply(rules, members, uid, command) {
  if (!members.includes(uid)) return 403;
  const {action, index, text, expected} = command;
  if (!['add', 'edit', 'remove', 'accept'].includes(action)
      || Object.keys(command).some(k => !['action', 'index', 'text', 'expected'].includes(k))) return 400;
  if (action === 'add' || action === 'edit') {
    if (typeof text !== 'string' || !text.trim() || Array.from(text.trim()).length > 200) return 400;
  }
  if (action === 'add') {
    if (rules.length >= 20) return 409;
    rules.push({text: text.trim(), acceptedBy: []});
    return 200;
  }
  if (!Number.isInteger(index) || index < 0 || !rules[index] || rules[index].text !== expected) return 409;
  const rule = rules[index];
  if (action === 'remove') rules.splice(index, 1);
  if (action === 'accept' && !rule.acceptedBy.includes(uid)) rule.acceptedBy.push(uid);
  if (action === 'edit') {
    if (text.trim() === rule.text) return 204;
    rules[index] = {text: text.trim(), acceptedBy: []};
  }
  return 200;
}

async function handle(request, env) {
  try {
    const url = new URL(request.url);
    const path = RULES_PATH.exec(url.pathname);
    if (!path || url.search || request.method !== 'POST') return response(404);
    const {local, authorization, root, base: db} = firebaseGateway(request, env);
    const {uid} = local ? readEmulatorToken(authorization)
      : await verifier.verify(authorization, env.FIREBASE_PROJECT_ID);
    const command = await jsonBody(request, 16384);
    if (!command || typeof command !== 'object' || Array.isArray(command)) return response(400);

    // Separate acceptance quota so an edit burst cannot prevent voting.
    const limiter = env.HOUSE_RULES_LIMITER;
    if (!limiter && !local) return response(503);
    const key = (command.action === 'accept' ? 'accept:' : 'change:') + uid;
    if (limiter && (await limiter.limit({key})).success !== true) return response(429);

    const name = '/households/' + path[1];
    const read = await fetch(db + name, {headers: {authorization}, redirect: 'manual', signal: AbortSignal.timeout(10000)});
    if (!read.ok) return response(403);
    const {fields, updateTime} = await read.json();
    if (!updateTime || fields.status.stringValue !== 'active') return response(403);
    const members = strings(fields.memberUids);
    const rules = values(fields.rules).map(entry => {
      const r = entry.mapValue.fields;
      return {text: r.text.stringValue, acceptedBy: members.filter(id => strings(r.acceptedBy).includes(id))};
    });
    const status = apply(rules, members, uid, command);
    if (status !== 200) return response(status === 204 ? 200 : status);
    const encoded = rules.map(rule => ({mapValue: {fields: {
      text: str(rule.text), acceptedBy: {arrayValue: {values: rule.acceptedBy.map(str)}}}}}));
    const writes = [{update: {name: root + name, fields: {rules: {arrayValue: {values: encoded}}}},
      updateMask: {fieldPaths: ['rules']}, currentDocument: {updateTime}, updateTransforms: [stamp('updatedAt')]}];
    if (command.action === 'edit') {
      for (const member of members) {
        if (member === uid) continue;
        const id = crypto.randomUUID();
        const type = str('rule_change');
        writes.push({update: {name: root + '/notifications/' + id, fields: {
          notificationId: str(id), recipientUid: str(member), type, read: {booleanValue: false},
          title: str('House rules'), body: str('A house rule changed. Review it and accept again.'),
          data: {mapValue: {fields: {type, targetId: str(path[1])}}}}},
        currentDocument: {exists: false}, updateTransforms: [stamp('createdAt')]});
      }
    }
    // Compare-and-set ensures a concurrent leave, close, edit or vote cannot be overwritten.
    const token = local ? 'owner' : await tokens.get(env);
    const result = await fetch(db + ':commit', {method: 'POST', redirect: 'manual', signal: AbortSignal.timeout(10000),
      headers: {authorization: 'Bearer ' + token, 'content-type': 'application/json'}, body: JSON.stringify({writes})});
    if (result.ok) return response(200);
    if ([409, 412].includes(result.status) || (await result.json()).error?.status === 'FAILED_PRECONDITION') {
      return response(409);
    }
    return response(503);
  } catch (error) {
    if (error instanceof AuthError || error instanceof RequestError) return response(error.status);
    return response(503);
  }
}
module.exports = {handle, apply, RULES_PATH};
