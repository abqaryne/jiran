'use strict';

const {createAdminTokens} = require('./admin-token');
const {
  LifecycleError,
  redeemInviteCode,
  leaveHousehold,
  createOrJoinHouseholdFromMoveIn,
} = require('./household-lifecycle');
const {
  RequestError,
  claimedUid,
  fail,
  firebaseGateway,
  json,
  jsonBody,
} = require('./http');

const JOIN_PATH = '/households/join';
const FROM_MOVE_IN_PATH = '/households/from-move-in';
const LEAVE_PATH = /^\/households\/([A-Za-z0-9_-]{1,128})\/leave$/;
const STATUS_BY_CODE = {
  'invalid-argument': 400,
  'permission-denied': 403,
  'not-found': 404,
  'already-exists': 409,
  'failed-precondition': 409,
  'out-of-range': 409,
  'resource-exhausted': 429,
  internal: 500,
};

function matches(pathname) {
  return pathname === JOIN_PATH || pathname === FROM_MOVE_IN_PATH || LEAVE_PATH.test(pathname);
}

const str = field => (field && typeof field.stringValue === 'string' ? field.stringValue : null);
const intVal = field => (field && field.integerValue !== undefined ? Number(field.integerValue) : 0);
const boolVal = field => Boolean(field && field.booleanValue);
const tsVal = field => (field && field.timestampValue ? new Date(field.timestampValue) : null);
const arrStr = field => (field?.arrayValue?.values || []).map(v => v.stringValue).filter(Boolean);

function toFsValue(value) {
  if (value === null || value === undefined) return {nullValue: null};
  if (value instanceof Date) return {timestampValue: value.toISOString()};
  if (typeof value === 'boolean') return {booleanValue: value};
  if (typeof value === 'number') return {integerValue: String(Math.trunc(value))};
  if (typeof value === 'string') return {stringValue: value};
  if (Array.isArray(value)) return {arrayValue: {values: value.map(toFsValue)}};
  const fields = {};
  for (const [k, v] of Object.entries(value)) {
    fields[k] = toFsValue(v);
  }
  return {mapValue: {fields}};
}

function mapHousehold(doc) {
  if (!doc || !doc.fields) return null;
  const f = doc.fields;
  const id = doc.name ? doc.name.split('/').pop() : str(f.householdId);
  return {
    householdId: str(f.householdId) || id,
    memberUids: arrStr(f.memberUids),
    hostUid: str(f.hostUid),
    name: str(f.name),
    areaId: str(f.areaId),
    listingId: str(f.listingId),
    inviteCode: str(f.inviteCode),
    status: str(f.status),
    createdAt: tsVal(f.createdAt),
    updatedAt: tsVal(f.updatedAt),
    updateTime: doc.updateTime || null,
  };
}

function mapExpense(doc) {
  const f = doc.fields || {};
  const splitAmong = (f.splitAmong?.arrayValue?.values || []).map(item => {
    const sf = item?.mapValue?.fields || {};
    return {uid: str(sf.uid), shareSen: intVal(sf.shareSen)};
  });
  return {
    expenseId: str(f.expenseId),
    settled: boolVal(f.settled),
    amountSen: intVal(f.amountSen),
    paidByUid: str(f.paidByUid),
    splitAmong,
  };
}

