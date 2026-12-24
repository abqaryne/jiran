'use strict';
const {createAdminTokens} = require('./admin-token');
const CRON = '0 * * * *';
// One OAuth request, cursor read, query and cursor write leave 46 subrequests.
// Eight chores use at most 3 requests each before pushes. Reserve two pushes per chore.
const PAGE = 8;
const PUSH_LIMIT = 2;

function createChoreSchedule({tokens = createAdminTokens({messaging: true}), request = fetch} = {}) {
  return async (env, now) => {
    if (env.MODE !== 'production' || env.FIREBASE_PROJECT_ID !== 'jiran-mad') {
      throw new Error('Chore schedule is production only');
    }
    return runReminders({project: env.FIREBASE_PROJECT_ID, token: await tokens.get(env), now, request});
  };
}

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
    const response = await request(host + '/v1/' + root + path, {headers, redirect: 'manual',
      method: body ? 'POST' : 'GET', body: body ? JSON.stringify(body) : undefined});
    if (response.status === 404 && !body) return null;
    if (response.status === 409 || response.status === 412) return null;
    if (!response.ok) throw new Error('Firestore reminder request failed: ' + response.status);
    return response.json();
  }
  const day = localDay(now);
  const cursorPath = '/workerState/choreReminders';
  const cursor = await api(cursorPath);
  const after = cursor?.fields?.after?.arrayValue?.values;
  const due = await api(':runQuery', {structuredQuery: {from: [{collectionId: 'chores'}],
    where: {fieldFilter: {field: {fieldPath: 'dueDate'}, op: 'LESS_THAN', value: time(start(day + 1))}},
    orderBy: ['dueDate', '__name__'].map(fieldPath => ({field: {fieldPath}, direction: 'ASCENDING'})),
    ...(after?.length ? {startAt: {values: after, before: false}} : {}), limit: PAGE + 1}});
  const stats = {advanced: 0, notified: 0, sent: 0, retired: 0, failed: 0};
  const page = due.map(row => row.document).filter(Boolean);
  const docs = page.slice(0, PAGE);
  for (const doc of docs) {
    try {
      await processChore(doc);
    } catch {
      stats.failed++; // No task text, tokens or member identifiers in logs.
    }
  }
  // Advance even past failed, stale and already-notified entries. Wrap at the end.
  if (page.length > PAGE || after?.length) {
    const last = docs.at(-1);
    const values = page.length > PAGE ? [last.fields.dueDate, {referenceValue: last.name}] : [];
    const saved = await api(':commit', {writes: [{update: {name: root + cursorPath,
      fields: {after: {arrayValue: {values}}}}, currentDocument: cursor
        ? {updateTime: cursor.updateTime} : {exists: false}}]});
    if (!saved) throw new Error('Reminder cursor changed');
  }
  return stats;

  async function processChore(doc) {
    const f = doc.fields;
    const choreId = f.choreId?.stringValue;
    const householdId = f.householdId?.stringValue;
    if (!id(choreId) || !id(householdId) || doc.name !== root + '/chores/' + choreId) throw new Error('Invalid chore');
    const homeName = root + '/households/' + householdId;
    const read = await api(':batchGet', {documents: [doc.name, homeName], newTransaction: {readWrite: {}}});
    if (!read) return;
    const transaction = read.find(item => item.transaction)?.transaction;
    if (!transaction) throw new Error('Missing reminder transaction');
    const home = read.find(item => item.found?.name === homeName)?.found;
    const current = read.find(item => item.found?.name === doc.name)?.found;
    if (home?.fields?.status?.stringValue === 'closed' && current?.updateTime === doc.updateTime) {
      // Preserve history for members and retention cleanup, but remove the dueDate index entry.
      const archived = await api(':commit', {transaction, writes: [{update: {name: doc.name,
        fields: {closedDueDate: f.dueDate}}, updateMask: {fieldPaths: ['closedDueDate', 'dueDate']},
        currentDocument: {updateTime: doc.updateTime}}]});
      if (archived) stats.retired++;
      return;
    }
    if (home?.fields?.status?.stringValue !== 'active' || current?.updateTime !== doc.updateTime) {
      await api(':rollback', {transaction});
      return;
    }
    let chore, next;
    try {
      chore = {currentUid: f.currentUid.stringValue, frequency: f.frequency.stringValue,
        rotation: users(f.rotation), dueDate: new Date(f.dueDate.timestampValue), done: f.done.booleanValue};
      next = advance(chore, users(home.fields.memberUids), now);
    } catch (error) {
      await api(':rollback', {transaction});
      throw error;
    }
    const uid = next.currentUid;
    const changed = chore.done !== next.done || chore.currentUid !== uid ||
      localDay(chore.dueDate) !== localDay(next.dueDate) || chore.rotation.join() !== next.rotation.join();
    const notify = localDay(next.dueDate) === day && now.getTime() >= start(day).getTime() + 8 * 3600000;
    if (!changed && !notify) {
      await api(':rollback', {transaction});
      return;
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
    if (!await api(':commit', {transaction, writes})) return;
    if (changed) stats.advanced++;
    if (!notify) return;
    stats.notified++;
    if (local) return;
    const devices = await api('/users/' + uid + '/fcmTokens');
    for (const device of (devices?.documents || []).slice(0, PUSH_LIMIT)) {
      const address = device.fields.token?.stringValue;
      if (!address) continue;
      const response = await request('https://fcm.googleapis.com/v1/projects/jiran-mad/messages:send',
        {method: 'POST', headers, redirect: 'manual', body: JSON.stringify({
          message: {token: address, data, android: {priority: 'HIGH', ttl: '3600s'}}})});
      if (response.ok) stats.sent++;
      else console.warn('Chore delivery failed', response.status);
    }
  }
}
module.exports = {advance, runReminders, createChoreSchedule, CRON};
