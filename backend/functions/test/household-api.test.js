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
