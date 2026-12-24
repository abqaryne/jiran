const {retentionCutoff, cleanupClosedHouseholds, createHouseholdCleanupStore} = require('../../worker/household-cleanup');

const now = new Date('2026-12-06T12:30:00Z');
const doc = (name, status = 'closed', closedAt = '2026-06-06T12:30:00Z') => ({name, updateTime: 'version',
  fields: {status: {stringValue: status}, closedAt: {timestampValue: closedAt}, memberUids: {arrayValue: {values: []}}}});

test.each([
  ['2026-12-06T12:30:00Z', '2026-06-06T12:30:00.000Z'],
  ['2026-08-31T12:30:00Z', '2026-02-28T12:30:00.000Z'],
  ['2024-08-31T12:30:00Z', '2024-02-29T12:30:00.000Z'],
  ['2026-01-31T00:00:00Z', '2025-07-31T00:00:00.000Z'],
])('six calendar months %s', (input, expected) => {
  expect(retentionCutoff(new Date(input)).toISOString()).toBe(expected);
});

function fixture() {
  const documents = new Map([
    ['households/old', doc('households/old')],
    ['households/active', doc('households/active', 'active')],
    ['households/recent', doc('households/recent', 'closed', '2026-06-06T12:30:00.001Z')],
    ['expenses/e1', doc('expenses/e1')], ['chores/c1', doc('chores/c1')],
    ['households/old/balanceHistory/leaver', doc('households/old/balanceHistory/leaver')],
    ['households/old/missing/parent/deep/child', doc('households/old/missing/parent/deep/child')],
  ]);
  const removed = [];
  const store = {
    expired: jest.fn(async () => [...documents.values()].filter(d => d.name.split('/').length === 2 && d.name.startsWith('households/'))),
    getDocument: jest.fn(async name => documents.get(name)),
    linked: jest.fn(async collection => [...documents.values()].filter(d => d.name.startsWith(collection + '/')).slice(0, 1)),
    async *children(name) {
      if (name === 'households/old') {
        const history = documents.get(name + '/balanceHistory/leaver');
        if (history) yield history;
        yield {name: name + '/missing/parent'};
      }
      if (name === 'households/old/missing/parent') {
        const child = documents.get(name + '/deep/child');
        if (child) yield child;
      }
    },
    clearMembership: jest.fn(async () => false),
    deleteDocument: jest.fn(async d => { documents.delete(d.name); removed.push(d.name); }),
  };
  return {store, documents, removed};
}

test('inclusive cutoff, top-level linked data, nested history and missing intermediate docs; parent last', async () => {
  const {store, documents, removed} = fixture();
  expect(await cleanupClosedHouseholds(store, {now})).toEqual({deletedDocuments: 5, deletedHouseholds: 1, incomplete: false});
  expect(removed.at(-1)).toBe('households/old');
  expect([...documents.keys()]).toEqual(['households/active', 'households/recent']);
  expect(store.expired).toHaveBeenCalledWith(new Date('2026-06-06T12:30:00Z'), 25);
  expect((await cleanupClosedHouseholds(store, {now})).deletedDocuments).toBe(0);
});

test('bounded run resumes partial deletion without orphaning descendants', async () => {
  const {store, documents} = fixture();
  expect(await cleanupClosedHouseholds(store, {now, maxDeletes: 2})).toEqual({deletedDocuments: 2, deletedHouseholds: 0, incomplete: true});
  expect(documents.has('households/old')).toBe(true);
  expect((await cleanupClosedHouseholds(store, {now})).deletedHouseholds).toBe(1);
});

test('failure stops deletion and preserves parent for retry', async () => {
  const {store, documents} = fixture();
  store.deleteDocument.mockRejectedValueOnce(new Error('quota'));
  await expect(cleanupClosedHouseholds(store, {now})).rejects.toThrow('quota');
  expect(documents.has('households/old')).toBe(true);
  expect((await cleanupClosedHouseholds(store, {now})).deletedHouseholds).toBe(1);
});

test('invalid date and budget rejected', async () => {
  expect(() => retentionCutoff(new Date('invalid'))).toThrow();
  await expect(cleanupClosedHouseholds({}, {maxDeletes: 0})).rejects.toThrow();
});

