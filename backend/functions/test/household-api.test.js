'use strict';

const {createHouseholdApi} = require('../../worker/household-api');
const {AuthError} = require('../../worker/firebase-token');

const now = new Date('2026-12-25T12:00:00Z');
const localEnv = {MODE: 'local', FIREBASE_PROJECT_ID: 'demo-jiran'};
const prodEnv = {MODE: 'production', FIREBASE_PROJECT_ID: 'jiran-mad'};

function emulatorToken(uid) {
  const sec = Math.floor(Date.now() / 1000);
  const header = Buffer.from(JSON.stringify({alg: 'none'})).toString('base64url');
  const payload = Buffer.from(JSON.stringify({
    sub: uid,
    aud: 'demo-jiran',
    iss: 'https://securetoken.google.com/demo-jiran',
    iat: sec - 60,
    auth_time: sec - 60,
    exp: sec + 3600,
    email: `${uid}@siswa.um.edu.my`,
    email_verified: true,
  })).toString('base64url');
  return `Bearer ${header}.${payload}.`;
}

function jsonResponse(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {'content-type': 'application/json'},
  });
}

test('production rejects unverified or fake token via verifier', async () => {
  const verifier = {
    verify: jest.fn(async () => {
      throw new AuthError(401, 'authentication-required');
    }),
  };
  const api = createHouseholdApi({
    verifier,
    tokens: {get: async () => 'admin-tok'},
    fetchImpl: jest.fn(),
  });
  const req = new Request('https://api.example.com/households/join', {
    method: 'POST',
    headers: {
      authorization: emulatorToken('spoofed'),
      'content-type': 'application/json',
    },
    body: JSON.stringify({inviteCode: 'ABC123'}),
  });
  const res = await api.fetch(req, prodEnv);
  expect(res.status).toBe(401);
  expect(verifier.verify).toHaveBeenCalledTimes(1);
});

test('POST /households/join uses firebaseGateway, jsonBody, and expectedUpdateTime', async () => {
  const calls = [];
  const fetchImpl = jest.fn(async (url, init = {}) => {
    calls.push({url, method: init.method || 'GET', body: init.body ? JSON.parse(init.body) : null});
    if (url.endsWith('/users/u2/private/membership')) {
      return new Response('', {status: 404});
    }
    if (url.endsWith(':runQuery')) {
      return jsonResponse([{
        document: {
          name: 'projects/demo-jiran/databases/(default)/documents/households/h1',
          updateTime: '2026-12-25T10:00:00Z',
          fields: {
            householdId: {stringValue: 'h1'},
            memberUids: {arrayValue: {values: [{stringValue: 'u1'}]}},
            hostUid: {stringValue: 'u1'},
            inviteCode: {stringValue: 'JOIN88'},
            status: {stringValue: 'active'},
            createdAt: {timestampValue: now.toISOString()},
          },
        },
      }]);
    }
    if (url.endsWith(':commit')) {
      return jsonResponse({writeResults: []});
    }
    throw new Error(`Unexpected URL: ${url}`);
  });

  const api = createHouseholdApi({fetchImpl, now: () => now});
  const req = new Request('http://127.0.0.1:8787/households/join', {
    method: 'POST',
    headers: {
      authorization: emulatorToken('u2'),
      'content-type': 'application/json',
    },
    body: JSON.stringify({inviteCode: 'join88'}),
  });

  const res = await api.fetch(req, localEnv);
  expect(res.status).toBe(200);
  const payload = await res.json();
  expect(payload).toEqual({householdId: 'h1', memberUids: ['u1', 'u2']});

  const commitCall = calls.find(c => c.url.endsWith(':commit'));
  expect(commitCall).toBeDefined();
  expect(commitCall.body.writes[0].currentDocument).toEqual({updateTime: '2026-12-25T10:00:00Z'});
});

