const {planJourney} = require('./gtfs-journey');
// Engineering bounds, not market data.
const MAX_FEED_AGE_SECONDS = 120 * 86400;
const MAX_WALK_METRES = 1000;
const STOPS_PER_LINE = 2;
const MAX_STOPS = 16;
const TRANSFER_BUFFER_SECONDS = 120;
const START = 'journey:start', END = 'journey:end';
const SHUTTLE_WARNING = 'The UM shuttle may not run on public holidays, semester breaks or study week. Check before you go.';
const RAIL_ENDED_WARNING = 'LRT times for this date are not in our timetable yet, so the LRT is not included.';

function straightMetres(a, b) {
  const rad = Math.PI / 180;
  const h = Math.sin((b.latitude - a.latitude) * rad / 2) ** 2
    + Math.cos(a.latitude * rad) * Math.cos(b.latitude * rad) * Math.sin((b.longitude - a.longitude) * rad / 2) ** 2;
  return 2 * 6371000 * Math.asin(Math.sqrt(h));
}

/** Reads the compact rows that scripts/build-transit-data.cjs writes. */
function expandFeed(data) {
  return {source: data.source, coverage: data.coverage, issues: [], fareSen: null,
    stops: new Map(data.stops.map(([id, name, latitude, longitude]) => [id, {id, name, latitude, longitude}])),
    routes: new Map(data.routes.map(([id, name, type]) => [id, {id, name, type, kind: type === 3 ? 'bus' : 'rail'}])),
    calendars: new Map(data.calendars), exceptions: new Map(data.exceptions.map(([key, dates]) => [key, new Map(dates)])),
    transferRules: new Map(data.transferRules.map(rule => [JSON.stringify([rule.from, rule.to]), rule])),
    trips: data.trips.map(([id, routeId, serviceId, stops, windows]) => ({id, routeId, serviceId,
      stops: stops.map(([stopId, arrival, departure, flags], sequence) => ({id: stopId, sequence, arrival, departure,
        pickup: (flags & 1) > 0, dropOff: (flags & 2) > 0, estimated: (flags & 4) > 0})),
      frequencies: windows.map(([start, end, headway, exact]) => ({start, end, headway, exact: exact === 1})),
      estimated: stops.some(stop => (stop[3] & 4) > 0)}))};
}

/** The UM timetable prints only a start and an end, so a stop in between is "no later than the printed end". */
function shuttleFeed(data) {
  const key = id => `um-shuttle:${id}`;
  const clock = text => { const [hour, minute] = text.split(':').map(Number); return hour * 3600 + minute * 60; };
  const recorded = Date.parse(`${data.recordedDate}T00:00:00Z`);
  return {source: {id: 'um-shuttle', url: data.sourceUrl, fetchedAt: `${data.recordedDate}T00:00:00Z`}, coverage: null,
    issues: [], fareSen: null, exceptions: new Map(), transferRules: new Map(),
    stops: new Map(Object.entries(data.stops).map(([id, stop]) =>
      [key(id), {id: key(id), name: stop.name, latitude: stop.latitude, longitude: stop.longitude}])),
    routes: new Map([...new Set(data.trips.map(trip => trip.route))].map(route =>
      [key(route), {id: key(route), name: `UM Shuttle ${route}`, type: 3, kind: 'shuttle'}])),
    calendars: new Map([['um', {start: recorded, end: recorded + MAX_FEED_AGE_SECONDS * 1000,
      days: [7, 1, 2, 3, 4, 5, 6].map(day => data.operatingDaysIso.includes(day))}]]),
    trips: data.trips.map((trip, index) => {
      const end = clock(trip.arrive);
      const at = (id, sequence, time, pickup) => ({id: key(id), sequence, arrival: time, departure: time,
        pickup, dropOff: !pickup, estimated: !pickup && trip.via.length > 0});
      return {id: key(`trip-${index}`), routeId: key(trip.route), serviceId: 'um', frequencies: [], estimated: trip.via.length > 0,
        stops: [at(trip.from, 0, clock(trip.depart), true),
          ...[...trip.via, trip.to].map((id, step) => at(id, step + 1, end, false))]};
    })};
}

