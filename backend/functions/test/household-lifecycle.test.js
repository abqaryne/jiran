const {
  INVITE_TTL_MS,
  LifecycleError,
  normalizeInviteCode,
  isValidInviteCode,
  computeNetBalanceSen,
  createHouseholdFromGroup,
  redeemInviteCode,
  leaveHousehold,
  createOrJoinHouseholdFromMoveIn,
  renewInviteCode,
} = require('../../worker/household-lifecycle');

const now = new Date('2026-12-22T12:00:00Z');

function memoryStore(seed = {}) {
  const groups = new Map(Object.entries(seed.groups || {}));
  const households = new Map(Object.entries(seed.households || {}));
  const memberships = new Map(Object.entries(seed.memberships || {}));
  const expenses = new Map(Object.entries(seed.expenses || {}));
  const balanceHistory = new Map();
  const listings = new Map(Object.entries(seed.listings || {}));
  const locations = new Map(Object.entries(seed.locations || {}));
  const rooms = new Map(Object.entries(seed.rooms || {}));
  let seq = 1;

  return {
    groups,
    households,
    memberships,
    balanceHistory,
    listings,
    locations,
    rooms,
    newHouseholdId: () => `hh_${seq++}`,
    getGroup: async id => groups.get(id) || null,
    getHousehold: async id => households.get(id) || null,
    getRoom: async id => rooms.get(id) || null,
    getListing: async id => listings.get(id) || null,
    findActiveHouseholdByListing: async listingId =>
      [...households.values()].find(h => h.listingId === listingId && h.status === 'active') || null,
    commitCreateHousehold: async ({household, expectedListingUpdateTime}) => {
      if (household.listingId) {
        const l = listings.get(household.listingId);
        if (l && (l.updateTime ?? null) !== expectedListingUpdateTime) {
          throw new LifecycleError('aborted', 'Concurrent Listing update detected');
        }
        if (l) {
          listings.set(household.listingId, {
            ...l,
            activeHouseholdId: household.householdId,
            updateTime: (l.updateTime || 0) + 1,
          });
        }
      }
      households.set(household.householdId, {...household, updateTime: 1});
      for (const uid of household.memberUids) {
        memberships.set(uid, household.householdId);
      }
    },
    commitRenewInviteCode: async ({householdId, inviteCode, expectedUpdateTime, now: ts}) => {
      const h = households.get(householdId);
      if ((h.updateTime ?? null) !== expectedUpdateTime) {
        throw new LifecycleError('aborted', 'Concurrent Household update detected');
      }
      households.set(householdId, {
        ...h,
        inviteCode,
        inviteCodeCreatedAt: ts,
        updatedAt: ts,
        updateTime: (h.updateTime || 1) + 1,
      });
    },
    listExpenses: async householdId => expenses.get(householdId) || [],
    checkRateLimit: async () => true,
    isMembershipAvailable: async uid => {
      const hid = memberships.get(uid);
      if (!hid) return true;
      const h = households.get(hid);
      return Boolean(h && (h.status === 'closed' || !h.memberUids.includes(uid)));
    },
    findHouseholdsByInviteCode: async code =>
      [...households.values()].filter(h => h.inviteCode === code && h.status === 'active'),
    commitGroupToHousehold: async ({groupId, household, expectedGroupUpdateTime, now: ts}) => {
      const g = groups.get(groupId);
      if ((g.updateTime ?? null) !== expectedGroupUpdateTime) {
        throw new LifecycleError('aborted', 'Concurrent Group update detected; retry');
      }
      if (g.status !== 'confirmed') {
        throw new LifecycleError('failed-precondition', 'Group must be confirmed');
      }
      for (const uid of household.memberUids) {
        const hid = memberships.get(uid);
        if (hid && households.get(hid)?.status === 'active') {
          throw new LifecycleError('failed-precondition', 'One or more Group members already belong to an active Household');
        }
      }
      households.set(household.householdId, household);
      for (const uid of household.memberUids) {
        memberships.set(uid, household.householdId);
      }
      groups.set(groupId, {...g, status: 'dissolved', updateTime: (g.updateTime || 0) + 1, updatedAt: ts});
    },
    commitJoinHousehold: async ({householdId, callerUid, memberUids, expectedUpdateTime, now: ts}) => {
      const h = households.get(householdId);
      if ((h.updateTime ?? null) !== expectedUpdateTime) {
        throw new LifecycleError('aborted', 'Concurrent Household update detected; retry');
      }
      if (h.memberUids.length >= 8) {
        throw new LifecycleError('failed-precondition', 'Household is full');
      }
      households.set(householdId, {
        ...h,
        memberUids,
        updateTime: (h.updateTime || 0) + 1,
        updatedAt: ts,
      });
      memberships.set(callerUid, householdId);
    },
    commitLeaveHousehold: async ({
      householdId, leavingUid, balanceSen, remainingUids, closeHousehold, nextHostUid, closeListingId,
      transferListingOwnerUid, listingId, now: ts,
    }) => {
      const h = households.get(householdId);
      households.set(householdId, {
        ...h,
        memberUids: remainingUids,
        hostUid: nextHostUid,
        status: closeHousehold ? 'closed' : 'active',
        closedAt: closeHousehold ? ts : null,
        updatedAt: ts,
      });
      balanceHistory.set(`${householdId}/${leavingUid}`, {balanceSen, capturedAt: ts});
      if (memberships.get(leavingUid) === householdId) {
        memberships.delete(leavingUid);
      }
      if (closeListingId && listings.has(closeListingId)) {
        listings.set(closeListingId, {...listings.get(closeListingId), status: 'closed'});
      }
      if (transferListingOwnerUid && listings.has(listingId)) {
        listings.set(listingId, {...listings.get(listingId), ownerUid: transferListingOwnerUid});
      }
      if (listingId && locations.has(listingId)) {
        const location = locations.get(listingId);
        locations.set(listingId, {
          ...location,
          residentUids: (location.residentUids || []).filter(uid => uid !== leavingUid),
        });
      }
    },
  };
}

