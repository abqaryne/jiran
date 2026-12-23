'use strict';
const {advance, runReminders} = require('../../worker/chore-reminders');

const now = new Date('2026-04-03T00:00:00Z');
const dueDate = new Date('2026-04-02T16:00:00Z');
const base = {currentUid: 'A', frequency: 'weekly', rotation: ['A', 'B', 'C'], done: false, dueDate};

test.each([['daily', 1], ['weekly', 7], ['biweekly', 14]])('%s wraps without skipping', (frequency, days) => {
  const next = advance({...base, frequency, currentUid: 'C'}, base.rotation,
    new Date('2026-04-03T16:00:00Z'));
  expect(next.currentUid).toBe('A');
  expect(next.dueDate.getTime()).toBe(dueDate.getTime() + days * 86400000);
});

test('a leaver is replaced once and the joiner goes last', () => {
  const next = advance(base, ['D', 'C', 'B'], new Date('2026-04-03T16:00:00Z'));
  expect(next.currentUid).toBe('B');
  expect(next.rotation).toEqual(['B', 'C', 'D']);
});

test('a completed turn becomes actionable on its due day in Malaysia', () => {
  const finished = {...base, done: true};
  expect(advance(finished, base.rotation, new Date(dueDate.getTime() - 1)).done).toBe(true);
  expect(advance(finished, base.rotation, dueDate).done).toBe(false);
});

function fixture({closed, stale, duplicate} = {}) {
  const root = 'projects/jiran-mad/databases/(default)/documents';
  const roster = {arrayValue: {values: [{stringValue: 'A'}]}};
  const home = {name: root + '/households/h', fields: {
    memberUids: roster, status: {stringValue: closed ? 'closed' : 'active'}}};
  const doc = {name: root + '/chores/c', updateTime: 'first', fields: {
    choreId: {stringValue: 'c'}, householdId: {stringValue: 'h'}, frequency: {stringValue: 'daily'},
    rotation: roster, currentUid: {stringValue: 'A'}, done: {booleanValue: false},
    dueDate: {timestampValue: dueDate.toISOString()}, task: {stringValue: 'Private task'}}};
  const request = jest.fn(async (url, init) => {
    if (url.endsWith(':runQuery')) return Response.json([{document: doc}]);
    if (url.endsWith(':batchGet')) return Response.json([{transaction: 'tx', found: home},
      {found: {...doc, updateTime: stale ? 'changed' : 'first'}}]);
    if (url.endsWith(':rollback')) return Response.json({});
    if (url.endsWith(':commit')) {
      const {transaction, writes} = JSON.parse(init.body);
      expect(transaction).toBe('tx');
      expect(writes.at(-1).currentDocument.exists).toBe(false);
      expect(writes.at(-1).update.fields.recipientUid.stringValue).toBe('A');
      return Response.json({}, {status: duplicate ? 409 : 200});
    }
    if (url.endsWith('/users/A/fcmTokens')) {
      return Response.json({documents: [{fields: {token: {stringValue: 'test-device'}}}]});
    }
    expect(url).toBe('https://fcm.googleapis.com/v1/projects/jiran-mad/messages:send');
    const {message} = JSON.parse(init.body);
    expect(message.token).toBe('test-device');
    expect(message.data).toEqual({type: 'chore_reminder', targetId: 'c'});
    expect(init.body).not.toContain('Private task');
    return Response.json({});
  });
  return {project: 'jiran-mad', token: 'mock', now, request};
}

test('sends a minimal data message only after the notification commits', async () => {
  expect(await runReminders(fixture())).toEqual({advanced: 0, notified: 1, sent: 1});
});
test.each(['closed', 'stale', 'duplicate'])('no delivery for %s turn', async flag => {
  const result = await runReminders(fixture({[flag]: true}));
  expect(result.sent).toBe(0);
  expect(result.notified).toBe(0);
});
test('no reminder before 08:00 MYT', async () => {
  const options = fixture();
  options.now = new Date(now.getTime() - 1);
  expect((await runReminders(options)).sent).toBe(0);
});
