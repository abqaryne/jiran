'use strict';

const INVITE_CODE_ALPHABET = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789';
const INVITE_CODE_REGEX = /^[A-Z0-9]{6}$/;
const INVITE_TTL_MS = 7 * 24 * 60 * 60 * 1000;
const MAX_MEMBERS = 8;

class LifecycleError extends Error {
  constructor(code, message) {
    super(message || code);
    this.code = code;
  }
}

function fail(code, message) {
  throw new LifecycleError(code, message);
}

function normalizeInviteCode(raw) {
  if (typeof raw !== 'string') return '';
  return raw.trim().toUpperCase();
}

function isValidInviteCode(code) {
  return INVITE_CODE_REGEX.test(code);
}

function generateInviteCode(cryptoApi = globalThis.crypto) {
  const bytes = new Uint8Array(6);
  cryptoApi.getRandomValues(bytes);
  let code = '';
  for (let i = 0; i < 6; i++) {
    code += INVITE_CODE_ALPHABET[bytes[i] % INVITE_CODE_ALPHABET.length];
  }
  return code;
}

function assertUid(uid) {
  if (typeof uid !== 'string' || !/^[A-Za-z0-9_-]{1,128}$/.test(uid)) {
    fail('invalid-argument', 'Valid uid is required');
  }
}

function assertDate(now) {
  if (!(now instanceof Date) || !Number.isFinite(now.getTime())) {
    fail('invalid-argument', 'Valid Date is required');
  }
}

/**
 * Deterministic E7.1 net balance calculation in integer sen for {@code targetUid}.
 * Positive = owed to targetUid, negative = targetUid owes. Settled expenses are ignored.
 */
function computeNetBalanceSen(expenses, targetUid) {
  assertUid(targetUid);
  if (!Array.isArray(expenses)) return 0;
  let balance = 0n;
  for (const expense of expenses) {
    if (!expense || expense.settled) continue;
    const amount = BigInt(expense.amountSen);
    if (expense.paidByUid === targetUid) {
      balance += amount;
    }
    if (Array.isArray(expense.splitAmong)) {
      for (const share of expense.splitAmong) {
        if (share && share.uid === targetUid) {
          balance -= BigInt(share.shareSen);
        }
      }
    }
  }
  const result = Number(balance);
  if (!Number.isSafeInteger(result)) {
    fail('out-of-range', 'Balance exceeds safe integer range');
  }
  return result;
}

/** Room price in sen per member, or null unless every member has exactly one valid price. */
function agreedPrices(split, members) {
  const entries = (Array.isArray(split) ? split : []).filter(entry => members.includes(entry.memberUid)
    && Number.isSafeInteger(entry.priceSen) && entry.priceSen >= 0);
  const prices = Object.fromEntries(entries.map(entry => [entry.memberUid, entry.priceSen]));
  return entries.length === members.length && Object.keys(prices).length === members.length ? prices : null;
}

/**
 * Atomically converts a confirmed Group (2..8 members, all accepted) into an active Household
 * and updates every member's {@code users/{uid}/private/membership} pointer.
 */
async function createHouseholdFromGroup(store, {groupId, callerUid, now = new Date(), cryptoApi = globalThis.crypto} = {}) {
  assertUid(groupId);
  assertUid(callerUid);
  assertDate(now);
  if (!await store.checkRateLimit(callerUid)) fail('resource-exhausted', 'Too many attempts');

  const group = await store.getGroup(groupId);
  if (!group) fail('not-found', 'Group not found');
  if (group.status !== 'confirmed') fail('failed-precondition', 'Group must be confirmed');
  const members = Array.isArray(group.memberUids) ? [...new Set(group.memberUids)] : [];
  if (members.length < 2 || members.length > MAX_MEMBERS) {
    fail('failed-precondition', 'Group must have 2 to 8 members');
  }
  if (!members.includes(callerUid)) fail('permission-denied', 'Caller must be a Group member');
  const accepted = new Set(Array.isArray(group.acceptedBy) ? group.acceptedBy : []);
  if (!members.every(uid => accepted.has(uid))) {
    fail('failed-precondition', 'All Group members must accept the split');
  }

  for (const uid of members) {
    assertUid(uid);
    const available = await store.isMembershipAvailable(uid);
    if (!available) {
      fail('already-exists', 'One or more Group members already belong to an active Household');
    }
  }

  const signerUid = group.checklist && group.checklist.signerUid;
  const hostUid = members.includes(signerUid)
    ? signerUid
    : (members.includes(group.createdByUid) ? group.createdByUid : members[0]);

  const inviteCode = generateInviteCode(cryptoApi);
  const household = {
    householdId: store.newHouseholdId(),
    memberUids: members,
    hostUid,
    name: group.name || group.targetName || 'My Unit',
    areaId: group.areaId || null,
    // Never the target Listing: its Host has not accepted this Group, so the Group may not claim the Listing.
    listingId: null,
    roomPrices: agreedPrices(group.roomSplit, members),
    inviteCode,
    inviteCodeCreatedAt: now,
    rules: [],
    status: 'active',
    createdAt: now,
    updatedAt: now,
  };

  await store.commitGroupToHousehold({
    groupId,
    household,
    expectedGroupUpdateTime: group.updateTime ?? null,
    now,
  });
  return {householdId: household.householdId, inviteCode, hostUid, memberUids: members};
}