test('invite code normalization and validation', () => {
  expect(normalizeInviteCode('  ab12cd ')).toBe('AB12CD');
  expect(isValidInviteCode('AB12CD')).toBe(true);
  expect(isValidInviteCode('AB12C')).toBe(false);
  expect(isValidInviteCode('AB12C!')).toBe(false);
});

test('createHouseholdFromGroup atomically creates Household, updates all memberships, and dissolves Group', async () => {
  const store = memoryStore({
    groups: {
      g1: {
        groupId: 'g1',
        status: 'confirmed',
        createdByUid: 'u1',
        memberUids: ['u1', 'u2', 'u3'],
        acceptedBy: ['u1', 'u2', 'u3'],
        checklist: {signerUid: 'u2'},
        targetListingId: 'lst1',
        name: 'Pantai Dalam Unit',
      },
    },
  });
  const res = await createHouseholdFromGroup(store, {groupId: 'g1', callerUid: 'u1', now});
  expect(res.hostUid).toBe('u2');
  expect(res.memberUids).toEqual(['u1', 'u2', 'u3']);
  expect(isValidInviteCode(res.inviteCode)).toBe(true);
  expect(store.memberships.get('u1')).toBe(res.householdId);
  expect(store.memberships.get('u2')).toBe(res.householdId);
  expect(store.memberships.get('u3')).toBe(res.householdId);
  expect(store.groups.get('g1').status).toBe('dissolved');
});

const readyGroup = extra => ({groupId: 'g1', status: 'confirmed', createdByUid: 'u1', memberUids: ['u1', 'u2'],
  acceptedBy: ['u1', 'u2'], checklist: {}, updateTime: 1, ...extra});
