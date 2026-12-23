'use strict';
const {chatPhotoTag} = require('./chat-photos');

// E5.2: a chat is kept for 30 days after its Connection ended (schema section 3), then its photos, messages and the chat go.
const RETENTION_MS = 30 * 86400000;
const CONNECTION_PAGE = 300;
const MESSAGE_PAGE = 100;
const MAX_REQUESTS = 12; // The rest of the run belongs to the other parts.

const query = (collectionId, options) => ({structuredQuery: {from: [{collectionId}], ...options,
  orderBy: [{field: {fieldPath: '__name__'}, direction: 'ASCENDING'}]}});
const documents = rows => rows.filter(row => row.document).map(row => row.document);
const idOf = name => name.split('/').pop();

/** Deletes the photos that were uploaded to this chat, sent or not. True when Cloudinary (1000 a request) has more. */
async function deletePhotos(pairId, env, fetchImpl) {
  if (!env.CLOUDINARY_CLOUD_NAME || !env.CLOUDINARY_API_KEY || !env.CLOUDINARY_API_SECRET) throw new Error();
  const tag = await chatPhotoTag(pairId, env.CLOUDINARY_API_SECRET);
  const response = await fetchImpl(`https://api.cloudinary.com/v1_1/${env.CLOUDINARY_CLOUD_NAME}/resources/image/tags/${tag}?invalidate=true`, {
    method: 'DELETE', redirect: 'manual', signal: AbortSignal.timeout(15000),
    headers: {authorization: `Basic ${btoa(`${env.CLOUDINARY_API_KEY}:${env.CLOUDINARY_API_SECRET}`)}`}});
  if (!response.ok) throw new Error();
  const {deleted, partial} = await response.json();
  if (!deleted || !Object.values(deleted).every(result => ['deleted', 'not_found'].includes(result))) throw new Error();
  return partial === true;
}

/**
 * The age comes from the database's own time of the last change; Rules let a Connection end once and never change after.
 * The photos go before the messages, and the chat last, so a run that stops can be continued.
 * A chat that fails is left for the next run and does not block the others.
 */
async function cleanupEndedChats({post, root, now, env, fetchImpl}) {
  let used = 0, deleted = 0, failed = false, cursor;
  const enough = count => used + count <= MAX_REQUESTS;
  const send = (...args) => { used++; return post(...args); };
  while (enough(2)) {
    const page = documents(await send('runQuery', query('connections', {select: {fields: [{fieldPath: '__name__'}]}, limit: CONNECTION_PAGE,
      where: {fieldFilter: {field: {fieldPath: 'status'}, op: 'EQUAL', value: {stringValue: 'ended'}}},
      ...(cursor ? {startAt: {values: [{referenceValue: cursor}], before: false}} : {})})));
    const old = page.filter(({name, updateTime}) => Date.parse(updateTime) <= now.getTime() - RETENTION_MS && /^[A-Za-z0-9_-]+$/.test(idOf(name)));
    const chats = old.length ? (await send('batchGet', {documents: old.map(({name}) => `${root}/chats/${idOf(name)}`), mask: {fieldPaths: ['chatId']}}))
      .filter(row => row.found).map(row => row.found.name) : [];
    for (const chat of chats) {
      try {
        for (let more = true; more;) {
          if (!enough(1)) return {deleted, failed, complete: false};
          used++;
          more = await deletePhotos(idOf(chat), env, fetchImpl);
        }
        for (let more = true; more;) {
          if (!enough(2)) return {deleted, failed, complete: false};
          const messages = documents(await send('runQuery', query('messages', {select: {fields: [{fieldPath: '__name__'}]}, limit: MESSAGE_PAGE}),
            `/chats/${idOf(chat)}`));
          more = messages.length === MESSAGE_PAGE;
          await send('commit', {writes: [...messages.map(({name}) => name), ...(more ? [] : [chat])].map(name => ({delete: name}))});
        }
        deleted++;
      } catch { failed = true; }
    }
    if (page.length < CONNECTION_PAGE) return {deleted, failed, complete: true};
    cursor = page[page.length - 1].name;
  }
  return {deleted, failed, complete: false};
}
module.exports = {cleanupEndedChats};