/**
 * Validates and redeems a 6-character invite code (valid 7 days from Household creation,
 * unambiguous across active Households, max 8 members, caller not already in an active Household).
 */
async function redeemInviteCode(store, {inviteCode, callerUid, now = new Date()} = {}) {
  assertUid(callerUid);
  assertDate(now);
  const code = normalizeInviteCode(inviteCode);
  if (!isValidInviteCode(code)) fail('invalid-argument', 'Invite code must be 6 uppercase letters/digits');

  if (typeof store.checkRateLimit !== 'function') {
    fail('internal', 'Rate limiter is required');
  }
  const allowed = await store.checkRateLimit(callerUid, now);
  if (!allowed) fail('resource-exhausted', 'Too many invite code attempts');

  const available = await store.isMembershipAvailable(callerUid);
  if (!available) fail('failed-precondition', 'You are already in an active Household');

  const matches = await store.findHouseholdsByInviteCode(code);
  if (!matches || matches.length === 0) fail('not-found', 'Invite code not found');
  if (matches.length > 1) fail('failed-precondition', 'Invite code is ambiguous');

  const household = matches[0];
  if (household.status !== 'active') fail('failed-precondition', 'Household is closed');
  const codeTimestamp = household.inviteCodeCreatedAt ?? household.createdAt;
  const createdAt = codeTimestamp instanceof Date ? codeTimestamp : new Date(codeTimestamp);
  if (!Number.isFinite(createdAt.getTime())) fail('failed-precondition', 'Invalid Household createdAt');
  const ageMs = now.getTime() - createdAt.getTime();
  if (ageMs < 0 || ageMs >= INVITE_TTL_MS) fail('failed-precondition', 'Invite code has expired');

  const members = Array.isArray(household.memberUids) ? household.memberUids : [];
  if (members.includes(callerUid)) fail('already-exists', 'Already a member of this Household');
  if (members.length >= MAX_MEMBERS) fail('failed-precondition', 'Household is full');

  const nextMembers = [...members, callerUid];
  // Pass expectedUpdateTime so the persistence adapter enforces an atomic transaction /
  // currentDocument.updateTime precondition and re-checks memberUids.length < MAX_MEMBERS.
  await store.commitJoinHousehold({
    householdId: household.householdId,
    callerUid,
    memberUids: nextMembers,
    expectedUpdateTime: household.updateTime ?? null,
    now,
  });
  return {householdId: household.householdId, memberUids: nextMembers};
}

/**
 * Server-side departure workflow: computes deterministic E7.1 balance snapshot, writes
 * {@code households/{id}/balanceHistory/{leavingUid}}, updates roster/Host (or closes
 * Household when the last member leaves / closes Listing if Host leaves with no successor),
 * and clears the leaver's {@code users/{uid}/private/membership} pointer atomically.
 */
