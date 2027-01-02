'use strict';
const {createCommuteService} = require('../functions/src/commute-service');
const {createOrsClient, ORS_SOURCE} = require('../functions/src/ors-client');
const {createTransitPlanner, expandFeed, shuttleFeed, indexFeeds, emissionLegsFor} = require('../functions/src/transit-planner');
const transitData = require('../functions/config/transit-um.json');
const shuttleData = require('../functions/config/um-shuttle.json');
const {faculties} = require('../functions/config/faculties.json');
const costs = require('../functions/config/commute-assumptions.json');
const {RequestError, fail, json, firebaseGateway, claimedUid, jsonBody, readDocuments} = require('./http');

const CACHE_SECONDS = 7 * 86400;
const MAX_CARDS = 30;
const DATA_VERSION = `1-${transitData.feeds[0].source.fetchedAt.slice(0, 10)}-${shuttleData.recordedDate}`;
const STATUS = {'invalid-argument': [400, 'invalid-request'], 'permission-denied': [403, 'access-denied'],
  unauthenticated: [401, 'authentication-required'], 'resource-exhausted': [429, 'limit-reached'],
  'deadline-exceeded': [504, 'timeout']};
// Unpacked at start-up, which has its own CPU allowance; a request on the free plan has only 10 ms.
const FEEDS = [...transitData.feeds.map(expandFeed), shuttleFeed(shuttleData)];
const FEED_INDEX = indexFeeds(FEEDS);
const isId = value => typeof value === 'string' && /^[A-Za-z0-9_-]{1,128}$/.test(value);
const object = value => value !== null && typeof value === 'object' && !Array.isArray(value);
const place = point => `${point.latitude.toFixed(4)},${point.longitude.toFixed(4)}`; // About 11 m.
const whole = value => Number.isSafeInteger(value) && value >= 0;
const isWalk = value => value === null || (object(value) && whole(value.durationSeconds) && whole(value.distanceMetres));
const isRoute = value => object(value) && (value.status === 'unavailable' ? value.reason === 'missing_route'
  : value.status === 'available' && whole(value.durationSeconds) && whole(value.distanceMetres));

/** Shared route facts by place, faculty point and data version. No user, Listing or Room ID. A failed cache is only a miss. */
function factCache(kv) {
  return {
    async get(key, valid) {
      try { const hit = await kv?.get(key, 'json'); return object(hit) && valid(hit.fact) ? hit : null; } catch { return null; }
    },
    async put(key, fact) {
      try { await kv?.put(key, JSON.stringify({fact}), {expirationTtl: CACHE_SECONDS}); } catch { /* next caller asks again */ }
    },
  };
}
function numberField(field) {
  const value = Number(field?.doubleValue ?? field?.integerValue ?? NaN);
  return Number.isFinite(value) ? value : fail(503, 'location-unavailable');
}
const originOf = listing => ({latitude: numberField(listing.lat), longitude: numberField(listing.lng)});
const precisionOf = listing => listing.coordinateSource?.stringValue === 'area_center_estimate' ? 'area_center' : 'unspecified';
function facultyOf(user) {
  const faculty = user?.faculty?.stringValue;
  if (!Object.hasOwn(faculties, faculty ?? '')) fail(409, 'faculty-required');
  const {latitude, longitude} = faculties[faculty];
  return {faculty, destination: {latitude, longitude}};
}

