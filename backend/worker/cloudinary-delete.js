'use strict';

/** Cloudinary cannot be asked: without these three settings nothing may be marked as deleted. */
const canDelete = env => Boolean(env.CLOUDINARY_CLOUD_NAME && env.CLOUDINARY_API_KEY && env.CLOUDINARY_API_SECRET);

/** Deletes images by tag or by ID (Admin API). Throws unless all of them are gone. True when Cloudinary (1000 a request) has more. */
async function deleteImages(target, env, fetchImpl) {
  if (!canDelete(env)) throw new Error();
  const response = await fetchImpl(`https://api.cloudinary.com/v1_1/${env.CLOUDINARY_CLOUD_NAME}/resources/image/${target}`, {
    method: 'DELETE', redirect: 'manual', signal: AbortSignal.timeout(15000),
    headers: {authorization: `Basic ${btoa(`${env.CLOUDINARY_API_KEY}:${env.CLOUDINARY_API_SECRET}`)}`}});
  if (!response.ok) throw new Error();
  const {deleted, partial} = await response.json();
  if (!deleted || !Object.values(deleted).every(result => ['deleted', 'not_found'].includes(result))) throw new Error();
  return partial === true;
}
module.exports = {canDelete, deleteImages};