async function leaveHousehold(store, {householdId, leavingUid, chosenHostUid = null, now = new Date()} = {}) {
  assertUid(householdId);
  assertUid(leavingUid);
  assertDate(now);
  if (chosenHostUid !== null && chosenHostUid !== undefined) {
    assertUid(chosenHostUid);
  }

  const household = await store.getHousehold(householdId);
  if (!household) fail('not-found', 'Household not found');
  if (household.status !== 'active') fail('failed-precondition', 'Household is already closed');
  const members = Array.isArray(household.memberUids) ? household.memberUids : [];
  if (!members.includes(leavingUid)) fail('permission-denied', 'Not a member of this Household');

  const expenses = await store.listExpenses(householdId);
  const balanceSen = computeNetBalanceSen(expenses, leavingUid);
  const remaining = members.filter(uid => uid !== leavingUid);

  const isLastMember = remaining.length === 0;
  const isHost = household.hostUid === leavingUid;
  const listing = household.listingId ? await store.getListing(household.listingId) : null;
  const leavingUidOwnsListing = listing?.hostUid === leavingUid;
  let nextHostUid = household.hostUid;
  let closeListingId = null;
  let transferListingOwnerUid = null;

  if (isLastMember) {
    if (chosenHostUid) fail('invalid-argument', 'Cannot hand over Host role when last member leaves');
    nextHostUid = null;
    closeListingId = leavingUidOwnsListing ? household.listingId : null;
  } else if (isHost) {
    if (chosenHostUid) {
      if (!remaining.includes(chosenHostUid)) {
        fail('invalid-argument', 'Next Host must be a remaining Household member');
      }
      nextHostUid = chosenHostUid;
      transferListingOwnerUid = leavingUidOwnsListing ? chosenHostUid : null;
    } else {
      // Leaving Host must no longer be recorded as Host when nobody accepts.
      nextHostUid = null;
      if (leavingUidOwnsListing) {
        closeListingId = household.listingId;
      }
    }
  } else if (chosenHostUid) {
    fail('permission-denied', 'Only the Host can hand over the Host role');
  }

  await store.commitLeaveHousehold({
    householdId,
    leavingUid,
    balanceSen,
    remainingUids: isLastMember ? members : remaining,
    closeHousehold: isLastMember,
    nextHostUid,
    closeListingId,
    transferListingOwnerUid,
    listingId: household.listingId ?? null,
    expectedUpdateTime: household.updateTime ?? null,
    now,
  });

  return {
    householdId,
    leavingUid,
    balanceSen,
    closedHousehold: isLastMember,
    closedListingId: closeListingId,
    nextHostUid: isLastMember ? null : nextHostUid,
  };
}

/**
 * Automatically creates or joins an active Household for a Listing when a tenant confirms move-in
 * on an occupied Room (E5.3, FR5.1). Idempotent if the caller is already in that Listing's Household.
 */
