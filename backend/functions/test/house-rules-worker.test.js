'use strict';

const {apply, handle} = require('../../worker/house-rules');

test.each(['add', 'edit'])('%s enforces 200 Unicode characters after trimming', action => {
  const rules = [{text: 'Old', acceptedBy: ['a']}];
  const command = {action, index: 0, expected: 'Old'};
  const send = text => apply(rules, ['a'], 'a', {...command, text});
  const limit = '😀'.repeat(200);
  expect(send(limit + 'x')).toBe(400);
  expect(rules[0].acceptedBy).toEqual(['a']);
  expect(send(' ' + limit + ' ')).toBe(200);
  expect(rules.at(-1)).toEqual({text: limit, acceptedBy: []});
});

test('the limiter receives verified student identity and separates voting from changes', async () => {
  const part = obj => Buffer.from(JSON.stringify(obj)).toString('base64url');
  const now = Math.floor(Date.now() / 1000);
  const claims = {sub: 'student', email: 'student@siswa.um.edu.my', email_verified: true,
    exp: now + 60, iat: now, auth_time: now, aud: 'demo-jiran', iss: 'https://securetoken.google.com/demo-jiran'};
  const authorization = 'Bearer ' + part({alg: 'none'}) + '.' + part(claims) + '.';
  const limit = jest.fn(async () => ({success: false}));
  const env = {MODE: 'local', FIREBASE_PROJECT_ID: 'demo-jiran', HOUSE_RULES_LIMITER: {limit}};
  const post = (action, auth = authorization) => handle(new Request('http://localhost/households/test/rules', {
    method: 'POST', headers: {authorization: auth, 'content-type': 'application/json'}, body: JSON.stringify({action}),
  }), env);
  expect((await post('edit', '')).status).toBe(401);
  expect(limit).not.toHaveBeenCalled();
  for (const action of ['add', 'edit', 'remove', 'accept']) {
    expect((await post(action)).status).toBe(429);
    expect(limit).toHaveBeenLastCalledWith({key: (action === 'accept' ? 'accept:' : 'change:') + 'student'});
  }
});
