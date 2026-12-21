// E2.4 fictional data only. Geographic source notes: docs/team/gathan/e2.4-seeding.md.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const REFERENCE = path.join(__dirname, '../../docs/product/reference-prices-oct-2026.md');
const TYPES = ['small', 'medium', 'master'];
const AREA_POINTS = [
  ['pantai_dalam', 'Pantai Dalam', 3.1016, 101.6689],
  ['kerinchi', 'Kerinchi', 3.11297, 101.66673],
  ['bangsar_south', 'Bangsar South', 3.10628, 101.66761],
  ['section_17_pj', 'Section 17 PJ', 3.12522, 101.63524],
];
const STATIONS = [
  {stationName: 'Kerinchi', mode: 'LRT', lat: 3.11549, lng: 101.6685},
  {stationName: 'Universiti', mode: 'LRT', lat: 3.11455, lng: 101.6617},
  // Official GTFS bus stop 12000750, not the rail platform or a verified walking access point.
  {stationName: 'Phileo Damansara (Gate A)', mode: 'Bus', lat: 3.128419, lng: 101.642747},
];
const AMENITIES = [
  ['wifi', 'washing_machine'], ['aircon', 'washing_machine', 'cooking_allowed'],
  ['wifi', 'aircon', 'parking'],
];

function referenceRanges(text = fs.readFileSync(REFERENCE, 'utf8')) {
  const ranges = new Map();
  const pattern = /^\| (Pantai Dalam|Kerinchi|Bangsar South|Section 17 PJ) \| (small|medium|master) \| (\d+)–(\d+) \| (\d+)–(\d+) \|/gm;
  for (const match of text.matchAll(pattern)) {
    const [, area, type, minRm, maxRm, minSen, maxSen] = match;
    assert.equal(Number(minRm) * 100, Number(minSen), 'Reference RM/sen mismatch');
    assert.equal(Number(maxRm) * 100, Number(maxSen), 'Reference RM/sen mismatch');
    assert(Number(minSen) < Number(maxSen), 'Invalid reference interval');
    const key = `${area}/${type}`;
    assert(!ranges.has(key), 'Duplicate reference interval');
    ranges.set(key, [Number(minSen), Number(maxSen)]);
  }
  assert.equal(ranges.size, 12, 'Expected all 12 approved reference intervals');
  return ranges;
}

// Haversine estimate, rounded to 10 m. Never a walking distance or a commute estimate.
function straightLineMeters(a, b) {
  const rad = degrees => degrees * Math.PI / 180;
  const h = Math.sin(rad(b.lat - a.lat) / 2) ** 2
    + Math.cos(rad(a.lat)) * Math.cos(rad(b.lat)) * Math.sin(rad(b.lng - a.lng) / 2) ** 2;
  return Math.round(6371000 * 2 * Math.asin(Math.sqrt(Math.min(1, h))) / 10) * 10;
}

function buildDataset() {
  const ranges = referenceRanges();
  const areas = AREA_POINTS.map(([areaId, name, lat, lng]) => ({
    areaId, name, lat, lng,
    nearestStations: STATIONS.map(station => ({stationName: station.stationName, mode: station.mode,
      distanceMeters: straightLineMeters({lat, lng}, station)}))
      .sort((a, b) => a.distanceMeters - b.distanceMeters).slice(0, 2),
    coordinateSource: 'area_center_estimate', stationDistanceBasis: 'straight_line_estimate',
  }));
  const listings = [], rooms = [], hosts = [];
  for (const [areaIndex, area] of areas.entries()) {
    for (let variant = 0; variant < 3; variant++) {
      const number = String(areaIndex * 3 + variant + 1).padStart(2, '0');
      const listingId = `sample-e24-listing-${number}`;
      const ownerUid = `sample-e24-host-${number}`;
      const unitRooms = TYPES.map(type => {
        const [min, max] = ranges.get(`${area.name}/${type}`);
        // Three interior points (quarter, midpoint, three-quarter); never the endpoints.
        return {roomId: `${listingId}-${type}`, listingId, type,
          priceSen: min + Math.floor((max - min) * (variant + 1) / 4), status: 'vacant'};
      });
      rooms.push(...unitRooms);
      listings.push({listingId, ownerUid, areaId: area.areaId,
        buildingName: `Fictional Sample Home ${number}`, buildingAddress: 'Fictional location — sample data',
        lat: area.lat, lng: area.lng, coordinateSource: 'area_center_estimate',
        totalRentSen: unitRooms.reduce((sum, room) => sum + room.priceSen, 0), depositSen: 0,
        genderPref: ['any', 'female_only', 'male_only'][variant], amenities: [...AMENITIES[variant]],
        photoUrls: [], isSample: true, status: 'active'});
      hosts.push({uid: ownerUid, firstName: `Fictional Host ${number}`, initials: 'FH',
        gender: variant === 1 ? 'female' : 'male', faculty: 'FSKTM', year: 2, lifestyleTags: []});
    }
  }
  const data = {areas, hosts, listings, rooms, config: {roomPriceWeights: {master: 1.3, medium: 1, small: 0.7}}};
  validateDataset(data);
  return data;
}