async function createOrJoinHouseholdFromMoveIn(
  store,
  {roomId, callerUid, now = new Date(), cryptoApi = globalThis.crypto} = {},
) {
  assertUid(roomId);
  assertUid(callerUid);
  assertDate(now);

  const room = await store.getRoom(roomId);
  if (!room) fail('not-found', 'Room not found');
  if (room.occupiedByUid !== callerUid) fail('permission-denied', 'Caller does not occupy this Room');
  if (!room.movedInAt) fail('failed-precondition', 'Move-in must be confirmed first');
  assertUid(room.listingId);

  const listing = await store.getListing(room.listingId);
  if (!listing) fail('not-found', 'Listing not found');

  if (listing.activeHouseholdId) {
    const linked = await store.getHousehold(listing.activeHouseholdId);
    if (linked && linked.status === 'closed') {
      const movedInAt = room.movedInAt instanceof Date ? room.movedInAt : new Date(room.movedInAt);
      const closedAt = linked.closedAt ? (linked.closedAt instanceof Date ? linked.closedAt : new Date(linked.closedAt)) : null;
      if (!closedAt || !Number.isFinite(closedAt.getTime()) || movedInAt.getTime() <= closedAt.getTime()) {
        fail('failed-precondition', 'Household for this move-in was already closed');
      }
    }
  }

  const activeForListing = await store.findActiveHouseholdByListing(room.listingId);
  if (activeForListing) {
    const members = Array.isArray(activeForListing.memberUids) ? activeForListing.memberUids : [];
    if (members.includes(callerUid)) {
      return {
        householdId: activeForListing.householdId,
        created: false,
        memberUids: members,
        hostUid: activeForListing.hostUid ?? null,
      };
    }
    const available = await store.isMembershipAvailable(callerUid);
    if (!available) fail('failed-precondition', 'You are already in an active Household');
    if (members.length >= MAX_MEMBERS) fail('failed-precondition', 'Household is full');
    const nextMembers = [...members, callerUid];
    await store.commitJoinHousehold({
      householdId: activeForListing.householdId,
      callerUid,
      memberUids: nextMembers,
      expectedUpdateTime: activeForListing.updateTime ?? null,
      now,
    });
    return {
      householdId: activeForListing.householdId,
      created: false,
      memberUids: nextMembers,
      hostUid: activeForListing.hostUid ?? null,
    };
  }

  const callerAvailable = await store.isMembershipAvailable(callerUid);
  if (!callerAvailable) fail('failed-precondition', 'You are already in an active Household');

  const hostUid = listing.hostUid;
  const includeHost = typeof hostUid === 'string' && hostUid !== callerUid
    && /^[A-Za-z0-9_-]{1,128}$/.test(hostUid)
    && await store.isMembershipAvailable(hostUid);
  const memberUids = includeHost ? [hostUid, callerUid] : [callerUid];
  const resolvedHostUid = includeHost ? hostUid : callerUid;
  const inviteCode = generateInviteCode(cryptoApi);

  const household = {
    householdId: store.newHouseholdId(),
    memberUids,
    hostUid: resolvedHostUid,
    name: listing.title || 'My Unit',
    areaId: listing.areaId || null,
    listingId: room.listingId,
    inviteCode,
    inviteCodeCreatedAt: now,
    rules: [],
    status: 'active',
    createdAt: now,
    updatedAt: now,
  };

  try {
    await store.commitCreateHousehold({
      household,
      expectedListingUpdateTime: listing.updateTime ?? null,
      now,
    });
    return {
      householdId: household.householdId,
      created: true,
      memberUids,
      hostUid: resolvedHostUid,
      inviteCode,
    };
  } catch (error) {
    if (error instanceof LifecycleError && ['aborted', 'failed-precondition'].includes(error.code)) {
      const winner = await store.findActiveHouseholdByListing(room.listingId);
      if (winner) {
        const members = Array.isArray(winner.memberUids) ? winner.memberUids : [];
        if (members.includes(callerUid)) {
          return {
            householdId: winner.householdId,
            created: false,
            memberUids: members,
            hostUid: winner.hostUid ?? null,
          };
        }
        if (members.length >= MAX_MEMBERS) fail('failed-precondition', 'Household is full');
        const nextMembers = [...members, callerUid];
        await store.commitJoinHousehold({
          householdId: winner.householdId,
          callerUid,
          memberUids: nextMembers,
          expectedUpdateTime: winner.updateTime ?? null,
          now,
        });
        return {
          householdId: winner.householdId,
          created: false,
          memberUids: nextMembers,
          hostUid: winner.hostUid ?? null,
        };
      }
    }
    throw error;
  }
}

/**
 * Generates a fresh 6-character invite code for an active Household and resets its 7-day TTL.
 */
async function renewInviteCode(store, {householdId, callerUid, now = new Date(), cryptoApi = globalThis.crypto} = {}) {
  assertUid(householdId);
  assertUid(callerUid);
  assertDate(now);

  const household = await store.getHousehold(householdId);
  if (!household) fail('not-found', 'Household not found');
  if (household.status !== 'active') fail('failed-precondition', 'Household is closed');
  const members = Array.isArray(household.memberUids) ? household.memberUids : [];
  if (!members.includes(callerUid)) fail('permission-denied', 'Not a member of this Household');

  const inviteCode = generateInviteCode(cryptoApi);
  await store.commitRenewInviteCode({
    householdId,
    inviteCode,
    expectedUpdateTime: household.updateTime ?? null,
    now,
  });
  return {householdId, inviteCode};
}

module.exports = {
  INVITE_TTL_MS,
  MAX_MEMBERS,
  LifecycleError,
  normalizeInviteCode,
  isValidInviteCode,
  generateInviteCode,
  computeNetBalanceSen,
  createHouseholdFromGroup,
  redeemInviteCode,
  leaveHousehold,
  createOrJoinHouseholdFromMoveIn,
  renewInviteCode,
};
