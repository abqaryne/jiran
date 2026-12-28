const assert = require('node:assert/strict');

function encodeField(val) {
  if (val instanceof Date) return {timestampValue: val.toISOString()};
  if (val === null || val === undefined) return {nullValue: null};
  if (typeof val === 'string') return {stringValue: val};
  if (typeof val === 'number') {
    return Number.isInteger(val) ? {integerValue: String(val)} : {doubleValue: val};
  }
  if (typeof val === 'boolean') return {booleanValue: val};
  if (Array.isArray(val)) return {arrayValue: {values: val.map(encodeField)}};
  if (typeof val === 'object') {
    const fields = {};
    for (const [k, v] of Object.entries(val)) {
      fields[k] = encodeField(v);
    }
    return {mapValue: {fields}};
  }
  return {nullValue: null};
}

function encodeFields(data) {
  const fields = {};
  for (const [k, v] of Object.entries(data)) {
    fields[k] = encodeField(v);
  }
  return fields;
}

function makeClient(base, token, project) {
  const docPrefix = `projects/${project}/databases/(default)/documents`;
  return {
    async query(collection, filters) {
      return fetch(`${base}:runQuery`, {method: 'POST',
        headers: {'Content-Type': 'application/json', ...(token ? {Authorization: `Bearer ${token}`} : {})},
        body: JSON.stringify({structuredQuery: {from: [{collectionId: collection}],
          where: {compositeFilter: {op: 'AND', filters: filters.map(([field, value]) => ({
            fieldFilter: {field: {fieldPath: field}, op: 'EQUAL', value: {stringValue: value}},
          }))}}}}), signal: AbortSignal.timeout(10000)});
    },
    async queryListings(field, value) {
      return fetch(`${base}:runQuery`, {method: 'POST',
        headers: {'Content-Type': 'application/json', ...(token ? {Authorization: `Bearer ${token}`} : {})},
        body: JSON.stringify({structuredQuery: {from: [{collectionId: 'listings'}],
          ...(field ? {where: {fieldFilter: {field: {fieldPath: field}, op: 'EQUAL',
            value: {stringValue: value}}}} : {})}}), signal: AbortSignal.timeout(10000)});
    },
    async commit(writes) {
      return fetch(`${base}:commit`, {method: 'POST',
        headers: {'Content-Type': 'application/json', ...(token ? {Authorization: `Bearer ${token}`} : {})},
        body: JSON.stringify({writes}), signal: AbortSignal.timeout(10000)});
    },
    async get(path) {
      return fetch(`${base}/${path}`, {
        headers: token ? {Authorization: `Bearer ${token}`} : {},
        signal: AbortSignal.timeout(10000),
      });
    },
    async set(path, data, maskFields = null) {
      const update = {
        name: `${docPrefix}/${path}`,
        fields: encodeFields(data),
      };
      const write = {update};
      if (/^(expenses|contractChecks)\/[^/]+$/.test(path) && !data.createdAt && !maskFields) {
        write.updateTransforms = [{fieldPath: 'createdAt', setToServerValue: 'REQUEST_TIME'}];
      }
      if (/^listings\/[^/]+$/.test(path)) {
        write.updateTransforms = [{fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'}];
        delete update.fields.updatedAt;
      }
      if (/^listingRequests\/[^/]+$/.test(path)) {
        write.updateTransforms = (maskFields ? ['updatedAt'] : ['createdAt', 'updatedAt'])
          .map(fieldPath => ({fieldPath, setToServerValue: 'REQUEST_TIME'}));
      }
      if (/^users\/[^/]+\/fcmTokens\/[^/]+$/.test(path)) {
        write.updateTransforms = [{fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'}];
        delete update.fields.updatedAt;
      }
      if (maskFields && Array.isArray(maskFields)) {
        write.updateMask = {fieldPaths: maskFields};
      }
      return fetch(`${base}:commit`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...(token ? {Authorization: `Bearer ${token}`} : {}),
        },
        body: JSON.stringify({writes: [write]}),
        signal: AbortSignal.timeout(10000),
      });
    },
    async delete(path) {
      return fetch(`${base}:commit`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...(token ? {Authorization: `Bearer ${token}`} : {}),
        },
        body: JSON.stringify({writes: [{delete: `${docPrefix}/${path}`}]}),
        signal: AbortSignal.timeout(10000),
      });
    },
  };
}

async function createAuthUser(authBase, email, password, emailVerified = true) {
  const signupRes = await fetch(`${authBase}/accounts:signUp?key=fake-key`, {
    method: 'POST',
    headers: {'Content-Type': 'application/json'},
    body: JSON.stringify({email, password, returnSecureToken: true}),
  });
  assert.equal(signupRes.status, 200, 'User creation failed');
  const signup = await signupRes.json();
  const uid = signup.localId;

  if (emailVerified) {
    const updateRes = await fetch(`${authBase}/accounts:update?key=fake-key`, {
      method: 'POST',
      headers: {'Content-Type': 'application/json', Authorization: 'Bearer owner'},
      body: JSON.stringify({localId: uid, emailVerified: true}),
    });
    assert.equal(updateRes.status, 200, 'User verification failed');
    const loginRes = await fetch(`${authBase}/accounts:signInWithPassword?key=fake-key`, {
      method: 'POST',
      headers: {'Content-Type': 'application/json'},
      body: JSON.stringify({email, password, returnSecureToken: true}),
    });
    assert.equal(loginRes.status, 200, 'User login failed');
    const login = await loginRes.json();
    return {uid, email, token: login.idToken};
  } else {
    return {uid, email, token: signup.idToken};
  }
}