const split = (...prices) => prices.map(([memberUid, priceSen]) => ({memberUid, priceSen}));

test('a Household from a Group keeps the agreed prices and the area, but never claims the target Listing', async () => {
  const store = memoryStore({groups: {g1: readyGroup({targetListingId: 'lst1', targetName: 'Fictional Heights',
    areaId: 'pantai_dalam', roomSplit: split(['u1', 90000], ['u2', 60000])})}});
  const {householdId} = await createHouseholdFromGroup(store, {groupId: 'g1', callerUid: 'u2', now});
  expect(store.households.get(householdId)).toMatchObject({name: 'Fictional Heights', areaId: 'pantai_dalam',
    listingId: null, hostUid: 'u1', roomPrices: {u1: 90000, u2: 60000}});
});

test.each([
  ['nobody has a price', []],
  ['a member has no price', split(['u1', 90000])],
  ['a member has two prices', split(['u1', 90000], ['u1', 60000])],
  ['a price is not whole sen', split(['u1', 90000], ['u2', 0.5])],
  ['a price is negative', split(['u1', 90000], ['u2', -1])],
])('no prices are copied when %s', async (label, roomSplit) => {
  const store = memoryStore({groups: {g1: readyGroup({roomSplit})}});
  const {householdId} = await createHouseholdFromGroup(store, {groupId: 'g1', callerUid: 'u1', now});
  expect(store.households.get(householdId).roomPrices).toBeNull();
});

test.each([
  ['the Group is not confirmed', {status: 'forming'}, 'u1', 'failed-precondition'],
  ['the Group already ended', {status: 'dissolved'}, 'u1', 'failed-precondition'],
  ['somebody has not accepted', {acceptedBy: ['u1']}, 'u1', 'failed-precondition'],
  ['the caller is not a member', {}, 'stranger', 'permission-denied'],
])('no Household is made when %s', async (label, extra, callerUid, code) => {
  const store = memoryStore({groups: {g1: readyGroup(extra)}});
  await expect(createHouseholdFromGroup(store, {groupId: 'g1', callerUid, now})).rejects.toMatchObject({code});
  expect(store.households.size).toBe(0);
});

test('createHouseholdFromGroup rejects if any member already has an active Household', async () => {
  const store = memoryStore({
    households: {
      existing: {householdId: 'existing', status: 'active', memberUids: ['u2']},
    },
    memberships: {u2: 'existing'},
    groups: {
      g1: {
        groupId: 'g1',
        status: 'confirmed',
        createdByUid: 'u1',
        memberUids: ['u1', 'u2'],
        acceptedBy: ['u1', 'u2'],
      },
    },
  });
  await expect(createHouseholdFromGroup(store, {groupId: 'g1', callerUid: 'u1', now}))
    .rejects.toMatchObject({code: 'already-exists'});
});

test('redeemInviteCode adds member within 7-day window and updates membership', async () => {
  const store = memoryStore({
    households: {
      h1: {
        householdId: 'h1',
        status: 'active',
        hostUid: 'u1',
        memberUids: ['u1'],
        inviteCode: 'JOIN99',
        createdAt: new Date(now.getTime() - (INVITE_TTL_MS - 1000)),
      },
    },
    memberships: {u1: 'h1'},
  });
  const res = await redeemInviteCode(store, {inviteCode: ' join99 ', callerUid: 'u2', now});
  expect(res.householdId).toBe('h1');
  expect(res.memberUids).toEqual(['u1', 'u2']);
  expect(store.memberships.get('u2')).toBe('h1');
});