test('POST /households/{id}/leave uses initial updateTime and vacates leaving member room', async () => {
  const calls = [];
  const fetchImpl = jest.fn(async (url, init = {}) => {
    const body = init.body ? JSON.parse(init.body) : null;
    calls.push({url, method: init.method || 'GET', body});
    if (url.endsWith('/households/h1')) {
      return jsonResponse({
        name: 'projects/demo-jiran/databases/(default)/documents/households/h1',
        updateTime: '2026-12-25T11:00:00Z',
        fields: {
          householdId: {stringValue: 'h1'},
          memberUids: {arrayValue: {values: [{stringValue: 'u1'}, {stringValue: 'u2'}]}},
          hostUid: {stringValue: 'u1'},
          listingId: {stringValue: 'lst1'},
          status: {stringValue: 'active'},
        },
      });
    }
    if (url.endsWith(':runQuery') && body?.structuredQuery?.from?.[0]?.collectionId === 'expenses') {
      return jsonResponse([]);
    }
    if (url.endsWith(':runQuery') && body?.structuredQuery?.from?.[0]?.collectionId === 'rooms') {
      return jsonResponse([{
        document: {
          name: 'projects/demo-jiran/databases/(default)/documents/rooms/r2',
          updateTime: '2026-12-25T09:00:00Z',
          fields: {
            roomId: {stringValue: 'r2'},
            listingId: {stringValue: 'lst1'},
            occupiedByUid: {stringValue: 'u2'},
            status: {stringValue: 'occupied'},
          },
        },
      }]);
    }
    if (url.endsWith('/listings/lst1/private/location')) {
      return jsonResponse({
        updateTime: '2026-12-25T08:00:00Z',
        fields: {
          exactAddress: {stringValue: 'Fictional Unit 1'},
          residentUids: {arrayValue: {values: [{stringValue: 'u1'}, {stringValue: 'u2'}]}},
        },
      });
    }
    if (url.endsWith('/listings/lst1')) {
      return jsonResponse({
        updateTime: '2026-12-25T07:00:00Z',
        fields: {ownerUid: {stringValue: 'u1'}, status: {stringValue: 'active'}},
      });
    }
    if (url.endsWith('/listingRequests/lst1_u2')) {
      return jsonResponse({
        updateTime: '2026-12-25T06:00:00Z',
        fields: {status: {stringValue: 'accepted'}},
      });
    }
    if (url.endsWith(':commit')) {
      return jsonResponse({writeResults: []});
    }
    throw new Error(`Unexpected URL: ${url}`);
  });

  const api = createHouseholdApi({fetchImpl, now: () => now});
  const req = new Request('http://127.0.0.1:8787/households/h1/leave', {
    method: 'POST',
    headers: {
      authorization: emulatorToken('u2'),
      'content-type': 'application/json',
    },
    body: JSON.stringify({}),
  });

  const res = await api.fetch(req, localEnv);
  expect(res.status).toBe(200);
  // Only 1 GET /households/h1 (no second read inside commitLeaveHousehold).
  expect(calls.filter(c => c.url.endsWith('/households/h1'))).toHaveLength(1);
  const commitCall = calls.find(c => c.url.endsWith(':commit'));
  const hhWrite = commitCall.body.writes.find(w => w.update.name.endsWith('/households/h1'));
  expect(hhWrite.currentDocument).toEqual({updateTime: '2026-12-25T11:00:00Z'});
  const roomWrite = commitCall.body.writes.find(w => w.update.name.endsWith('/rooms/r2'));
  expect(roomWrite.update.fields.status.stringValue).toBe('vacant');
  expect(roomWrite.updateMask.fieldPaths).toEqual(['status', 'occupiedByUid', 'movedInAt', 'updatedAt']);
  const locationWrite = commitCall.body.writes.find(w => w.update.name.endsWith('/listings/lst1/private/location'));
  expect(locationWrite.update.fields.residentUids.arrayValue.values).toEqual([{stringValue: 'u1'}]);
  expect(locationWrite.currentDocument).toEqual({updateTime: '2026-12-25T08:00:00Z'});
  const listingWrite = commitCall.body.writes.find(w => w.update.name.endsWith('/listings/lst1'));
  expect(listingWrite.update.fields.ownerUid).toBeUndefined();
  expect(listingWrite.updateMask.fieldPaths).toEqual(['updatedAt']);
  const requestWrite = commitCall.body.writes.find(w => w.update.name.endsWith('/listingRequests/lst1_u2'));
  expect(requestWrite.update.fields.status.stringValue).toBe('cancelled');
  expect(requestWrite.update.fields.updatedAt.timestampValue).toBe(now.toISOString());
  expect(requestWrite.currentDocument).toEqual({updateTime: '2026-12-25T06:00:00Z'});
});

