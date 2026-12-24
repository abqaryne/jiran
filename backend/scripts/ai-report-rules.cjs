// E8.4 Report a wrong AI result. One case per row of the Access table in TASKS/E8/E8.4.md.
// Called by the product suite, so CI/emulator-smoke includes every case below.
const {randomBytes} = require('node:crypto');

async function checkAiReportRules(ctx) {
  const {base, prefix, admin, reporter, other, blocked, reporterUid, otherUid, reporterToken,
    encodeFields, assertDenied, assertPermitted, nonce} = ctx;
  const autoId = () => randomBytes(10).toString('hex');
  const stamp = {fieldPath: 'createdAt', setToServerValue: 'REQUEST_TIME'};
  const body = (extra = {}) => ({feature: 'contract_check', reason: 'Fictional note: clause 4 is marked OK.', ...extra});
  const send = (client, data, id = autoId(), stamps = [stamp]) => client.commit([{
    update: {name: `${prefix}/aiReports/${id}`, fields: encodeFields(data)},
    ...(stamps.length ? {updateTransforms: stamps} : {}),
  }]);

  console.log('4d. E8.4 Report a wrong AI result (aiReports)...');
  const ownCheck = `ai_own_${nonce}`;
  const otherCheck = `ai_other_${nonce}`;
  for (const [id, uid] of [[ownCheck, reporterUid], [otherCheck, otherUid]]) {
    await assertPermitted(admin.commit([{update: {name: `${prefix}/contractChecks/${id}`,
      fields: encodeFields({checkId: id, uid})}}]), 'Fixture contract check');
  }

  for (const [client, label] of blocked) {
    await assertDenied(send(client, body()), `${label} cannot report an AI result`);
  }

  for (const feature of ['search_filters', 'match_reasons', 'contract_check']) {
    await assertPermitted(send(reporter, body({feature})), `Student reports ${feature} without an output ID`);
  }
  await assertPermitted(send(reporter, body({reason: 'x'.repeat(500)})), 'A 500-character note is accepted');
  const saved = autoId();
  await assertPermitted(send(reporter, body({outputId: ownCheck}), saved), 'Student reports their own contract check');

  await assertDenied(send(reporter, body({outputId: otherCheck})), "Another student's contract check is denied");
  await assertDenied(send(reporter, body({outputId: `missing_${nonce}`})), 'An unknown contract check is denied');
  await assertDenied(send(reporter, body({outputId: 7})), 'An output ID that is not text is denied');
  for (const feature of ['search_filters', 'match_reasons']) {
    await assertDenied(send(reporter, body({feature, outputId: ownCheck})), `${feature} cannot carry an output ID`);
  }
  await assertDenied(send(reporter, body({feature: 'chat'})), 'Unknown feature is denied');
  await assertDenied(send(reporter, {feature: 'contract_check'}), 'A report without a note is denied');
  await assertDenied(send(reporter, body({reason: '   '})), 'A blank note is denied');
  await assertDenied(send(reporter, body({reason: 'x'.repeat(501)})), 'A 501-character note is denied');
  await assertDenied(send(reporter, body({reason: 5})), 'A note that is not text is denied');
  await assertDenied(send(reporter, body({reporterUid})), 'A reporter UID (extra field) is denied');
  await assertDenied(send(reporter, {...body(), createdAt: new Date(Date.now() - 60000)}, undefined, []),
    'createdAt must be the server time');
  await assertDenied(send(reporter, body(), undefined, []), 'createdAt is required');
  await assertDenied(send(reporter, body(), 'short'), 'The report ID must be an automatic ID');

  await assertDenied(send(reporter, body({reason: 'Changed.'}), saved), 'Sender cannot change the report');
  await assertDenied(reporter.get(`aiReports/${saved}`), 'Sender cannot read the report');
  await assertDenied(other.get(`aiReports/${saved}`), 'Another student cannot read the report');
  await assertDenied(fetch(`${base}:runQuery`, {method: 'POST',
    headers: {'Content-Type': 'application/json', Authorization: `Bearer ${reporterToken}`},
    body: JSON.stringify({structuredQuery: {from: [{collectionId: 'aiReports'}], limit: 1}}),
    signal: AbortSignal.timeout(10000)}), 'Nobody can list reports');
  await assertDenied(reporter.delete(`aiReports/${saved}`), 'Sender cannot delete the report');
}

module.exports = {checkAiReportRules};