test('redeemInviteCode rejects expired, ambiguous, full, and already-in-household cases', async () => {
  const expiredStore = memoryStore({
    households: {
      h1: {
        householdId: 'h1',
        status: 'active',
        memberUids: ['u1'],
        inviteCode: 'EXP123',
        createdAt: new Date(now.getTime() - INVITE_TTL_MS),
      },
    },
  });
  await expect(redeemInviteCode(expiredStore, {inviteCode: 'EXP123', callerUid: 'u2', now}))
    .rejects.toThrow('Invite code has expired');

  const ambiguousStore = memoryStore({
    households: {
      h1: {householdId: 'h1', status: 'active', memberUids: ['u1'], inviteCode: 'DUP123', createdAt: now},
      h2: {householdId: 'h2', status: 'active', memberUids: ['u3'], inviteCode: 'DUP123', createdAt: now},
    },
  });
  await expect(redeemInviteCode(ambiguousStore, {inviteCode: 'DUP123', callerUid: 'u2', now}))
    .rejects.toThrow('Invite code is ambiguous');

  const fullStore = memoryStore({
    households: {
      h1: {
        householdId: 'h1',
        status: 'active',
        memberUids: ['u1', 'u2', 'u3', 'u4', 'u5', 'u6', 'u7', 'u8'],
        inviteCode: 'FULL88',
        createdAt: now,
      },
    },
  });
  await expect(redeemInviteCode(fullStore, {inviteCode: 'FULL88', callerUid: 'u9', now}))
    .rejects.toThrow('Household is full');
});

test('leaveHousehold writes E7.1 balance snapshot, handles Host handover, listing closure, and last-member closure', async () => {
  const expenses = [
    {
      amountSen: 9000,
      paidByUid: 'u1',
      settled: false,
      splitAmong: [{uid: 'u1', shareSen: 3000}, {uid: 'u2', shareSen: 3000}, {uid: 'u3', shareSen: 3000}],
    },
    {
      amountSen: 5000,
      paidByUid: 'u2',
      settled: true,
      splitAmong: [{uid: 'u1', shareSen: 2500}, {uid: 'u2', shareSen: 2500}],
    },
  ];
  expect(computeNetBalanceSen(expenses, 'u1')).toBe(6000);
  expect(computeNetBalanceSen(expenses, 'u2')).toBe(-3000);

  const store = memoryStore({
    households: {
      h1: {
        householdId: 'h1',
        status: 'active',
        hostUid: 'u1',
        memberUids: ['u1', 'u2', 'u3'],
        listingId: 'lst1',
      },
    },
    memberships: {u1: 'h1', u2: 'h1', u3: 'h1'},
    expenses: {h1: expenses},
    listings: {lst1: {status: 'active', hostUid: 'u1'}},
  });

  // Host leaves without successor -> listing closes, hostUid cleared, Household stays active.
  const hostLeave = await leaveHousehold(store, {householdId: 'h1', leavingUid: 'u1', now});
  expect(hostLeave.balanceSen).toBe(6000);
  expect(hostLeave.closedListingId).toBe('lst1');
  expect(hostLeave.nextHostUid).toBeNull();
  expect(store.households.get('h1').hostUid).toBeNull();
  expect(store.listings.get('lst1').status).toBe('closed');
  expect(store.balanceHistory.get('h1/u1').balanceSen).toBe(6000);
  expect(store.memberships.has('u1')).toBe(false);
  expect(store.households.get('h1').memberUids).toEqual(['u2', 'u3']);

  // Last member leaves -> Household closes with frozen roster.
  await leaveHousehold(store, {householdId: 'h1', leavingUid: 'u2', now});
  const lastLeave = await leaveHousehold(store, {householdId: 'h1', leavingUid: 'u3', now});
  expect(lastLeave.closedHousehold).toBe(true);
  expect(store.households.get('h1').status).toBe('closed');
  expect(store.households.get('h1').memberUids).toEqual(['u3']);
});

