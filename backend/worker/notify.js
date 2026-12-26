'use strict';
const {RequestError, fail, json, firebaseGateway, claimedUid, jsonBody, readDocuments} = require('./http');
const {createAdminTokens} = require('./admin-token');

const NOTIFY_PATH = '/notifications';
const FRESH_MS = 10 * 60 * 1000; // Naming an old message again must not mark the chat unread.
const string = field => field?.stringValue;
const text = stringValue => ({stringValue});
// Generic words only: a lock screen is not private (E5.4). Same words as NotificationData in the app.
const WORDS = {
  connection_request: ['New connection request', 'Someone sent you a connection request.'],
  request_accepted: ['Request accepted', 'Your connection request was accepted.'],
  request_declined: ['Request declined', 'Your connection request was declined.'],
  chat_message: ['New message', 'You have a new chat message.'],
};
const nothing = () => fail(409, 'nothing-to-send');

/** Who must hear about the last step of a listing request, from its stored state and the caller's part in it. */
function fromListingRequest(id, request, uid) {
  const hostUid = string(request.hostUid), requesterUid = string(request.requesterUid), status = string(request.status);
  if (!hostUid || !requesterUid || hostUid === requesterUid) fail(403, 'access-denied');
  if (uid === requesterUid && status === 'pending') return {recipientUid: hostUid, type: 'connection_request', targetId: id};
  if (uid === hostUid && status === 'accepted') return {recipientUid: requesterUid, type: 'request_accepted', targetId: id};
  if (uid === hostUid && status === 'rejected') return {recipientUid: requesterUid, type: 'request_declined', targetId: id};
  return uid === hostUid || uid === requesterUid ? nothing() : fail(403, 'access-denied');
}
/** The same for a Match. Passing on somebody who never asked tells them nothing. */
function fromMatch(id, match, uid) {
  const uidA = string(match.uidA), uidB = string(match.uidB);
  if (!uidA || !uidB || uidA === uidB || (uid !== uidA && uid !== uidB)) fail(403, 'access-denied');
  const [mine, theirs] = uid === uidA ? [match.statusA, match.statusB].map(string) : [match.statusB, match.statusA].map(string);
  const recipientUid = uid === uidA ? uidB : uidA;
  if (mine === 'requested' && (theirs ?? 'none') === 'none') return {recipientUid, type: 'connection_request', targetId: id};
  if (mine === 'accepted' && theirs === 'requested') return {recipientUid, type: 'request_accepted', targetId: id};
  if (mine === 'rejected' && theirs === 'requested') return {recipientUid, type: 'request_declined', targetId: id};
  return nothing();
}
function fromMessage(chatId, message, connection, uid, now) {
  const uidA = string(connection?.uidA), uidB = string(connection?.uidB);
  if (!message || !uidA || !uidB || (uid !== uidA && uid !== uidB) || string(message.senderUid) !== uid) fail(403, 'access-denied');
  const age = now - Date.parse(message.sentAt?.timestampValue);
  if (string(connection.status) !== 'active' || !(age < FRESH_MS)) nothing();
  return {recipientUid: uid === uidA ? uidB : uidA, type: 'chat_message', targetId: chatId};
}

/**
 * E5.4: POST /notifications tells the other person about a step the caller has just saved. The body names the document
 * only; the recipient, the type and the words come from what is stored and is read with the caller's own token, so Rules
 * prove that they take part. The admin token is used for one notification document.
 */
function createNotifyWorker({fetchImpl = (...args) => globalThis.fetch(...args),
  adminTokens = createAdminTokens({fetchImpl}), now = Date.now} = {}) {
  async function save(gateway, env, {recipientUid, type, targetId}) {
    const chat = type === 'chat_message';
    // One inbox item per step; a chat keeps one item that moves up and becomes unread again.
    const id = chat ? `chat_${targetId}_${recipientUid}` : `${type}_${targetId}`;
    const [title, body] = WORDS[type];
    const fields = {notificationId: text(id), recipientUid: text(recipientUid), type: text(type), title: text(title), body: text(body),
      read: {booleanValue: false}, data: {mapValue: {fields: {type: text(type), targetId: text(targetId)}}}};
    const token = gateway.local ? 'owner' : await adminTokens.get(env);
    let response;
    try {
      response = await fetchImpl(`${gateway.base}:commit`, {method: 'POST', redirect: 'manual', signal: AbortSignal.timeout(10000),
        headers: {authorization: `Bearer ${token}`, 'content-type': 'application/json'},
        body: JSON.stringify({writes: [{update: {name: `${gateway.root}/notifications/${id}`, fields},
          updateTransforms: [{fieldPath: 'createdAt', setToServerValue: 'REQUEST_TIME'}],
          ...(chat ? {} : {currentDocument: {exists: false}})}]})});
    } catch { fail(503, 'database-unavailable'); }
    void response.body?.cancel().catch(() => {});
    if (!response.ok && (chat || response.status !== 409)) fail(503, 'database-unavailable'); // 409: told before.
  }

  return {async fetch(request, env) {
    try {
      const url = new URL(request.url);
      if (url.pathname !== NOTIFY_PATH || url.search) fail(404, 'not-found');
      if (request.method !== 'POST') fail(405, 'method-not-allowed');
      const gateway = firebaseGateway(request, env);
      const uid = claimedUid(gateway.authorization);
      const data = await jsonBody(request, 1024);
      const keys = {listingRequest: 'id,source', match: 'id,source', message: 'id,messageId,source'};
      if (data === null || typeof data !== 'object' || !Object.hasOwn(keys, data.source)
          || Object.keys(data).sort().join() !== keys[data.source]
          || ![data.id, data.messageId ?? 'x'].every(id => typeof id === 'string' && /^[A-Za-z0-9_-]{1,90}$/.test(id))) {
        fail(400, 'invalid-request');
      }
      const {source, id, messageId} = data;
      const paths = {listingRequest: [`listingRequests/${id}`], match: [`matches/${id}`],
        message: [`chats/${id}/messages/${messageId}`, `connections/${id}`]};
      const [document, connection] = await readDocuments(gateway, paths[source], fetchImpl);
      if (!document) fail(403, 'access-denied');
      // After the read: Firestore has accepted the token, so nobody can use up another student's limit.
      if (!gateway.local) {
        if (!env.NOTIFY_LIMITER) fail(503, 'service-unavailable');
        if ((await env.NOTIFY_LIMITER.limit({key: uid})).success !== true) fail(429, 'too-many-requests');
      }
      await save(gateway, env, source === 'message' ? fromMessage(id, document, connection, uid, now())
        : (source === 'match' ? fromMatch : fromListingRequest)(id, document, uid));
      return json({ok: true});
    } catch (error) {
      if (error instanceof RequestError) return json({error: error.message}, error.status);
      return json({error: 'service-unavailable'}, 503);
    }
  }};
}
module.exports = {createNotifyWorker, NOTIFY_PATH};
