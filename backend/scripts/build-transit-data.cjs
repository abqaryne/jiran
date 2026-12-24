// Offline step: turns extracted public GTFS tables into the small timetable the Worker bundles.
// Usage: node backend/scripts/build-transit-data.cjs <folder with rapid-bus-kl, rapid-bus-mrtfeeder, rapid-rail-kl> <fetchedAt ISO>
const fs = require('node:fs');
const path = require('node:path');
const {normalizeGtfs} = require('../functions/src/gtfs');

const FEEDS = ['rapid-bus-kl', 'rapid-bus-mrtfeeder', 'rapid-rail-kl'];
const FILES = ['agency', 'stops', 'routes', 'trips', 'stop_times', 'calendar', 'calendar_dates', 'frequencies', 'transfers', 'feed_info'];
// UM and the seeded Areas (Pantai Dalam, Kerinchi, Bangsar South, Section 17 PJ) with a margin.
const BOX = {south: 3.09, north: 3.14, west: 101.625, east: 101.685};
const CAMPUS = {south: 3.109, north: 3.134, west: 101.644, east: 101.6635};
const inside = (stop, box) => stop.latitude >= box.south && stop.latitude <= box.north
  && stop.longitude >= box.west && stop.longitude <= box.east;

/** Keeps routes that serve campus, and only their stops in the box. Frequency windows move with the first kept stop. */
function compactFeed(feed) {
  const campusRoutes = new Set(feed.trips.filter(trip => trip.stops.some(stop => inside(feed.stops.get(stop.id), CAMPUS)))
    .map(trip => trip.routeId));
  const trips = [];
  for (const trip of feed.trips) {
    if (!campusRoutes.has(trip.routeId)) continue;
    const stops = trip.stops.filter(stop => inside(feed.stops.get(stop.id), BOX));
    if (stops.length < 2) continue;
    const shift = stops[0].departure - trip.stops[0].departure;
    trips.push({...trip, stops, frequencies: trip.frequencies.map(window =>
      ({...window, start: window.start + shift, end: window.end + shift}))});
  }
  const stopIds = new Set(trips.flatMap(trip => trip.stops.map(stop => stop.id)));
  const services = new Set(trips.map(trip => trip.serviceId));
  const pick = (map, keep) => [...map].filter(([key]) => keep.has(key));
  return {source: feed.source, coverage: feed.coverage,
    stops: pick(feed.stops, stopIds).map(([, s]) => [s.id, s.name, s.latitude, s.longitude]),
    routes: pick(feed.routes, campusRoutes).map(([, r]) => [r.id, r.name, r.type]),
    calendars: pick(feed.calendars, services),
    exceptions: pick(feed.exceptions, services).map(([key, dates]) => [key, [...dates]]),
    transferRules: [...feed.transferRules.values()].filter(rule => stopIds.has(rule.from) && stopIds.has(rule.to)),
    // [sequence position is implied] stop, arrival, departure, flags: 1 pickup, 2 drop-off, 4 estimated
    trips: trips.map(trip => [trip.id, trip.routeId, trip.serviceId,
      trip.stops.map(s => [s.id, s.arrival, s.departure, (s.pickup ? 1 : 0) + (s.dropOff ? 2 : 0) + (s.estimated ? 4 : 0)]),
      trip.frequencies.map(w => [w.start, w.end, w.headway, w.exact ? 1 : 0])])};
}

function build(folder, fetchedAt) {
  return {licence: 'Prasarana via data.gov.my, CC BY 4.0', feeds: FEEDS.map(id => {
    const tables = {};
    for (const name of FILES) {
      const file = path.join(folder, id, `${name}.txt`);
      if (fs.existsSync(file)) tables[`${name}.txt`] = fs.readFileSync(file, 'utf8');
    }
    return compactFeed(normalizeGtfs(tables,
      {id, url: `https://api.data.gov.my/gtfs-static/prasarana?category=${id}`, fetchedAt}));
  })};
}

if (require.main === module) {
  const [folder, fetchedAt] = process.argv.slice(2);
  if (!folder || !fetchedAt) { console.error('Usage: build-transit-data.cjs <folder> <fetchedAt>'); process.exit(1); }
  const data = build(folder, fetchedAt);
  const target = path.join(__dirname, '../functions/config/transit-um.json');
  fs.writeFileSync(target, `${JSON.stringify(data)}\n`);
  for (const feed of data.feeds) console.log(feed.source.id, `${feed.stops.length} stops, ${feed.routes.length} routes, ${feed.trips.length} trips`);
  console.log(`${fs.statSync(target).size} bytes`);
}
module.exports = {compactFeed, build};