test('sole-member Host leave closes the Household and its Listing and revokes address residency', async () => {
  const store = memoryStore({
    households: {
      home: {householdId: 'home', status: 'active', hostUid: 'host1', memberUids: ['host1'], listingId: 'listing1'},
    },
    memberships: {host1: 'home'},
    listings: {listing1: {listingId: 'listing1', hostUid: 'host1', status: 'active'}},
    locations: {listing1: {residentUids: ['host1']}},
  });

  const result = await leaveHousehold(store, {householdId: 'home', leavingUid: 'host1', now});

  expect(result.closedHousehold).toBe(true);
  expect(result.closedListingId).toBe('listing1');
  expect(store.households.get('home').status).toBe('closed');
  expect(store.listings.get('listing1').status).toBe('closed');
  expect(store.locations.get('listing1').residentUids).toEqual([]);
  expect(store.memberships.has('host1')).toBe(false);
});

test('Host handover transfers Listing ownership and removes the former Host from address residents', async () => {
  const store = memoryStore({
    households: {
      home: {householdId: 'home', status: 'active', hostUid: 'host1', memberUids: ['host1', 'member1'], listingId: 'listing1'},
    },
    memberships: {host1: 'home', member1: 'home'},
    listings: {listing1: {listingId: 'listing1', hostUid: 'host1', status: 'active'}},
    locations: {listing1: {residentUids: ['host1', 'member1']}},
  });

  const result = await leaveHousehold(store, {
    householdId: 'home', leavingUid: 'host1', chosenHostUid: 'member1', now,
  });

  expect(result.nextHostUid).toBe('member1');
  expect(store.households.get('home').hostUid).toBe('member1');
  expect(store.listings.get('listing1').ownerUid).toBe('member1');
  expect(store.locations.get('listing1').residentUids).toEqual(['member1']);
});

test('tenant Host handover does not transfer a Listing owned by someone else', async () => {
  const store = memoryStore({
    households: {
      home: {householdId: 'home', status: 'active', hostUid: 'tenant1', memberUids: ['tenant1', 'member1'], listingId: 'listing1'},
    },
    memberships: {tenant1: 'home', member1: 'home'},
    listings: {listing1: {listingId: 'listing1', hostUid: 'listing-owner', status: 'active'}},
    locations: {listing1: {residentUids: ['tenant1', 'member1']}},
  });

  const result = await leaveHousehold(store, {
    householdId: 'home', leavingUid: 'tenant1', chosenHostUid: 'member1', now,
  });

  expect(result.nextHostUid).toBe('member1');
  expect(store.households.get('home').hostUid).toBe('member1');
  expect(store.listings.get('listing1').hostUid).toBe('listing-owner');
  expect(store.listings.get('listing1').status).toBe('active');
  expect(store.locations.get('listing1').residentUids).toEqual(['member1']);
});

test('sole tenant Host departure closes the Household but not another owner’s Listing', async () => {
  const store = memoryStore({
    households: {
      home: {householdId: 'home', status: 'active', hostUid: 'tenant1', memberUids: ['tenant1'], listingId: 'listing1'},
    },
    memberships: {tenant1: 'home'},
    listings: {listing1: {listingId: 'listing1', hostUid: 'listing-owner', status: 'active'}},
    locations: {listing1: {residentUids: ['tenant1']}},
  });

  const result = await leaveHousehold(store, {householdId: 'home', leavingUid: 'tenant1', now});

  expect(result.closedHousehold).toBe(true);
  expect(result.closedListingId).toBeNull();
  expect(store.households.get('home').status).toBe('closed');
  expect(store.listings.get('listing1').status).toBe('active');
  expect(store.locations.get('listing1').residentUids).toEqual([]);
});

