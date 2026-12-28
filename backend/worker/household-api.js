'use strict';

const {createAdminTokens} = require('./admin-token');
const {createTokenVerifier, readEmulatorToken, AuthError} = require('./firebase-token');
const {
  LifecycleError,
  createHouseholdFromGroup,
  redeemInviteCode,
  leaveHousehold,
  createOrJoinHouseholdFromMoveIn,
  renewInviteCode,
} = require('./household-lifecycle');
const {
  RequestError,
  firebaseGateway,
  json,
  jsonBody,
} = require('./http');

const JOIN_PATH = '/households/join';
const FROM_MOVE_IN_PATH = '/households/from-move-in';
const FROM_GROUP_PATH = '/households/from-group';
const LEAVE_PATH = /^\/households\/([A-Za-z0-9_-]{1,128})\/leave$/;
const RENEW_PATH = /^\/households\/([A-Za-z0-9_-]{1,128})\/invite-code$/;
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
  return pathname === JOIN_PATH
    || pathname === FROM_MOVE_IN_PATH
    || pathname === FROM_GROUP_PATH
    || LEAVE_PATH.test(pathname)
    || RENEW_PATH.test(pathname);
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
    inviteCodeCreatedAt: tsVal(f.inviteCodeCreatedAt),
    status: str(f.status),
    closedAt: tsVal(f.closedAt),
    createdAt: tsVal(f.createdAt),
    updatedAt: tsVal(f.updatedAt),
    updateTime: doc.updateTime || null,
  };
}

