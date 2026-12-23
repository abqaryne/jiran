'use strict';

// Kuala Lumpur has a fixed UTC+8 offset. Keep in sync with Android ChoreRotation.
const DAY = 86400000;
const OFFSET = 8 * 3600000;
const localDay = date => Math.floor((date.getTime() + OFFSET) / DAY);
const start = day => new Date(day * DAY - OFFSET);
const id = value => typeof value === 'string' && /^[a-zA-Z0-9_-]{1,128}$/.test(value);

function advance(chore, members, now) {
  const interval = new Map([['daily', 1], ['weekly', 7], ['biweekly', 14]]).get(chore.frequency);
  if (!interval || !members.length || !members.every(id) || !chore.rotation.includes(chore.currentUid)
      || !Number.isFinite(chore.dueDate.getTime())) throw new Error('Invalid rotation');
  const order = chore.rotation.filter(uid => members.includes(uid));
  for (const uid of members) if (!order.includes(uid)) order.push(uid);
  const cursor = chore.rotation.indexOf(chore.currentUid);
  const next = [...chore.rotation.slice(cursor), ...chore.rotation.slice(0, cursor)]
    .find(uid => members.includes(uid)) || order[0];
  const due = localDay(chore.dueDate);
  const missed = Math.max(0, Math.ceil((localDay(now) - due) / interval));
  const turns = members.includes(chore.currentUid) ? missed : Math.max(0, missed - 1);
  return {rotation: order, currentUid: order[(order.indexOf(next) + turns) % order.length],
    dueDate: start(due + missed * interval), done: chore.done && localDay(now) < due};
}

const str = stringValue => ({stringValue});
const time = date => ({timestampValue: date.toISOString()});
const users = field => (field?.arrayValue?.values || []).map(v => v.stringValue);

// Scheduled entry only. The local adapter never contacts FCM.
async function runReminders({project, token, now, request = fetch}) {
  if (!['demo-jiran', 'jiran-mad'].includes(project) || !token) throw new Error('Missing project or token');
  const local = project === 'demo-jiran';
  const host = local ? 'http://127.0.0.1:8080' : 'https://firestore.googleapis.com';
  const root = 'projects/' + project + '/databases/(default)/documents';
  const headers = {authorization: 'Bearer ' + token, 'content-type': 'application/json'};
  async function api(path, body) {
    const response = await request(host + '/v1/' + root + path, {headers, redirect: 'error',
      method: body ? 'POST' : 'GET', body: body ? JSON.stringify(body) : undefined});
    if (response.status === 404 && !body) return null;
    if (response.status === 409 || response.status === 412) return null;
    if (!response.ok) throw new Error('Firestore reminder request failed: ' + response.status);
    return response.json();
  }
  const day = localDay(now);
  const due = await api(':runQuery', {structuredQuery: {from: [{collectionId: 'chores'}],
    where: {fieldFilter: {field: {fieldPath: 'dueDate'}, op: 'LESS_THAN', value: time(start(day + 1))}}}});
  const stats = {advanced: 0, notified: 0, sent: 0};
  for (const {document: doc} of due) {
    if (!doc) continue;
    const f = doc.fields;
    const choreId = f.choreId?.stringValue;
    const householdId = f.householdId?.stringValue;
    if (!id(choreId) || !id(householdId) || doc.name !== root + '/chores/' + choreId) continue;
    const homeName = root + '/households/' + householdId;
    const read = await api(':batchGet', {documents: [doc.name, homeName], newTransaction: {readWrite: {}}});
    if (!read) continue;
    const transaction = read.find(item => item.transaction)?.transaction;
    if (!transaction) throw new Error('Missing reminder transaction');
    const home = read.find(item => item.found?.name === homeName)?.found;
    const current = read.find(item => item.found?.name === doc.name)?.found;
    if (home?.fields.status.stringValue !== 'active' || current?.updateTime !== doc.updateTime) {
      await api(':rollback', {transaction});
      continue;
    }
    const chore = {currentUid: f.currentUid.stringValue, frequency: f.frequency.stringValue,
      rotation: users(f.rotation), dueDate: new Date(f.dueDate.timestampValue), done: f.done.booleanValue};
    const next = advance(chore, users(home.fields.memberUids), now);
    const uid = next.currentUid;
    const changed = chore.done !== next.done || chore.currentUid !== uid ||
      localDay(chore.dueDate) !== localDay(next.dueDate) || chore.rotation.join() !== next.rotation.join();
    const notify = localDay(next.dueDate) === day && now.getTime() >= start(day).getTime() + 8 * 3600000;
    if (!changed && !notify) {
      await api(':rollback', {transaction});
      continue;
    }

    // A concurrent completion or move-out invalidates this commit. Retry on the next tick.
    const writes = [];
    if (changed) {
      const fields = {rotation: {arrayValue: {values: next.rotation.map(str)}}, currentUid: str(uid),
        dueDate: time(next.dueDate), done: {booleanValue: next.done}};
      writes.push({update: {name: doc.name, fields}, updateMask: {fieldPaths: Object.keys(fields)},
        currentDocument: {updateTime: doc.updateTime},
        updateTransforms: [{fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'}]});
    }
    const data = {type: 'chore_reminder', targetId: choreId};
    if (notify) {
      const notificationId = 'chore_' + choreId + '_' + day + '_' + uid;
      const fields = {notificationId: str(notificationId), recipientUid: str(uid), type: str(data.type),
        title: str('Chores'), body: str('It’s your turn today. Open Chores to see what’s due.'),
        read: {booleanValue: false}, createdAt: time(now),
        data: {mapValue: {fields: {type: str(data.type), targetId: str(choreId)}}}};
      writes.push({update: {name: root + '/notifications/' + notificationId, fields},
        currentDocument: {exists: false}});
    }
    if (!await api(':commit', {transaction, writes})) continue;
    if (changed) stats.advanced++;
    if (!notify) continue;
    stats.notified++;
    if (local) continue;
    const devices = await api('/users/' + uid + '/fcmTokens');
    for (const device of devices?.documents || []) {
      const address = device.fields.token?.stringValue;
      if (!address) continue;
      const response = await request('https://fcm.googleapis.com/v1/projects/jiran-mad/messages:send',
        {method: 'POST', headers, redirect: 'error', body: JSON.stringify({
          message: {token: address, data, android: {priority: 'HIGH', ttl: '3600s'}}})});
      if (response.ok) stats.sent++;
      else console.warn('Chore delivery failed', response.status);
    }
  }
  return stats;
}
module.exports = {advance, runReminders};