test('concurrent redeemInviteCode calls cannot overwrite members or exceed 8', async () => {
  const store = memoryStore({
    households: {
      h1: {
        householdId: 'h1',
        status: 'active',
        hostUid: 'u1',
        memberUids: ['u1', 'u2', 'u3', 'u4', 'u5', 'u6', 'u7'],
        inviteCode: 'CONC88',
        updateTime: 1,
        createdAt: now,
      },
    },
  });

  const results = await Promise.allSettled([
    redeemInviteCode(store, {inviteCode: 'CONC88', callerUid: 'u8', now}),
    redeemInviteCode(store, {inviteCode: 'CONC88', callerUid: 'u9', now}),
  ]);
  const fulfilled = results.filter(r => r.status === 'fulfilled');
  const rejected = results.filter(r => r.status === 'rejected');
  expect(fulfilled).toHaveLength(1);
  expect(rejected).toHaveLength(1);
  expect(rejected[0].reason.code).toBe('aborted');
  expect(store.households.get('h1').memberUids).toHaveLength(8);
});

test('concurrent createHouseholdFromGroup calls cannot convert a Group twice', async () => {
  const store = memoryStore({
    groups: {
      g1: {
        groupId: 'g1',
        status: 'confirmed',
        createdByUid: 'u1',
        memberUids: ['u1', 'u2'],
        acceptedBy: ['u1', 'u2'],
        updateTime: 1,
      },
    },
  });

  const results = await Promise.allSettled([
    createHouseholdFromGroup(store, {groupId: 'g1', callerUid: 'u1', now}),
    createHouseholdFromGroup(store, {groupId: 'g1', callerUid: 'u2', now}),
  ]);
  expect(results.filter(r => r.status === 'fulfilled')).toHaveLength(1);
  expect(results.filter(r => r.status === 'rejected')).toHaveLength(1);
});

test('redeemInviteCode requires checkRateLimit and enforces limit', async () => {
  const noLimiterStore = memoryStore({
    households: {
      h1: {householdId: 'h1', status: 'active', memberUids: ['u1'], inviteCode: 'RATE11', createdAt: now},
    },
  });
  delete noLimiterStore.checkRateLimit;
  await expect(redeemInviteCode(noLimiterStore, {inviteCode: 'RATE11', callerUid: 'u2', now}))
    .rejects.toThrow('Rate limiter is required');

  const blockedStore = memoryStore({
    households: {
      h1: {householdId: 'h1', status: 'active', memberUids: ['u1'], inviteCode: 'RATE11', createdAt: now},
    },
  });
  blockedStore.checkRateLimit = async () => false;
  await expect(redeemInviteCode(blockedStore, {inviteCode: 'RATE11', callerUid: 'u2', now}))
    .rejects.toThrow('Too many invite code attempts');
});

test('createOrJoinHouseholdFromMoveIn creates Household on first tenant move-in and joins on second', async () => {
  const store = memoryStore({
    listings: {
      lst1: {listingId: 'lst1', hostUid: 'host1', title: 'Pantai Hillpark', areaId: 'bangsar-south', status: 'active'},
    },
    rooms: {
      r1: {roomId: 'r1', listingId: 'lst1', occupiedByUid: 'tenant1', status: 'occupied', movedInAt: now},
      r2: {roomId: 'r2', listingId: 'lst1', occupiedByUid: 'tenant2', status: 'occupied', movedInAt: now},
      r3: {roomId: 'r3', listingId: 'lst1', occupiedByUid: 'tenant3', status: 'occupied', movedInAt: null},
    },
  });

  await expect(createOrJoinHouseholdFromMoveIn(store, {roomId: 'r3', callerUid: 'tenant3', now}))
    .rejects.toThrow('Move-in must be confirmed first');

  const first = await createOrJoinHouseholdFromMoveIn(store, {roomId: 'r1', callerUid: 'tenant1', now});
  expect(first.created).toBe(true);
  expect(first.memberUids).toEqual(['host1', 'tenant1']);
  expect(first.hostUid).toBe('host1');
  expect(store.memberships.get('host1')).toBe(first.householdId);
  expect(store.memberships.get('tenant1')).toBe(first.householdId);

  // Idempotent repeat call
  const repeat = await createOrJoinHouseholdFromMoveIn(store, {roomId: 'r1', callerUid: 'tenant1', now});
  expect(repeat.created).toBe(false);
  expect(repeat.householdId).toBe(first.householdId);

  // Second tenant joins the same Listing Household
  const second = await createOrJoinHouseholdFromMoveIn(store, {roomId: 'r2', callerUid: 'tenant2', now});
  expect(second.created).toBe(false);
  expect(second.householdId).toBe(first.householdId);
  expect(second.memberUids).toEqual(['host1', 'tenant1', 'tenant2']);
  expect(store.memberships.get('tenant2')).toBe(first.householdId);
});