const FACTORS = {walk: 'walking-operational-zero', bus: 'uk-average-local-bus', shuttle: 'uk-average-local-bus', rail: 'uk-light-rail'};
const emissionLegsFor = steps => steps.map(step => ({factorId: FACTORS[step.type], distanceMetres: step.distanceMetres}));
/** The last date a service can run: the end of its calendar, or a later day that was added to it. */
function lastServiceDay(feed, serviceId) {
  const added = [...(feed.exceptions.get(serviceId) ?? [])].filter(([, runs]) => runs).map(([day]) => day);
  return Math.max(feed.calendars.get(serviceId)?.end ?? -Infinity, ...added);
}
function localIso(millis) {
  return `${new Date(Math.ceil(millis / 1000) * 1000 + 8 * 3600000).toISOString().slice(0, 19)}+08:00`;
}
/** The nearest stops of every line in range, so one busy line cannot crowd out the others. */
function nearest(stops, linesAt, point) {
  const used = new Map();
  return stops.map(stop => ({stop, metres: straightMetres(stop, point)})).filter(item => item.metres <= MAX_WALK_METRES)
    .sort((a, b) => a.metres - b.metres || (a.stop.id < b.stop.id ? -1 : 1)).filter(({stop}) => {
      const fresh = [...linesAt.get(stop.id)].filter(line => (used.get(line) ?? 0) < STOPS_PER_LINE);
      for (const line of fresh) used.set(line, (used.get(line) ?? 0) + 1);
      return fresh.length > 0;
    }).slice(0, MAX_STOPS).map(item => item.stop);
}

/** What the planner needs to know about the feeds. It has no request data, so the Worker builds it once and shares it. */
function indexFeeds(feeds) {
  const stops = new Map(feeds.flatMap(feed => [...feed.stops]));
  const routes = new Map(feeds.flatMap(feed => [...feed.routes]));
  const trips = new Map(feeds.flatMap(feed => feed.trips.map(trip => [trip.id, trip])));
  const boarding = new Map(), alighting = new Map(); // stop -> lines
  const note = (index, stop, line) => index.set(stop, (index.get(stop) ?? new Set()).add(line));
  for (const trip of trips.values()) for (const stop of trip.stops) {
    if (stop.pickup) note(boarding, stop.id, trip.routeId);
    if (stop.dropOff) note(alighting, stop.id, trip.routeId);
  }
  const railUntil = new Map(); // rail line -> last published date
  for (const feed of feeds) for (const trip of feed.trips) {
    if (routes.get(trip.routeId).kind !== 'rail') continue;
    railUntil.set(trip.routeId, Math.max(railUntil.get(trip.routeId) ?? -Infinity, lastServiceDay(feed, trip.serviceId)));
  }
  const stopList = index => [...index.keys()].map(id => stops.get(id));
  const boardable = stopList(boarding), alightable = stopList(alighting);
  return {stops, routes, trips, boarding, alighting, railUntil, boardable, alightable};
}

/**
 * One-way public transport for leaving at a given moment: walk, scheduled rides, walk. Walking times come from
 * walkMatrix (openrouteservice), never from a straight line. Core logic; needs human review.
 */