function validateDataset(data) {
  const ranges = referenceRanges();
  assert(data.listings.length >= 10 && data.listings.length <= 15, 'Expected 10–15 listings');
  for (const [collection, id] of [['areas', 'areaId'], ['hosts', 'uid'], ['listings', 'listingId'], ['rooms', 'roomId']]) {
    assert.equal(new Set(data[collection].map(item => item[id])).size, data[collection].length, 'Duplicate ID');
  }
  assert.equal(data.areas.length, 4);
  for (const [areaId, name, lat, lng] of AREA_POINTS) {
    const area = data.areas.find(item => item.areaId === areaId);
    assert(area && area.name === name && area.lat === lat && area.lng === lng, 'Unexpected area point');
    assert.equal(area.coordinateSource, 'area_center_estimate');
    assert.equal(area.stationDistanceBasis, 'straight_line_estimate');
    assert.equal(area.nearestStations.length, 2);
    for (const station of area.nearestStations) {
      const source = STATIONS.find(item => item.stationName === station.stationName);
      assert(source, 'Unknown reference station');
      assert.deepEqual(station, {stationName: source.stationName, mode: source.mode,
        distanceMeters: straightLineMeters(area, source)});
    }
  }
  assert.equal(data.hosts.length, data.listings.length);
  assert.deepEqual(data.config, {roomPriceWeights: {master: 1.3, medium: 1, small: 0.7}});
  for (const host of data.hosts) {
    assert.match(host.uid, /^sample-e24-host-\d{2}$/);
    assert.equal(host.firstName, `Fictional Host ${host.uid.slice(-2)}`);
    assert.equal(host.initials, 'FH');
    assert.equal(host.faculty, 'FSKTM');
    assert(['male', 'female'].includes(host.gender));
    assert.equal(host.year, 2);
    assert.deepEqual(host.lifestyleTags, []);
  }
  for (const listing of data.listings) {
    assert.match(listing.listingId, /^sample-e24-listing-\d{2}$/);
    assert.equal(listing.isSample, true);
    assert.equal(listing.buildingName, `Fictional Sample Home ${listing.listingId.slice(-2)}`);
    assert.equal(listing.buildingAddress, 'Fictional location — sample data');
    assert.deepEqual(listing.photoUrls, []);
    assert.equal(listing.depositSen, 0);
    assert.equal(listing.status, 'active');
    assert(listing.amenities.every(item => AMENITIES.flat().includes(item)), 'Unknown amenity');
    assert(data.hosts.some(host => host.uid === listing.ownerUid), 'Unknown Host');
    assert(['any', 'female_only', 'male_only'].includes(listing.genderPref));
    const area = data.areas.find(item => item.areaId === listing.areaId);
    assert(area, 'Unknown Area');
    assert.equal(listing.lat, area.lat);
    assert.equal(listing.lng, area.lng);
    assert.equal(listing.coordinateSource, 'area_center_estimate');
    const rooms = data.rooms.filter(room => room.listingId === listing.listingId);
    assert.deepEqual(rooms.map(room => room.type).sort(), [...TYPES].sort());
    let total = 0;
    for (const room of rooms) {
      assert.equal(room.roomId, `${listing.listingId}-${room.type}`);
      assert.equal(room.status, 'vacant');
      const [min, max] = ranges.get(`${area.name}/${room.type}`);
      assert(Number.isSafeInteger(room.priceSen) && room.priceSen > min && room.priceSen < max,
        'Room price must be strictly inside reference range');
      total += room.priceSen;
    }
    assert(Number.isSafeInteger(listing.totalRentSen) && total <= listing.totalRentSen, 'Room sum exceeds rent');
  }
  assert(data.rooms.every(room => data.listings.some(listing => listing.listingId === room.listingId)), 'Orphan Room');
  // Restricted fields/text make privacy testable without pretending to detect arbitrary copied prose.
  const permitted = {
    areas: 'areaId name lat lng nearestStations coordinateSource stationDistanceBasis',
    hosts: 'uid firstName initials gender faculty year lifestyleTags',
    listings: 'listingId ownerUid areaId buildingName buildingAddress lat lng coordinateSource totalRentSen depositSen genderPref amenities photoUrls isSample status',
    rooms: 'roomId listingId type priceSen status',
  };
  for (const [collection, keys] of Object.entries(permitted)) {
    for (const item of data[collection]) {
      assert.deepEqual(Object.keys(item).sort(), keys.split(' ').sort(), 'Unexpected field (privacy/schema)');
    }
  }
  assert(!/https?:\/\/|\+60|@/.test(JSON.stringify(data)), 'No URLs or contact data');
  return data;
}

module.exports = {buildDataset, validateDataset, referenceRanges, straightLineMeters};