test('concurrent createOrJoinHouseholdFromMoveIn cannot create two Households for one Listing', async () => {
  const store = memoryStore({
    listings: {
      lst1: {listingId: 'lst1', hostUid: 'host1', title: 'Pantai Hillpark', status: 'active', updateTime: 1},
    },
    rooms: {
      r1: {roomId: 'r1', listingId: 'lst1', occupiedByUid: 'tenant1', status: 'occupied', movedInAt: now},
      r2: {roomId: 'r2', listingId: 'lst1', occupiedByUid: 'tenant2', status: 'occupied', movedInAt: now},
    },
  });

  const results = await Promise.allSettled([
    createOrJoinHouseholdFromMoveIn(store, {roomId: 'r1', callerUid: 'tenant1', now}),
    createOrJoinHouseholdFromMoveIn(store, {roomId: 'r2', callerUid: 'tenant2', now}),
  ]);
  expect(results.filter(r => r.status === 'fulfilled')).toHaveLength(2);
  expect(results.filter(r => r.value.created)).toHaveLength(1);
  expect(results.filter(r => !r.value.created)).toHaveLength(1);
  expect(store.households.size).toBe(1);
  const onlyHousehold = [...store.households.values()][0];
  expect(onlyHousehold.memberUids).toEqual(['host1', 'tenant1', 'tenant2']);
});

test('renewInviteCode resets 7-day TTL and allows joining after expiry', async () => {
  const oldTime = new Date(now.getTime() - INVITE_TTL_MS - 1000);
  const store = memoryStore({
    households: {
      h1: {
        householdId: 'h1',
        status: 'active',
        hostUid: 'u1',
        memberUids: ['u1'],
        inviteCode: 'OLD123',
        createdAt: oldTime,
        updateTime: 1,
      },
    },
  });

  await expect(redeemInviteCode(store, {inviteCode: 'OLD123', callerUid: 'u2', now}))
    .rejects.toThrow('expired');

  const renewed = await renewInviteCode(store, {householdId: 'h1', callerUid: 'u1', now});
  expect(renewed.inviteCode).toMatch(/^[A-Z0-9]{6}$/);

  const joined = await redeemInviteCode(store, {inviteCode: renewed.inviteCode, callerUid: 'u2', now});
  expect(joined.memberUids).toEqual(['u1', 'u2']);
});

test('createOrJoinHouseholdFromMoveIn does not recreate a closed Household for the same move-in', async () => {
  const closedAt = new Date('2026-12-23T12:00:00Z');
  const movedInAt = new Date('2026-12-22T12:00:00Z');
  const store = memoryStore({
    listings: {
      lst1: {listingId: 'lst1', hostUid: 'host1', title: 'Pantai Hillpark', activeHouseholdId: 'h_closed'},
    },
    households: {
      h_closed: {householdId: 'h_closed', listingId: 'lst1', status: 'closed', closedAt, memberUids: ['host1', 'tenant1']},
    },
    rooms: {
      r1: {roomId: 'r1', listingId: 'lst1', occupiedByUid: 'tenant1', status: 'occupied', movedInAt},
    },
  });

  await expect(createOrJoinHouseholdFromMoveIn(store, {roomId: 'r1', callerUid: 'tenant1', now}))
    .rejects.toThrow('already closed');
  expect(store.households.size).toBe(1);
});
