const assert = require('node:assert/strict');
const {makeClient, encodeFields, createAuthUser} = require('./product-rules-smoke.cjs');

async function checkHouseholdRules({authBase, firestoreHost, project}) {
  assert.equal(project, 'demo-jiran');
  assert.equal(firestoreHost, '127.0.0.1:8080');
  const root = `projects/${project}/databases/(default)/documents`;
  const base = `http://${firestoreHost}/v1/${root}`;
  const nonce = Date.now();
  const users = [];
  for (const [name, domain, verified] of [['a', 'siswa.um.edu.my', true],
    ['b', 'siswa.um.edu.my', true], ['c', 'siswa.um.edu.my', true],
    ['unverified', 'siswa.um.edu.my', false], ['staff', 'um.edu.my', true], ['external', 'example.com', true]]) {
    users.push(await createAuthUser(authBase, `${name}-hh-${nonce}@${domain}`, 'fake-test-password', verified));
  }
  const [a, b, c] = users.map(u => u.uid);
  const clients = users.map(u => makeClient(base, u.token, project));
  const [A, B, C] = clients;
  const admin = makeClient(base, 'owner', project);
  const invalid = [...clients.slice(3), makeClient(base, null, project)];
  let allowed = 0;
  let denied = 0;
  async function ok(promise, label) {
    const response = await promise;
    assert.equal(response.status, 200, `${label}: ${await response.text()}`);
    allowed++;
  }
  async function no(promise, label) {
    const response = await promise;
    assert.equal(response.status, 403, `${label}: ${await response.text()}`);
    denied++;
  }
  const h = `solo_${nonce}`;
  function write(path, data, timestamps = [], mask) {
    return {update: {name: `${root}/${path}`, fields: encodeFields(data)},
      ...(timestamps.length ? {updateTransforms: timestamps.map(fieldPath => ({fieldPath, setToServerValue: 'REQUEST_TIME'}))} : {}),
      ...(mask ? {updateMask: {fieldPaths: mask}} : {})};
  }
  function solo(id, uid) {
    return [write(`households/${id}`, {householdId: id, memberUids: [uid], hostUid: uid,
      name: 'Fictional UM Unit', inviteCode: 'ABC123', rules: [], status: 'active'}, ['createdAt', 'updatedAt']),
    write(`users/${uid}/private/membership`, {householdId: id}, ['updatedAt'])];
  }
  await no(A.commit([solo(h, a)[0]]), 'solo create without membership');
  await no(A.commit([solo(h, a)[1]]), 'membership claim without household');
  for (const client of invalid) await no(client.commit(solo(h, a)), 'unverified/non-UM/anonymous creation');
  await no(B.commit(solo(h, a)), 'impersonated creator');
  const listingCreate = solo(h, a);
  listingCreate[0].update.fields.listingId = {stringValue: 'unowned-listing'};
  await no(A.commit(listingCreate), 'client Group/Listing conversion denied');
  const pricedCreate = solo(h, a);
  pricedCreate[0].update.fields.roomPrices = encodeFields({x: {[a]: 100}}).x;
  await no(A.commit(pricedCreate), 'client writes agreed Group prices');
  const twoMembers = solo(h, a);
  twoMembers[0].update.fields.memberUids = encodeFields({x: [a, b]}).x;
  await no(A.commit(twoMembers), 'client adds another member at creation');
  await ok(A.commit(solo(h, a)), 'solo student creation');
  await no(A.commit(solo(`second_${nonce}`, a)), 'second active household');
  await no(A.delete(`users/${a}/private/membership`), 'membership deletion bypass');
  await no(A.set(`users/${a}/private/membership`, {householdId: null}), 'membership release bypass');
  await no(B.commit([solo(`steal_${nonce}`, b)[0], solo(`steal_${nonce}`, a)[1]]), 'claim somebody else pointer');
  const concurrent = await Promise.all([C.commit(solo(`race1_${nonce}`, c)), C.commit(solo(`race2_${nonce}`, c))]);
  assert.deepEqual(concurrent.map(r => r.status).sort(), [200, 403], 'one concurrent claim wins');
  allowed++;
  denied++;
  await ok(admin.set(`households/${h}`, {memberUids: [a, b]}, ['memberUids']), 'server adds member fixture');
  const expId = `expense_${nonce}`;
  const choreId = `chore_${nonce}`;
  const expense = {expenseId: expId, householdId: h, description: 'Fictional bill', amountSen: 101,
    paidByUid: a, splitAmong: [{uid: a, shareSen: 51}, {uid: b, shareSen: 50}], date: new Date(), settled: false};
  const chore = {choreId, householdId: h, task: 'Clean kitchen', frequency: 'weekly', rotation: [a, b],
    currentUid: a, dueDate: new Date(), done: false};
  const expenseWrite = () => write(`expenses/${expId}`, expense, ['createdAt']);
  const choreWrite = () => write(`chores/${choreId}`, chore, ['createdAt', 'updatedAt']);
  for (const client of [C, ...invalid]) {
    await no(client.commit([expenseWrite()]), 'outsider creates expense');
    await no(client.commit([choreWrite()]), 'outsider creates chore');
  }
  for (const patch of [{amountSen: 1.5}, {amountSen: -1}, {amountSen: 102}, {paidByUid: c},
    {splitAmong: [{uid: c, shareSen: 101}]}, {splitAmong: [{uid: a, shareSen: 51}, {uid: a, shareSen: 50}]},
    {splitAmong: [{uid: a, shareSen: -1}, {uid: b, shareSen: 102}]}, {unexpected: true}]) {
    await no(A.commit([write(`expenses/${expId}`, {...expense, ...patch}, ['createdAt'])]), 'invalid expense');
  }
  for (const patch of [{frequency: 'yearly'}, {rotation: [a, c]}, {rotation: [a, a]}, {currentUid: c},
    {done: 'yes'}, {task: ''}, {unexpected: true}]) {
    await no(A.commit([write(`chores/${choreId}`, {...chore, ...patch}, ['createdAt', 'updatedAt'])]), 'invalid chore');
  }
  await ok(A.commit([expenseWrite()]), 'member creates expense');
  await ok(B.commit([choreWrite()]), 'member creates chore');
  const paths = [`households/${h}`, `expenses/${expId}`, `chores/${choreId}`];
  for (const path of paths) {
    await ok(A.get(path), 'member reads');
    await ok(B.get(path), 'second member reads');
    for (const client of [C, ...invalid]) {
      await no(client.get(path), 'outsider reads');
      await no(client.set(path, {unexpected: true}, ['unexpected']), 'outsider updates');
      await no(client.delete(path), 'outsider deletes');
    }
  }
  for (const patch of [{memberUids: [a, b, c]}, {hostUid: b}, {inviteCode: 'ZZZZZZ'},
    {householdId: 'other'}, {createdAt: new Date()}, {rules: [{text: 'spoof', acceptedBy: [b]}]}]) {
    await no(A.commit([write(`households/${h}`, patch, ['updatedAt'], Object.keys(patch))]), 'immutable Household fields');
  }
  await no(A.delete(`households/${h}`), 'client deletes household');
  await no(B.commit([write(`households/${h}`, {status: 'closed'}, ['closedAt', 'updatedAt'], ['status'])]),
    'non-Host member closes household');
  await ok(B.commit([write(`households/${h}`, {name: 'Renamed fictional unit'}, ['updatedAt'], ['name'])]),
    'non-Host member renames household');
  // E7.3: the area a member chooses in Household settings.
  const setArea = (client, areaId) => client.commit([write(`households/${h}`, {areaId}, ['updatedAt'], ['areaId'])]);
  await ok(setArea(A, 'kerinchi'), 'Host chooses the area');
  await ok(setArea(B, 'pantai_dalam'), 'non-Host member changes the area');
  for (const client of [C, ...invalid]) await no(setArea(client, 'kerinchi'), 'outsider chooses the area');
  for (const areaId of ['', 7, 'a'.repeat(129)]) await no(setArea(A, areaId), 'invalid area');
  await no(A.set(`expenses/${expId}`, {householdId: 'other'}, ['householdId']), 'expense reparent');
  await no(A.commit([write(`chores/${choreId}`, {householdId: 'other'}, ['updatedAt'], ['householdId'])]), 'chore reparent');
  await ok(B.set(`expenses/${expId}`, {settled: true}, ['settled']), 'member updates expense');
  await ok(A.set(`expenses/${expId}`, {description: 'Updated fictional bill'}, ['description']), 'member edits expense fields');
  await ok(A.commit([write(`chores/${choreId}`, {done: true}, ['updatedAt'], ['done'])]), 'member updates chore');
  await ok(A.delete(`expenses/${expId}`), 'active member deletes expense');
  await ok(B.delete(`chores/${choreId}`), 'active member deletes chore');
  await ok(A.commit([expenseWrite(), choreWrite()]), 'restore data');
  const badId = `..\\users\\${c}`;
  await no(A.commit([write(`expenses/${badId}`, {...expense, expenseId: badId}, ['createdAt'])]), 'expense ID that looks like a path');
  await no(A.commit([write(`chores/${badId}`, {...chore, choreId: badId}, ['createdAt', 'updatedAt'])]), 'chore ID that looks like a path');
  // Leaver fixture: server captures only this student's balance, then removes their UID.
  const history = `households/${h}/balanceHistory/${b}`;
  await ok(admin.set(history, {balanceSen: -50, capturedAt: new Date()}), 'server snapshot fixture');
  await ok(admin.set(`households/${h}`, {memberUids: [a]}, ['memberUids']), 'server leave fixture');
  await ok(A.set(`expenses/${expId}`, {settled: true}, ['settled']), 'settle preserved historical split after leave');
  await ok(B.get(history), 'leaver reads own balance');
  for (const client of [A, C, ...invalid]) await no(client.get(history), 'others cannot read leaver balance');
  for (const path of paths) await no(B.get(path), 'leaver cannot read shared documents');
  await no(B.set(history, {balanceSen: 0}), 'leaver edits snapshot');
  await no(B.delete(history), 'leaver deletes snapshot');
  await no(B.set(`households/${h}/balanceHistory/${a}`, {balanceSen: 0}), 'leaver creates snapshot');
  const close = () => write(`households/${h}`, {status: 'closed'}, ['closedAt', 'updatedAt'], ['status']);
  await no(A.commit([close(), write(`expenses/${expId}`, {settled: true}, [], ['settled'])]), 'close and expense write atomic bypass');
  await no(A.commit([close(), write(`chores/${choreId}`, {done: true}, ['updatedAt'], ['done'])]), 'close and chore write atomic bypass');
  await no(A.commit([write(`households/${h}`, {status: 'closed', closedAt: new Date(0)}, ['updatedAt'], ['status', 'closedAt'])]), 'backdated closure');
  await ok(A.commit([close()]), 'close household');
  for (const path of paths) {
    await ok(A.get(path), 'closed retained reads');
    await no(A.delete(path), 'closed deletes denied');
  }
  await ok(B.get(history), 'closed leaver history');
  await no(A.commit([close()]), 'closed timestamp cannot reset');
  await no(setArea(A, 'kerinchi'), 'area of a closed Household');
  await no(A.commit([write(`households/${h}`, {status: 'active'}, ['updatedAt'], ['status'])]), 'cannot reopen');
  await no(A.set(`expenses/${expId}`, {settled: true}, ['settled']), 'closed expense update');
  await no(A.commit([write(`chores/${choreId}`, {done: true}, ['updatedAt'], ['done'])]), 'closed chore update');
  await no(A.commit([write(`expenses/new_${nonce}`, {...expense, expenseId: `new_${nonce}`}, ['createdAt'])]), 'closed expense create');
  await no(A.commit([write(`chores/new_${nonce}`, {...chore, choreId: `new_${nonce}`}, ['createdAt', 'updatedAt'])]), 'closed chore create');
  await no(A.set(`households/${h}/unknown/doc`, {data: 'no'}), 'unknown subcollection denied');
  await ok(A.commit(solo(`replacement_${nonce}`, a)), 'closed pointer permits new active household');
  await ok(A.get(`households/${h}`), 'old closed history retained after new household');
  const largeId = `eight_${nonce}`;
  const eight = [a, b, c, 'fictional4', 'fictional5', 'fictional6', 'fictional7', 'fictional8'];
  await ok(admin.set(`households/${largeId}`, {memberUids: eight, status: 'active'}), 'eight-member validation fixture');
  const fullExpense = {...expense, expenseId: largeId, householdId: largeId, amountSen: 8,
    splitAmong: eight.map(uid => ({uid, shareSen: 1}))};
  await ok(A.commit([write(`expenses/${largeId}`, fullExpense, ['createdAt'])]), 'eight valid splits within Rules expression budget');
  await ok(B.set(`expenses/${largeId}`, {description: 'Eight-share edited bill'}, ['description']), 'eight-share edit');
  const query = async (client, collectionId, id) => {
    const token = client === A ? users[0].token : users[2].token;
    return fetch(`${base}:runQuery`, {method: 'POST', headers: {'Content-Type': 'application/json', Authorization: `Bearer ${token}`},
      body: JSON.stringify({structuredQuery: {from: [{collectionId}], ...(id ? {where: {fieldFilter: {
        field: {fieldPath: 'householdId'}, op: 'EQUAL', value: {stringValue: id}}}} : {})}})});
  };
  for (const collection of ['expenses', 'chores']) {
    await ok(query(A, collection, h), 'member scoped query');
    await no(query(C, collection, h), 'nonmember scoped query');
    await no(query(A, collection), 'unscoped query denied');
  }
  // Exercise the actual REST cleanup adapter against nested and top-level emulator records.
  const {createHouseholdCleanupStore, cleanupClosedHouseholds} = require('../worker/household-cleanup');
  const oldId = `expired_${nonce}`;
  const oldPath = `households/${oldId}`;
  await ok(admin.set(oldPath, {status: 'closed', closedAt: new Date('2026-06-06T00:00:00Z'),
    memberUids: [a]}), 'expired retention fixture');
  await ok(admin.set(`expenses/old_${nonce}`, {householdId: oldId}), 'expired linked expense');
  await ok(admin.set(`chores/old_${nonce}`, {householdId: oldId}), 'expired linked chore');
  await ok(admin.commit([write(`expenses/..\\users\\${c}`, {householdId: oldId})]), 'expired expense named like a path');
  await ok(admin.set(`users/${c}/private/budget`, {fixture: true}), 'data of an unrelated student');
  await ok(admin.set(`${oldPath}/balanceHistory/${a}`, {balanceSen: 0}), 'expired history');
  await ok(admin.set(`${oldPath}/missing/parent/deep/child`, {fixture: true}), 'missing intermediate fixture');
  const store = createHouseholdCleanupStore({projectId: project, accessToken: 'owner', emulatorHost: firestoreHost});
  const cleanup = await cleanupClosedHouseholds(store, {now: new Date('2026-12-06T00:00:00Z'), maxDeletes: 2});
  assert.equal(cleanup.incomplete, true);
  assert.equal((await admin.get(oldPath)).status, 200, 'parent retained for resume');
  const resumed = await cleanupClosedHouseholds(store, {now: new Date('2026-12-06T00:00:00Z')});
  assert.equal(resumed.deletedHouseholds, 1);
  for (const path of [oldPath, `expenses/old_${nonce}`, `chores/old_${nonce}`,
    `${oldPath}/balanceHistory/${a}`, `${oldPath}/missing/parent/deep/child`]) {
    assert.equal((await admin.get(path)).status, 404, 'cleanup deletes descendant and parent');
  }
  assert.equal((await admin.get(`users/${c}/private/budget`)).status, 200, 'cleanup never reaches another student');
  await ok(A.get(`users/${a}/private/membership`), 'cleanup preserves new household membership');
  await ok(A.get(`households/${h}`), 'cleanup preserves recent closed Household');

  // Verify inviteCodeCreatedAt, hostUid: null, occupant_* splitAmong, and listings.activeHouseholdId rules.
  const hhExtId = `hh_ext_${nonce}`;
  const lstExtId = `lst_ext_${nonce}`;
  const roomExtId = `room_ext_${nonce}`;
  const sampleDate = new Date('2026-12-25T12:00:00Z');
  await ok(admin.commit([write(`households/${hhExtId}`, {
    householdId: hhExtId,
    memberUids: [a, b],
    hostUid: null,
    name: 'Shared Unit',
    inviteCode: 'EXT123',
    inviteCodeCreatedAt: sampleDate,
    rules: [],
    status: 'active',
    listingId: lstExtId,
  }, ['createdAt', 'updatedAt'])]), 'admin seed household with inviteCodeCreatedAt and null hostUid');
  await ok(A.commit([write(`households/${hhExtId}`, {name: 'Renamed Unit'}, ['updatedAt'], ['name', 'updatedAt'])]),
    'remaining member can rename household with inviteCodeCreatedAt and null hostUid');
  await no(A.commit([write(`households/${hhExtId}`, {inviteCodeCreatedAt: new Date()}, ['updatedAt'],
    ['inviteCodeCreatedAt', 'updatedAt'])]), 'member cannot modify inviteCodeCreatedAt');
  await ok(admin.set(`rooms/${roomExtId}`, {
    roomId: roomExtId,
    listingId: lstExtId,
    type: 'small',
    status: 'occupied',
    priceSen: 4000,
  }), 'admin seed occupied Room without an account occupant');
  await ok(admin.commit([write(`expenses/exp_occ_${nonce}`, {
    expenseId: `exp_occ_${nonce}`,
    householdId: hhExtId,
    description: 'Rent',
    amountSen: 10000,
    paidByUid: a,
    splitAmong: [{uid: a, shareSen: 6000}, {uid: `occupant_small__${roomExtId}`, roomId: roomExtId, shareSen: 4000}],
    date: sampleDate,
    settled: false,
  }, ['createdAt'])]), 'admin seed baseline for occupant split');
  await ok(B.commit([write(`expenses/exp_occ_client_${nonce}`, {
    expenseId: `exp_occ_client_${nonce}`,
    householdId: hhExtId,
    description: 'Water',
    amountSen: 5000,
    paidByUid: b,
    splitAmong: [{uid: b, shareSen: 3000}, {uid: `occupant_small__${roomExtId}`, roomId: roomExtId, shareSen: 2000}],
    date: sampleDate,
    settled: false,
  }, ['createdAt'])]), 'member can create expense for an actual anonymous Room occupant');
  await no(B.commit([write(`expenses/exp_fake_occupant_${nonce}`, {
    expenseId: `exp_fake_occupant_${nonce}`,
    householdId: hhExtId,
    description: 'Fabricated occupant',
    amountSen: 5000,
    paidByUid: b,
    splitAmong: [{uid: `occupant_small__fake_${nonce}`, shareSen: 5000}],
    date: sampleDate,
    settled: false,
  }, ['createdAt'])]), 'member cannot use fabricated occupant ID without a Room reference');
  await no(B.commit([write(`expenses/exp_wrong_occupant_${nonce}`, {
    expenseId: `exp_wrong_occupant_${nonce}`,
    householdId: hhExtId,
    description: 'Mismatched room type',
    amountSen: 5000,
    paidByUid: b,
    splitAmong: [{uid: `occupant_master__${roomExtId}`, roomId: roomExtId, shareSen: 5000}],
    date: sampleDate,
    settled: false,
  }, ['createdAt'])]), 'member cannot assign an actual Room to a fabricated occupant type');
  await no(B.commit([write(`expenses/exp_nonmember_${nonce}`, {
    expenseId: `exp_nonmember_${nonce}`,
    householdId: hhExtId,
    description: 'Invalid',
    amountSen: 5000,
    paidByUid: b,
    splitAmong: [{uid: c, shareSen: 5000}],
    date: sampleDate,
    settled: false,
  }, ['createdAt'])]), 'member cannot split with non-member uid');

  const splitHouseholdId = `hh_many_splits_${nonce}`;
  await ok(admin.set(`households/${splitHouseholdId}`, {
    householdId: splitHouseholdId,
    memberUids: [a],
    hostUid: a,
    name: 'Fictional Split Test Unit',
    inviteCode: `S${String(nonce).slice(-5)}`,
    inviteCodeCreatedAt: sampleDate,
    rules: [],
    status: 'active',
    listingId: lstExtId,
  }), 'admin seed one-member split Household');
  const anonymousRooms = Array.from({length: 7}, (_, i) => {
    const roomId = `room_many_${nonce}_${i + 1}`;
    const type = i < 3 ? 'small' : i < 5 ? 'medium' : 'master';
    return {roomId, type};
  });
  for (const room of anonymousRooms) {
    await ok(admin.set(`rooms/${room.roomId}`, {
      roomId: room.roomId,
      listingId: lstExtId,
      type: room.type,
      status: 'occupied',
      priceSen: 1000,
    }), 'admin seed occupied anonymous Room for split limit test');
  }
  const anonymousUid = room => `occupant_${room.type}__${room.roomId}`;
  const splitExpense = (expenseId, description, shareAmong, householdId = splitHouseholdId) => ({
    expenseId,
    householdId,
    description,
    amountSen: shareAmong.length * 2500,
    paidByUid: a,
    splitAmong: shareAmong,
    date: sampleDate,
    settled: false,
  });
  const threeAnonShares = [
    {uid: a, shareSen: 2500},
    ...anonymousRooms.slice(0, 3).map(room => ({
      uid: anonymousUid(room), roomId: room.roomId, shareSen: 2500,
    })),
  ];
  const threeShareExpenseId = `exp_three_anon_${nonce}`;
  const threeShareExpense = splitExpense(threeShareExpenseId, 'Three anonymous Rooms', threeAnonShares);
  await ok(A.commit([write(`expenses/${threeShareExpenseId}`, threeShareExpense, ['createdAt'])]),
    'one member plus three anonymous occupants creates expense');
  await ok(A.commit([write(`expenses/${threeShareExpenseId}`, {
    ...threeShareExpense, description: 'Edited three anonymous Rooms',
  }, [], ['description'])]), 'one member plus three anonymous occupants edits unchanged split');

  const eightShareHouseholdId = `hh_eight_share_${nonce}`;
  const eightMemberUids = [a, b, c, 'fixture_member_4', 'fixture_member_5', 'fixture_member_6',
    'fixture_member_7', 'fixture_member_8'];
  await ok(admin.set(`households/${eightShareHouseholdId}`, {
    householdId: eightShareHouseholdId,
    memberUids: eightMemberUids,
    hostUid: a,
    name: 'Fictional Eight-Share Unit',
    inviteCode: `E${String(nonce).slice(-5)}`,
    inviteCodeCreatedAt: sampleDate,
    rules: [],
    status: 'active',
    listingId: lstExtId,
  }), 'admin seed eight-member split Household');
  const eightShares = eightMemberUids.map(uid => ({uid, shareSen: 2500}));
  const eightShareExpenseId = `exp_eight_shares_${nonce}`;
  const eightShareExpense = splitExpense(
    eightShareExpenseId, 'Eight shares', eightShares, eightShareHouseholdId);
  await ok(A.commit([write(`expenses/${eightShareExpenseId}`, eightShareExpense, ['createdAt'])]),
    'expense shared by eight members is created');
  await ok(A.commit([write(`expenses/${eightShareExpenseId}`, {
    ...eightShareExpense, description: 'Edited eight shares',
  }, [], ['description'])]), 'expense shared by eight members edits its description');
  await no(A.commit([write(`expenses/${eightShareExpenseId}`, {
    ...eightShareExpense,
    splitAmong: [{uid: `occupant_small__fake_${nonce}`, roomId: `fake_${nonce}`, shareSen: 20000}],
  }, [], ['splitAmong'])]), 'changed eight-share split revalidates and rejects fabricated Room occupant');

  // Eight shares is the largest split. Every mix must stay below the 1000-expression limit of the Rules engine.
  const occupantShare = room => ({uid: anonymousUid(room), roomId: room.roomId, shareSen: 2500});
  for (const members of [1, 2, 3, 4]) {
    const mixId = `hh_mix_${members}_${nonce}`;
    // The caller is last in the list, the most expensive place to be found.
    const memberUids = [...eightMemberUids.slice(3, 2 + members), a];
    const mix = `${members} member(s) plus ${8 - members} anonymous occupants`;
    await ok(admin.set(`households/${mixId}`, {
      householdId: mixId, memberUids, hostUid: a, name: 'Fictional Mixed Unit',
      inviteCode: `M${members}${String(nonce).slice(-4)}`, inviteCodeCreatedAt: sampleDate,
      rules: [], status: 'active', listingId: lstExtId,
    }), `admin seed Household: ${mix}`);
    const shares = [...memberUids.map(uid => ({uid, shareSen: 2500})),
      ...anonymousRooms.slice(0, 8 - members).map(occupantShare)];
    const mixExpenseId = `exp_mix_${members}_${nonce}`;
    const create = (id, splitAmong, amountSen = 20000) => A.commit([write(`expenses/${id}`,
      {...splitExpense(id, mix, splitAmong, mixId), amountSen}, ['createdAt'])]);
    await ok(create(mixExpenseId, shares), `${mix}: create`);
    await ok(A.commit([write(`expenses/${mixExpenseId}`, {
      description: 'Edited', amountSen: 40000, splitAmong: shares.map(share => ({...share, shareSen: 5000})),
    }, [], ['description', 'amountSen', 'splitAmong'])]), `${mix}: change the amount and every share`);
    const last = shares[7];
    await no(create(`${mixExpenseId}_fake`, [...shares.slice(0, 7),
      {...last, uid: `occupant_master__fake_${nonce}`, roomId: `fake_${nonce}`}]), `${mix}: last occupant is made up`);
    await no(create(`${mixExpenseId}_twice`, [...shares.slice(0, 7), shares[6]]), `${mix}: same Room twice`);
    await no(create(`${mixExpenseId}_sum`, shares, 20001), `${mix}: shares do not add up`);
    await no(create(`${mixExpenseId}_minus`, [{...shares[0], shareSen: 5001}, ...shares.slice(1, 7),
      {...last, shareSen: -1}]), `${mix}: negative last share`);
    // Four shares of 2^62 add up to 2^64, which wraps around to 0 in 64-bit integers.
    await no(create(`${mixExpenseId}_huge`, shares.map((share, i) => ({...share,
      shareSen: i < 4 ? 2 ** 62 : 5000}))), `${mix}: huge shares that wrap around to the amount`);
  }

  await ok(admin.commit([write(`listings/${lstExtId}`, {
    listingId: lstExtId,
    ownerUid: a,
    areaId: 'bangsar-south',
    buildingName: 'Test Building',
    lat: 3.11,
    lng: 101.66,
    totalRentSen: 150000,
    depositSen: 300000,
    genderPref: 'any',
    amenities: ['wifi'],
    photoUrls: [],
    isSample: false,
    status: 'active',
    activeHouseholdId: hhExtId,
    expiresAt: new Date(Date.now() + 86400000),
  }, ['createdAt', 'updatedAt']), write(`listings/${lstExtId}/private/location`, {
    exactAddress: 'Fictional Unit 1',
    residentUids: [a],
  })]), 'admin seed listing with activeHouseholdId and private location');
  await ok(admin.commit([write(`listingRequests/${lstExtId}_${b}`, {
    requestId: `${lstExtId}_${b}`,
    listingId: lstExtId,
    hostUid: a,
    requesterUid: b,
    message: 'Fictional request',
    status: 'accepted',
  }, ['createdAt', 'updatedAt'])]), 'admin seed accepted requester for address access');
  await ok(A.commit([write(`listings/${lstExtId}`, {buildingName: 'Updated Building'}, ['updatedAt'],
    ['buildingName', 'updatedAt'])]), 'host can edit listing when activeHouseholdId is set');
  await no(A.commit([write(`listings/${lstExtId}`, {activeHouseholdId: 'other_hh'}, ['updatedAt'],
    ['activeHouseholdId', 'updatedAt'])]), 'host cannot change activeHouseholdId');
  await ok(A.get(`listings/${lstExtId}/private/location`), 'current Listing owner reads exact address');
  await ok(B.get(`listings/${lstExtId}/private/location`), 'accepted Listing requester reads exact address');
  await ok(admin.commit([write(`listingRequests/${lstExtId}_${b}`, {status: 'cancelled'},
    ['updatedAt'], ['status', 'updatedAt'])]), 'server cancels accepted request on Household leave');
  await no(B.get(`listings/${lstExtId}/private/location`), 'cancelled requester loses exact-address access');
  await ok(admin.commit([
    write(`listings/${lstExtId}`, {status: 'closed'}, ['updatedAt'], ['status']),
    write(`listings/${lstExtId}/private/location`, {residentUids: []}, [], ['residentUids']),
  ]), 'server closes Listing and removes former Host from residents');
  await no(A.get(`listings/${lstExtId}/private/location`), 'former Listing owner cannot read closed Listing address');

  console.log(`PASS E7.2: ${allowed} allowed, ${denied} denied, concurrent claim checked`);
}

module.exports = {checkHouseholdRules};
