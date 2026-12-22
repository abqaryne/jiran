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
    expiredUnitEvaluations: jest.fn(async () => []),
    groupsTargetingEvaluation: jest.fn(async () => []),
    documentRoot: 'projects/demo-jiran/databases/(default)/documents',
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
  expect(await cleanupClosedHouseholds(store, {now})).toEqual({
    deletedDocuments: 5, deletedHouseholds: 1, deletedUnitEvaluations: 0, incomplete: false,
  });
  expect(removed.at(-1)).toBe('households/old');
  expect([...documents.keys()]).toEqual(['households/active', 'households/recent']);
  expect(store.expired).toHaveBeenCalledWith(new Date('2026-06-06T12:30:00Z'), 25);
  expect((await cleanupClosedHouseholds(store, {now})).deletedDocuments).toBe(0);
});

test('bounded run resumes partial deletion without orphaning descendants', async () => {
  const {store, documents} = fixture();
  expect(await cleanupClosedHouseholds(store, {now, maxDeletes: 2})).toEqual({
    deletedDocuments: 2, deletedHouseholds: 0, deletedUnitEvaluations: 0, incomplete: true,
  });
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

test('expired unattached evaluations are deleted while Group-linked and unexpired evaluations remain', async () => {
  const old = '2026-09-22T12:30:00Z';
  const recent = '2026-12-07T12:30:00Z';
  const documents = new Map([
    ['unitEvaluations/expired', {name: 'unitEvaluations/expired', updateTime: 'v1',
      fields: {expiresAt: {timestampValue: old}}}],
    ['unitEvaluations/group-id', {name: 'unitEvaluations/group-id', updateTime: 'v2',
      fields: {expiresAt: {timestampValue: old}, groupId: {stringValue: 'group-one'}}}],
    ['unitEvaluations/target-id', {name: 'unitEvaluations/target-id', updateTime: 'v3',
      fields: {expiresAt: {timestampValue: old}}}],
    ['unitEvaluations/recent', {name: 'unitEvaluations/recent', updateTime: 'v4',
      fields: {expiresAt: {timestampValue: recent}}}],
    ['groups/group-one', {name: 'groups/group-one', updateTime: 'g1', fields: {memberUids: {arrayValue: {values: []}}}}],
    ['groups/target-group', {name: 'groups/target-group', updateTime: 'g2',
      fields: {targetEvalId: {stringValue: 'target-id'}}}],
  ]);
  const store = {
    expired: jest.fn(async () => []),
    expiredUnitEvaluations: jest.fn(async () => [...documents.values()]
      .filter(document => document.name.startsWith('unitEvaluations/'))),
    groupsTargetingEvaluation: jest.fn(async id => [...documents.values()]
      .filter(document => document.name.startsWith('groups/')
        && document.fields.targetEvalId?.stringValue === id)),
    documentRoot: 'projects/demo-jiran/databases/(default)/documents',
    getDocument: jest.fn(async name => documents.get(name.replace(
      'projects/demo-jiran/databases/(default)/documents/', ''))),
    deleteDocument: jest.fn(async document => documents.delete(document.name)),
  };

  const result = await cleanupClosedHouseholds(store, {now});

  expect(result).toEqual({deletedDocuments: 1, deletedHouseholds: 0, deletedUnitEvaluations: 1, incomplete: false});
  expect([...documents.keys()]).toEqual([
    'unitEvaluations/group-id', 'unitEvaluations/target-id', 'unitEvaluations/recent',
    'groups/group-one', 'groups/target-group',
  ]);
  expect(store.getDocument).toHaveBeenCalledWith(
    'projects/demo-jiran/databases/(default)/documents/groups/group-one');
});

test('evaluation cleanup pages past retained Group-linked documents and respects delete budget', async () => {
  const old = '2026-09-22T12:30:00Z';
  const retained = Array.from({length: 25}, (_, index) => ({
    name: `unitEvaluations/retained-${String(index).padStart(2, '0')}`,
    updateTime: `retained-v${index}`,
    fields: {expiresAt: {timestampValue: old}, groupId: {stringValue: 'group-one'}},
  }));
  const later = ['later-expired', 'later-expired-2'].map((id, index) => ({
    name: `unitEvaluations/${id}`, updateTime: `later-v${index}`,
    fields: {expiresAt: {timestampValue: old}},
  }));
  const documents = new Map([
    ...retained.map(document => [document.name, document]),
    ...later.map(document => [document.name, document]),
    ['groups/group-one', {name: 'groups/group-one', updateTime: 'g1'}],
  ]);
  const removed = [];
  const store = {
    expired: jest.fn(async () => []),
    expiredUnitEvaluations: jest.fn(async (_cutoff, _limit, cursor) => cursor ? later : retained),
    groupsTargetingEvaluation: jest.fn(async () => []),
    documentRoot: 'projects/demo-jiran/databases/(default)/documents',
    getDocument: jest.fn(async name => documents.get(name.replace(
      'projects/demo-jiran/databases/(default)/documents/', ''))),
    deleteDocument: jest.fn(async document => {
      documents.delete(document.name);
      removed.push(document.name);
    }),
  };

  const result = await cleanupClosedHouseholds(store, {now, maxDeletes: 1});

  expect(result).toEqual({deletedDocuments: 1, deletedHouseholds: 0, deletedUnitEvaluations: 1, incomplete: true});
  expect(removed).toEqual(['unitEvaluations/later-expired']);
  expect(documents.has('unitEvaluations/later-expired-2')).toBe(true);
  expect(store.expiredUnitEvaluations).toHaveBeenNthCalledWith(1, now, 25, null);
  expect(store.expiredUnitEvaluations).toHaveBeenNthCalledWith(2, now, 25, retained[24]);
});

test('Group targetEvalId protects an expired evaluation from cleanup', async () => {
  const documents = new Map([
    ['unitEvaluations/targeted', {name: 'unitEvaluations/targeted', updateTime: 'v1',
      fields: {expiresAt: {timestampValue: '2026-09-22T12:30:00Z'}}}],
    ['groups/target-group', {name: 'groups/target-group', updateTime: 'g1',
      fields: {targetEvalId: {stringValue: 'targeted'}}}],
  ]);
  const store = {
    expired: jest.fn(async () => []),
    expiredUnitEvaluations: jest.fn(async () => [documents.get('unitEvaluations/targeted')]),
    groupsTargetingEvaluation: jest.fn(async id => [...documents.values()]
      .filter(document => document.name.startsWith('groups/')
        && document.fields.targetEvalId?.stringValue === id)),
    documentRoot: 'projects/demo-jiran/databases/(default)/documents',
    getDocument: jest.fn(async name => documents.get(name.replace(
      'projects/demo-jiran/databases/(default)/documents/', ''))),
    deleteDocument: jest.fn(async document => documents.delete(document.name)),
  };

  const result = await cleanupClosedHouseholds(store, {now});

  expect(result.deletedUnitEvaluations).toBe(0);
  expect(documents.has('unitEvaluations/targeted')).toBe(true);
});

test('evaluation cleanup adapter queries expiresAt and Group targetEvalId', async () => {
  const fetchImpl = jest.fn(async () => Response.json([]));
  const store = createHouseholdCleanupStore({projectId: 'demo-jiran', accessToken: 'fake',
    emulatorHost: '127.0.0.1:8080', fetchImpl});

  await store.expiredUnitEvaluations(now, 25);
  const cursorName = 'projects/demo-jiran/databases/(default)/documents/unitEvaluations/last';
  await store.expiredUnitEvaluations(now, 25, {
    name: cursorName, fields: {expiresAt: {timestampValue: now.toISOString()}},
  });
  await store.groupsTargetingEvaluation('expired-id', 1);

  const expiryQuery = JSON.parse(fetchImpl.mock.calls[0][1].body).structuredQuery;
  expect(expiryQuery.from).toEqual([{collectionId: 'unitEvaluations'}]);
  expect(expiryQuery.where.fieldFilter).toEqual({field: {fieldPath: 'expiresAt'},
    op: 'LESS_THAN_OR_EQUAL', value: {timestampValue: now.toISOString()}});
  expect(expiryQuery.orderBy).toEqual([
    {field: {fieldPath: 'expiresAt'}, direction: 'ASCENDING'},
    {field: {fieldPath: '__name__'}, direction: 'ASCENDING'},
  ]);
  const cursorQuery = JSON.parse(fetchImpl.mock.calls[1][1].body).structuredQuery;
  expect(cursorQuery.startAt).toEqual({values: [
    {timestampValue: now.toISOString()}, {referenceValue: cursorName},
  ], before: false});
  const groupQuery = JSON.parse(fetchImpl.mock.calls[2][1].body).structuredQuery;
  expect(groupQuery.from).toEqual([{collectionId: 'groups'}]);
  expect(groupQuery.where.fieldFilter).toEqual({field: {fieldPath: 'targetEvalId'},
    op: 'EQUAL', value: {stringValue: 'expired-id'}});
});