test('Host leave atomically transfers Listing ownership to the successor', async () => {
  const calls = [];
  const fetchImpl = jest.fn(async (url, init = {}) => {
    const body = init.body ? JSON.parse(init.body) : null;
    calls.push({url, body});
    if (url.endsWith('/households/h1')) {
      return jsonResponse({
        updateTime: '2026-12-25T11:00:00Z',
        fields: {
          householdId: {stringValue: 'h1'},
          memberUids: {arrayValue: {values: [{stringValue: 'u1'}, {stringValue: 'u2'}]}},
          hostUid: {stringValue: 'u1'},
          listingId: {stringValue: 'lst1'},
          status: {stringValue: 'active'},
        },
      });
    }
    if (url.endsWith(':runQuery')) return jsonResponse([]);
    if (url.endsWith('/listings/lst1/private/location')) {
      return jsonResponse({
        updateTime: '2026-12-25T08:00:00Z',
        fields: {
          residentUids: {arrayValue: {values: [{stringValue: 'u1'}, {stringValue: 'u2'}]}},
        },
      });
    }
    if (url.endsWith('/listings/lst1')) {
      return jsonResponse({
        updateTime: '2026-12-25T07:00:00Z',
        fields: {ownerUid: {stringValue: 'u1'}, status: {stringValue: 'active'}},
      });
    }
    if (url.includes('/listingRequests/')) return new Response('', {status: 404});
    if (url.endsWith(':commit')) return jsonResponse({writeResults: []});
    throw new Error(`Unexpected URL: ${url}`);
  });

  const api = createHouseholdApi({fetchImpl, now: () => now});
  const req = new Request('http://127.0.0.1:8787/households/h1/leave', {
    method: 'POST',
    headers: {
      authorization: emulatorToken('u1'),
      'content-type': 'application/json',
    },
    body: JSON.stringify({chosenHostUid: 'u2'}),
  });

  const res = await api.fetch(req, localEnv);
  expect(res.status).toBe(200);
  const commitCall = calls.find(c => c.url.endsWith(':commit'));
  const listingWrite = commitCall.body.writes.find(w => w.update.name.endsWith('/listings/lst1'));
  expect(listingWrite.update.fields.ownerUid.stringValue).toBe('u2');
  expect(listingWrite.currentDocument).toEqual({updateTime: '2026-12-25T07:00:00Z'});
  const locationWrite = commitCall.body.writes.find(w => w.update.name.endsWith('/listings/lst1/private/location'));
  expect(locationWrite.update.fields.residentUids.arrayValue.values).toEqual([{stringValue: 'u2'}]);
  expect(locationWrite.currentDocument).toEqual({updateTime: '2026-12-25T08:00:00Z'});
  expect(commitCall.body.writes.some(w => w.update.name.includes('/listingRequests/'))).toBe(false);
});

test('POST /households/{id}/invite-code renews invite code', async () => {
  const calls = [];
  const fetchImpl = jest.fn(async (url, init = {}) => {
    calls.push({url, body: init.body ? JSON.parse(init.body) : null});
    if (url.endsWith('/households/h1')) {
      return jsonResponse({
        name: 'projects/demo-jiran/databases/(default)/documents/households/h1',
        updateTime: '2026-12-25T11:00:00Z',
        fields: {
          householdId: {stringValue: 'h1'},
          memberUids: {arrayValue: {values: [{stringValue: 'u1'}]}},
          hostUid: {stringValue: 'u1'},
          status: {stringValue: 'active'},
        },
      });
    }
    if (url.endsWith(':commit')) {
      return jsonResponse({writeResults: []});
    }
    throw new Error(`Unexpected URL: ${url}`);
  });

  const api = createHouseholdApi({fetchImpl, now: () => now});
  const req = new Request('http://127.0.0.1:8787/households/h1/invite-code', {
    method: 'POST',
    headers: {
      authorization: emulatorToken('u1'),
      'content-type': 'application/json',
    },
    body: JSON.stringify({}),
  });

  const res = await api.fetch(req, localEnv);
  expect(res.status).toBe(200);
  const payload = await res.json();
  expect(payload.householdId).toBe('h1');
  expect(payload.inviteCode).toMatch(/^[A-Z0-9]{6}$/);
});

