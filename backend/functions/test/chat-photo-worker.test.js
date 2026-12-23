'use strict';
const {createHash, createHmac} = require('node:crypto');
const {createChatPhotoWorker} = require('../../worker/chat-photos');

const part = value => Buffer.from(JSON.stringify(value)).toString('base64url');
const tokenOf = sub => `${part({alg: 'none'})}.${part({sub})}.sig`;
const ROOT = 'projects/jiran-mad/databases/(default)/documents';
const text = value => ({stringValue: value});
const JPEG = new Uint8Array([255, 216, 255, 0]);
const CLOUD = {CLOUDINARY_CLOUD_NAME: 'fixture-cloud', CLOUDINARY_API_KEY: 'k', CLOUDINARY_API_SECRET: 's', CLOUDINARY_UPLOAD_PRESET: 'p'};

function setup({connection = {uidA: text('amy'), uidB: text('ben'), status: text('active')}, readStatus = 200, admitted = true, env = {}} = {}) {
  const uploads = [], forms = [], reads = [], limiter = {limit: jest.fn(async () => ({success: admitted}))};
  const fetchImpl = async (url, options) => {
    if (url.startsWith('https://api.cloudinary.com/')) {
      const id = options.body.get('public_id');
      uploads.push(id);
      forms.push(Object.fromEntries(options.body));
      return Response.json({public_id: id, resource_type: 'image', format: 'jpg',
        secure_url: `https://res.cloudinary.com/fixture-cloud/image/upload/v1/${id}.jpg`});
    }
    const {documents: [name]} = JSON.parse(options.body);
    reads.push({name, auth: options.headers.authorization});
    if (readStatus !== 200) return new Response('{}', {status: readStatus});
    return Response.json([connection ? {found: {name, fields: connection}} : {missing: name}]);
  };
  const worker = createChatPhotoWorker({fetchImpl});
  const call = async ({uid = 'amy', path = '/chats/amy_ben/photos', method = 'POST', type = 'image/jpeg', body = JPEG, auth = `Bearer ${tokenOf(uid)}`} = {}) => {
    const response = await worker.fetch(new Request(`https://x.workers.dev${path}`, {method,
      headers: {'content-type': type, ...(auth ? {authorization: auth} : {})}, ...(method === 'POST' ? {body} : {})}),
    {MODE: 'production', FIREBASE_PROJECT_ID: 'jiran-mad', PHOTO_LIMITER: limiter, ...CLOUD, ...env});
    return {status: response.status, body: await response.json()};
  };
  return {call, uploads, forms, reads, limiter};
}

test('either person of an active Connection gets a photo URL that names nobody', async () => {
  for (const uid of ['amy', 'ben']) {
    const s = setup();
    const result = await s.call({uid});
    expect(result).toEqual({status: 200, body: {photoUrl: `https://res.cloudinary.com/fixture-cloud/image/upload/v1/${s.uploads[0]}.jpg`}});
    expect(s.uploads[0]).toMatch(/^chats\/[0-9a-f-]{36}$/);
    // The tag tells the nightly deletion which chat the photo belongs to, also when it is never sent. It names nobody.
    const {tags, timestamp, signature} = s.forms[0];
    expect(tags).toBe(`chat-${createHmac('sha256', 's').update('chat-photos:amy_ben').digest('hex').slice(0, 32)}`);
    expect(signature).toBe(createHash('sha256').update(`overwrite=false&public_id=${s.uploads[0]}&tags=${tags}&timestamp=${timestamp}&upload_preset=ps`).digest('hex'));
    expect(s.reads).toEqual([{name: `${ROOT}/connections/amy_ben`, auth: `Bearer ${tokenOf(uid)}`}]);
    expect(s.limiter.limit).toHaveBeenCalledWith({key: uid});
  }
});
test.each([
  ['a stranger', {}, {uid: 'eve'}, 403],
  ['no Connection', {connection: null}, {}, 403],
  ['an ended Connection', {connection: {uidA: text('amy'), uidB: text('ben'), status: text('ended')}}, {}, 409],
  ['a read refused by the Rules', {readStatus: 403}, {}, 403],
  ['a refused token', {readStatus: 401}, {}, 401],
  ['too many photos', {admitted: false}, {}, 429],
  ['a missing limiter', {env: {PHOTO_LIMITER: undefined}}, {}, 503],
  ['missing Cloudinary settings', {env: {CLOUDINARY_API_SECRET: undefined}}, {}, 503],
  ['a PDF', {}, {type: 'application/pdf', body: new TextEncoder().encode('%PDF-1.4')}, 400],
  ['a file that only claims to be a JPEG', {}, {body: new TextEncoder().encode('%PDF-1.4')}, 400],
  ['more than 2 MB', {}, {body: new Uint8Array(2 * 1024 * 1024 + 1)}, 413],
  ['no token', {}, {auth: null}, 401],
  ['another method', {}, {method: 'GET'}, 405],
  ['a query', {}, {path: '/chats/amy_ben/photos?u=x'}, 404],
])('%s uploads nothing', async (label, options, request, status) => {
  const s = setup(options);
  expect((await s.call(request)).status).toBe(status);
  expect(s.uploads).toHaveLength(0);
});