function createFirestoreStore({gateway, adminToken, env, fetchImpl = globalThis.fetch, cryptoApi = globalThis.crypto}) {
  const root = `projects/${gateway.projectId}/databases/(default)/documents`;
  const baseUrl = `${gateway.baseUrl}/v1/`;

  async function request(path, body, method = body ? 'POST' : 'GET') {
    const response = await fetchImpl(baseUrl + path, {
      method,
      headers: {
        authorization: `Bearer ${adminToken}`,
        'content-type': 'application/json',
      },
      ...(body ? {body: JSON.stringify(body)} : {}),
      redirect: 'manual',
      signal: AbortSignal.timeout(10000),
    });
    if (response.status === 404 && method === 'GET') return null;
    if (response.status === 409) throw new LifecycleError('failed-precondition', 'Concurrent update conflict');
    if (!response.ok) throw new RequestError(503, 'firestore-unavailable');
    return response.status === 204 ? {} : response.json();
  }

  const docName = (...parts) => `${root}/${parts.map(encodeURIComponent).join('/')}`;

  async function query(collectionId, filters, limit = 50) {
    const rows = await request(`${root}:runQuery`, {
      structuredQuery: {
        from: [{collectionId}],
        where: filters.length === 1 ? filters[0] : {compositeFilter: {op: 'AND', filters}},
        limit,
      },
    });
    return (Array.isArray(rows) ? rows : []).filter(r => r.document).map(r => r.document);
  }

  const filter = (fieldPath, op, value) => ({fieldFilter: {field: {fieldPath}, op, value}});

  return {
    newHouseholdId() {
      return cryptoApi.randomUUID();
    },

    async checkRateLimit(uid) {
      if (!env?.HOUSE_RULES_LIMITER?.limit) return true;
      const {success} = await env.HOUSE_RULES_LIMITER.limit({key: `household-join:${uid}`});
      return Boolean(success);
    },

    async isMembershipAvailable(uid) {
      const doc = await request(docName('users', uid, 'private', 'membership'));
      const hid = str(doc?.fields?.householdId);
      if (!hid) return true;
      const hh = await request(docName('households', hid));
      if (!hh) return true;
      const mapped = mapHousehold(hh);
      return mapped.status === 'closed' || !mapped.memberUids.includes(uid);
    },

    async findHouseholdsByInviteCode(code) {
      const docs = await query('households', [filter('inviteCode', 'EQUAL', {stringValue: code})], 2);
      return docs.map(mapHousehold);
    },

    async getHousehold(householdId) {
      const doc = await request(docName('households', householdId));
      return mapHousehold(doc);
    },

    async getRoom(roomId) {
      const doc = await request(docName('rooms', roomId));
      if (!doc?.fields) return null;
      const f = doc.fields;
      return {
        roomId: str(f.roomId) || roomId,
        listingId: str(f.listingId),
        occupiedByUid: str(f.occupiedByUid),
        status: str(f.status),
        movedInAt: tsVal(f.movedInAt),
      };
    },

    async getListing(listingId) {
      const doc = await request(docName('listings', listingId));
      if (!doc?.fields) return null;
      const f = doc.fields;
      return {
        listingId: str(f.listingId) || listingId,
        hostUid: str(f.ownerUid) || str(f.hostUid),
        title: str(f.title) || str(f.buildingName),
        areaId: str(f.areaId),
        status: str(f.status),
      };
    },

    async findActiveHouseholdByListing(listingId) {
      const docs = await query('households', [
        filter('listingId', 'EQUAL', {stringValue: listingId}),
        filter('status', 'EQUAL', {stringValue: 'active'}),
      ], 1);
      return docs.length > 0 ? mapHousehold(docs[0]) : null;
    },

    async listExpenses(householdId) {
      const docs = await query('expenses', [
        filter('householdId', 'EQUAL', {stringValue: householdId}),
      ], 500);
      return docs.map(mapExpense);
    },

    async commitCreateHousehold({household, now}) {
      const fields = {
        householdId: toFsValue(household.householdId),
        memberUids: toFsValue(household.memberUids),
        hostUid: toFsValue(household.hostUid),
        inviteCode: toFsValue(household.inviteCode),
        rules: toFsValue([]),
        status: toFsValue('active'),
        createdAt: toFsValue(now),
        updatedAt: toFsValue(now),
      };
      if (household.name) fields.name = toFsValue(household.name);
      if (household.areaId) fields.areaId = toFsValue(household.areaId);
      if (household.listingId) fields.listingId = toFsValue(household.listingId);

      const writes = [
        {
          update: {name: docName('households', household.householdId), fields},
          currentDocument: {exists: false},
        },
        ...household.memberUids.map(uid => ({
          update: {
            name: docName('users', uid, 'private', 'membership'),
            fields: {householdId: toFsValue(household.householdId), updatedAt: toFsValue(now)},
          },
        })),
      ];
      await request(`${root}:commit`, {writes});
    },

    async commitJoinHousehold({householdId, callerUid, memberUids, expectedUpdateTime, now}) {
      const writes = [
        {
          update: {
            name: docName('households', householdId),
            fields: {
              memberUids: toFsValue(memberUids),
              updatedAt: toFsValue(now),
            },
          },
          updateMask: {fieldPaths: ['memberUids', 'updatedAt']},
          currentDocument: expectedUpdateTime ? {updateTime: expectedUpdateTime} : {exists: true},
        },
        {
          update: {
            name: docName('users', callerUid, 'private', 'membership'),
            fields: {householdId: toFsValue(householdId), updatedAt: toFsValue(now)},
          },
        },
      ];
      await request(`${root}:commit`, {writes});
    },

    async commitLeaveHousehold({
      householdId,
      leavingUid,
      balanceSen,
      remainingUids,
      closeHousehold,
      nextHostUid,
      closeListingId,
      now,
    }) {
      const current = await request(docName('households', householdId));
      if (!current?.updateTime) throw new LifecycleError('not-found', 'Household not found');

      const hhFields = closeHousehold
        ? {
          status: toFsValue('closed'),
          closedAt: toFsValue(now),
          updatedAt: toFsValue(now),
        }
        : {
          memberUids: toFsValue(remainingUids),
          hostUid: toFsValue(nextHostUid),
          updatedAt: toFsValue(now),
        };
      const fieldPaths = closeHousehold
        ? ['status', 'closedAt', 'updatedAt']
        : ['memberUids', 'hostUid', 'updatedAt'];

      const writes = [
        {
          update: {
            name: docName('households', householdId, 'balanceHistory', leavingUid),
            fields: {
              balanceSen: toFsValue(balanceSen),
              capturedAt: toFsValue(now),
            },
          },
        },
        {
          update: {
            name: docName('households', householdId),
            fields: hhFields,
          },
          updateMask: {fieldPaths},
          currentDocument: {updateTime: current.updateTime},
        },
        {
          update: {
            name: docName('users', leavingUid, 'private', 'membership'),
            fields: {householdId: toFsValue(null), updatedAt: toFsValue(now)},
          },
        },
      ];

      if (closeListingId) {
        const listing = await request(docName('listings', closeListingId));
        if (listing) {
          writes.push({
            update: {
              name: docName('listings', closeListingId),
              fields: {status: toFsValue('closed'), updatedAt: toFsValue(now)},
            },
            updateMask: {fieldPaths: ['status', 'updatedAt']},
            currentDocument: {exists: true},
          });
        }
      }

      await request(`${root}:commit`, {writes});
    },
  };
}

