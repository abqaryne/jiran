const {createMatchWorker} = require('../../worker/matches');
const root = 'projects/demo-jiran/databases/(default)/documents';
const token = uid => `x.${Buffer.from(JSON.stringify({sub: uid})).toString('base64url')}.x`;
const int = value => ({integerValue: String(value)});
const stored = (changes = {}) => {
  const answers = {sleep: int(0), cleanliness: int(4), noise: int(2), cooking: int(2), smoking: {booleanValue: false}, pets: {booleanValue: false},
    budget: {mapValue: {fields: {minSen: int(40000), maxSen: int(60000)}}}, ...changes};
  return {answers: {mapValue: {fields: Object.fromEntries(Object.entries(answers).filter(([, value]) => value))}}};
};

/** A small Firestore: own answers by batchGet with the student's token, everything else with the server key. */
function setup({mine = stored(), others = {}, matches = {}, connections = {}, status = [], env = {}, ownStatus = 200} = {}) {
  const calls = [];
  const fetchImpl = async (url, options) => {
    const body = JSON.parse(options.body), action = String(url).split(':').pop().split('?')[0];
    calls.push({action, body, authorization: options.headers.authorization});
    if (action === 'batchGet' && body.documents[0].includes('/matchProfiles/')) {
      if (ownStatus !== 200) return Response.json({}, {status: ownStatus});
      return Response.json(body.documents.map(name => mine ? {found: {name, fields: mine}} : {missing: name}));
    }
    if (action === 'runQuery') return Response.json(Object.entries(others).map(([uid, fields]) => ({document: {name: `${root}/matchProfiles/${uid}`, fields}})));
    if (action === 'batchGet' && body.documents[0].includes('/connections/')) return Response.json(body.documents.map(name => connections[name.split('/').pop()]
      ? {found: {name, fields: {status: {stringValue: connections[name.split('/').pop()]}}}} : {missing: name}));
    if (action === 'batchGet') return Response.json(body.documents.map(name => matches[name.split('/').pop()]
      ? {found: {name, updateTime: '2026-12-23T00:00:00.000001Z', fields: matches[name.split('/').pop()]}} : {missing: name}));
    return Response.json({status: body.writes.map((_, index) => status[index] ? {code: status[index]} : {})});
  };
  const worker = createMatchWorker({fetchImpl});
  const refresh = (body = {}, uid = 'bea', extra = {}) => worker.fetch(new Request('http://127.0.0.1:8787/matches/refresh', {method: 'POST',
    headers: {'content-type': 'application/json', ...(uid ? {authorization: `Bearer ${token(uid)}`} : {})}, body: JSON.stringify(body), ...extra}),
  {MODE: 'local', FIREBASE_PROJECT_ID: 'demo-jiran', ...env});
  return {calls, refresh, writes: () => calls.filter(call => call.action === 'batchWrite').flatMap(call => call.body.writes)};
}

