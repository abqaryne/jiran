// E5.2 Chat and viewing. Real Auth tokens and Firestore REST writes evaluated by emulator Rules.
// Called by the product suite, so CI/emulator-smoke includes every case below.
async function checkChatRules(ctx) {
  const {prefix, admin, first, second, stranger, blocked, firstUid, secondUid,
    encodeFields, assertDenied, assertPermitted, nonce} = ctx;
  const [low, high] = firstUid < secondUid ? [firstUid, secondUid] : [secondUid, firstUid];
  const chatId = `${low}_${high}`;
  const chat = `chats/${chatId}`;
  const connection = `connections/${chatId}`;
  const stamp = fields => fields.map(fieldPath => ({fieldPath, setToServerValue: 'REQUEST_TIME'}));
  const createChat = (client, data = {chatId, participantUids: [firstUid, secondUid]},
    stamps = ['createdAt', 'lastMessageAt'], id = chatId) => client.commit([{
    update: {name: `${prefix}/chats/${id}`, fields: encodeFields(data)}, updateTransforms: stamp(stamps),
  }]);
  const message = (client, id, data, stamps = ['sentAt']) => client.commit([{
    update: {name: `${prefix}/${chat}/messages/${id}`, fields: encodeFields({messageId: id, ...data})},
    ...(stamps.length ? {updateTransforms: stamp(stamps)} : {}),
  }]);
  const text = (uid, body = 'Fictional hello') => ({senderUid: uid, kind: 'text', text: body, attachmentType: 'none'});
  const later = days => new Date(Date.now() + days * 86400000);
  const viewing = (uid, at = later(3), extra = {}) => ({senderUid: uid, kind: 'viewing', text: '',
    attachmentType: 'none', viewingAt: at, ...extra});
  const accept = (uid, replyTo) => ({senderUid: uid, kind: 'viewingAccepted', text: '', attachmentType: 'none', replyTo});
  const touch = (client, stamps = ['lastMessageAt'], extra = {}) => client.commit([{
    update: {name: `${prefix}/${chat}`, fields: encodeFields(extra)},
    updateMask: {fieldPaths: Object.keys(extra)}, updateTransforms: stamp(stamps),
  }]);
  const id = name => `${name}_${nonce}`;

  console.log(`4b. E5.2 Chat and viewing (${chat})...`);
  // No Connection yet: the pair can read the empty path but cannot open a chat.
  // A missing document reads as 404 when Rules allow it and 403 when they do not.
  await assertPermitted(first.get(chat).then(res => (res.status === 404 ? {status: 200} : res)),
    'Participant reads a chat that does not exist yet');
  await assertDenied(stranger.get(chat), 'Stranger cannot read a chat path of another pair');
  await assertDenied(createChat(first), 'Chat cannot open before the Connection');

  await assertPermitted(admin.set(connection, {pairId: chatId, uidA: low, uidB: high, source: 'match',
    status: 'active', createdAt: new Date()}), 'Seed active Connection');
  await assertDenied(createChat(first, {chatId: 'other', participantUids: [firstUid, secondUid]}, undefined, 'other'),
    'Chat ID must be the pair ID');
  await assertDenied(createChat(first, {chatId, participantUids: [firstUid, secondUid]}, ['createdAt']),
    'Chat needs lastMessageAt from the server');
  await assertDenied(createChat(first, {chatId, participantUids: [firstUid, secondUid], listingId: 'x'}),
    'Chat cannot carry extra fields');
  await assertDenied(createChat(stranger, {chatId, participantUids: [firstUid, secondUid]}),
    'Stranger cannot open the chat of a pair');
  for (const [client, label] of blocked) {
    await assertDenied(createChat(client), `${label} cannot open a chat`);
  }
  await assertDenied(message(first, id('early'), text(firstUid)), 'Message needs the chat to exist');
  await assertPermitted(createChat(first), 'Participant opens the chat of an active Connection');
  await assertPermitted(second.get(chat), 'Other participant reads the chat');
  await assertDenied(stranger.get(chat), 'Stranger cannot read the chat');
  for (const [client, label] of blocked) {
    await assertDenied(client.get(chat), `${label} cannot read a chat`);
  }

  // Text messages
  await assertPermitted(message(first, id('t1'), text(firstUid)), 'Participant sends a text message');
  await assertPermitted(touch(first), 'Sender moves lastMessageAt');
  await assertDenied(touch(first, ['lastMessageAt'], {participantUids: [firstUid, 'x']}), 'Chat participants cannot change');
  await assertPermitted(message(second, id('t2'), text(secondUid, 'Fictional reply')), 'Other participant replies');
  await assertPermitted(second.get(`${chat}/messages/${id('t1')}`),
    'Other participant reads a message');
  await assertDenied(stranger.get(`${chat}/messages/${id('t1')}`), 'Stranger cannot read a message');
  await assertDenied(message(stranger, id('x1'), text(firstUid)), 'Stranger cannot send in the chat');
  await assertDenied(message(first, id('x2'), text(secondUid)), 'Sender cannot pose as the other person');
  await assertDenied(message(first, id('x3'), text(firstUid, '   ')), 'Blank text is denied');
  await assertDenied(message(first, id('x4'), text(firstUid, 'x'.repeat(2001))), 'Text over 2000 characters is denied');
  await assertDenied(message(first, id('x5'), {...text(firstUid), sentAt: new Date(Date.now() - 60000)}, []), 'sentAt must be the server time');
  await assertDenied(message(first, id('x6'), {...text(firstUid), messageId: 'other'}), 'messageId must match the document');
  await assertDenied(message(first, id('x7'), {...text(firstUid), kind: 'contract'}), 'Unknown kind is denied');
  await assertDenied(message(first, id('x8'), {...text(firstUid), attachmentType: 'pdf',
    attachmentUrl: 'https://res.cloudinary.com/demo/raw/upload/agreement.pdf'}), 'A text cannot carry a file');
  await assertDenied(first.commit([{update: {name: `${prefix}/${chat}/messages/${id('t1')}`,
    fields: encodeFields({text: 'Edited'})}, updateMask: {fieldPaths: ['text']}}]), 'Messages cannot be edited');
  await assertDenied(first.commit([{delete: `${prefix}/${chat}/messages/${id('t1')}`}]), 'Messages cannot be deleted');
  await assertDenied(first.commit([{delete: `${prefix}/${chat}`}]), 'Chats cannot be deleted');

  // Photos: Cloudinary URLs only
  const photo = url => ({senderUid: firstUid, kind: 'photo', text: '', attachmentType: 'photo', attachmentUrl: url});
  await assertPermitted(message(first, id('p1'), photo('https://res.cloudinary.com/demo/image/upload/v1/room.jpg')),
    'Participant sends a photo');
  await assertDenied(message(first, id('p2'), photo('https://example.com/room.jpg')), 'Photo from another host is denied');
  await assertDenied(message(first, id('p3'), {...photo('https://res.cloudinary.com/demo/image/upload/room.jpg'),
    attachmentType: 'none'}), 'Photo needs attachmentType photo');

  // Viewing proposals
  await assertDenied(message(first, id('v0'), viewing(firstUid, later(-1))), 'A viewing in the past is denied');
  await assertDenied(message(first, id('v0b'), viewing(firstUid, later(2), {text: 'note'})), 'A viewing has no text');
  await assertPermitted(message(first, id('v1'), viewing(firstUid)), 'Participant proposes a viewing');
  await assertDenied(message(first, id('a0'), accept(firstUid, id('v1'))), 'The proposer cannot accept their own proposal');
  await assertDenied(message(second, id('a1'), accept(secondUid, id('t1'))), 'Only a viewing proposal can be accepted');
  await assertDenied(message(second, id('a2'), accept(secondUid, id('missing'))), 'A missing proposal cannot be accepted');
  await assertPermitted(message(second, id('v2'), viewing(secondUid, later(4), {replyTo: id('v1')})),
    'Other participant suggests another time');
  await assertDenied(message(second, id('v3'), viewing(secondUid, later(4), {replyTo: id('t1')})),
    'A change must point at a viewing proposal');
  await assertPermitted(message(first, id('a3'), accept(firstUid, id('v2'))), 'Proposer of the first time accepts the change');

  // The Connection ends: the chat stays readable (retention) but closes for writing.
  await assertPermitted(admin.set(connection, {pairId: chatId, uidA: low, uidB: high, source: 'match',
    status: 'ended', createdAt: new Date(), endedAt: new Date()}), 'Seed ended Connection');
  await assertPermitted(second.get(`${chat}/messages/${id('t1')}`), 'Messages stay readable after the Connection ends');
  await assertDenied(message(first, id('t3'), text(firstUid)), 'No new messages after the Connection ends');
  await assertDenied(touch(first), 'Chat cannot change after the Connection ends');
}

module.exports = {checkChatRules};