function createCommuteWorker({fetchImpl = (...args) => globalThis.fetch(...args), now = Date.now} = {}) {
  function routing(env) {
    if (!env.ORS_API_KEY) fail(503, 'routing-not-configured');
    const ors = createOrsClient({apiKey: env.ORS_API_KEY, fetchImpl});
    const cache = factCache(env.COMMUTE_CACHE);
    async function direct(profile, origin, destination, signal) {
      const key = `${DATA_VERSION}|${profile}|${place(origin)}|${place(destination)}`;
      const hit = await cache.get(key, isRoute);
      if (hit) return hit.fact;
      const fact = await ors.route(profile, origin, destination, {signal});
      await cache.put(key, fact);
      return fact;
    }
    // The stops near a place depend only on the place and the data version, so the whole table is one entry.
    async function walkMatrix(from, to, {signal, kind}) {
      const key = `${DATA_VERSION}|walk-${kind}|${place(kind === 'access' ? from[0] : to[0])}`;
      const fits = table => Array.isArray(table) && table.length === from.length
        && table.every(row => Array.isArray(row) && row.length === to.length && row.every(isWalk));
      const hit = await cache.get(key, fits);
      if (hit) return hit.fact;
      const table = await ors.matrix('foot-walking', from, to, {signal});
      await cache.put(key, table);
      return table;
    }
    const planner = createTransitPlanner({feeds: FEEDS, index: FEED_INDEX, walkMatrix,
      feederBusFareSen: costs.feederBusFareSen, feederBusFareSource: costs.feederBusFareSource,
      shuttleFareSen: shuttleData.fareSen, shuttleFareSource: shuttleData.fareSource});
    return {ors, cache, planner, direct};
  }
  async function admit(env, local, uid) {
    if (!env.COMMUTE_LIMITER) return local || fail(503, 'service-unavailable');
    return (await env.COMMUTE_LIMITER.limit({key: uid})).success === true;
  }

  /** Everything about one Room that the caller may read. */
  async function readRoom(request, gateway, uid) {
    const data = await jsonBody(request, 1024);
    if (!object(data) || Object.keys(data).length !== 2 || !isId(data.listingId) || !isId(data.roomId)) fail(400, 'invalid-request');
    const [user, profile, listing, room] = await readDocuments(gateway,
      ['users/' + uid, `users/${uid}/private/profile`, 'listings/' + data.listingId, 'rooms/' + data.roomId], fetchImpl);
    if (!listing || !room) fail(404, 'not-found');
    if (room.listingId?.stringValue !== data.listingId) fail(403, 'access-denied');
    return {ids: data, profile, origin: originOf(listing), originPrecision: precisionOf(listing), ...facultyOf(user)};
  }

  /**
   * E7.3: the caller's own Unit. Rules let only members read a Household; the check here repeats that. The start is the
   * building of its Listing, or the centre of its area when it was made without a Listing. Never the exact Unit.
   */
  async function readUnit(request, gateway, uid) {
    const data = await jsonBody(request, 1024);
    if (!object(data) || Object.keys(data).length !== 1 || !isId(data.householdId)) fail(400, 'invalid-request');
    const [user, profile, household] = await readDocuments(gateway,
      ['users/' + uid, `users/${uid}/private/profile`, 'households/' + data.householdId], fetchImpl);
    if (!household) fail(404, 'not-found');
    if (!household.memberUids?.arrayValue?.values?.some(member => member.stringValue === uid)) fail(403, 'access-denied');
    if (household.status?.stringValue !== 'active') fail(409, 'household-closed');
    const target = facultyOf(user);
    // Members type the area ID, so it is checked before it becomes part of a path.
    const listingId = household.listingId?.stringValue, areaId = household.areaId?.stringValue;
    if (!isId(listingId) && !isId(areaId)) fail(409, 'area-required');
    const [start] = await readDocuments(gateway, [isId(listingId) ? 'listings/' + listingId : 'areas/' + areaId], fetchImpl);
    if (!start) fail(404, 'not-found');
    // The commute service only compares these two IDs with each other; a Unit has no Room to choose.
    return {ids: {listingId: data.householdId, roomId: data.householdId}, profile, origin: originOf(start),
      originPrecision: isId(listingId) ? precisionOf(start) : 'area_center', ...target};
  }

  /**
   * E9.1: an Evaluation of the caller, or the Target Unit of a Group they are in. Rules let nobody else read it; the
   * check here repeats that. The start is the area centre that the app saved with it.
   */
  async function readEvaluation(request, gateway, uid) {
    const data = await jsonBody(request, 1024);
    if (!object(data) || Object.keys(data).length !== 1 || !isId(data.evaluationId)) fail(400, 'invalid-request');
    const [user, profile, unit] = await readDocuments(gateway,
      ['users/' + uid, `users/${uid}/private/profile`, 'unitEvaluations/' + data.evaluationId], fetchImpl);
    if (!unit) fail(404, 'not-found');
    if (unit.createdByUid?.stringValue !== uid) {
      const groupId = unit.groupId?.stringValue;
      if (!isId(groupId)) fail(403, 'access-denied');
      const [group] = await readDocuments(gateway, ['groups/' + groupId], fetchImpl);
      if (!group?.memberUids?.arrayValue?.values?.some(member => member.stringValue === uid)
        || group.targetEvalId?.stringValue !== data.evaluationId || group.status?.stringValue === 'dissolved') fail(403, 'access-denied');
    }
    const target = facultyOf(user), start = originOf(unit);
    // The creator writes these numbers, so a place that cannot exist never reaches the routing service.
    if (Math.abs(start.latitude) > 90 || Math.abs(start.longitude) > 180) fail(409, 'area-required');
    return {ids: {listingId: data.evaluationId, roomId: data.evaluationId}, profile, origin: start,
      originPrecision: 'area_center', ...target};
  }

  /** Every mode from one start; `read` decides who may ask and where the trip starts. */
  const options = read => async (request, env, gateway, uid) => {
    const {ids, profile, origin: start, originPrecision, faculty, destination} = await read(request, gateway, uid);
    const {planner, direct} = routing(env);
    const compute = createCommuteService({now,
      loadAuthorizedContext: async () => ({viewerUid: uid, ...ids, roomListingId: ids.listingId, origin: start, destination,
        drivingAllowed: profile?.hasCar?.booleanValue === true}),
      loadAssumptions: async () => ({version: costs.version, ...costs.pricing}),
      consumeQuota: () => admit(env, gateway.local, uid),
      routesClient: {computeRoute: ({origin, destination: end, travelMode, departTime}, {signal}) =>
        travelMode === 'TRANSIT' ? planner.plan({origin, destination: end, departure: Date.parse(departTime), signal})
          : direct(travelMode === 'WALK' ? 'foot-walking' : 'driving-car', origin, end, signal)},
      emissionProfileFor: ({mode, route}) => ({allowUkProxy: true, legs: mode === 'transit' ? emissionLegsFor(route.steps)
        : [{distanceMetres: route.distanceMetres, ...({walking: {factorId: 'walking-operational-zero'},
          driving: {factorId: 'uk-average-petrol-car', occupants: 1},
          e_hailing: {factorId: 'uk-regular-taxi', occupants: 1}})[mode]}]}),
    });
    const result = await compute({auth: {uid, token: {email_verified: true}}, data: ids});
    // Stop coordinates belong to the route page, not to this list.
    for (const option of result.options) option.steps = option.steps?.map(({stops, ...step}) => step);
    return json({...result, dataSource: 'estimate', faculty, originPrecision});
  };

  /** E4.4: the legs of the public transport option, with stop points for the map. */
  const transitRoute = read => async (request, env, gateway, uid) => {
    const {origin, originPrecision, faculty, destination} = await read(request, gateway, uid);
    const {planner} = routing(env);
    if (!await admit(env, gateway.local, uid)) fail(429, 'limit-reached');
    const departure = now();
    const plan = await planner.plan({origin, destination, departure, signal: AbortSignal.timeout(2800)});
    const shared = {dataSource: 'estimate', isEstimate: true, status: plan.status, faculty, originPrecision,
      departTime: new Date(departure).toISOString(), origin, destination};
    if (plan.status !== 'available') return json({...shared, reason: plan.reason, steps: []});
    const fare = plan.transitFareSen ?? null;
    return json({...shared, arriveTime: new Date(departure + plan.durationSeconds * 1000).toISOString(),
      durationSeconds: plan.durationSeconds, distanceMetres: plan.distanceMetres,
      perTripCostSen: fare, fareStatus: fare === null ? 'unavailable' : 'known', costSource: plan.transitFareSource,
      transferCount: Math.max(0, plan.steps.filter(step => step.type !== 'walk').length - 1),
      routeSource: plan.source, warnings: plan.warnings, steps: plan.steps});
  };

  /**
   * One figure per Listing for the Room cards. The selected mode is the lowest known fare and walking costs RM 0,
   * so when a walking path exists it is the selected mode and nothing else needs to be looked up.
   */
  async function cards(request, env, gateway, uid) {
    const data = await jsonBody(request, 8192);
    const ids = data?.listingIds;
    if (!object(data) || Object.keys(data).length !== 1 || !Array.isArray(ids) || !ids.length || ids.length > MAX_CARDS
        || !ids.every(isId) || new Set(ids).size !== ids.length) fail(400, 'invalid-request');
    const [user, , ...listings] = await readDocuments(gateway,
      ['users/' + uid, `users/${uid}/private/profile`, ...ids.map(id => 'listings/' + id)], fetchImpl);
    const {faculty, destination} = facultyOf(user);
    const {ors, cache} = routing(env);
    if (!await admit(env, gateway.local, uid)) fail(429, 'limit-reached');
    const key = origin => `${DATA_VERSION}|card-walk|${place(origin)}|${place(destination)}`;
    const origins = new Map(listings.filter(Boolean).map(originOf).map(origin => [key(origin), origin]));
    const facts = new Map(), missing = [];
    await Promise.all([...origins].map(async ([id, origin]) => {
      const hit = await cache.get(id, isWalk);
      if (hit) facts.set(id, hit.fact); else missing.push([id, origin]);
    }));
    if (missing.length) {
      const table = await ors.matrix('foot-walking', missing.map(([, origin]) => origin), [destination]);
      await Promise.all(missing.map(([id], index) => {
        facts.set(id, table[index][0]);
        return cache.put(id, table[index][0]);
      }));
    }
    return json({dataSource: 'estimate', isEstimate: true, faculty, routeSource: ORS_SOURCE,
      cards: listings.map((listing, index) => {
        const fact = listing && facts.get(key(originOf(listing)));
        return fact ? {listingId: ids[index], status: 'available', mode: 'walking', durationSeconds: fact.durationSeconds,
          distanceMetres: fact.distanceMetres, perTripCostSen: 0}
          : {listingId: ids[index], status: 'unavailable', reason: 'missing_route'};
      })});
  }

  const routes = {'/commute': options(readRoom), '/commute/cards': cards, '/transit-route': transitRoute(readRoom),
    '/commute/unit': options(readUnit), '/commute/unit/transit-route': transitRoute(readUnit),
    '/commute/evaluation': options(readEvaluation)};
  return {async fetch(request, env) {
    try {
      const url = new URL(request.url);
      if (url.search || !Object.hasOwn(routes, url.pathname)) fail(404, 'not-found');
      if (request.method !== 'POST') fail(405, 'method-not-allowed');
      const gateway = firebaseGateway(request, env);
      // The owner-only profile read in every route proves this uid: Rules deny it for anyone else's token.
      return await routes[url.pathname](request, env, gateway, claimedUid(gateway.authorization));
    } catch (error) {
      if (error instanceof RequestError) return json({error: error.message}, error.status);
      const [status, code] = STATUS[error?.code] ?? [503, 'service-unavailable'];
      return json({error: code}, status);
    }
  }};
}
module.exports = {createCommuteWorker};