test('writes one Match per other student, with the ID sorted and both sides open', async () => {
  const {refresh, writes, calls} = setup({others: {amy: stored(), bea: stored(), cat: stored({smoking: {booleanValue: true}})}});
  const response = await refresh();
  expect(response.status).toBe(200);
  expect(await response.json()).toEqual({status: 'ok', matches: 2, changed: 2});
  expect(writes().map(write => write.update.name.split('/').pop())).toEqual(['amy_bea', 'bea_cat']);
  const [first, second] = writes();
  expect(first).toMatchObject({currentDocument: {exists: false}, update: {fields: {matchId: {stringValue: 'amy_bea'}, uidA: {stringValue: 'amy'},
    uidB: {stringValue: 'bea'}, statusA: {stringValue: 'none'}, statusB: {stringValue: 'none'}, status: {stringValue: 'match'},
    scoreBasisPoints: int(10000), score: {doubleValue: 100}, formulaVersion: {stringValue: 'normalized-v1'}, weightVersion: {stringValue: 'survey-2026-12'},
    aiGenerated: {booleanValue: false}, fallbackUsed: {booleanValue: true}}}});
  expect(first.updateTransforms.map(item => item.fieldPath)).toEqual(['createdAt', 'updatedAt']);
  expect(first.update.fields.factors.arrayValue.values).toHaveLength(7);
  expect(second.update.fields.scoreBasisPoints).toEqual(int(8500));
  expect(second.update.fields.aiReasons.arrayValue.values.some(item => /differ on smoking/.test(item.stringValue))).toBe(true);
  expect(calls[0].authorization).toBe(`Bearer ${token('bea')}`); // Rules prove who asks before the server key is used.
  expect(calls.slice(1).every(call => call.authorization === 'Bearer owner')).toBe(true);
});
test('stored Matches and the answer never contain a raw answer', async () => {
  const {refresh, writes} = setup({others: {amy: stored({budget: {mapValue: {fields: {minSen: int(41234), maxSen: int(56789)}}}})}});
  const text = JSON.stringify(await (await refresh()).json()) + JSON.stringify(writes());
  expect(text).not.toMatch(/41234|56789|minSen|answers/);
  // How close each answer is, in numbers, would let the other student work the answer out.
  expect(text).not.toMatch(/similarity/i);
  const {fields} = writes()[0].update;
  expect(Number(fields.scoreBasisPoints.integerValue) % 100).toBe(0);
  expect(fields.score.doubleValue * 100).toBe(Number(fields.scoreBasisPoints.integerValue));
});
test('an existing Match keeps its request, message and dates; only the score fields change', async () => {
  const {refresh, writes} = setup({others: {amy: stored()}, matches: {amy_bea: {weightVersion: {stringValue: 'older'}}}});
  expect((await refresh()).status).toBe(200);
  const [write] = writes();
  expect(write.currentDocument).toEqual({updateTime: '2026-12-23T00:00:00.000001Z'});
  expect(write.updateTransforms).toBeUndefined();
  expect(write.updateMask.fieldPaths.sort()).toEqual(['aiGenerated', 'aiReasons', 'factors', 'fallbackUsed', 'formulaVersion', 'reasons', 'score', 'scoreBasisPoints', 'weightVersion']);
  expect(Object.keys(write.update.fields).every(key => write.updateMask.fieldPaths.includes(key))).toBe(true);
});
test.each(['statusA', 'statusB'])('a Match that one student ended (%s) gets no new score', async side => {
  const {refresh, writes} = setup({others: {amy: stored()}, matches: {amy_bea: {weightVersion: {stringValue: 'older'}, [side]: {stringValue: 'rejected'}}}});
  expect((await refresh()).status).toBe(200);
  expect(writes()).toEqual([]);
});
test.each([['ended', 0], ['active', 1]])('a connected Match whose Connection is %s: %i new scores', async (state, count) => {
  const {refresh, writes} = setup({others: {amy: stored()}, connections: {amy_bea: state},
    matches: {amy_bea: {weightVersion: {stringValue: 'older'}, statusA: {stringValue: 'requested'}, statusB: {stringValue: 'accepted'}}}});
  expect(await (await refresh()).json()).toEqual({status: 'ok', matches: 1, changed: count});
  expect(writes()).toHaveLength(count);
});
test('two students whose Connection was ended are not matched again', async () => {
  const {refresh, writes} = setup({others: {amy: stored(), cat: stored()}, connections: {amy_bea: 'ended'}});
  expect(await (await refresh()).json()).toEqual({status: 'ok', matches: 2, changed: 1});
  expect(writes().map(write => write.update.name.split('/').pop())).toEqual(['bea_cat']);
});
test('a Match that changed since it was read, for example ended, is left alone', async () => {
  const {refresh} = setup({others: {amy: stored()}, matches: {amy_bea: {weightVersion: {stringValue: 'older'}}}, status: [9]});
  expect((await refresh()).status).toBe(200);
});
test('an unchanged Match is not written again, so its AI reasons stay', async () => {
  const first = setup({others: {amy: stored()}});
  await first.refresh();
  const saved = {...first.writes()[0].update.fields, aiGenerated: {booleanValue: true}};
  const again = setup({others: {amy: stored()}, matches: {amy_bea: saved}});
  expect(await (await again.refresh()).json()).toEqual({status: 'ok', matches: 1, changed: 0});
  expect(again.writes()).toEqual([]);
});
test('a new missing answer or another level is written; a change too small to show is not', async () => {
  const first = setup({others: {amy: stored()}});
  await first.refresh();
  const matches = {amy_bea: first.writes()[0].update.fields};
  const changed = async others => (await (await setup({others, matches}).refresh()).json()).changed;
  expect(await changed({amy: stored({sleep: int(1)})})).toBe(0);
  expect(await changed({amy: stored({noise: int(0)})})).toBe(1);
  expect(await changed({amy: stored({pets: null})})).toBe(1);
});
test('a Match that still holds the exact similarity of an older version is written again without it', async () => {
  for (const other of [stored(), stored({pets: null})]) {
    const first = setup({others: {amy: other}});
    await first.refresh();
    const saved = structuredClone(first.writes()[0].update.fields);
    saved.factors.arrayValue.values[1].mapValue.fields.similarityBasisPoints = int(7500);
    const again = setup({others: {amy: other}, matches: {amy_bea: saved}});
    expect((await (await again.refresh()).json()).changed).toBe(1);
    expect(JSON.stringify(again.writes())).not.toContain('similarityBasisPoints');
  }
});
test('a student with a missing answer has no score, never zero', async () => {
  const {refresh, writes} = setup({others: {amy: stored({pets: null})}});
  await refresh();
  const {fields} = writes()[0].update;
  expect(fields).not.toHaveProperty('score');
  expect(fields).not.toHaveProperty('scoreBasisPoints');
  expect(fields).toMatchObject({aiReasons: {arrayValue: {values: []}}, fallbackUsed: {booleanValue: false}});
});
test('an unreadable or empty profile is left out and does not stop the others', async () => {
  const {refresh, writes} = setup({others: {amy: stored({noise: int(9)}), cat: stored(), dan: {}}});
  expect((await refresh()).status).toBe(200);
  expect(writes().map(write => write.update.name.split('/').pop())).toEqual(['bea_cat']);
});
test('asks for at most 100 other students', async () => {
  const others = Object.fromEntries(Array.from({length: 101}, (_, index) => [`s${index}`, stored()]));
  const {refresh, calls} = setup({others});
  expect(await (await refresh()).json()).toMatchObject({matches: 100, changed: 100});
  expect(calls.find(call => call.action === 'runQuery').body.structuredQuery.limit).toBe(101);
});
test('nobody else answered yet: an empty list, nothing written', async () => {
  const {refresh, calls} = setup({others: {bea: stored()}});
  expect(await (await refresh()).json()).toEqual({status: 'ok', matches: 0, changed: 0});
  expect(calls).toHaveLength(2);
});
test.each([['no answers', null], ['a missing answer', stored({pets: null})], ['an invalid answer', stored({noise: int(9)})]])('own profile with %s: refused before the server key is used', async (_, mine) => {
  const {refresh, calls} = setup({mine, others: {amy: stored()}});
  const response = await refresh();
  expect([response.status, await response.json()]).toEqual([409, {error: 'answers-incomplete'}]);
  expect(calls).toHaveLength(1);
});
test('a token that Rules refuse gets nothing', async () => {
  const {refresh, calls} = setup({ownStatus: 403, others: {amy: stored()}});
  expect((await refresh()).status).toBe(403);
  expect(calls).toHaveLength(1);
  expect((await setup().refresh({}, null)).status).toBe(401);
});
test('no input is accepted: the student cannot name another one', async () => {
  expect((await setup().refresh({userId: 'amy'})).status).toBe(400);
  expect((await setup().refresh([])).status).toBe(400);
});
test('the other student created the same Match a moment ago: that is fine; any other failure is reported', async () => {
  expect((await setup({others: {amy: stored()}, status: [6]}).refresh()).status).toBe(200);
  expect((await setup({others: {amy: stored()}, status: [7]}).refresh()).status).toBe(503);
});
test('too many requests are refused before anybody else is read', async () => {
  const {refresh, calls} = setup({env: {MATCH_LIMITER: {limit: async () => ({success: false})}}});
  expect((await refresh()).status).toBe(429);
  expect(calls).toHaveLength(1);
});
