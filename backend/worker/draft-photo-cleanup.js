'use strict';
const {canDelete, deleteImages} = require('./cloudinary-delete');

// E2.1 (Ary, 23 Dec 2026): the photos of a draft that was never published go 30 days after its last change. The draft stays.
const RETENTION_MS = 30 * 86400000;
const PAGE = 300;
const MAX_REQUESTS = 7; // The rest of the run belongs to the other parts.

/** The Cloudinary IDs of the photos of this Listing. Any other address is skipped. */
function photoIds(urls, listingId, cloudName) {
  const prefix = `https://res.cloudinary.com/${cloudName}/image/upload/`;
  return urls.filter(url => url.startsWith(prefix))
    .map(url => /^(?:v\d+\/)?(listings\/([A-Za-z0-9_-]+)\/[A-Za-z0-9_-]+)\.(?:jpe?g|png)$/.exec(url.slice(prefix.length)))
    .filter(match => match?.[2] === listingId).map(match => match[1]);
}

/**
 * The addresses leave the draft first, and only if nobody changed it since it was read: a Listing that the Host publishes
 * at that moment keeps its photos. When Cloudinary then fails, the addresses go back, so that a later run tries again.
 */
async function cleanupDraftPhotos({post, root, now, env, fetchImpl}) {
  let used = 0, deleted = 0, failed = false, cursor;
  const enough = count => used + count <= MAX_REQUESTS;
  const send = (...args) => { used++; return post(...args); };
  const filter = (fieldPath, op, value) => ({fieldFilter: {field: {fieldPath}, op, value}});
  while (enough(1)) {
    const page = (await send('runQuery', {structuredQuery: {from: [{collectionId: 'listings'}], limit: PAGE,
      select: {fields: [{fieldPath: 'photoUrls'}, {fieldPath: 'updatedAt'}]},
      where: {compositeFilter: {op: 'AND', filters: [filter('status', 'EQUAL', {stringValue: 'draft'}),
        filter('updatedAt', 'LESS_THAN_OR_EQUAL', {timestampValue: new Date(now.getTime() - RETENTION_MS).toISOString()})]}},
      orderBy: ['updatedAt', '__name__'].map(fieldPath => ({field: {fieldPath}, direction: 'ASCENDING'})),
      ...(cursor ? {startAt: {values: [cursor.fields.updatedAt, {referenceValue: cursor.name}], before: false}} : {})}}))
      .filter(row => row.document).map(row => row.document);
    for (const {name, updateTime, fields} of page) {
      const values = fields?.photoUrls?.arrayValue?.values ?? [];
      if (!values.length) continue;
      if (!canDelete(env)) return {deleted, failed: true, complete: true};
      if (!enough(3)) return {deleted, failed, complete: false};
      try {
        await send('commit', {writes: [{update: {name, fields: {photoUrls: {arrayValue: {}}}},
          updateMask: {fieldPaths: ['photoUrls']}, currentDocument: {updateTime}}]});
        const ids = photoIds(values.map(value => value.stringValue ?? ''), name.split('/').pop(), env.CLOUDINARY_CLOUD_NAME);
        if (!ids.length) continue;
        try {
          used++;
          await deleteImages(`upload?${new URLSearchParams([...ids.map(id => ['public_ids[]', id]), ['invalidate', 'true']])}`, env, fetchImpl);
          deleted += ids.length;
        } catch (error) {
          await send('commit', {writes: [{update: {name, fields: {}}, updateMask: {fieldPaths: []}, currentDocument: {exists: true},
            updateTransforms: [{fieldPath: 'photoUrls', appendMissingElements: {values}}]}]});
          throw error;
        }
      } catch { failed = true; }
    }
    if (page.length < PAGE) return {deleted, failed, complete: true};
    cursor = page[page.length - 1];
  }
  return {deleted, failed, complete: false};
}
module.exports = {cleanupDraftPhotos};