function groupFixture(groupId, createdByUid, memberUids, overrides = {}) {
  const now = new Date();
  return {
    groupId,
    createdByUid,
    memberUids,
    maxMembers: Math.max(2, memberUids.length),
    inviteCode: 'GROUP1',
    inviteExpiresAt: new Date(now.getTime() + 7 * 24 * 60 * 60 * 1000),
    joinRequests: [],
    roomSplit: [],
    splitOption: 'room_type',
    memberStatus: memberUids.map(uid => ({uid, status: 'not_sure', note: ''})),
    checklist: {contractChecked: false, depositDiscussed: false},
    acceptedBy: [],
    status: 'forming',
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function updateGroup(client, project, groupId, data) {
  const root = `projects/${project}/databases/(default)/documents`;
  return client.commit([{
    update: {name: `${root}/groups/${groupId}`, fields: encodeFields(data)},
    updateMask: {fieldPaths: [...Object.keys(data), 'updatedAt']},
    updateTransforms: [{fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'}],
  }]);
}

async function checkT23AccessMatrix({authBase, base, prefix, project, admin, owner, ownerUid,
  matchUser, matchUid, stranger, strangerUid, unverified, unverifiedUid, nonUm, nonUmUid,
  assertDenied, assertPermitted, nonce}) {
  const connectionUser = await createAuthUser(authBase, `matrix-connection-${nonce}@siswa.um.edu.my`, 'pass123');
  const householdUser = await createAuthUser(authBase, `matrix-household-${nonce}@siswa.um.edu.my`, 'pass123');
  const connectionClient = makeClient(base, connectionUser.token, project);
  const householdClient = makeClient(base, householdUser.token, project);
  const uidA = ownerUid;
  const uidB = matchUid;
  const uidD = connectionUser.uid;
  const uidE = householdUser.uid;
  const connectionId = uidA < uidD ? `${uidA}_${uidD}` : `${uidD}_${uidA}`;
  const matchId = uidA < uidB ? `${uidA}_${uidB}` : `${uidB}_${uidA}`;
  const householdId = `matrix_household_${nonce}`;
  const groupId = `matrix_group_${nonce}`;
  const listingId = `matrix_listing_${nonce}`;
  const locationListingId = `matrix_location_listing_${nonce}`;
  const requestId = `${listingId}_${uidB}`;
  const chatId = connectionId;
  const setFixture = async (path, data) => {
    const response = await admin.set(path, data);
    assert.equal(response.status, 200, `Admin matrix fixture failed: ${path}`);
  };
  const stamp = new Date();

  await setFixture(`connections/${connectionId}`, {pairId: connectionId,
    uidA: uidA < uidD ? uidA : uidD, uidB: uidA < uidD ? uidD : uidA, status: 'active'});
  await setFixture(`households/${householdId}`, {householdId, memberUids: [uidA, uidE],
    hostUid: uidA, status: 'active'});
  await setFixture(`users/${uidA}/private/membership`, {householdId});
  await setFixture(`users/${uidE}/private/membership`, {householdId});
  await setFixture(`groups/${groupId}`, {memberUids: [uidA, uidB], createdByUid: uidA});
  await setFixture(`listings/${listingId}`, {listingId, ownerUid: uidA, status: 'active',
    areaId: 'matrix-area', buildingName: 'Fictional Matrix Building', buildingAddress: 'Fictional street',
    lat: 0, lng: 0, totalRentSen: 100000, depositSen: 0, genderPref: 'any', amenities: [],
    photoUrls: [], isSample: true, createdAt: stamp, expiresAt: new Date(Date.now() + 86400000)});
  await setFixture(`listings/${locationListingId}`, {listingId: locationListingId, ownerUid: uidA,
    status: 'active', areaId: 'matrix-area', buildingName: 'Fictional Matrix Building',
    lat: 0, lng: 0, totalRentSen: 100000, depositSen: 0, genderPref: 'any', amenities: [],
    photoUrls: [], isSample: true, createdAt: stamp, expiresAt: new Date(Date.now() + 86400000)});
  await setFixture(`listingRequests/${requestId}`, {requestId, listingId, hostUid: uidA,
    requesterUid: uidB, message: 'Fictional request', status: 'pending', createdAt: stamp, updatedAt: stamp});
  const locationRequestId = `${locationListingId}_${uidD}`;
  await setFixture(`listingRequests/${locationRequestId}`, {requestId: locationRequestId,
    listingId: locationListingId, hostUid: uidA, requesterUid: uidD,
    message: 'Fictional accepted request', status: 'accepted', createdAt: stamp, updatedAt: stamp});

  const rows = [
    {id: 'M01', path: '_connectionChecks/{uid}', actualPath: `_connectionChecks/${uidA}`,
      data: {checkedAt: stamp}, allow: ['O']},
    {id: 'M02', path: 'users/{uid}', actualPath: `users/${uidA}`,
      data: {uid: uidA, initials: 'A.M.', gender: 'female', faculty: 'FSKTM', year: 2}, allow: ['S', 'M', 'C', 'H', 'O']},
    {id: 'M03', path: 'users/{uid}/private/profile', actualPath: `users/${uidA}/private/profile`,
      data: {fullName: 'Fictional Owner', privacy: {showPhoneToConnections: true}}, allow: ['O']},
    {id: 'M04', path: 'users/{uid}/private/contact', actualPath: `users/${uidA}/private/contact`,
      data: {firstName: 'Fictional'}, allow: ['C', 'H', 'O']},
    {id: 'M05', path: 'users/{uid}/private/phone', actualPath: `users/${uidA}/private/phone`,
      data: {phoneNumber: '+60000000000'}, allow: ['C', 'H', 'O']},
    {id: 'M06', path: 'users/{uid}/private/membership', actualPath: `users/${uidA}/private/membership`,
      data: {householdId}, allow: ['O']},
    {id: 'M07', path: 'users/{uid}/private/timetable', actualPath: `users/${uidA}/private/timetable`,
      data: {entries: []}, allow: ['H', 'O']},
    {id: 'M08', path: 'users/{uid}/private/photo', actualPath: `users/${uidA}/private/photo`,
      data: {photoUrl: 'https://example.invalid/fictional.jpg'}, allow: ['H', 'O']},
    {id: 'M09', path: 'users/{uid}/fcmTokens/{tokenId}', actualPath: `users/${uidA}/fcmTokens/matrix-token`,
      data: {token: 'fictional-token', platform: 'android', updatedAt: stamp}, allow: ['O']},
    {id: 'M10', path: 'users/{uid}/savedRooms/{roomId}', actualPath: `users/${uidA}/savedRooms/matrix-room`,
      data: {roomId: 'matrix-room', listingId, savedAt: stamp}, allow: ['O']},
    {id: 'M11', path: 'areas/{areaId}', actualPath: `areas/matrix_${nonce}`,
      data: {areaId: `matrix_${nonce}`, name: 'Fictional area', lat: 0, lng: 0}, allow: ['S', 'M', 'C', 'H', 'O']},
    {id: 'M12', path: 'listings/{listingId}', actualPath: `listings/${listingId}`, seed: false,
      allow: ['S', 'M', 'C', 'H', 'O']},
    {id: 'M13', path: 'listings/{listingId}/private/location',
      actualPath: `listings/${locationListingId}/private/location`,
      data: {exactAddress: 'Fictional Unit 1', residentUids: [uidA]},
      allow: ['C', 'O'], householdAllow: false},
    {id: 'M14', path: 'listingRequests/{requestId}', actualPath: `listingRequests/${requestId}`,
      data: {requestId, listingId, hostUid: uidA, requesterUid: uidB, message: 'Fictional request',
        status: 'pending', createdAt: stamp, updatedAt: stamp}, allow: ['M', 'O']},
    {id: 'M15', path: 'connections/{pairId}', actualPath: `connections/${connectionId}`,
      data: {pairId: connectionId, uidA: uidA < uidD ? uidA : uidD,
        uidB: uidA < uidD ? uidD : uidA, status: 'active'}, allow: ['C', 'O']},
    {id: 'M16', path: 'rooms/{roomId}', actualPath: `rooms/matrix_room_${nonce}`,
      data: {roomId: `matrix_room_${nonce}`, listingId, type: 'small', priceSen: 35000,
        status: 'vacant', createdAt: stamp, updatedAt: stamp}, allow: ['S', 'M', 'C', 'H', 'O']},
    {id: 'M17', path: 'matchProfiles/{uid}', actualPath: `matchProfiles/${uidA}`,
      data: {uid: uidA, answers: {}, updatedAt: stamp}, allow: ['O']},
    {id: 'M18', path: 'matches/{matchId}', actualPath: `matches/${matchId}`,
      data: {matchId, uidA: uidA < uidB ? uidA : uidB, uidB: uidA < uidB ? uidB : uidA},
      allow: ['M', 'O']},
    {id: 'M19', path: 'groups/{groupId}', actualPath: `groups/${groupId}`,
      data: {memberUids: [uidA, uidB], createdByUid: uidA, targetEvalId: `matrix_eval_${nonce}`}, allow: ['M', 'O']},
    {id: 'M20', path: 'unitEvaluations/{evalId}', actualPath: `unitEvaluations/matrix_eval_${nonce}`,
      data: {createdByUid: uidA, groupId}, allow: ['M', 'O']},
    {id: 'M21', path: 'households/{householdId}', actualPath: `households/${householdId}`,
      data: {householdId, memberUids: [uidA, uidE], hostUid: uidA, status: 'active'},
      allow: ['H', 'O']},
    {id: 'M22', path: 'households/{householdId}/balanceHistory/{uid}',
      actualPath: `households/${householdId}/balanceHistory/${uidA}`,
      data: {balanceSen: 0, capturedAt: stamp}, allow: ['O']},
    {id: 'M23', path: 'expenses/{expenseId}', actualPath: `expenses/matrix_expense_${nonce}`,
      data: {expenseId: `matrix_expense_${nonce}`, householdId}, allow: ['H', 'O']},
    {id: 'M24', path: 'chores/{choreId}', actualPath: `chores/matrix_chore_${nonce}`,
      data: {choreId: `matrix_chore_${nonce}`, householdId}, allow: ['H', 'O']},
    {id: 'M25', path: 'contractChecks/{checkId}', actualPath: `contractChecks/matrix_check_${nonce}`,
      data: {uid: uidA, summary: 'Fictional'}, allow: ['O']},
    {id: 'M26', path: 'chats/{chatId}', actualPath: `chats/${chatId}`,
      data: {chatId, participantUids: [uidA, uidD]}, allow: ['C', 'O']},
    {id: 'M27', path: 'chats/{chatId}/messages/{messageId}',
      actualPath: `chats/${chatId}/messages/matrix-message`,
      data: {messageId: 'matrix-message', senderUid: uidA, kind: 'text', text: 'Fictional message',
        attachmentType: 'none', sentAt: stamp}, allow: ['C', 'O']},
    {id: 'M28', path: 'config/{docId}', actualPath: 'config/matrix',
      data: {testSetting: 'fictional'}, allow: ['S', 'M', 'C', 'H', 'O']},
    {id: 'M29', path: 'reports/{reportId}', actualPath: `reports/matrix_report_${nonce}`,
      data: {reporterUid: uidA, targetId: listingId}, allow: []},
    {id: 'M30', path: 'notifications/{notificationId}', actualPath: `notifications/matrix_notification_${nonce}`,
      data: {recipientUid: uidA, read: false}, allow: ['O']},
    {id: 'M31', path: '{unmatchedCollection}/{docId}', actualPath: `matrixUnknown/${nonce}`,
      data: {private: true}, allow: []},
  ];

  const stages = [
    {key: 'UV', label: 'unverified', client: unverified},
    {key: 'NU', label: 'non-UM', client: nonUm},
    {key: 'S', label: 'stranger', client: stranger},
    {key: 'M', label: 'Match participant', client: matchUser},
    {key: 'C', label: 'active Connection', client: connectionClient},
    {key: 'H', label: 'Household member', client: householdClient},
    {key: 'O', label: 'owner', client: owner},
  ];
  console.log('7a. Testing T2.3 diagnostic check UM-only ownership...');
  const checkPath = `_connectionChecks/${ownerUid}`;
  const ownWrite = (uid, create) => ({
    update: {name: `${prefix}/_connectionChecks/${uid}`, fields: {}},
    updateTransforms: [{fieldPath: 'checkedAt', setToServerValue: 'REQUEST_TIME'}],
    ...(create ? {currentDocument: {exists: false}} : {updateMask: {fieldPaths: ['checkedAt']}}),
  });
  await assertPermitted(owner.commit([ownWrite(ownerUid, true)]),
    'T2.3-DIAG-UM-OWNER-CREATE: verified UM owner creates check');
  await assertPermitted(owner.get(checkPath), 'T2.3-DIAG-UM-OWNER-READ: verified UM owner reads check');
  await assertPermitted(owner.commit([ownWrite(ownerUid, false)]),
    'T2.3-DIAG-UM-OWNER-UPDATE: verified UM owner updates check');
  const outsiderCheckPath = `_connectionChecks/${nonUmUid}`;
  await setFixture(outsiderCheckPath, {checkedAt: stamp});
  await assertDenied(nonUm.get(outsiderCheckPath),
    'T2.3-DIAG-NONUM-READ: verified non-UM owner cannot read check');
  await assertDenied(nonUm.commit([ownWrite(nonUmUid, true)]),
    'T2.3-DIAG-NONUM-CREATE: verified non-UM owner cannot create check');
  await assertDenied(nonUm.commit([ownWrite(nonUmUid, false)]),
    'T2.3-DIAG-NONUM-UPDATE: verified non-UM owner cannot update check');
  await assertDenied(nonUm.delete(outsiderCheckPath),
    'T2.3-DIAG-NONUM-DELETE: verified non-UM owner cannot delete check');
  const unverifiedCheckPath = `_connectionChecks/${unverifiedUid}`;
  await setFixture(unverifiedCheckPath, {checkedAt: stamp});
  await assertDenied(unverified.get(unverifiedCheckPath),
    'T2.3-DIAG-UNVERIFIED-READ: unverified owner cannot read check');
  await assertDenied(unverified.commit([ownWrite(unverifiedUid, true)]),
    'T2.3-DIAG-UNVERIFIED-CREATE: unverified owner cannot create check');
  await assertDenied(unverified.commit([ownWrite(unverifiedUid, false)]),
    'T2.3-DIAG-UNVERIFIED-UPDATE: unverified owner cannot update check');
  await assertDenied(unverified.delete(unverifiedCheckPath),
    'T2.3-DIAG-UNVERIFIED-DELETE: unverified owner cannot delete check');
  await assertPermitted(owner.delete(checkPath), 'T2.3-DIAG-UM-OWNER-DELETE: verified UM owner deletes check');

  await assertDenied(unverified.set(`users/${unverifiedUid}`, {uid: unverifiedUid}),
    'T2.3-BASELINE-UNVERIFIED-WRITE: unverified user cannot create a profile');
  await assertDenied(nonUm.set(`users/${nonUmUid}`, {uid: nonUmUid}),
    'T2.3-BASELINE-NONUM-WRITE: non-UM user cannot create a profile');

  console.log('7. Testing T2.3 Collection x Stage read access matrix...');
  for (const row of rows) {
    if (row.data) await setFixture(row.actualPath, row.data);
    for (const stage of stages) {
      const caseId = `T2.3 ${row.id}-${stage.key}`;
      if (row.allow.includes(stage.key)) {
        await assertPermitted(stage.client.get(row.actualPath), `${caseId}: read ${row.path} as ${stage.label}`);
      } else {
        await assertDenied(stage.client.get(row.actualPath), `${caseId}: read ${row.path} as ${stage.label}`);
      }
    }
  }
}

async function checkGroupRules({authBase, base, project, admin, owner, ownerUid, matchUser, matchUid,
  stranger, strangerUid, unverified, nonUm, anon, assertDenied, assertPermitted, nonce}) {
  console.log('7b. Testing E9.2 Group rules...');
  const groupId = `rules_group_forming_${nonce}`;
  const groupPath = `groups/${groupId}`;
  const members = [ownerUid, matchUid];
  const group = groupFixture(groupId, ownerUid, members, {
    maxMembers: 4,
    roomSplit: [{memberUid: ownerUid, roomType: 'medium', priceSen: 100000}],
  });
  const setFixture = async (path, data, maskFields = null) => {
    const response = await admin.set(path, data, maskFields);
    assert.equal(response.status, 200, `Admin Group fixture failed: ${path}: ${await response.text()}`);
  };
  const setGroup = (client, data) => updateGroup(client, project, groupId, data);
  const stateGroups = ['forming', 'confirmed', 'dissolved'];

  await setFixture(groupPath, group);
  for (const status of stateGroups.slice(1)) {
    const stateId = `rules_group_${status}_${nonce}`;
    const stateGroup = groupFixture(stateId, ownerUid, members, {
      status,
      memberStatus: members.map(uid => ({uid, status: 'in', note: ''})),
    });
    await setFixture(`groups/${stateId}`, stateGroup);
  }

  for (const status of stateGroups) {
    const path = `groups/rules_group_${status}_${nonce}`;
    await assertPermitted(owner.get(path), `Group creator reads ${status} Group`);
    await assertPermitted(matchUser.get(path), `Group member reads ${status} Group`);
    for (const [client, label] of [[stranger, 'nonmember'], [unverified, 'unverified student'],
      [nonUm, 'non-UM user'], [anon, 'anonymous user']]) {
      await assertDenied(client.get(path), `${label} cannot read ${status} Group`);
    }
  }

  const clientCreation = groupFixture(`client_create_${nonce}`, ownerUid, [ownerUid, matchUid], {maxMembers: 4});
  for (const [client, label] of [[owner, 'creator'], [matchUser, 'member'], [stranger, 'nonmember'],
    [unverified, 'unverified student'], [nonUm, 'non-UM user'], [anon, 'anonymous user']]) {
    await assertDenied(client.set(`groups/client_create_${nonce}_${label.replaceAll(' ', '_')}`, clientCreation),
      `${label} cannot create a Group directly`);
  }

  for (const [client, label] of [[owner, 'creator'], [matchUser, 'member']]) {
    for (const [field, value] of [
      ['memberUids', [ownerUid]],
      ['createdByUid', matchUid],
      ['inviteCode', 'OTHER1'],
      ['inviteExpiresAt', new Date()],
      ['joinRequests', [{uid: strangerUid, requestedAt: new Date()}]],
      ['createdAt', new Date()],
      ['groupId', 'another_group'],
    ]) {
      await assertDenied(setGroup(client, {[field]: value}), `${label} cannot change server-owned ${field}`);
    }
  }
  await assertDenied(owner.set(groupPath, {updatedAt: new Date(0)}, ['updatedAt']),
    'client cannot choose Group updatedAt');
  await assertDenied(owner.delete(groupPath), 'client cannot delete a Group');
  await assertDenied(stranger.set(groupPath, {status: 'forming'}, ['status']),
    'nonmember cannot update a Group');
  await assertDenied(unverified.set(groupPath, {status: 'forming'}, ['status']),
    'unverified student cannot update a Group');
  await assertDenied(nonUm.set(groupPath, {status: 'forming'}, ['status']),
    'non-UM user cannot update a Group');
  await assertDenied(anon.set(groupPath, {status: 'forming'}, ['status']),
    'anonymous user cannot update a Group');

  await assertPermitted(setGroup(owner, {name: 'Updated fictional group'}),
    'creator can update the Group name');
  await assertDenied(setGroup(matchUser, {name: 'Forged group name'}),
    'non-creator cannot update the Group name');
  await assertPermitted(setGroup(owner, {maxMembers: 5}),
    'creator can change maxMembers within bounds');
  await assertPermitted(setGroup(owner, {maxMembers: 2}),
    'creator can set maxMembers to the current roster size');
  await assertDenied(setGroup(matchUser, {maxMembers: 6}),
    'non-creator cannot change maxMembers');
  for (const maxMembers of [1, 9, 2.5]) {
    await assertDenied(setGroup(owner, {maxMembers}), `creator cannot set invalid maxMembers ${maxMembers}`);
  }
  const threeMemberId = `rules_group_three_${nonce}`;
  await setFixture(`groups/${threeMemberId}`, groupFixture(threeMemberId, ownerUid,
    [ownerUid, matchUid, strangerUid], {maxMembers: 4}));
  await assertDenied(updateGroup(owner, project, threeMemberId, {maxMembers: 2}),
    'creator cannot reduce maxMembers below the current roster');

  await assertDenied(setGroup(owner, {status: 'confirmed'}),
    'Group cannot be confirmed while a member is not In');
  await assertPermitted(setGroup(matchUser, {
    memberStatus: [{uid: ownerUid, status: 'not_sure', note: ''}, {uid: matchUid, status: 'in', note: ''}],
  }), 'member can update their own status');
  await assertDenied(setGroup(matchUser, {
    memberStatus: [{uid: ownerUid, status: 'in', note: ''}, {uid: matchUid, status: 'in', note: ''}],
  }), 'member cannot change another member status');
  const allIn = members.map(uid => ({uid, status: 'in', note: ''}));
  await assertPermitted(setGroup(owner, {memberStatus: allIn}),
    'creator can update their own status');
  await assertDenied(setGroup(owner, {status: 'confirmed'}),
    'Group cannot be confirmed until every member accepts the split');
  await assertDenied(setGroup(matchUser, {status: 'dissolved'}),
    'client cannot dissolve a Group; the server handles dissolution');
  await assertPermitted(setGroup(matchUser, {
    checklist: {contractChecked: true, depositDiscussed: true, signerUid: matchUid},
  }), 'member can update the non-gating checklist and choose a member as signer');

  await assertDenied(setGroup(matchUser, {acceptedBy: [ownerUid]}),
    'member cannot record another member acceptance');
  await assertPermitted(setGroup(matchUser, {acceptedBy: [matchUid]}),
    'member can record their own acceptance');
  await assertPermitted(setGroup(owner, {acceptedBy: [ownerUid, matchUid]}),
    'creator can add their own acceptance without changing another');
  await assertDenied(setGroup(matchUser, {acceptedBy: [matchUid]}),
    'member cannot remove another member acceptance');
  await assertPermitted(setGroup(owner, {acceptedBy: [matchUid]}),
    'member can remove their own acceptance');
  await assertPermitted(setGroup(matchUser, {acceptedBy: []}),
    'member can clear their own acceptance');
  await assertPermitted(setGroup(matchUser, {acceptedBy: [matchUid]}),
    'member can accept again before a price change');
  await assertPermitted(setGroup(owner, {acceptedBy: [ownerUid, matchUid]}),
    'creator can add their own acceptance before a price change');
  await assertPermitted(setGroup(owner, {status: 'confirmed'}),
    'Group can be confirmed when every member is In and has accepted the split');
  await assertPermitted(setGroup(matchUser, {
    memberStatus: [{uid: ownerUid, status: 'in', note: ''}, {uid: matchUid, status: 'not_sure', note: ''}],
    status: 'forming',
  }), 'member can return a confirmed Group to forming by changing their own status');
  await assertDenied(setGroup(matchUser, {roomSplit: [{memberUid: ownerUid, roomType: 'master', priceSen: 120000}]}),
    'changing a price without resetting acceptances is denied');
  await assertPermitted(setGroup(matchUser, {
    roomSplit: [{memberUid: ownerUid, roomType: 'master', priceSen: 120000}],
    acceptedBy: [],
  }), 'member can change prices when every acceptance is reset');
  await assertDenied(setGroup(matchUser, {roomSplit: [{memberUid: strangerUid, roomType: 'small', priceSen: 1}]}),
    'room split cannot assign a nonmember');
  await assertDenied(setGroup(matchUser, {roomSplit: [{memberUid: ownerUid, roomType: 'small', priceSen: -1}]}),
    'room split cannot contain a negative price');
  await assertDenied(setGroup(matchUser, {splitOption: 'invented'}),
    'Group split option must be one of the supported values');
  await assertDenied(setGroup(matchUser, {
    memberStatus: [{uid: ownerUid, status: 'maybe', note: ''}, {uid: matchUid, status: 'in', note: ''}],
  }), 'Group member status must use a supported value');
  await assertDenied(setGroup(matchUser, {
    memberStatus: [{uid: ownerUid, status: 'in', note: 'x'.repeat(101)}, {uid: matchUid, status: 'in', note: ''}],
  }), 'Group member note must not exceed the app limit');
  await assertDenied(setGroup(matchUser, {checklist: {contractChecked: 'yes', depositDiscussed: false}}),
    'checklist values must be booleans');
  await assertDenied(setGroup(matchUser, {checklist: {contractChecked: false, depositDiscussed: false, signerUid: strangerUid}}),
    'signer must be a Group member');
  await assertDenied(setGroup(matchUser, {acceptedBy: [strangerUid]}),
    'acceptance list cannot contain a nonmember');
  await assertDenied(setGroup(matchUser, {unexpected: true}),
    'Group updates cannot add fields outside the schema');

  const additionalMembers = [];
  for (let index = 0; index < 5; index++) {
    const account = await createAuthUser(authBase, `group-size-${index}-${nonce}@siswa.um.edu.my`, 'pass123');
    additionalMembers.push({uid: account.uid, client: makeClient(base, account.token, project)});
  }
  const availableMembers = [
    {uid: ownerUid, client: owner},
    {uid: matchUid, client: matchUser},
    {uid: strangerUid, client: stranger},
    ...additionalMembers,
  ];
  for (const size of [3, 4, 8]) {
    const fullSplitId = `rules_group_full_split_${size}_${nonce}`;
    const fullSplitMembers = availableMembers.slice(0, size);
    const fullSplitUids = fullSplitMembers.map(member => member.uid);
    const fullSplitPath = `groups/${fullSplitId}`;
    const fullSplit = fullSplitMembers.map(member => ({
      memberUid: member.uid,
      roomType: 'single',
      priceSen: 100000,
    }));
    await setFixture(fullSplitPath, groupFixture(fullSplitId, ownerUid, fullSplitUids, {
      maxMembers: size,
    }));
    await assertPermitted(updateGroup(owner, project, fullSplitId, {
      roomSplit: fullSplit,
      splitOption: 'custom',
    }), `${size}-member Group can set a full room split`);

    let acceptedBy = [];
    for (const member of fullSplitMembers) {
      acceptedBy = [...acceptedBy, member.uid];
      await assertPermitted(updateGroup(member.client, project, fullSplitId, {acceptedBy}),
        `${size}-member Group member can accept the full split`);
    }

    let memberStatus = fullSplitMembers.map(member => ({uid: member.uid, status: 'not_sure', note: ''}));
    for (let index = 0; index < fullSplitMembers.length; index++) {
      memberStatus = memberStatus.map((status, statusIndex) => statusIndex === index
        ? {...status, status: 'in'} : status);
      await assertPermitted(updateGroup(fullSplitMembers[index].client, project, fullSplitId, {memberStatus}),
        `${size}-member Group member can mark their own status In`);
    }
    await assertPermitted(updateGroup(owner, project, fullSplitId, {status: 'confirmed'}),
      `${size}-member Group can confirm after full split acceptance`);
  }

  const listingId = `matrix_listing_${nonce}`;
  const evaluationId = `group_target_${nonce}`;
  await setFixture(`unitEvaluations/${evaluationId}`, {createdByUid: ownerUid, buildingName: 'Fictional target'});
  await assertPermitted(setGroup(matchUser, {targetListingId: listingId}),
    'member can select an existing Listing as the Target Unit');
  await assertDenied(setGroup(matchUser, {targetListingId: `missing_${nonce}`}),
    'member cannot select a missing Listing');
  await assertPermitted(setGroup(matchUser, {targetEvalId: evaluationId}),
    'member can select an existing Evaluation as the Target Unit');
  await assertDenied(setGroup(matchUser, {targetEvalId: `missing_${nonce}`}),
    'member cannot select a missing Evaluation');
  await assertPermitted(setGroup(matchUser, {targetListingId: null, targetEvalId: null}),
    'member can clear the Target Unit');

  await assertDenied(matchUser.get(`users/${ownerUid}/private/contact`),
    'Group membership alone does not unlock another member contact');
  await assertDenied(matchUser.get(`users/${ownerUid}/private/phone`),
    'Group membership alone does not unlock another member phone');
  await assertDenied(matchUser.get(`listings/matrix_location_listing_${nonce}/private/location`),
    'Group membership alone does not unlock an exact Unit address');

  const removedId = `rules_group_removed_${nonce}`;
  await setFixture(`groups/${removedId}`, groupFixture(removedId, ownerUid, members, {maxMembers: 4}));
  await setFixture(`groups/${removedId}`, {
    memberUids: [ownerUid],
    memberStatus: [{uid: ownerUid, status: 'not_sure', note: ''}],
    acceptedBy: [],
    status: 'dissolved',
  }, ['memberUids', 'memberStatus', 'acceptedBy', 'status']);
  await assertPermitted(owner.get(`groups/${removedId}`), 'remaining Group member can read after server removal');
  await assertDenied(matchUser.get(`groups/${removedId}`), 'server-removed member can no longer read the Group');
}

async function checkProductRules({authBase, firestoreHost, project}) {
  assert.equal(project, 'demo-jiran', 'Rules tests must never target a live project');
  assert.equal(firestoreHost, '127.0.0.1:8080', 'Rules tests require local Firestore');
  assert.equal(authBase, 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1', 'Rules tests require local Auth');
  const base = `http://${firestoreHost}/v1/projects/${project}/databases/(default)/documents`;
  const admin = makeClient(base, 'owner', project);
  const anon = makeClient(base, null, project);

  const nonce = Date.now();
  console.log('Setting up test accounts for NFR2 Security Rules suite...');
  const studentA = await createAuthUser(authBase, `student-a-${nonce}@siswa.um.edu.my`, 'pass123', true);
  const studentB = await createAuthUser(authBase, `student-b-${nonce}@siswa.um.edu.my`, 'pass123', true);
  const studentC = await createAuthUser(authBase, `student-c-${nonce}@siswa.um.edu.my`, 'pass123', true);
  const unverified = await createAuthUser(authBase, `unverified-${nonce}@siswa.um.edu.my`, 'pass123', false);
  const staff = await createAuthUser(authBase, `staff-${nonce}@um.edu.my`, 'pass123', true);
  const outsider = await createAuthUser(authBase, `outsider-${nonce}@example.com`, 'pass123', true);

  const clientA = makeClient(base, studentA.token, project);
  const clientB = makeClient(base, studentB.token, project);
  const clientC = makeClient(base, studentC.token, project);
  const clientUnverified = makeClient(base, unverified.token, project);
  const clientStaff = makeClient(base, staff.token, project);
  const clientOutsider = makeClient(base, outsider.token, project);

  let deniedCount = 0;
  let passedCount = 0;

  async function assertDenied(promise, label) {
    const res = await promise;
    assert.equal(res.status, 403, `Expected DENIED (403) for: ${label}, got ${res.status}`);
    deniedCount++;
  }

  async function assertPermitted(promise, label) {
    const res = await promise;
    const details = res.status >= 200 && res.status < 300 ? '' : `: ${await res.text()}`;
    assert.ok(res.status >= 200 && res.status < 300,
      `Expected PERMITTED (2xx) for: ${label}, got ${res.status}${details}`);
    passedCount++;
  }

  console.log('1. Testing Access Baseline (ADR-0006)...');
  const setAreaRes = await admin.set('areas/pantai_dalam', {name: 'Pantai Dalam', lat: 3.11, lng: 101.66});
  assert.equal(setAreaRes.status, 200, 'Admin setup area must succeed');

  await assertDenied(anon.get('areas/pantai_dalam'), 'Anonymous read');
  await assertDenied(clientUnverified.get('areas/pantai_dalam'), 'Unverified student read');
  await assertDenied(clientOutsider.get('areas/pantai_dalam'), 'Non-UM email read');
  await assertDenied(clientStaff.get('areas/pantai_dalam'), 'Staff um.edu.my email read');
  await assertPermitted(clientA.get('areas/pantai_dalam'), 'Verified siswa student read areas');
  await assertDenied(clientA.set('areas/pantai_dalam', {name: 'Hacked'}), 'Student write to areas');

  console.log('2. Testing Public Profile & Privacy Subdocuments (NFR2)...');
  await assertPermitted(
    clientA.set(`users/${studentA.uid}`, {uid: studentA.uid, initials: 'S.A.', gender: 'female', faculty: 'FSKTM', year: 2}),
    'Student A creates own public profile'
  );
  await assertDenied(
    clientB.set(`users/${studentA.uid}`, {uid: studentA.uid, initials: 'H.B.'}),
    'Student B writes to Student A public profile'
  );
  await assertPermitted(clientB.get(`users/${studentA.uid}`), 'Student B reads Student A public profile');

  await assertPermitted(
    clientA.set(`users/${studentA.uid}/private/profile`, {fullName: 'Student A Full', budgetMinSen: 30000, privacy: {showPhoneToConnections: false}}),
    'Student A creates own private profile'
  );
  await assertPermitted(clientA.get(`users/${studentA.uid}/private/profile`), 'Student A reads own private profile');
  await assertDenied(clientB.get(`users/${studentA.uid}/private/profile`), 'Student B reads Student A private profile');

  await assertPermitted(
    clientA.set(`users/${studentA.uid}/private/contact`, {firstName: 'Aisyah'}),
    'Student A creates own contact'
  );
  await assertPermitted(
    clientB.set(`users/${studentB.uid}/private/contact`, {firstName: 'Bob'}),
    'Student B creates own contact'
  );
  await assertPermitted(
    clientA.set(`users/${studentA.uid}/private/phone`, {phoneNumber: '+60123456789'}),
    'Student A creates own phone'
  );
  await assertPermitted(
    clientA.set(`users/${studentA.uid}/private/timetable`, {entries: [{day: 1, start: '09:00', end: '11:00', building: 'FSKTM'}]}),
    'Student A creates own timetable'
  );
  await assertPermitted(
    clientA.set(`users/${studentA.uid}/private/photo`, {photoUrl: 'https://example.com/photo.jpg'}),
    'Student A creates own photo'
  );

  await assertDenied(clientB.get(`users/${studentA.uid}/private/contact`), 'Stranger reads Student A contact before active Connection');
  await assertDenied(clientB.get(`users/${studentA.uid}/private/phone`), 'Stranger reads Student A phone before active Connection');
  await assertDenied(clientB.get(`users/${studentA.uid}/private/timetable`), 'Stranger reads Student A timetable');
  await assertDenied(clientB.get(`users/${studentA.uid}/private/photo`), 'Stranger reads Student A photo');

  console.log('3. Testing Contract Checks Privacy (ADR-0005)...');
  const contractCheck = {checkId: `cc_${nonce}`, uid: studentA.uid, summary: 'OK', aiGenerated: true,
    flags: [{level: 'ok', clause: '1. Parties', text: 'A usual clause.'}], deleteAfter: new Date(Date.now() + 30 * 86400000)};
  await assertDenied(clientA.set(`contractChecks/cc_${nonce}`, contractCheck), 'Student A writes a result of their own');
  await assertPermitted(admin.set(`contractChecks/cc_${nonce}`, {...contractCheck, createdAt: new Date()}), 'The server saves a result for Student A');
  await assertDenied(clientA.set(`contractChecks/cc_${nonce}`, {summary: 'Nothing to worry about.'}, ['summary']), 'Student A changes a saved result');
  await assertPermitted(clientA.get(`contractChecks/cc_${nonce}`), 'Student A reads own contract check');
  for (const [client, label] of [[clientB, 'Student B'], [clientUnverified, 'An unverified student']]) {
    await assertDenied(client.get(`contractChecks/cc_${nonce}`), `${label} reads Student A contract check`);
    await assertDenied(client.delete(`contractChecks/cc_${nonce}`), `${label} deletes Student A contract check`);
  }
  await assertPermitted(clientA.delete(`contractChecks/cc_${nonce}`), 'Student A deletes own contract check');

  console.log('3b. Testing Unit Evaluation privacy and ownership...');
  const evaluationId = `evaluation_${nonce}`;
  const evaluationGroupId = `evaluation_group_${nonce}`;
  const groupRes = await admin.set(`groups/${evaluationGroupId}`, {
    memberUids: [studentA.uid, studentB.uid],
    createdByUid: studentA.uid,
    targetEvalId: evaluationId,
  });
  assert.equal(groupRes.status, 200, 'Admin setup evaluation Group must succeed');
  const evaluation = {
    createdByUid: studentA.uid,
    buildingName: 'Fictional Building A',
    areaId: 'fictional-area',
    lat: 0,
    lng: 0,
    referenceUrl: 'Fictional property reference note; never fetched',
    totalRentSen: 150000,
    depositSen: 0,
    rooms: [
      {type: 'master', priceSen: 65000, assignedUid: studentA.uid},
      {type: 'medium', priceSen: 50000, assignedUid: studentB.uid},
      {type: 'small', priceSen: 35000, assignedUid: null},
    ],
    createdAt: new Date(),
    expiresAt: new Date(Date.now() + 90 * 24 * 60 * 60 * 1000),
  };
  await assertDenied(clientA.set(`unitEvaluations/forged_${nonce}`, {
    ...evaluation, createdByUid: studentB.uid,
  }), 'Student A cannot create an evaluation as Student B');
  await assertDenied(clientUnverified.set(`unitEvaluations/unverified_${nonce}`, {
    ...evaluation, createdByUid: unverified.uid,
  }), 'Unverified user cannot create a Unit Evaluation');
  await assertPermitted(clientA.set(`unitEvaluations/${evaluationId}`, evaluation),
    'Creator creates a private Unit Evaluation with E9.1 fields');
  await assertPermitted(clientA.get(`unitEvaluations/${evaluationId}`), 'Creator reads own Unit Evaluation');
  await assertPermitted(clientA.set(`unitEvaluations/${evaluationId}`,
    {groupId: evaluationGroupId}, ['groupId']), 'Creator attaches evaluation to a Group they belong to');
  await assertPermitted(clientB.get(`unitEvaluations/${evaluationId}`), 'Group member reads attached Unit Evaluation');
  for (const [fields, label] of [[{targetEvalId: 'another'}, 'chose another Evaluation'], [{targetEvalId: null}, 'has no Target Unit'],
    [{targetEvalId: evaluationId, status: 'dissolved'}, 'ended']]) {
    await admin.set(`groups/${evaluationGroupId}`, fields, Object.keys(fields));
    await assertDenied(clientB.get(`unitEvaluations/${evaluationId}`), `Member cannot read the Evaluation after the Group ${label}`);
    await assertPermitted(clientA.get(`unitEvaluations/${evaluationId}`), `Creator still reads it after the Group ${label}`);
  }
  await admin.set(`groups/${evaluationGroupId}`, {status: 'confirmed'}, ['status']);
  await assertPermitted(clientB.get(`unitEvaluations/${evaluationId}`), 'Member reads the Target Unit of a confirmed Group');
  await assertDenied(clientC.set(`unitEvaluations/nonmember_create_${nonce}`, {
    ...evaluation, createdByUid: studentC.uid, groupId: evaluationGroupId,
  }), 'Nonmember cannot create an evaluation attached to a Group');
  const privateEvaluationId = `private_${nonce}`;
  await assertPermitted(clientC.set(`unitEvaluations/${privateEvaluationId}`, {
    ...evaluation, createdByUid: studentC.uid, groupId: null,
  }), 'Nonmember creates a private evaluation with a null Group');
  await assertDenied(clientC.set(`unitEvaluations/${privateEvaluationId}`,
    {groupId: evaluationGroupId}, ['groupId']), 'Nonmember cannot attach own evaluation to a Group');
  for (const [client, label] of [[anon, 'Anonymous'], [clientUnverified, 'Unverified'],
    [clientStaff, 'Staff'], [clientOutsider, 'Non-UM'], [clientC, 'Nonmember']]) {
    await assertDenied(client.get(`unitEvaluations/${evaluationId}`), `${label} cannot read Unit Evaluation`);
  }
  await assertDenied(clientA.set(`unitEvaluations/${evaluationId}`,
    {createdByUid: studentB.uid}, ['createdByUid']), 'Creator cannot transfer evaluation ownership');
  await assertDenied(clientB.set(`unitEvaluations/${evaluationId}`,
    {buildingName: 'Changed by group member'}, ['buildingName']), 'Group member cannot edit Unit Evaluation');
  await assertDenied(clientB.delete(`unitEvaluations/${evaluationId}`), 'Group member cannot delete Unit Evaluation');
  await assertDenied(clientC.set(`unitEvaluations/${evaluationId}`,
    {buildingName: 'Changed by outsider'}, ['buildingName']), 'Nonmember cannot edit Unit Evaluation');
  await assertDenied(clientC.delete(`unitEvaluations/${evaluationId}`), 'Nonmember cannot delete Unit Evaluation');
  await assertPermitted(clientA.set(`unitEvaluations/${evaluationId}`,
    {buildingName: 'Fictional Building A, edited'}, ['buildingName']), 'Creator edits own Unit Evaluation');
  const secondGroupId = `target_group_${nonce}`;
  const targetGroup = groupFixture(secondGroupId, studentA.uid, [studentA.uid], {
    targetEvalId: null,
    maxMembers: 2,
  });
  const targetGroupRes = await admin.set(`groups/${secondGroupId}`, targetGroup);
  assert.equal(targetGroupRes.status, 200, 'Server setup target Group must succeed');
  await assertPermitted(updateGroup(clientA, project, secondGroupId, {targetEvalId: evaluationId}),
    'Member targets an existing Evaluation');
  await assertDenied(updateGroup(clientA, project, secondGroupId, {targetEvalId: `gone_${nonce}`}),
    'Member cannot target an Evaluation that does not exist');
  await assertDenied(clientA.set(`groups/new_${nonce}`, groupFixture(`new_${nonce}`, studentA.uid, [studentA.uid])),
    'Member cannot create a Group for an Evaluation that does not exist');
  await assertPermitted(clientA.delete(`unitEvaluations/${evaluationId}`), 'Creator deletes own Unit Evaluation');
  await assertPermitted(updateGroup(clientA, project, secondGroupId, {name: 'Fictional group'}),
    'Creator edits a Group whose Evaluation is gone');
  await assertPermitted(updateGroup(clientA, project, secondGroupId, {targetEvalId: null}),
    'Member clears the target');

  console.log('4. Testing Connection Unlocking Privacy (ADR-0007) and Connected Chats...');
  const pairId = studentA.uid < studentB.uid ? `${studentA.uid}_${studentB.uid}` : `${studentB.uid}_${studentA.uid}`;

  await assertDenied(clientA.set(`connections/${pairId}`, {status: 'active'}), 'Client creates connection');
  await assertDenied(clientA.delete(`connections/${pairId}`), 'Client deletes connection');

  // Verify that stranger C cannot create a chat without an active connection
  const chatCA = `chat_ca_${nonce}`;
  await assertDenied(
    clientC.set(`chats/${chatCA}`, {chatId: chatCA, participantUids: [studentC.uid, studentA.uid]}),
    'Stranger C creates chat with Student A without active connection'
  );

  const setConnRes = await admin.set(`connections/${pairId}`, {
    pairId,
    uidA: studentA.uid < studentB.uid ? studentA.uid : studentB.uid,
    uidB: studentA.uid < studentB.uid ? studentB.uid : studentA.uid,
    status: 'active',
  });
  assert.equal(setConnRes.status, 200, 'Admin setup connection must succeed');

  await assertPermitted(clientB.get(`users/${studentA.uid}/private/contact`), 'Connected Student B reads Student A firstName');
  await assertPermitted(clientA.get(`users/${studentB.uid}/private/contact`), 'Connected Student A reads Student B firstName');
  await assertDenied(clientC.get(`users/${studentA.uid}/private/contact`), 'Third-party Student C reads Student A contact');

  await assertDenied(clientB.get(`users/${studentA.uid}/private/phone`), 'Connected Student B reads phone when opt-in is false');
  await clientA.set(`users/${studentA.uid}/private/profile`, {privacy: {showPhoneToConnections: true}}, ['privacy']);
  await assertPermitted(clientB.get(`users/${studentA.uid}/private/phone`), 'Connected Student B reads phone when opt-in is true');
  // E10.1: turning the switch off hides the number from an existing Connection at once; other fields stay.
  const phoneSwitch = on => clientA.set(`users/${studentA.uid}/private/profile`, {privacy: {showPhoneToConnections: on}}, ['privacy.showPhoneToConnections']);
  await assertPermitted(phoneSwitch(false), 'Student A turns the phone switch off');
  await assertDenied(clientB.get(`users/${studentA.uid}/private/phone`), 'Connected Student B reads phone after the switch is turned off');
  await assertDenied(clientC.get(`users/${studentA.uid}/private/phone`), 'Stranger C reads phone after the switch is turned off');
  await assertDenied(clientB.set(`users/${studentA.uid}/private/phone`, {phoneNumber: '+60000000000'}), 'Connected Student B changes Student A phone');
  await assertDenied(clientB.set(`users/${studentA.uid}/private/profile`, {privacy: {showPhoneToConnections: true}}, ['privacy.showPhoneToConnections']), 'Connected Student B turns Student A phone switch on');
  await assertPermitted(clientA.get(`users/${studentA.uid}/private/phone`), 'Student A reads own phone while it is hidden');
  await assertPermitted(phoneSwitch(true), 'Student A turns the phone switch on again');
  await assertDenied(clientC.get(`users/${studentA.uid}/private/phone`), 'Stranger C reads phone while it is shared with Connections');

  // Connected Student A creates the chat with Student B (allowed because the Connection is active).
  // E5.2: the chat ID is the pair ID; full chat cases are in chat-rules.cjs (section 4b).
  const chatId = pairId;
  const chatPrefix = `projects/${project}/databases/(default)/documents`;
  const stamp = fields => fields.map(fieldPath => ({fieldPath, setToServerValue: 'REQUEST_TIME'}));
  await assertPermitted(
    clientA.commit([{update: {name: `${chatPrefix}/chats/${chatId}`,
      fields: encodeFields({chatId, participantUids: [studentA.uid, studentB.uid]})},
    updateTransforms: stamp(['createdAt', 'lastMessageAt'])}]),
    'Connected Student A creates chat with Student B'
  );
  await assertPermitted(
    clientB.commit([{update: {name: `${chatPrefix}/chats/${chatId}/messages/m1`,
      fields: encodeFields({messageId: 'm1', senderUid: studentB.uid, kind: 'text', text: 'Hello!', attachmentType: 'none'})},
    updateTransforms: stamp(['sentAt'])}]),
    'Participant B sends message in chat'
  );
  await assertDenied(
    clientC.commit([{update: {name: `${chatPrefix}/chats/${chatId}/messages/m2`,
      fields: encodeFields({messageId: 'm2', senderUid: studentC.uid, kind: 'text', text: 'Intruder', attachmentType: 'none'})},
    updateTransforms: stamp(['sentAt'])}]),
    'Stranger C sends message in chat'
  );
  await assertDenied(clientC.get(`chats/${chatId}`), 'Stranger C reads chat');

  // Participant ends connection
  await assertDenied(clientA.set(`connections/${pairId}`, {status: 'ended'}, ['status']), 'Participant ends connection without an end time');
  await assertDenied(clientA.set(`connections/${pairId}`, {status: 'ended', endedAt: new Date('2020-01-01T00:00:00Z')}, ['status', 'endedAt']), 'Participant ends connection with a time of their own');
  await assertPermitted(clientA.commit([{update: {name: `${chatPrefix}/connections/${pairId}`, fields: encodeFields({status: 'ended'})},
    updateMask: {fieldPaths: ['status']}, updateTransforms: stamp(['endedAt'])}]), 'Participant ends connection');
  // A second end would restart the 30 days after which the chat is deleted.
  for (const [client, who] of [[clientA, 'The same participant'], [clientB, 'The other participant']]) {
    await assertDenied(client.commit([{update: {name: `${chatPrefix}/connections/${pairId}`, fields: encodeFields({status: 'ended'})},
      updateMask: {fieldPaths: ['status']}, updateTransforms: stamp(['endedAt'])}]), `${who} ends an ended connection again`);
  }
  await assertDenied(clientC.set(`connections/${pairId}`, {status: 'ended'}, ['status']), 'Stranger ends connection');

  console.log('5. Testing Listing Requests & Location Privacy...');
  const listingId = `listing_${nonce}`;
  // Existing published Listing fixture; E2.1 clients create drafts only.
  await assertPermitted(
    admin.set(`listings/${listingId}`, {listingId, ownerUid: studentA.uid, totalRentSen: 120000,
      areaId: 'sample-area', buildingName: 'Fictional Building', buildingAddress: 'Jalan Fiksi 1', lat: 0, lng: 0, depositSen: 0,
      genderPref: 'any', amenities: [], photoUrls: [], isSample: true, status: 'active',
      createdAt: new Date(), expiresAt: new Date(Date.now() + 30 * 86400000)}),
    'Admin seeds published listing fixture'
  );

  // Host cannot change ownerUid on listing update
  await assertDenied(
    clientA.set(`listings/${listingId}`, {ownerUid: studentB.uid, totalRentSen: 130000}, ['ownerUid', 'totalRentSen']),
    'Host A attempts to change listing ownerUid'
  );
  await assertPermitted(
    clientA.set(`listings/${listingId}`, {ownerUid: studentA.uid, totalRentSen: 130000}, ['ownerUid', 'totalRentSen']),
    'Host A updates listing retaining same ownerUid'
  );

  await assertPermitted(
    clientA.set(`listings/${listingId}/private/location`, {exactAddress: 'A-12-03, Pantai Hillpark', residentUids: [studentA.uid]}),
    'Host A sets exact location'
  );

  await assertDenied(clientB.get(`listings/${listingId}/private/location`), 'Applicant reads exact address before request accepted');
  await assertPermitted(clientB.get(`listings/${listingId}`), 'Student reads the public Building address');

  const reqId = `${listingId}_${studentB.uid}`;

  // Requester cannot set hostUid to self to attempt self-acceptance
  await assertDenied(
    clientB.set(`listingRequests/${reqId}`, {requestId: reqId, listingId, hostUid: studentB.uid, requesterUid: studentB.uid, message: 'Fictional viewing request', status: 'pending'}),
    'Requester B sets hostUid to self to attempt self-acceptance'
  );

  // Requester cannot set mismatched hostUid
  await assertDenied(
    clientB.set(`listingRequests/${reqId}`, {requestId: reqId, listingId, hostUid: studentC.uid, requesterUid: studentB.uid, message: 'Fictional viewing request', status: 'pending'}),
    'Requester B sets hostUid to mismatched third party'
  );

  // Valid request: hostUid matches listing ownerUid and is not requester
  await assertPermitted(
    clientB.set(`listingRequests/${reqId}`, {requestId: reqId, listingId, hostUid: studentA.uid, requesterUid: studentB.uid, message: 'Fictional viewing request', status: 'pending'}),
    'Student B sends viewing request to Host A'
  );
  await assertDenied(clientC.get(`listingRequests/${reqId}`), 'Third-party reads listing request');

  await assertPermitted(
    clientA.set(`listingRequests/${reqId}`, {status: 'accepted'}, ['status']),
    'Host A accepts listing request'
  );

  await assertPermitted(clientB.get(`listings/${listingId}/private/location`), 'Accepted applicant B reads exact address');
  await assertDenied(clientC.get(`listings/${listingId}/private/location`), 'Unaccepted student C reads exact address');

  console.log('5b. Testing E2.1 private drafts and field validation...');
  console.log('Testing E2.1 Building picker area access...');
  await assertPermitted(admin.set(`areas/sample_${nonce}`, {
    areaId: `sample_${nonce}`, name: 'Fictional sample area', lat: 0, lng: 0,
  }), 'Admin seeds fictional area reference');
  for (const [client, label] of [[anon, 'Anonymous'], [clientUnverified, 'Unverified'],
    [clientStaff, 'Staff'], [clientOutsider, 'Non-UM']]) {
    await assertDenied(client.get(`areas/sample_${nonce}`), `${label} reads area reference`);
  }
  await assertPermitted(clientA.get(`areas/sample_${nonce}`), 'Verified UM student reads area reference');
  await assertDenied(clientA.set(`areas/sample_${nonce}`, {lat: 1}, ['lat']), 'Student cannot edit seeded area');
  const areaQuery = await fetch(`${base}:runQuery`, {
    method: 'POST', headers: {'Content-Type': 'application/json', Authorization: `Bearer ${studentA.token}`},
    body: JSON.stringify({structuredQuery: {from: [{collectionId: 'areas'}], limit: 501}}),
    signal: AbortSignal.timeout(10000),
  });
  await assertPermitted(Promise.resolve(areaQuery), 'Picker bounded areas query');
  const {makeListingDraft} = require('../functions/src/listing-draft');
  const draftId = `draft_${nonce}`;
  const draft = makeListingDraft({areaId: 'sample-area', buildingName: 'Fictional Building', buildingAddress: 'Jalan Fiksi 1',
    coordinateSource: 'area_center_estimate',
    lat: 0, lng: 0, totalRentSen: 100000, depositSen: 0, genderPref: 'any',
    amenities: ['wifi'], exactAddress: 'Fictional Unit 1'}, studentA.uid, draftId);
  const prefix = `projects/${project}/databases/(default)/documents`;
  const draftWrites = () => [
    {update: {name: `${prefix}/listings/${draftId}`, fields: encodeFields(draft.listing)},
      updateTransforms: ['createdAt', 'updatedAt'].map(fieldPath => ({fieldPath, setToServerValue: 'REQUEST_TIME'}))},
    {update: {name: `${prefix}/listings/${draftId}/private/location`, fields: encodeFields(draft.location)}},
  ];
  await assertDenied(clientA.commit(draftWrites().slice(0, 1)), 'Draft missing atomic private location');
  for (const [client, label] of [[anon, 'Anonymous'], [clientB, 'Forged owner'],
    [clientUnverified, 'Unverified'], [clientStaff, 'Staff'], [clientOutsider, 'Non-UM']]) {
    await assertDenied(client.commit(draftWrites()), `${label} draft creation`);
  }
  draft.listing.coordinateSource = 'verified';
  await assertDenied(clientA.commit(draftWrites()), 'Reject invented coordinate provenance on create');
  draft.listing.coordinateSource = 'area_center_estimate';
  await assertPermitted(clientA.commit(draftWrites()), 'Host creates draft and private location atomically');
  await assertDenied(clientA.set(`listings/${draftId}`, {}, ['coordinateSource']), 'Cannot erase estimate source');
  await assertDenied(clientA.set(`listings/${draftId}`, {coordinateSource: 'verified'}, ['coordinateSource']),
    'Cannot relabel estimates as verified');
  await assertPermitted(clientA.get(`listings/${draftId}`), 'Host reads draft');
  await assertPermitted(clientA.get(`listings/${draftId}/private/location`), 'Host reads draft address');
  await assertDenied(clientB.get(`listings/${draftId}`), 'Stranger reads draft');
  await assertDenied(anon.queryListings('status', 'active'), 'Anonymous Listing query');
  await assertDenied(clientB.queryListings(), 'Unfiltered query could include private drafts');
  await assertDenied(clientB.queryListings('status', 'draft'), 'Stranger queries all drafts');
  await assertPermitted(clientA.queryListings('ownerUid', studentA.uid), 'Host queries own Listings');
  await assertPermitted(clientB.queryListings('status', 'active'), 'Student queries active Listings');
  await assertDenied(clientB.get(`listings/${draftId}/private/location`), 'Stranger reads draft address');
  await assertDenied(clientB.set(`listings/${draftId}`, {depositSen: 1}, ['depositSen']), 'Stranger edits draft');
  for (const change of [{totalRentSen: 1.5}, {depositSen: -1}, {buildingName: 'x'.repeat(201)},
    {buildingAddress: 'x'.repeat(301)}, {buildingAddress: ''}, {buildingAddress: 42},
    {ownerUid: studentB.uid}, {listingId: 'different'}, {status: 'active'}, {isSample: true},
    {createdAt: new Date(0)}, {exactAddress: 'must stay private'}, {amenities: [false]},
    {photoUrls: ['http://example.com/x']}, {photoUrls: Array(6).fill('https://res.cloudinary.com/fixture/image/upload/x')},
    {lat: 91}, {genderPref: 'invalid'}, {expiresAt: new Date()}]) {
    await assertDenied(clientA.set(`listings/${draftId}`, change, Object.keys(change)),
      `Invalid draft update ${Object.keys(change)[0]}`);
  }
  await assertDenied(clientA.set(`listings/${draftId}`, {}, ['buildingName']), 'Cannot remove required field');
  await assertPermitted(clientA.set(`listings/${draftId}`, {depositSen: 100}, ['depositSen']), 'Host edits valid draft');
  await assertPermitted(clientA.set(`listings/${draftId}`, {buildingAddress: 'Jalan Fiksi 2'}, ['buildingAddress']),
    'Host edits the public Building address');
  await assertPermitted(clientA.set(`listings/${draftId}`, {
    photoUrls: [`https://res.cloudinary.com/fixture-cloud/image/upload/v1/listings/${draftId}/photo.jpg`],
  }, ['photoUrls']), 'Host stores Cloudinary URL');
  await assertDenied(clientA.set(`listings/${draftId}/private/location`,
    {exactAddress: 'Fictional Unit 1', residentUids: [studentA.uid, studentB.uid]}), 'Draft cannot grant stranger residency');
  await assertDenied(clientB.set(`listingRequests/${draftId}_${studentB.uid}`, {
    listingId: draftId, hostUid: studentA.uid, requesterUid: studentB.uid, status: 'pending',
  }), 'Draft cannot receive viewing requests');
  await assertDenied(clientA.delete(`listings/${draftId}`), 'Deletion deferred to Listing lifecycle');

  console.log('5b-2. Testing E2.2 Room prices...');
  const roomWrite = (roomId, fields, create) => ({
    update: {name: `${prefix}/rooms/${roomId}`, fields: encodeFields(fields)},
    updateTransforms: (create ? ['createdAt', 'updatedAt'] : ['updatedAt'])
      .map(fieldPath => ({fieldPath, setToServerValue: 'REQUEST_TIME'})),
    ...(create ? {currentDocument: {exists: false}} : {updateMask: {fieldPaths: Object.keys(fields).concat('updatedAt')}}),
  });
  const draftRoomId = `room_draft_${nonce}`;
  const draftRoom = {roomId: draftRoomId, listingId: draftId, type: 'master', priceSen: 45000, status: 'vacant'};
  await assertDenied(clientB.commit([roomWrite(draftRoomId, draftRoom, true)]), 'Stranger adds Room to a draft');
  for (const change of [{type: 'penthouse'}, {priceSen: 1.5}, {priceSen: -1}, {priceSen: 100001},
    {status: 'rented'}, {roomId: 'different'}, {occupiedByUid: 'resident-of-vacant-room'}, {exactAddress: 'private'}]) {
    await assertDenied(clientA.commit([roomWrite(draftRoomId, {...draftRoom, ...change}, true)]),
      `Invalid Room ${Object.keys(change)[0]}`);
  }
  await assertPermitted(clientA.commit([roomWrite(draftRoomId, draftRoom, true)]), 'Host adds a priced Room to the draft');
  await assertPermitted(clientA.get(`rooms/${draftRoomId}`), 'Host reads draft Room');
  await assertDenied(clientB.get(`rooms/${draftRoomId}`), 'Stranger reads draft Room price');
  await assertPermitted(clientA.commit([roomWrite(draftRoomId, {priceSen: 50000}, false)]), 'Host changes the Room price');
  await assertDenied(clientA.commit([roomWrite(draftRoomId, {listingId}, false)]), 'Room cannot move to another Listing');
  await assertDenied(clientA.commit([roomWrite(draftRoomId, {priceSen: 100001}, false)]), 'Room price above the Unit rent');
  await assertDenied(clientB.commit([roomWrite(draftRoomId, {priceSen: 1}, false)]), 'Stranger changes a Room price');
  const activeRoomId = `room_active_${nonce}`;
  await assertPermitted(admin.set(`rooms/${activeRoomId}`, {roomId: activeRoomId, listingId, type: 'small', priceSen: 30000,
    status: 'occupied', occupiedByUid: studentA.uid, createdAt: new Date(0), updatedAt: new Date(0)}), 'Seed an occupied Room of a published Listing');
  await assertPermitted(clientB.get(`rooms/${activeRoomId}`), 'Student reads a published Room price');
  await assertDenied(clientUnverified.get(`rooms/${activeRoomId}`), 'Unverified student reads a Room');
  const roomQuery = (token, id) => fetch(`${base}:runQuery`, {method: 'POST',
    headers: {'Content-Type': 'application/json', Authorization: `Bearer ${token}`},
    body: JSON.stringify({structuredQuery: {from: [{collectionId: 'rooms'}],
      where: {fieldFilter: {field: {fieldPath: 'listingId'}, op: 'EQUAL', value: {stringValue: id}}}, limit: 101}}),
    signal: AbortSignal.timeout(10000)});
  await assertPermitted(roomQuery(studentA.token, draftId), 'Host queries the Rooms of a draft');
  await assertDenied(roomQuery(studentB.token, draftId), 'Stranger queries the Rooms of a draft');
  await assertPermitted(roomQuery(studentB.token, listingId), 'Student queries the Rooms of a published Listing');

  await require('./listing-lifecycle-rules.cjs').checkListingLifecycleRules({
    base, prefix, admin, host: clientA, requester: clientB, stranger: clientC,
    blocked: [[anon, 'Anonymous'], [clientUnverified, 'Unverified'], [clientStaff, 'Staff'], [clientOutsider, 'Non-UM']],
    hostUid: studentA.uid, requesterUid: studentB.uid, strangerUid: studentC.uid,
    ineligibleOwners: [[clientUnverified, unverified.uid, 'Unverified'],
      [clientStaff, staff.uid, 'Staff'], [clientOutsider, outsider.uid, 'Non-UM']],
    encodeFields, assertDenied, assertPermitted, nonce,
  });
  await require('./match-rules.cjs').checkMatchRules({
    prefix, admin, host: clientA, requester: clientB, stranger: clientC,
    blocked: [[anon, 'Anonymous'], [clientUnverified, 'Unverified'], [clientStaff, 'Staff'], [clientOutsider, 'Non-UM']],
    hostUid: studentA.uid, requesterUid: studentB.uid, strangerUid: studentC.uid,
    encodeFields, assertDenied, assertPermitted, nonce,
  });
  await require('./ai-report-rules.cjs').checkAiReportRules({
    base, prefix, reporter: clientB, other: clientC,
    blocked: [[anon, 'Anonymous'], [clientUnverified, 'Unverified'], [clientStaff, 'Staff'], [clientOutsider, 'Non-UM']],
    reporterUid: studentB.uid, otherUid: studentC.uid, reporterToken: studentB.token,
    admin, encodeFields, assertDenied, assertPermitted, nonce,
  });
  await require('./report-rules.cjs').checkReportRules({
    prefix, host: clientA, reporter: clientB, other: clientC,
    blocked: [[anon, 'Anonymous'], [clientUnverified, 'Unverified'], [clientStaff, 'Staff'], [clientOutsider, 'Non-UM']],
    hostUid: studentA.uid, reporterUid: studentB.uid, otherUid: studentC.uid, listingId, draftId,
    encodeFields, assertDenied, assertPermitted, nonce,
  });
  await require('./move-in-rules.cjs').checkMoveInRules({
    prefix, admin, host: clientA, person: clientB, other: clientC,
    blocked: [[anon, 'Anonymous'], [clientUnverified, 'Unverified'], [clientStaff, 'Staff'], [clientOutsider, 'Non-UM']],
    hostUid: studentA.uid, personUid: studentB.uid, otherUid: studentC.uid,
    encodeFields, assertDenied, assertPermitted, nonce,
  });
  await require('./chat-rules.cjs').checkChatRules({
    prefix, admin, first: clientA, second: clientC, stranger: clientB,
    blocked: [[anon, 'Anonymous'], [clientUnverified, 'Unverified'], [clientStaff, 'Staff'], [clientOutsider, 'Non-UM']],
    firstUid: studentA.uid, secondUid: studentC.uid, encodeFields, assertDenied, assertPermitted, nonce,
  });

  console.log('5c. Testing verified UM Host through the real Worker handler and emulator Rules...');
  const {createListingWorker} = require('../worker/listings');
  const {webcrypto} = require('node:crypto');
  let providerCalls = 0;
  const worker = createListingWorker({cryptoApi: webcrypto, fetchImpl: async (url, options) => {
    if (String(url).startsWith('https://api.cloudinary.com/')) {
      providerCalls++;
      const id = options.body.get('public_id');
      return Response.json({public_id: id, resource_type: 'image', format: 'jpg',
        secure_url: `https://res.cloudinary.com/fixture-cloud/image/upload/v1/${id}.jpg`});
    }
    assert.ok(String(url).startsWith('http://127.0.0.1:8080/v1/projects/demo-jiran/'),
      'Host integration test must never call a live database');
    return fetch(url, options);
  }});
  const workerEnv = {MODE: 'local', FIREBASE_PROJECT_ID: 'demo-jiran', CLOUDINARY_CLOUD_NAME: 'fixture-cloud',
    CLOUDINARY_API_KEY: 'fake-key', CLOUDINARY_API_SECRET: 'fake-secret', CLOUDINARY_UPLOAD_PRESET: 'fixture'};
  const hostInput = {areaId: 'sample-area', buildingName: 'Fictional Building', lat: 0, lng: 0,
    coordinateSource: 'area_center_estimate', totalRentSen: 100000, depositSen: 0,
    genderPref: 'any', amenities: [], exactAddress: 'Fictional Unit 1', buildingAddress: 'Jalan Fiksi 1'};
  const workerRequest = (path, token, photo = false) => worker.fetch(new Request(`http://127.0.0.1${path}`, {
    method: 'POST', headers: {...(token ? {authorization: `Bearer ${token}`} : {}),
      'content-type': photo ? 'image/jpeg' : 'application/json'},
    body: photo ? new Uint8Array([255, 216, 255, 0]) : JSON.stringify(hostInput),
  }), workerEnv);
  assert.equal((await workerRequest('/listings', null)).status, 401);
  deniedCount++;
  const lookalike = await createAuthUser(authBase, `lookalike-${nonce}@siswa.um.edu.my.example.com`, 'pass123', true);
  for (const account of [unverified, staff, outsider, lookalike]) {
    await assertDenied(workerRequest('/listings', account.token), 'Worker denies ineligible Host creation');
  }
  const created = await workerRequest('/listings', studentA.token);
  assert.equal(created.status, 201);
  passedCount++;
  const savedId = (await created.json()).listingId;
  const saved = await clientA.get(`listings/${savedId}`);
  assert.equal(saved.status, 200);
  const savedFields = (await saved.json()).fields;
  assert.equal(savedFields.ownerUid.stringValue, studentA.uid);
  assert.equal(savedFields.status.stringValue, 'draft');
  assert.ok(!savedFields.exactAddress);
  await assertPermitted(clientA.get(`listings/${savedId}/private/location`), 'Worker-created address readable by Host');
  await assertDenied(clientB.get(`listings/${savedId}/private/location`), 'Worker-created address hidden from stranger');
  for (const account of [unverified, staff, outsider, lookalike, studentB]) {
    await assertDenied(workerRequest(`/listings/${savedId}/photos`, account.token, true),
      'Worker denies ineligible or non-owner photo upload');
  }
  assert.equal((await workerRequest(`/listings/${savedId}/photos`, null, true)).status, 401);
  deniedCount++;
  assert.equal(providerCalls, 0, 'Rejected Hosts never reach the photo provider');
  await assertPermitted(workerRequest(`/listings/${savedId}/photos`, studentA.token, true),
    'Verified Host uploads through a stub provider and real Rules');
  assert.equal(providerCalls, 1);

  console.log('5d. Testing E6.1 matchProfiles (owner only, validated answers)...');
  const profileWrite = (uid, answers, extra = {}) => ({
    update: {name: `${prefix}/matchProfiles/${uid}`, fields: encodeFields({uid, answers, ...extra})},
    updateTransforms: [{fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'}],
  });
  const fullAnswers = {sleep: 0, cleanliness: 3, noise: 1, cooking: 4, smoking: false, pets: true,
    budget: {minSen: 40000, maxSen: 60000}};
  await assertPermitted(clientA.commit([profileWrite(studentA.uid, {sleep: 1350})]), 'Owner saves a one-answer draft');
  await assertPermitted(clientA.commit([profileWrite(studentA.uid, fullAnswers)]), 'Owner saves all seven answers');
  await assertPermitted(clientA.get(`matchProfiles/${studentA.uid}`), 'Owner reads own answers');
  for (const [client, label] of [[clientB, 'Another student'], [anon, 'Anonymous'], [clientUnverified, 'Unverified'],
    [clientStaff, 'Staff'], [clientOutsider, 'Non-UM']]) {
    await assertDenied(client.get(`matchProfiles/${studentA.uid}`), `${label} reads someone's answers`);
  }
  await assertDenied(clientB.commit([profileWrite(studentA.uid, fullAnswers)]), 'Student writes another student\'s answers');
  await assertDenied(clientB.delete(`matchProfiles/${studentA.uid}`), 'Student deletes another student\'s answers');
  for (const change of [{sleep: 1440}, {sleep: -1}, {sleep: 1.5}, {cleanliness: 5}, {noise: -1}, {cooking: '4'},
    {smoking: 'no'}, {pets: 1}, {budget: {minSen: 70000, maxSen: 60000}}, {budget: {minSen: 0, maxSen: 0}},
    {budget: {minSen: 40000}}, {budget: {minSen: 40000, maxSen: 60000, extra: 1}}, {gender: 'male'}]) {
    await assertDenied(clientA.commit([profileWrite(studentA.uid, {...fullAnswers, ...change})]),
      `Invalid answer ${Object.keys(change)[0]} ${JSON.stringify(Object.values(change)[0])}`);
  }
  await assertDenied(clientA.commit([profileWrite(studentA.uid, fullAnswers, {score: 99})]), 'Extra top-level field');
  await assertDenied(clientA.commit([{update: {name: `${prefix}/matchProfiles/${studentA.uid}`,
    fields: encodeFields({uid: studentB.uid, answers: fullAnswers, updatedAt: new Date()})}}]), 'Forged uid and time');
  await assertPermitted(clientA.delete(`matchProfiles/${studentA.uid}`), 'Owner deletes own answers');

  console.log('5e. Testing E5.4 notification and FCM token access...');
  const notificationId = `notification_${nonce}`;
  const notificationPath = `notifications/${notificationId}`;
  const notification = {
    notificationId,
    recipientUid: studentA.uid,
    title: 'New connection request',
    body: 'Someone sent you a connection request.',
    type: 'connection_request',
    data: {type: 'connection_request', targetId: `request_${nonce}`},
    read: false,
    createdAt: new Date(),
  };
  const notificationSeed = await admin.set(notificationPath, notification);
  assert.equal(notificationSeed.status, 200, 'Admin setup notification must succeed');
  await assertPermitted(clientA.get(notificationPath), 'Recipient reads own notification');
  await assertPermitted(clientA.set(notificationPath, {read: true}, ['read']),
    'Recipient updates notification read to bool');
  await assertDenied(clientB.get(notificationPath), 'Non-recipient reads notification');
  await assertDenied(clientA.set(notificationPath, {title: 'Changed title'}, ['title']),
    'Recipient updates notification title');
  await assertDenied(clientA.set(notificationPath, {read: 'yes'}, ['read']),
    'Recipient updates notification read to non-bool');
  const clientCreatedNotificationId = `client_create_${nonce}`;
  await assertDenied(clientA.set(`notifications/${clientCreatedNotificationId}`,
    {...notification, notificationId: clientCreatedNotificationId}),
    'Client creates notification');
  await assertDenied(clientA.delete(notificationPath), 'Client deletes notification');

  const ownerTokenPath = `users/${studentA.uid}/fcmTokens/owner_token_${nonce}`;
  await assertPermitted(clientA.set(ownerTokenPath, {token: `owner-token-${nonce}`, platform: 'android'}),
    'Token owner creates FCM token');
  await assertPermitted(clientA.get(ownerTokenPath), 'Token owner reads FCM token');
  await assertPermitted(clientA.set(ownerTokenPath, {token: `owner-token-updated-${nonce}`, platform: 'android'}),
    'Token owner updates FCM token');
  await assertPermitted(clientA.delete(ownerTokenPath), 'Token owner deletes FCM token');

  const otherTokenPath = `users/${studentA.uid}/fcmTokens/other_token_${nonce}`;
  const otherTokenSeed = await admin.set(otherTokenPath, {
    token: `seed-token-${nonce}`,
    platform: 'android',
    updatedAt: new Date(),
  });
  assert.equal(otherTokenSeed.status, 200, 'Admin setup FCM token must succeed');
  await assertDenied(clientB.get(otherTokenPath), 'Other user reads FCM token');
  await assertDenied(clientB.set(`users/${studentA.uid}/fcmTokens/other_create_${nonce}`,
    {token: `other-token-${nonce}`, platform: 'android'}), 'Other user creates FCM token');
  await assertDenied(clientB.set(otherTokenPath, {token: `forged-token-${nonce}`, platform: 'android'}),
    'Other user updates FCM token');
  await assertDenied(clientB.delete(otherTokenPath), 'Other user deletes FCM token');

  const anonymousTokenPath = `users/${studentA.uid}/fcmTokens/anonymous_token_${nonce}`;
  const anonymousTokenSeed = await admin.set(anonymousTokenPath, {
    token: `anonymous-seed-${nonce}`,
    platform: 'android',
    updatedAt: new Date(),
  });
  assert.equal(anonymousTokenSeed.status, 200, 'Admin setup anonymous FCM token fixture must succeed');
  await assertDenied(anon.get(anonymousTokenPath), 'Unauthenticated user reads FCM token');
  await assertDenied(anon.set(`users/${studentA.uid}/fcmTokens/anonymous_create_${nonce}`,
    {token: `anonymous-token-${nonce}`, platform: 'android'}), 'Unauthenticated user creates FCM token');
  await assertDenied(anon.set(anonymousTokenPath, {token: `anonymous-update-${nonce}`, platform: 'android'}),
    'Unauthenticated user updates FCM token');
  await assertDenied(anon.delete(anonymousTokenPath), 'Unauthenticated user deletes FCM token');

  console.log('6. Testing Household & Co-household Data Isolation (Module 5)...');
  const householdId = `hh_${nonce}`;
  const setHhRes = await admin.set(`households/${householdId}`, {
    householdId,
    memberUids: [studentA.uid, studentB.uid], status: "active",
  });
  assert.equal(setHhRes.status, 200, 'Admin setup household must succeed');

  await assertPermitted(
    clientA.set(`expenses/exp_${nonce}`, {expenseId: `exp_${nonce}`, householdId, description: 'Wi-Fi', amountSen: 10000, paidByUid: studentA.uid, splitAmong: [{uid: studentA.uid, shareSen: 10000}], date: new Date(), settled: false}),
    'Household member A adds shared expense'
  );
  await assertPermitted(clientB.get(`expenses/exp_${nonce}`), 'Household member B reads shared expense');
  await assertDenied(clientC.get(`expenses/exp_${nonce}`), 'Non-member C reads shared expense');
  await assertDenied(clientC.get(`households/${householdId}`), 'Non-member C reads household');

  const setMemARes = await admin.set(`users/${studentA.uid}/private/membership`, {householdId});
  assert.equal(setMemARes.status, 200, 'Admin setup membership A must succeed');
  const setMemBRes = await admin.set(`users/${studentB.uid}/private/membership`, {householdId});
  assert.equal(setMemBRes.status, 200, 'Admin setup membership B must succeed');

  await assertPermitted(clientB.get(`users/${studentA.uid}/private/timetable`), 'Co-household member B reads timetable');
  await assertPermitted(clientB.get(`users/${studentA.uid}/private/photo`), 'Co-household member B reads photo');
  // Ary, 24 Dec 2026: the phone switch also applies inside the Household.
  const sharePhone = on => clientA.set(`users/${studentA.uid}/private/profile`, {privacy: {showPhoneToConnections: on}}, ['privacy.showPhoneToConnections']);
  await assertPermitted(sharePhone(false), 'Household member A turns the phone switch off');
  await assertDenied(clientB.get(`users/${studentA.uid}/private/phone`), 'Co-household member B reads phone while it is hidden');
  await assertPermitted(sharePhone(true), 'Household member A turns the phone switch on');
  await assertPermitted(clientB.get(`users/${studentA.uid}/private/phone`), 'Co-household member B reads phone while it is shared');
  await assertDenied(clientC.get(`users/${studentA.uid}/private/timetable`), 'Non-household member C reads timetable');

  await checkT23AccessMatrix({
    authBase, base, project, prefix: `projects/${project}/databases/(default)/documents`, admin,
    owner: clientA, ownerUid: studentA.uid, matchUser: clientB, matchUid: studentB.uid,
    stranger: clientC, strangerUid: studentC.uid, unverified: clientUnverified, unverifiedUid: unverified.uid,
    nonUm: clientOutsider, nonUmUid: outsider.uid, assertDenied, assertPermitted, nonce,
  });
  await checkGroupRules({
    authBase, base, project, admin, owner: clientA, ownerUid: studentA.uid,
    matchUser: clientB, matchUid: studentB.uid,
    stranger: clientC, strangerUid: studentC.uid, unverified: clientUnverified, nonUm: clientOutsider,
    anon, assertDenied, assertPermitted, nonce,
  });

  console.log(`\n========================================================`);
  console.log(`PASS: All NFR2 Security Rules checks succeeded!`);
  console.log(`Verified Denials (Unauthorized cases rejected): ${deniedCount}`);
  console.log(`Verified Permissions (Authorized cases allowed):  ${passedCount}`);
  console.log(`========================================================\n`);
}

module.exports = {checkProductRules, makeClient, encodeFields, createAuthUser};

if (require.main === module) {
  const authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST || '127.0.0.1:9099';
  const firestoreHost = process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8080';
  const project = 'demo-jiran';
  const authBase = `http://${authHost}/identitytoolkit.googleapis.com/v1`;

  checkProductRules({authBase, firestoreHost, project})
    .catch((err) => {
      console.error('NFR2 Security Rules Test Failure:', err);
      process.exit(1);
    });
}