function createTransitPlanner({feeds, walkMatrix, feederBusFareSen = null, feederBusFareSource = null,
  shuttleFareSen = null, shuttleFareSource = null, index = indexFeeds(feeds)}) {
  const {stops, routes, trips, boarding, alighting, railUntil, boardable, alightable} = index;
  /** True when a rail line near either end has no published date left, so its absence needs an explanation. */
  function railEnded(access, egress, departure) {
    const today = Date.parse(`${localIso(departure).slice(0, 10)}T00:00:00Z`);
    const lines = [...access.flatMap(stop => [...boarding.get(stop.id)]), ...egress.flatMap(stop => [...alighting.get(stop.id)])];
    return lines.some(line => railUntil.has(line) && railUntil.get(line) < today);
  }

  function ride(leg) {
    const trip = trips.get(leg.tripId), route = routes.get(leg.routeId);
    const first = trip.stops.findIndex(stop => stop.id === leg.fromStopId && stop.pickup);
    const last = trip.stops.findIndex((stop, index) => index > first && stop.id === leg.toStopId && stop.dropOff);
    const passed = trip.stops.slice(first, last + 1).map(stop => stops.get(stop.id));
    const metres = passed.slice(1).reduce((sum, stop, index) => sum + straightMetres(passed[index], stop), 0);
    return {type: route.kind, line: route.name, from: passed[0].name, to: passed.at(-1).name,
      departTime: leg.departureTime, arriveTime: leg.arrivalTime, waitSeconds: leg.waitSeconds,
      durationSeconds: (Date.parse(leg.arrivalTime) - Date.parse(leg.departureTime)) / 1000,
      distanceMetres: Math.round(metres), isEstimated: trip.estimated || trip.frequencies.some(window => !window.exact),
      stops: passed.map(({name, latitude, longitude}) => ({name, latitude, longitude}))};
  }

  return {async plan({origin, destination, departure, signal}) {
    const access = nearest(boardable, boarding, origin), egress = nearest(alightable, alighting, destination);
    if (!access.length || !egress.length) return {status: 'unavailable', reason: 'missing_route'};
    const [[toStops], fromStops] = await Promise.all([
      walkMatrix([origin], access, {signal, kind: 'access'}), walkMatrix(egress, [destination], {signal, kind: 'egress'})]);
    const walks = new Map();
    const transferLinks = [];
    const link = (fromStopId, toStopId, walk) => {
      if (!walk || walk.durationSeconds > 3600) return;
      walks.set(`${fromStopId}>${toStopId}`, walk);
      transferLinks.push({fromStopId, toStopId, seconds: Math.max(1, walk.durationSeconds), verified: true});
    };
    access.forEach((stop, index) => link(START, stop.id, toStops[index]));
    egress.forEach((stop, index) => link(stop.id, END, fromStops[index][0]));
    const asOf = new Date(departure).toISOString();
    const ends = {source: {id: 'journey', url: '', fetchedAt: asOf}, coverage: null, transferRules: new Map(), trips: [],
      stops: new Map([[START, {}], [END, {}]])};
    const journey = planJourney([ends, ...feeds], {fromStopId: START, toStopId: END, departTime: localIso(departure), asOf,
      maxFeedAgeSeconds: MAX_FEED_AGE_SECONDS, minTransferSeconds: TRANSFER_BUFFER_SECONDS, maxLegs: 2,
      maxJourneySeconds: 2 * 3600, transferLinks, requireRide: true});
    if (journey.status === 'unavailable') {
      return {status: 'unavailable', reason: journey.reason === 'search-limit' ? 'provider_unavailable' : 'missing_schedule'};
    }
    const steps = journey.legs.map(leg => {
      if (leg.type === 'transit') return ride(leg);
      const walk = walks.get(`${leg.fromStopId}>${leg.toStopId}`);
      return {type: 'walk', from: stops.get(leg.fromStopId)?.name ?? null, to: stops.get(leg.toStopId)?.name ?? null,
        durationSeconds: leg.durationSeconds, distanceMetres: walk.distanceMetres};
    });
    const rides = steps.filter(step => step.type !== 'walk');
    // Only feeder buses (T routes) and the UM shuttle have a flat fare here. One unknown leg makes the whole fare unknown.
    const fares = rides.map(step => step.type === 'shuttle' ? {sen: shuttleFareSen, source: shuttleFareSource}
      : step.type === 'bus' && /^T\d+$/.test(step.line) ? {sen: feederBusFareSen, source: feederBusFareSource} : {sen: null});
    const fareKnown = fares.every(fare => fare.sen !== null);
    const fareSource = [...new Set(fares.map(fare => fare.source).filter(Boolean))].join('; ');
    const warnings = ['Scheduled times, not live.', 'Ride distances are measured in straight lines between stops.'];
    if (rides.some(step => step.isEstimated)) warnings.push('Some times are estimated from how often the service runs or from the end of the trip.');
    if (rides.some(step => step.type === 'shuttle')) warnings.push(SHUTTLE_WARNING);
    if (railEnded(access, egress, departure)) warnings.push(RAIL_ENDED_WARNING);
    const sources = [...new Set(rides.map(step => step.type === 'shuttle' ? 'UM shuttle timetable (JPPHB)' : 'Prasarana GTFS via data.gov.my, CC BY 4.0'))];
    return {status: 'available', durationSeconds: journey.durationSeconds,
      distanceMetres: steps.reduce((sum, step) => sum + step.distanceMetres, 0),
      transitFareSen: fareKnown ? fares.reduce((sum, fare) => sum + fare.sen, 0) : null,
      ...(fareKnown && fareSource ? {transitFareSource: fareSource} : {}),
      source: `${sources.join('; ')}; walking © openrouteservice by HeiGIT | Data from OpenStreetMap`, warnings, steps,
      emissionLegs: emissionLegsFor(steps)};
  }};
}
module.exports = {expandFeed, shuttleFeed, indexFeeds, createTransitPlanner, straightMetres, emissionLegsFor};