function createHouseholdApi({
  fetchImpl = globalThis.fetch,
  tokens = createAdminTokens(fetchImpl),
  now = () => new Date(),
  cryptoApi = globalThis.crypto,
} = {}) {
  return {
    async fetch(request, env) {
      if (request.method !== 'POST') return json(405, {error: 'method-not-allowed'});
      try {
        const gateway = firebaseGateway(env);
        const caller = await claimedUid(request, gateway, env);
        const body = await jsonBody(request);
        const adminToken = gateway.local
          ? 'owner'
          : await tokens.token(env, 'https://www.googleapis.com/auth/datastore');
        const store = createFirestoreStore({gateway, adminToken, env, fetchImpl, cryptoApi});
        const {pathname} = new URL(request.url);

        if (pathname === JOIN_PATH) {
          const result = await redeemInviteCode(store, {
            inviteCode: body.inviteCode,
            callerUid: caller.uid,
            now: now(),
          });
          return json(200, result);
        }

        if (pathname === FROM_MOVE_IN_PATH) {
          const result = await createOrJoinHouseholdFromMoveIn(store, {
            roomId: body.roomId,
            callerUid: caller.uid,
            now: now(),
            cryptoApi,
          });
          return json(200, result);
        }

        const leaveMatch = LEAVE_PATH.exec(pathname);
        if (leaveMatch) {
          const result = await leaveHousehold(store, {
            householdId: leaveMatch[1],
            leavingUid: caller.uid,
            chosenHostUid: body.chosenHostUid ?? null,
            now: now(),
          });
          return json(200, result);
        }

        return json(404, {error: 'not-found'});
      } catch (error) {
        if (error instanceof LifecycleError) {
          return json(STATUS_BY_CODE[error.code] || 400, {error: error.code, message: error.message});
        }
        return fail(error);
      }
    },
  };
}

module.exports = {
  JOIN_PATH,
  FROM_MOVE_IN_PATH,
  LEAVE_PATH,
  matches,
  createHouseholdApi,
};