test('REST adapter uses compound cutoff query and precondition deletes', async () => {
  const fetchImpl = jest.fn(async () => Response.json([]));
  const store = createHouseholdCleanupStore({projectId: 'demo-jiran', accessToken: 'fake', emulatorHost: '127.0.0.1:8080', fetchImpl});
  await store.expired(retentionCutoff(now), 25);
  const query = JSON.parse(fetchImpl.mock.calls[0][1].body).structuredQuery;
  expect(query.where.compositeFilter.filters[1].fieldFilter).toEqual({field: {fieldPath: 'closedAt'},
    op: 'LESS_THAN_OR_EQUAL', value: {timestampValue: '2026-06-06T12:30:00.000Z'}});
  const name = 'projects/demo-jiran/databases/(default)/documents/households/old';
  await store.deleteDocument({name, updateTime: '2026-01-01T00:00:00Z'});
  expect(fetchImpl.mock.calls[1][0]).toContain(':commit');
  expect(JSON.parse(fetchImpl.mock.calls[1][1].body).writes).toEqual([
    {delete: name, currentDocument: {updateTime: '2026-01-01T00:00:00Z'}},
  ]);
  expect(() => createHouseholdCleanupStore({projectId: 'jiran-mad', accessToken: 'fake', emulatorHost: '127.0.0.1:8080'})).toThrow();
});

test('REST descendant enumeration follows both pagination tokens with showMissing', async () => {
  const name = 'projects/demo-jiran/databases/(default)/documents/households/old';
  const replies = [{collectionIds: ['one'], nextPageToken: 'collections2'},
    {documents: [{name: name + '/one/a'}], nextPageToken: 'docs2'},
    {documents: [{name: name + '/one/b'}]}, {collectionIds: ['two']},
    {documents: [{name: name + '/two/a'}]}];
  const fetchImpl = jest.fn(async () => Response.json(replies.shift()));
  const store = createHouseholdCleanupStore({projectId: 'demo-jiran', accessToken: 'fake', fetchImpl});
  const children = [];
  for await (const child of store.children(name)) children.push(child);
  expect(children).toHaveLength(3);
  expect(fetchImpl.mock.calls[2][0]).toContain('showMissing=true&pageToken=docs2');
  expect(JSON.parse(fetchImpl.mock.calls[3][1].body).pageToken).toBe('collections2');
});

test('membership moved to a new Household is not deleted', async () => {
  const fetchImpl = jest.fn(async () => Response.json({fields: {householdId: {stringValue: 'new'}}}));
  const store = createHouseholdCleanupStore({projectId: 'demo-jiran', accessToken: 'fake', fetchImpl});
  expect(await store.clearMembership('student', 'old')).toBe(false);
  expect(fetchImpl).toHaveBeenCalledTimes(1);
});

describe('document names chosen by a student', () => {
  const root = 'projects/demo-jiran/databases/(default)/documents';
  const store = fetchImpl => createHouseholdCleanupStore({projectId: 'demo-jiran', accessToken: 'fake', fetchImpl});

  test.each(['..\\users\\victim', '%2e%2e%5cusers', 'a?b', 'a#b', 'a:listCollectionIds', 'a b'])(
    'ID %s never leaves its own collection', async id => {
      const urls = [];
      const name = `${root}/expenses/${id}`;
      const db = store(async url => { urls.push(new URL(url)); return Response.json({collectionIds: ['sub']}); });
      await db.getDocument(name);
      for await (const child of db.children(name)) expect(child).toBeUndefined();
      expect(urls).toHaveLength(3);
      for (const url of urls) {
        expect(url.search.replace('?pageSize=50&showMissing=true', '')).toBe('');
        expect(url.hash).toBe('');
        expect(url.pathname.startsWith(`/v1/${root}/expenses/${encodeURIComponent(id)}`)).toBe(true);
      }
    });
  test('a child outside its parent stops the deletion', async () => {
    const replies = [{collectionIds: ['private']}, {documents: [{name: `${root}/users/victim/private/profile`, updateTime: 'v'}]}];
    const db = store(async () => Response.json(replies.shift()));
    await expect(db.children(`${root}/expenses/e1`).next()).rejects.toThrow('Unscoped document');
  });
});

test('one Household that fails does not block the others, and the run still reports it', async () => {
  const {store, documents} = fixture();
  documents.set('households/a-broken', doc('households/a-broken'));
  const order = [doc('households/a-broken'), doc('households/old')];
  store.expired.mockResolvedValue(order);
  const read = store.getDocument.getMockImplementation();
  store.getDocument.mockImplementation(async name => { if (name.endsWith('a-broken')) throw new Error('broken'); return read(name); });
  await expect(cleanupClosedHouseholds(store, {now})).rejects.toThrow('broken');
  expect(documents.has('households/old')).toBe(false);
  expect(documents.has('households/a-broken')).toBe(true);
});
