// E5.3 Move-in confirmation. Real Auth tokens and Firestore REST writes evaluated by emulator Rules.
// Called by the product suite. Row numbers follow the Access table in TASKS/E5/E5.3.md.
async function checkMoveInRules(ctx) {
  const {prefix, admin, host, person, other, blocked, hostUid, personUid, otherUid,
    encodeFields, assertDenied, assertPermitted, nonce} = ctx;
  const listingId = `movein_${nonce}`;
  const draftId = `movein_draft_${nonce}`;
  const roomId = `movein_room_${nonce}`;
  const roomPath = `rooms/${roomId}`;
  const location = `listings/${listingId}/private/location`;
  const requestPath = `listingRequests/${listingId}_${personUid}`;
  const pair = [hostUid, personUid].sort();
  const connection = `connections/${pair.join('_')}`;
  const listing = (id, status) => ({listingId: id, ownerUid: hostUid, areaId: 'fictional-area',
    buildingName: 'Fictional UM Building', lat: 0, lng: 0, totalRentSen: 100000, depositSen: 0, genderPref: 'any',
    amenities: [], photoUrls: [], isSample: true, status, createdAt: new Date(0), updatedAt: new Date(0),
    ...(status === 'draft' ? {} : {expiresAt: new Date(Date.now() + 86400000)})});
  const room = (extra = {}, id = listingId) => ({roomId, listingId: id, type: 'small', priceSen: 45000,
    status: 'vacant', createdAt: new Date(0), updatedAt: new Date(0), ...extra});
  const occupied = {status: 'occupied', occupiedByUid: personUid};
  const write = (path, data, {remove = [], stamps = ['updatedAt']} = {}) => ({
    update: {name: `${prefix}/${path}`, fields: encodeFields(data)},
    updateMask: {fieldPaths: Object.keys(data).concat(remove)},
    ...(stamps.length ? {updateTransforms: stamps.map(fieldPath => ({fieldPath, setToServerValue: 'REQUEST_TIME'}))} : {}),
  });
  const update = (client, path, data, options) => client.commit([write(path, data, options)]);
  const confirm = (client, extra = {}) => update(client, roomPath, extra, {stamps: ['movedInAt', 'updatedAt']});
  const seedRoom = (extra, id) => assertPermitted(admin.set(roomPath, room(extra, id)), 'Seed Room fixture');
  const seedRequest = status => assertPermitted(admin.set(requestPath, {requestId: `${listingId}_${personUid}`,
    listingId, hostUid, requesterUid: personUid, message: 'Fictional request', status,
    createdAt: new Date(0), updatedAt: new Date(0)}), `Seed ${status} request`);
  const seedConnection = status => assertPermitted(admin.set(connection, {pairId: pair.join('_'), uidA: pair[0],
    uidB: pair[1], source: 'match', status, createdAt: new Date(0)}), `Seed ${status} Connection`);
  const residents = uids => update(host, location, {residentUids: uids}, {stamps: []});
  const seedLocation = () => assertPermitted(admin.set(location,
    {exactAddress: 'Fictional Unit 1', residentUids: [hostUid]}), 'Seed private location');

  console.log(`4d. E5.3 Move-in confirmation (${roomPath})...`);
  await admin.delete(connection);
  await assertPermitted(admin.set(`listings/${listingId}`, listing(listingId, 'active')), 'Seed active Listing');
  await assertPermitted(admin.set(`listings/${draftId}`, listing(draftId, 'draft')), 'Seed draft Listing');
  await seedLocation();
  await seedRoom();

  // Rows 3 and 6: not eligible.
  await assertDenied(update(host, roomPath, occupied), 'Row 3: no request');
  await assertDenied(residents([hostUid, personUid]), 'Row 6: no request');
  for (const status of ['pending', 'rejected', 'cancelled']) {
    await seedRequest(status);
    await assertDenied(update(host, roomPath, occupied), `Row 3: ${status} request`);
    await assertDenied(residents([hostUid, personUid]), `Row 6: ${status} request`);
    await assertDenied(person.get(location), `${status} request cannot read the exact address`);
  }
  await seedRequest('accepted');
  await seedConnection('ended');
  await assertDenied(update(host, roomPath, occupied), 'Row 3: ended Connection, even with an accepted request');
  await assertDenied(residents([hostUid, personUid]), 'Row 6: ended Connection');

  // Rows 1, 2 and 4.
  await admin.delete(connection);
  for (const status of ['active', 'expired', 'closed']) {
    await assertPermitted(admin.set(`listings/${listingId}`, listing(listingId, status)), `Seed ${status} Listing`);
    await seedRoom();
    await assertPermitted(update(host, roomPath, occupied), `Row 1: accepted request, ${status} Listing`);
  }
  await assertPermitted(admin.set(`listings/${listingId}`, listing(listingId, 'active')), 'Seed active Listing');
  await admin.delete(requestPath);
  await seedConnection('active');
  await seedRoom();
  await assertPermitted(update(host, roomPath, occupied), 'Row 1: active Connection from a Match');
  await seedRoom({}, draftId);
  await assertDenied(update(host, roomPath, occupied), 'Row 2: draft Listing');
  await assertPermitted(update(host, roomPath, {status: 'occupied'}), 'Row 4: no Jiran account, draft Listing');
  await seedRoom();
  await assertPermitted(update(host, roomPath, {status: 'occupied'}), 'Row 4: no Jiran account, active Listing');

  // Row 5 and the rest of row 6.
  await assertDenied(residents([hostUid, otherUid]), 'Row 6: a stranger');
  await assertDenied(residents([hostUid, personUid, otherUid]), 'Row 6: two people at once');
  await assertDenied(residents([personUid]), 'Row 6: replacing the Host');
  await assertDenied(update(person, location, {residentUids: [hostUid, personUid]}, {stamps: []}),
    'Row 6: a person cannot add themself');
  await assertPermitted(residents([hostUid, personUid]), 'Row 5: eligible person');
  await assertDenied(residents([hostUid, personUid, personUid]), 'Row 6: the same person twice');
  await assertPermitted(person.get(location), 'Resident reads the exact address');
  await assertDenied(other.get(location), 'Stranger cannot read the exact address');
  await assertDenied(residents([hostUid]), 'Row 6: removing a person');

  // Row 7: the Host cannot confirm for the person.
  await seedRoom();
  await assertDenied(update(host, roomPath, occupied, {stamps: ['movedInAt', 'updatedAt']}), 'Row 7: mark and confirm');
  await assertPermitted(update(host, roomPath, occupied), 'Host marks the Room occupied');
  await assertDenied(confirm(host), 'Row 7: Host confirms for the person');

  // Row 8 and 12: finding the Room.
  await assertPermitted(person.query('rooms', [['occupiedByUid', personUid]]), 'Row 8: occupant finds their Room');
  await assertDenied(other.query('rooms', [['occupiedByUid', personUid]]), 'Row 12: query with someone else\'s UID');

  // Rows 10, 11 and 12 before the valid confirmation.
  for (const [client, label] of [[other, 'Another student'], ...blocked]) {
    await assertDenied(confirm(client), `Row 12: ${label} confirms`);
  }
  await assertDenied(update(person, roomPath, {movedInAt: new Date(0)}), 'Row 10: another time');
  for (const extra of [{priceSen: 1}, {type: 'master'}, {status: 'vacant'}, {occupiedByUid: otherUid}]) {
    await assertDenied(confirm(person, extra), `Row 10: also changes ${Object.keys(extra)[0]}`);
  }
  await seedConnection('ended');
  await assertDenied(confirm(person), 'Row 11: Connection ended');
  await seedConnection('active');
  await seedRoom();
  await assertDenied(confirm(person), 'Row 11: Room is vacant again');
  await seedRoom({status: 'occupied'});
  await assertDenied(confirm(person), 'Row 11: Room taken by someone without Jiran');

  // Row 13, then row 9.
  const household = `households/movein_${nonce}`;
  await assertPermitted(admin.set(household, {householdId: `movein_${nonce}`, listingId, hostUid,
    memberUids: [hostUid]}), 'Seed Household without the person');
  await seedRoom(occupied);
  await assertDenied(person.get(household), 'Row 13: not confirmed');
  await assertDenied(person.query('expenses', [['householdId', `movein_${nonce}`]]), 'Row 13: expenses, not confirmed');
  await assertPermitted(confirm(person), 'Row 9: occupant confirms');
  await assertDenied(confirm(person), 'Row 10: confirms again');
  await assertDenied(person.get(household), 'Row 13: confirmed, but not a member until the server adds them');

  // Row 7 after the confirmation.
  await assertPermitted(update(host, roomPath, {priceSen: 44000}), 'Host still edits the price of that Room');
  await assertDenied(update(host, roomPath, {}, {remove: ['movedInAt']}), 'Row 7: Host removes the confirmation');
  await assertDenied(update(host, roomPath, {movedInAt: new Date(0)}), 'Row 7: Host changes the confirmation');
  await assertDenied(update(host, roomPath, {occupiedByUid: hostUid}), 'Row 7: confirmation kept for another person');
  await assertDenied(update(host, roomPath, {status: 'vacant'}, {remove: ['occupiedByUid']}),
    'Row 7: confirmation kept on a vacant Room');
  await assertPermitted(update(host, roomPath, {status: 'vacant'}, {remove: ['occupiedByUid', 'movedInAt']}),
    'Host marks the Room vacant and the confirmation goes with it');
  await admin.delete(connection);
  await admin.delete(household);
}

module.exports = {checkMoveInRules};
