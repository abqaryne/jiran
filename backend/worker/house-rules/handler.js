'use strict';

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
    if (typeof text !== 'string' || !text.trim()) return 400;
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

async function handle(request, env, credential) {
  try {
    const url = new URL(request.url);
    const path = /^\/households\/([A-Za-z0-9_-]{1,128})\/rules$/.exec(url.pathname);
    if (!path || url.search || request.method !== 'POST') return response(404);
    const project = env.FIREBASE_PROJECT_ID;
    const local = env.MODE === 'local' && project === 'demo-jiran' &&
      ['localhost', '127.0.0.1'].includes(url.hostname);
    if (!local && !(env.MODE === 'production' && project === 'jiran-mad' && env.FIREBASE_WEB_KEY)) {
      return response(503);
    }
    const authorization = request.headers.get('authorization') || '';
    if (!/^Bearer [A-Za-z0-9_.-]{1,8192}$/.test(authorization)) return response(401);
    if (!request.headers.get('content-type')?.startsWith('application/json')) return response(415);
    const length = Number(request.headers.get('content-length'));
    if (!length || length > 16384) return response(413);
    let command;
    try {
      command = await request.json();
      if (!command || typeof command !== 'object') return response(400);
    } catch { return response(400); }

    // Authenticate with Identity Toolkit. Never accept an actor UID from the request body.
    const auth = local ? 'http://127.0.0.1:9099/identitytoolkit.googleapis.com' : 'https://identitytoolkit.googleapis.com';
    const key = local ? 'fake-key' : env.FIREBASE_WEB_KEY;
    const lookup = await fetch(auth + '/v1/accounts:lookup?key=' + encodeURIComponent(key), {
      method: 'POST', redirect: 'error', headers: {'content-type': 'application/json'},
      body: JSON.stringify({idToken: authorization.slice(7)})});
    if (!lookup.ok) return response(401);
    const user = (await lookup.json()).users?.[0];
    if (!user?.emailVerified || user.disabled || !/^[^@]+@siswa[.]um[.]edu[.]my$/.test(user.email)) return response(403);
    const root = 'projects/' + project + '/databases/(default)/documents';
    const db = (local ? 'http://127.0.0.1:8080' : 'https://firestore.googleapis.com') + '/v1/' + root;
    const name = '/households/' + path[1];
    const read = await fetch(db + name, {headers: {authorization}, redirect: 'error'});
    if (!read.ok) return response(403);
    const {fields, updateTime} = await read.json();
    if (!updateTime || fields.status.stringValue !== 'active') return response(403);
    const members = strings(fields.memberUids);
    const rules = values(fields.rules).map(entry => {
      const r = entry.mapValue.fields;
      return {text: r.text.stringValue, acceptedBy: members.filter(id => strings(r.acceptedBy).includes(id))};
    });
    const status = apply(rules, members, user.localId, command);
    if (status !== 200) return response(status === 204 ? 200 : status);
    const encoded = rules.map(rule => ({mapValue: {fields: {
      text: str(rule.text), acceptedBy: {arrayValue: {values: rule.acceptedBy.map(str)}}}}}));
    const writes = [{update: {name: root + name, fields: {rules: {arrayValue: {values: encoded}}}},
      updateMask: {fieldPaths: ['rules']}, currentDocument: {updateTime}, updateTransforms: [stamp('updatedAt')]}];
    if (command.action === 'edit') {
      for (const member of members) {
        if (member === user.localId) continue;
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
    const token = local ? 'owner' : await credential(env);
    const result = await fetch(db + ':commit', {method: 'POST', redirect: 'error',
      headers: {authorization: 'Bearer ' + token, 'content-type': 'application/json'}, body: JSON.stringify({writes})});
    if (result.ok) return response(200);
    if ([409, 412].includes(result.status) || (await result.json()).error?.status === 'FAILED_PRECONDITION') {
      return response(409);
    }
    return response(503);
  } catch { return response(503); }
}
module.exports = {handle, apply};
