'use strict';
const {chatPhotoName} = require('./chat-photos');

// E5.2: a chat is kept for 30 days after its Connection ended (schema section 3), then its photos, messages and the chat go.
const RETENTION_MS = 30 * 86400000;
const CONNECTION_PAGE = 300;
const MESSAGE_PAGE = 100;
const PHOTO_BATCH = 50; // Keeps the address of the Cloudinary request short.
const MAX_REQUESTS = 12; // The rest of the run belongs to the other parts.

const query = (collectionId, options) => ({structuredQuery: {from: [{collectionId}], ...options,
  orderBy: [{field: {fieldPath: '__name__'}, direction: 'ASCENDING'}]}});
const documents = rows => rows.filter(row => row.document).map(row => row.document);
const idOf = name => name.split('/').pop();

/** The Cloudinary IDs of the photos that were uploaded to this chat. A client may store any other address: it is skipped. */
async function photosOf(messages, pairId, env) {
  const urls = new Set(messages.map(({fields}) => fields?.attachmentUrl?.stringValue).filter(Boolean)), ids = new Set();
  if (urls.size && !(env.CLOUDINARY_CLOUD_NAME && env.CLOUDINARY_API_SECRET)) throw new Error(); // Cannot tell which photos are ours.
  const prefix = `https://res.cloudinary.com/${env.CLOUDINARY_CLOUD_NAME}/image/upload/`;
  for (const url of urls) {
    const [, name, id] = (url.startsWith(prefix) && /^(?:v\d+\/)?(chats\/([0-9a-f-]{36})-[0-9a-f]{32})\.(?:jpe?g|png)$/.exec(url.slice(prefix.length))) || [];
    if (name && name === await chatPhotoName(pairId, id, env.CLOUDINARY_API_SECRET)) ids.add(name);
  }
  return [...ids];
}

async function deletePhotos(ids, env, fetchImpl) {
  if (!env.CLOUDINARY_API_KEY || !env.CLOUDINARY_API_SECRET) throw new Error();
  const search = new URLSearchParams([...ids.map(id => ['public_ids[]', id]), ['invalidate', 'true']]);
  const response = await fetchImpl(`https://api.cloudinary.com/v1_1/${env.CLOUDINARY_CLOUD_NAME}/resources/image/upload?${search}`, {
    method: 'DELETE', redirect: 'manual', signal: AbortSignal.timeout(15000),
    headers: {authorization: `Basic ${btoa(`${env.CLOUDINARY_API_KEY}:${env.CLOUDINARY_API_SECRET}`)}`}});
  if (!response.ok) throw new Error();
  const {deleted} = await response.json();
  if (!ids.every(id => ['deleted', 'not_found'].includes(deleted?.[id]))) throw new Error();
}

/**
 * The age comes from the database's own time of the last change; Rules let a Connection end once and never change after.
 * The photos go before the messages that name them, and the chat last, so a run that stops can be continued.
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
          if (!enough(2 + MESSAGE_PAGE / PHOTO_BATCH)) return {deleted, failed, complete: false};
          const messages = documents(await send('runQuery', query('messages', {select: {fields: [{fieldPath: 'attachmentUrl'}]}, limit: MESSAGE_PAGE}),
            `/chats/${idOf(chat)}`));
          const photos = await photosOf(messages, idOf(chat), env);
          for (let i = 0; i < photos.length; i += PHOTO_BATCH) { used++; await deletePhotos(photos.slice(i, i + PHOTO_BATCH), env, fetchImpl); }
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
