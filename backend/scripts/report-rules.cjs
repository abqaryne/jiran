// E4.1 Report listing. Real Auth tokens and Firestore REST writes evaluated by emulator Rules.
// Called by the product suite, so CI/emulator-smoke includes every case below.
async function checkReportRules(ctx) {
  const {prefix, host, reporter, other, blocked, hostUid, reporterUid, otherUid, listingId, draftId,
    encodeFields, assertDenied, assertPermitted, nonce} = ctx;
  const stamp = {fieldPath: 'createdAt', setToServerValue: 'REQUEST_TIME'};
  const body = (uid, target = listingId, extra = {}) => ({reporterUid: uid, targetType: 'listing', targetId: target,
    reason: 'not_real', resolved: false, ...extra});
  const report = (client, data, id = `${data.targetId}_${data.reporterUid}`, stamps = [stamp]) => client.commit([{
    update: {name: `${prefix}/reports/${id}`, fields: encodeFields(data)},
    ...(stamps.length ? {updateTransforms: stamps} : {}),
  }]);

  console.log(`4c. E4.1 Report listing (reports/${listingId}_*)...`);
  for (const [client, label] of blocked) {
    await assertDenied(report(client, body(reporterUid)), `${label} cannot report a listing`);
  }
  await assertDenied(report(host, body(hostUid)), 'Host cannot report their own listing');
  await assertDenied(report(reporter, body(reporterUid), `${listingId}_${otherUid}`),
    'Report ID must be {listingId}_{reporterUid}');
  await assertDenied(report(reporter, body(otherUid), `${listingId}_${reporterUid}`),
    'Reporter cannot write a report as someone else');
  await assertDenied(report(reporter, body(reporterUid, listingId, {targetType: 'user'})),
    'Only listing reports are accepted');
  await assertDenied(report(reporter, body(reporterUid, listingId, {reason: 'spam'})), 'Unknown reason is denied');
  await assertDenied(report(reporter, body(reporterUid, listingId, {resolved: true})),
    'Reporter cannot mark a report resolved');
  await assertDenied(report(reporter, body(reporterUid, listingId, {priority: 'high'})), 'Extra fields are denied');
  await assertDenied(report(reporter, body(reporterUid, listingId, {note: 'x'.repeat(501)})),
    'Note longer than 500 characters is denied');
  await assertDenied(report(reporter, body(reporterUid, listingId, {note: '   '})), 'Blank note is denied');
  await assertDenied(report(reporter, {...body(reporterUid), createdAt: new Date(Date.now() - 60000)}, undefined, []),
    'createdAt must be the server time');
  await assertDenied(report(reporter, body(reporterUid, draftId)), 'A draft listing cannot be reported');
  await assertDenied(report(reporter, body(reporterUid, `missing_${nonce}`)), 'A missing listing cannot be reported');

  await assertPermitted(report(reporter, body(reporterUid, listingId,
    {reason: 'money_before_viewing', note: 'Fictional note: asked for a deposit before any viewing.'})),
  'Student reports a published listing with a note');
  await assertPermitted(report(other, body(otherUid, listingId, {reason: 'other'})),
    'Another student reports the same listing without a note');
  await assertDenied(report(reporter, body(reporterUid)), 'A second report by the same student is denied');
  await assertDenied(reporter.get(`reports/${listingId}_${reporterUid}`), 'Reporter cannot read the report');
  await assertDenied(host.get(`reports/${listingId}_${reporterUid}`), 'Host cannot read a report on their listing');
  await assertDenied(reporter.delete(`reports/${listingId}_${reporterUid}`), 'Reporter cannot delete the report');
}

module.exports = {checkReportRules};