describe('POST /households/from-group', () => {
  const text = stringValue => ({stringValue});
  const texts = (...values) => ({arrayValue: {values: values.map(text)}});
  const price = (uid, sen) => ({mapValue: {fields: {memberUid: text(uid), roomType: text('master'), priceSen: {integerValue: String(sen)}}}});
  const group = extra => ({status: text('confirmed'), createdByUid: text('u1'), memberUids: texts('u1', 'u2'), acceptedBy: texts('u1', 'u2'),
    checklist: {mapValue: {fields: {signerUid: text('u2')}}}, roomSplit: {arrayValue: {values: [price('u1', 90000), price('u2', 60000)]}},
    targetEvalId: text('e1'), ...extra});
  const run = async (documents, {uid = 'u1', body = {groupId: 'g1'}, commit = 200} = {}) => {
    const commits = [];
    const fetchImpl = jest.fn(async (url, init = {}) => {
      if (url.endsWith(':commit')) {
        commits.push(JSON.parse(init.body));
        return jsonResponse(commit === 200 ? {} : {error: {status: 'FAILED_PRECONDITION'}}, commit);
      }
      const fields = documents[url.split('/documents/')[1]];
      return fields ? jsonResponse({fields, updateTime: '2026-12-25T10:00:00Z'}) : new Response('', {status: 404});
    });
    const response = await createHouseholdApi({fetchImpl, now: () => now}).fetch(new Request('http://127.0.0.1:8787/households/from-group',
      {method: 'POST', headers: {authorization: emulatorToken(uid), 'content-type': 'application/json'}, body: JSON.stringify(body)}), localEnv);
    return {status: response.status, answer: await response.json(), commits};
  };
  const evaluation = extra => ({buildingName: text('Fictional Heights'), areaId: text('pantai_dalam'), createdByUid: text('u1'), ...extra});

  test('one commit makes the Household, moves every member and ends the Group', async () => {
    const {status, answer, commits} = await run({'groups/g1': group(), 'unitEvaluations/e1': evaluation({groupId: text('g1')})});
    expect(status).toBe(200);
    expect(answer).toMatchObject({hostUid: 'u2', memberUids: ['u1', 'u2']});
    expect(commits).toHaveLength(1);
    const [household, first, second, ended] = commits[0].writes;
    expect(household.currentDocument).toEqual({exists: false});
    expect(household.update.fields).toMatchObject({name: text('Fictional Heights'), areaId: text('pantai_dalam'),
      roomPrices: {mapValue: {fields: {u1: {integerValue: '90000'}, u2: {integerValue: '60000'}}}}});
    expect(household.update.fields).not.toHaveProperty('listingId');
    expect([first, second].map(write => write.update.name.split('/documents/')[1]))
      .toEqual(['users/u1/private/membership', 'users/u2/private/membership']);
    expect(ended).toMatchObject({update: {fields: {status: text('dissolved')}}, currentDocument: {updateTime: '2026-12-25T10:00:00Z'}});
    expect(ended.update.name).toMatch(/\/groups\/g1$/);
  });

  test('a target Listing gives name and area only; the Listing itself is not written', async () => {
    const {commits} = await run({'groups/g1': group({targetEvalId: {nullValue: null}, targetListingId: text('l1')}),
      'listings/l1': {buildingName: text('Fictional Court'), areaId: text('kerinchi'), ownerUid: text('host')}});
    expect(commits[0].writes[0].update.fields).toMatchObject({name: text('Fictional Court'), areaId: text('kerinchi')});
    expect(JSON.stringify(commits)).not.toMatch(/listings|listingId/);
  });

  test('an Evaluation that its owner did not open to this Group gives nothing away', async () => {
    const {commits} = await run({'groups/g1': group(), 'unitEvaluations/e1': evaluation({createdByUid: text('stranger')})});
    expect(JSON.stringify(commits)).not.toMatch(/Fictional Heights|pantai_dalam/);
    expect(commits[0].writes[0].update.fields.name).toEqual(text('My Unit'));
  });

  test.each([
    ['an unknown Group', {}, {}, 404, 'not-found'],
    ['a stranger', {'groups/g1': group()}, {uid: 'u9'}, 403, 'permission-denied'],
    ['a Group that is still forming', {'groups/g1': group({status: text('forming')})}, {}, 409, 'failed-precondition'],
    ['a member who lives in another Household', {'groups/g1': group(), 'users/u2/private/membership': {householdId: text('h9')},
      'households/h9': {status: text('active'), memberUids: texts('u2')}}, {}, 409, 'already-exists'],
    ['a path as ID', {}, {body: {groupId: '../users/u1'}}, 400, 'invalid-argument'],
    ['no ID', {}, {body: {}}, 400, 'invalid-argument'],
  ])('%s is refused without a write', async (label, documents, options, status, error) => {
    const result = await run(documents, options);
    expect(result).toMatchObject({status, answer: {error}});
    expect(result.commits).toHaveLength(0);
  });

  test('a Group that changed in the meantime is refused', async () => {
    expect(await run({'groups/g1': group()}, {commit: 400})).toMatchObject({status: 409, answer: {error: 'failed-precondition'}});
  });
});
