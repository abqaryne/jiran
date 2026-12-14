// E6.4 Match list and Connect. Real Auth tokens and Firestore REST writes evaluated by emulator Rules.
// Called by the product suite, so CI/emulator-smoke includes every case below.
async function checkMatchRules(ctx) {
  const {prefix, admin, host: memberA, requester: memberB, stranger, blocked, hostUid: uidA,
    requesterUid: uidB, strangerUid, encodeFields, assertDenied, assertPermitted, nonce} = ctx;
  const [low, high] = uidA < uidB ? [uidA, uidB] : [uidB, uidA];
  const clientOf = uid => (uid === uidA ? memberA : memberB);
  const a = clientOf(low);
  const b = clientOf(high);
  const matchId = `${low}_${high}`;
  const path = `matches/${matchId}`;
  const match = (statusA = 'none', statusB = 'none') => ({
    matchId, uidA: low, uidB: high, status: 'match', scoreBasisPoints: 8600, score: 86,
    formulaVersion: 'normalized-v1', weightVersion: 'synthetic-v1', factors: [], reasons: [],
    aiGenerated: false, fallbackUsed: true, statusA, statusB, isSample: true,
  });
  const seed = (statusA, statusB) => assertPermitted(admin.set(path, match(statusA, statusB)),
    `Seed match ${statusA}/${statusB}`);
  const write = (data, {timestamp = true} = {}) => ({
    update: {name: `${prefix}/${path}`, fields: encodeFields(data)},
    updateMask: {fieldPaths: Object.keys(data)},
    ...(timestamp ? {updateTransforms: [{fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'}]} : {}),
  });
  const update = (client, data, options) => client.commit([write(data, options)]);
  const hello = 'Fictional hello from a UM student';

  console.log(`5e. E6.4 Match list and Connect (${path})...`);
  await seed();
  await assertPermitted(a.get(path), 'Side A reads its Match');
  await assertPermitted(b.get(path), 'Side B reads its Match');
  await assertPermitted(a.query('matches', [['uidA', low]]), 'Side A queries its Matches');
  await assertPermitted(b.query('matches', [['uidB', high]]), 'Side B queries its Matches');
  await assertDenied(stranger.get(path), 'Stranger cannot read a Match');
  await assertDenied(stranger.query('matches', [['uidA', low]]), 'Stranger cannot query another student\'s Matches');
  for (const [client, label] of blocked) {
    await assertDenied(client.get(path), `${label} cannot read a Match`);
    await assertDenied(client.commit([write({statusA: 'requested', messageA: hello})]), `${label} cannot connect`);
  }
  await assertDenied(stranger.commit([write({statusA: 'requested', messageA: hello})]), 'Stranger cannot connect for A');

  // Connect: one side, with a message, only from none/none.
  await assertDenied(update(a, {statusB: 'requested', messageB: hello}), 'A cannot write B\'s side');
  await assertDenied(update(a, {statusA: 'requested'}), 'Connect needs a message');
  await assertDenied(update(a, {statusA: 'requested', messageA: ''}), 'Connect rejects an empty message');
  await assertDenied(update(a, {statusA: 'requested', messageA: 'x'.repeat(301)}), 'Connect rejects a long message');
  await assertDenied(update(a, {statusA: 'requested', messageA: hello}, {timestamp: false}), 'Connect needs updatedAt');
  await assertDenied(update(a, {statusA: 'accepted'}), 'A cannot accept without a request');
  await assertDenied(update(a, {statusA: 'invented'}), 'Unknown status is denied');
  for (const field of ['scoreBasisPoints', 'score', 'status', 'uidB', 'aiGenerated']) {
    await assertDenied(update(a, {statusA: 'requested', messageA: hello, [field]: 1}), `Connect cannot change ${field}`);
  }
  await assertPermitted(update(a, {statusA: 'requested', messageA: hello}), 'A connects with a message');
  await assertDenied(update(a, {statusA: 'requested', messageA: 'again'}), 'A cannot send the request twice');
  await assertDenied(update(b, {statusB: 'requested', messageB: hello}), 'B answers instead of a second request');
  await assertPermitted(update(b, {statusB: 'accepted'}), 'B accepts A\'s request');
  await assertDenied(update(b, {statusB: 'rejected'}), 'B cannot undo an accepted request');
  await assertDenied(update(a, {statusA: 'rejected'}), 'A cannot cancel after B accepted');

  await seed('requested', 'none');
  await assertPermitted(update(b, {statusB: 'rejected'}), 'B declines A\'s request');
  await assertDenied(update(b, {statusB: 'accepted'}), 'A declined request cannot be accepted later');
  await seed('requested', 'none');
  await assertPermitted(update(a, {statusA: 'rejected'}), 'A withdraws a pending request');
  await assertDenied(update(a, {statusA: 'requested', messageA: hello}), 'A withdrawn Match cannot reopen');
  await seed();
  await assertPermitted(update(a, {statusA: 'rejected'}), 'A passes on a Match');
  await assertDenied(update(b, {statusB: 'requested', messageB: hello}), 'B cannot connect after A passed');
  await seed();
  await assertDenied(a.delete(path), 'Participants cannot delete a Match');
  await assertDenied(a.commit([{update: {name: `${prefix}/matches/${low}_${strangerUid}`,
    fields: encodeFields({...match(), uidB: strangerUid})}, currentDocument: {exists: false}}]),
  'Students cannot create Matches (server only)');
}
module.exports = {checkMatchRules};
