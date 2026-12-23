'use strict';
// E5.2: a chat is kept for 30 days after its Connection ended (schema section 3), then its photos, messages and the chat go.
const RETENTION_MS = 30 * 86400000;
const CONNECTION_PAGE = 300;
const MESSAGE_PAGE = 100; // Cloudinary deletes at most 100 photos in one request.
const MAX_REQUESTS = 12; // The rest of the run belongs to the other parts.

const query = (collectionId, options) => ({structuredQuery: {from: [{collectionId}], ...options,
  orderBy: [{field: {fieldPath: '__name__'}, direction: 'ASCENDING'}]}});
const documents = rows => rows.filter(row => row.document).map(row => row.document);
const idOf = name => name.split('/').pop();

/** The Cloudinary ID of a photo that POST /chats/{pairId}/photos uploaded, or null. A client may store any other address. */
function chatPhotoId(url, cloudName) {
  const prefix = `https://res.cloudinary.com/${cloudName}/image/upload/`;
  if (typeof url !== 'string' || !cloudName || !url.startsWith(prefix)) return null;
  return /^(?:v\d+\/)?(chats\/[A-Za-z0-9-]+)\.(?:jpe?g|png)$/.exec(url.slice(prefix.length))?.[1] ?? null;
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
 * The age comes from the database's own time of the last change, not from endedAt: a student writes that field.
 * The photos go before the messages that name them, and the chat last, so a run that stops can be continued.
 */
async function cleanupEndedChats({post, root, now, env, fetchImpl}) {
  let used = 0, deleted = 0, cursor;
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
      for (let more = true; more;) {
        if (!enough(3)) return {deleted, complete: false};
        const messages = documents(await send('runQuery', query('messages', {select: {fields: [{fieldPath: 'attachmentUrl'}]}, limit: MESSAGE_PAGE}),
          `/chats/${idOf(chat)}`));
        const photos = [...new Set(messages.map(({fields}) => chatPhotoId(fields?.attachmentUrl?.stringValue, env.CLOUDINARY_CLOUD_NAME)).filter(Boolean))];
        if (messages.some(({fields}) => fields?.attachmentUrl) && !env.CLOUDINARY_CLOUD_NAME) throw new Error(); // Cannot tell which photos are ours.
        if (photos.length) { used++; await deletePhotos(photos, env, fetchImpl); }
        more = messages.length === MESSAGE_PAGE;
        await send('commit', {writes: [...messages.map(({name}) => name), ...(more ? [] : [chat])].map(name => ({delete: name}))});
      }
      deleted++;
    }
    if (page.length < CONNECTION_PAGE) return {deleted, complete: true};
    cursor = page[page.length - 1].name;
  }
  return {deleted, complete: false};
}
module.exports = {cleanupEndedChats};