function mapGroup(doc) {
  const f = doc.fields || {};
  return {
    status: str(f.status),
    name: str(f.name),
    createdByUid: str(f.createdByUid),
    memberUids: arrStr(f.memberUids),
    acceptedBy: arrStr(f.acceptedBy),
    checklist: {signerUid: str(f.checklist?.mapValue?.fields?.signerUid)},
    roomSplit: (f.roomSplit?.arrayValue?.values || []).map(item => {
      const entry = item?.mapValue?.fields || {};
      return {memberUid: str(entry.memberUid), priceSen: entry.priceSen ? intVal(entry.priceSen) : null};
    }),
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

function createFirestoreStore({root, base, adminToken, env, fetchImpl = globalThis.fetch, cryptoApi = globalThis.crypto}) {
  async function request(url, body, method = body ? 'POST' : 'GET') {
    const response = await fetchImpl(url, {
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
    if (response.status === 409 || response.status === 412) {
      throw new LifecycleError('failed-precondition', 'Concurrent update conflict');
    }
    if (response.status === 400) {
      const errBody = await response.json().catch(() => null);
      const fsStatus = errBody?.error?.status;
      if (fsStatus === 'FAILED_PRECONDITION' || fsStatus === 'ABORTED') {
        throw new LifecycleError('failed-precondition', 'Concurrent update conflict');
      }
    }
    if (!response.ok) throw new RequestError(503, 'firestore-unavailable');
    return response.status === 204 ? {} : response.json();
  }

  const docUrl = (...parts) => `${base}/${parts.map(encodeURIComponent).join('/')}`;
  const docName = (...parts) => `${root}/${parts.map(encodeURIComponent).join('/')}`;

  async function query(collectionId, filters, limit = 50) {
    const rows = await request(`${base}:runQuery`, {
      structuredQuery: {
        from: [{collectionId}],
        where: filters.length === 1 ? filters[0] : {compositeFilter: {op: 'AND', filters}},
        limit,
      },
    });
    return (Array.isArray(rows) ? rows : []).filter(r => r.document).map(r => r.document);
  }

  /** The new Household and the pointer of every member, for one atomic commit. */
  function newHousehold(household, now) {
    const fields = {
      householdId: toFsValue(household.householdId),
      memberUids: toFsValue(household.memberUids),
      hostUid: toFsValue(household.hostUid),
      inviteCode: toFsValue(household.inviteCode),
      inviteCodeCreatedAt: toFsValue(household.inviteCodeCreatedAt || now),
      rules: toFsValue([]),
      status: toFsValue('active'),
      createdAt: toFsValue(now),
      updatedAt: toFsValue(now),
    };
    for (const field of ['name', 'areaId', 'listingId', 'roomPrices']) {
      if (household[field]) fields[field] = toFsValue(household[field]);
    }
    return [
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
      const doc = await request(docUrl('users', uid, 'private', 'membership'));
      const hid = str(doc?.fields?.householdId);
      if (!hid) return true;
      const hh = await request(docUrl('households', hid));
      if (!hh) return true;
      const mapped = mapHousehold(hh);
      return mapped.status === 'closed' || !mapped.memberUids.includes(uid);
    },

    async findHouseholdsByInviteCode(code) {
      const docs = await query('households', [filter('inviteCode', 'EQUAL', {stringValue: code})], 2);
      return docs.map(mapHousehold);
    },

    async getHousehold(householdId) {
      const doc = await request(docUrl('households', householdId));
      return mapHousehold(doc);
    },

    /** The Group with the name and area of its Target Unit. A missing target only leaves those two empty. */
    async getGroup(groupId) {
      const doc = await request(docUrl('groups', groupId));
      if (!doc?.fields) return null;
      const listingId = str(doc.fields.targetListingId);
      const evalId = str(doc.fields.targetEvalId);
      const target = listingId ? await request(docUrl('listings', listingId))
        : evalId ? await request(docUrl('unitEvaluations', evalId)) : null;
      // A member can name any Evaluation as the target, so only one that its owner opened to this Group counts.
      const unit = listingId || str(target?.fields?.groupId) === groupId ? target?.fields : null;
      return {
        ...mapGroup(doc),
        targetName: str(unit?.buildingName)?.trim().slice(0, 100) || null,
        areaId: str(unit?.areaId),
      };
    },

    async getRoom(roomId) {
      const doc = await request(docUrl('rooms', roomId));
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
      const doc = await request(docUrl('listings', listingId));
      if (!doc?.fields) return null;
      const f = doc.fields;
      return {
        listingId: str(f.listingId) || listingId,
        hostUid: str(f.ownerUid) || str(f.hostUid),
        title: str(f.title) || str(f.buildingName),
        areaId: str(f.areaId),
        activeHouseholdId: str(f.activeHouseholdId),
        status: str(f.status),
        updateTime: doc.updateTime || null,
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

    async commitCreateHousehold({household, expectedListingUpdateTime, now}) {
      const writes = newHousehold(household, now);
      if (household.listingId) {
        writes.push({
          update: {
            name: docName('listings', household.listingId),
            fields: {activeHouseholdId: toFsValue(household.householdId), updatedAt: toFsValue(now)},
          },
          updateMask: {fieldPaths: ['activeHouseholdId', 'updatedAt']},
          currentDocument: expectedListingUpdateTime ? {updateTime: expectedListingUpdateTime} : {exists: true},
        });
      }
      await request(`${base}:commit`, {writes});
    },

    async commitGroupToHousehold({groupId, household, expectedGroupUpdateTime, now}) {
      if (!expectedGroupUpdateTime) throw new LifecycleError('failed-precondition', 'Group version is unknown');
      await request(`${base}:commit`, {writes: [
        ...newHousehold(household, now),
        {
          update: {
            name: docName('groups', groupId),
            fields: {status: toFsValue('dissolved'), updatedAt: toFsValue(now)},
          },
          updateMask: {fieldPaths: ['status', 'updatedAt']},
          currentDocument: {updateTime: expectedGroupUpdateTime},
        },
      ]});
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
      await request(`${base}:commit`, {writes});
    },

    async commitRenewInviteCode({householdId, inviteCode, expectedUpdateTime, now}) {
      const writes = [
        {
          update: {
            name: docName('households', householdId),
            fields: {
              inviteCode: toFsValue(inviteCode),
              inviteCodeCreatedAt: toFsValue(now),
              updatedAt: toFsValue(now),
            },
          },
          updateMask: {fieldPaths: ['inviteCode', 'inviteCodeCreatedAt', 'updatedAt']},
          currentDocument: expectedUpdateTime ? {updateTime: expectedUpdateTime} : {exists: true},
        },
      ];
      await request(`${base}:commit`, {writes});
    },

    async commitLeaveHousehold({
      householdId,
      leavingUid,
      balanceSen,
      remainingUids,
      closeHousehold,
      nextHostUid,
      closeListingId,
      transferListingOwnerUid,
      listingId,
      expectedUpdateTime,
      now,
    }) {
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
          currentDocument: expectedUpdateTime ? {updateTime: expectedUpdateTime} : {exists: true},
        },
        {
          update: {
            name: docName('users', leavingUid, 'private', 'membership'),
            fields: {householdId: toFsValue(null), updatedAt: toFsValue(now)},
          },
        },
      ];

      if (listingId) {
        const occupiedRooms = await query('rooms', [
          filter('listingId', 'EQUAL', {stringValue: listingId}),
          filter('occupiedByUid', 'EQUAL', {stringValue: leavingUid}),
        ], 10);
        for (const roomDoc of occupiedRooms) {
          const roomId = roomDoc.name ? roomDoc.name.split('/').pop() : str(roomDoc.fields?.roomId);
          if (!roomId) continue;
          writes.push({
            update: {
              name: docName('rooms', roomId),
              fields: {status: toFsValue('vacant'), updatedAt: toFsValue(now)},
            },
            updateMask: {fieldPaths: ['status', 'occupiedByUid', 'movedInAt', 'updatedAt']},
            currentDocument: roomDoc.updateTime ? {updateTime: roomDoc.updateTime} : {exists: true},
          });
        }

        const [listing, location] = await Promise.all([
          request(docUrl('listings', listingId)),
          request(docUrl('listings', listingId, 'private', 'location')),
        ]);
        if (!listing?.fields || !location?.fields) {
          throw new LifecycleError('failed-precondition', 'Linked Listing location is unavailable');
        }

        const residents = arrStr(location.fields.residentUids).filter(uid => uid !== leavingUid);
        const listingWrite = {
          update: {
            name: docName('listings', listingId),
            fields: {updatedAt: toFsValue(now)},
          },
          updateMask: {fieldPaths: ['updatedAt']},
          currentDocument: listing.updateTime ? {updateTime: listing.updateTime} : {exists: true},
        };
        const leavingUidOwnsListing = str(listing.fields.ownerUid) === leavingUid;
        if (leavingUidOwnsListing && transferListingOwnerUid) {
          listingWrite.update.fields.ownerUid = toFsValue(transferListingOwnerUid);
          listingWrite.updateMask.fieldPaths.push('ownerUid');
        } else if (leavingUidOwnsListing && closeListingId === listingId) {
          listingWrite.update.fields.status = toFsValue('closed');
          listingWrite.updateMask.fieldPaths.push('status');
        }
        writes.push(listingWrite, {
          update: {
            name: docName('listings', listingId, 'private', 'location'),
            fields: {residentUids: toFsValue(residents)},
          },
          updateMask: {fieldPaths: ['residentUids']},
          currentDocument: location.updateTime ? {updateTime: location.updateTime} : {exists: true},
        });

        const listingRequest = await request(docUrl('listingRequests', `${listingId}_${leavingUid}`));
        if (str(listingRequest?.fields?.status) === 'accepted') {
          writes.push({
            update: {
              name: docName('listingRequests', `${listingId}_${leavingUid}`),
              fields: {status: toFsValue('cancelled'), updatedAt: toFsValue(now)},
            },
            updateMask: {fieldPaths: ['status', 'updatedAt']},
            currentDocument: listingRequest.updateTime
              ? {updateTime: listingRequest.updateTime}
              : {exists: true},
          });
        }
      }

      await request(`${base}:commit`, {writes});
    },
  };
}

function createHouseholdApi({
  fetchImpl = globalThis.fetch,
  tokens = createAdminTokens({fetchImpl}),
  verifier = createTokenVerifier({fetchImpl}),
  now = () => new Date(),
  cryptoApi = globalThis.crypto,
} = {}) {
  return {
    async fetch(request, env) {
      if (request.method !== 'POST') return json({error: 'method-not-allowed'}, 405);
      try {
        const {local, authorization, root, base} = firebaseGateway(request, env);
        const {uid} = local
          ? readEmulatorToken(authorization)
          : await verifier.verify(authorization, env.FIREBASE_PROJECT_ID);
        const body = await jsonBody(request, 16384);
        const adminToken = local ? 'owner' : await tokens.get(env);
        const store = createFirestoreStore({root, base, adminToken, env, fetchImpl, cryptoApi});
        const {pathname} = new URL(request.url);

        if (pathname === JOIN_PATH) {
          const result = await redeemInviteCode(store, {
            inviteCode: body.inviteCode,
            callerUid: uid,
            now: now(),
          });
          return json(result, 200);
        }

        if (pathname === FROM_MOVE_IN_PATH) {
          const result = await createOrJoinHouseholdFromMoveIn(store, {
            roomId: body.roomId,
            callerUid: uid,
            now: now(),
            cryptoApi,
          });
          return json(result, 200);
        }

        if (pathname === FROM_GROUP_PATH) {
          const result = await createHouseholdFromGroup(store, {
            groupId: body?.groupId,
            callerUid: uid,
            now: now(),
            cryptoApi,
          });
          return json(result, 200);
        }

        const leaveMatch = LEAVE_PATH.exec(pathname);
        if (leaveMatch) {
          const result = await leaveHousehold(store, {
            householdId: leaveMatch[1],
            leavingUid: uid,
            chosenHostUid: body.chosenHostUid ?? null,
            now: now(),
          });
          return json(result, 200);
        }

        const renewMatch = RENEW_PATH.exec(pathname);
        if (renewMatch) {
          const result = await renewInviteCode(store, {
            householdId: renewMatch[1],
            callerUid: uid,
            now: now(),
            cryptoApi,
          });
          return json(result, 200);
        }

        return json({error: 'not-found'}, 404);
      } catch (error) {
        if (error instanceof AuthError || error instanceof RequestError) {
          return json({error: error.message}, error.status);
        }
        if (error instanceof LifecycleError) {
          return json({error: error.code, message: error.message}, STATUS_BY_CODE[error.code] || 400);
        }
        return json({error: 'internal-error'}, 500);
      }
    },
  };
}

module.exports = {
  JOIN_PATH,
  FROM_MOVE_IN_PATH,
  FROM_GROUP_PATH,
  LEAVE_PATH,
  RENEW_PATH,
  matches,
  createHouseholdApi,
};
