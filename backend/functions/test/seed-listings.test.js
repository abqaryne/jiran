const {buildDataset, validateDataset, referenceRanges, straightLineMeters} = require('../../scripts/seed-listings-data.cjs');
const {assertEmulator} = require('../../scripts/seed-listings.cjs');

test('12 fictional listings, 36 Rooms and all area/type/gender combinations use approved interior prices', () => {
  const data = buildDataset();
  expect(data.listings).toHaveLength(12);
  expect(data.rooms).toHaveLength(36);
  expect(data.hosts).toHaveLength(12);
  const ranges = referenceRanges();
  for (const area of data.areas) {
    const listings = data.listings.filter(item => item.areaId === area.areaId);
    expect(listings.map(item => item.genderPref).sort()).toEqual(['any', 'female_only', 'male_only']);
    for (const listing of listings) {
      expect(listing.isSample).toBe(true);
      const rooms = data.rooms.filter(item => item.listingId === listing.listingId);
      for (const room of rooms) {
        const [min, max] = ranges.get(`${area.name}/${room.type}`);
        expect(room.priceSen).toBeGreaterThan(min);
        expect(room.priceSen).toBeLessThan(max);
        expect(Number.isSafeInteger(room.priceSen)).toBe(true);
      }
      expect(rooms.reduce((sum, room) => sum + room.priceSen, 0)).toBeLessThanOrEqual(listing.totalRentSen);
    }
  }
  expect(buildDataset()).toEqual(data);
});

test.each([
  ['too few listings', data => data.listings.pop()], // Still 11; orphan Room/Host detection must reject.
  ['non-sample', data => { data.listings[0].isSample = false; }],
  ['lower endpoint', data => { data.rooms[0].priceSen = 35000; }],
  ['upper endpoint', data => { data.rooms[0].priceSen = 45000; }],
  ['fractional sen', data => { data.rooms[0].priceSen = 40000.5; }],
  ['rent cap', data => { data.listings[0].totalRentSen = 1; }],
  ['utilities', data => { data.listings[0].utilitiesSen = 0; }],
  ['phone', data => { data.hosts[0].phoneNumber = '+60000000000'; }],
  ['nonfictional address', data => { data.listings[0].buildingAddress = 'Unapproved location'; }],
  ['name', data => { data.hosts[0].firstName = 'Unapproved person'; }],
  ['description', data => { data.listings[0].description = 'Unapproved listing prose'; }],
  ['photo URL', data => { data.listings[0].photoUrls = ['https://example.invalid/photo.jpg']; }],
  ['text in amenities', data => { data.listings[0].amenities = ['Unapproved listing prose']; }],
  ['orphan Room', data => { data.rooms[0].listingId = 'missing'; }],
  ['duplicate Room', data => { data.rooms.push({...data.rooms[0]}); }],
  ['incorrect area', data => { data.areas[0].lat = 0; }],
])('rejects invalid dataset: %s', (name, mutate) => {
  const data = buildDataset();
  mutate(data);
  expect(() => validateDataset(data)).toThrow();
});

test('reference parser fails closed rather than making up missing ranges', () => {
  expect(() => referenceRanges('')).toThrow('12 approved');
});

test('station distances are geometric estimates, not fabricated route distances', () => {
  expect(straightLineMeters({lat: 0, lng: 0}, {lat: 0, lng: 0})).toBe(0);
  expect(straightLineMeters({lat: 0, lng: 0}, {lat: 0, lng: 1})).toBe(111190);
});

const localEnv = {FIRESTORE_EMULATOR_HOST: '127.0.0.1:8080', FIREBASE_AUTH_EMULATOR_HOST: '127.0.0.1:9099'};
test('seed accepts only explicitly configured demo-jiran local emulators', () => {
  expect(() => assertEmulator(localEnv, [])).not.toThrow();
  expect(() => assertEmulator({}, [])).toThrow();
  expect(() => assertEmulator(localEnv, ['--project', 'jiran-mad'])).toThrow();
});
test.each([
  ['FIRESTORE_EMULATOR_HOST', 'firestore.googleapis.com:443'],
  ['FIRESTORE_EMULATOR_HOST', 'localhost:8080'],
  ['FIREBASE_AUTH_EMULATOR_HOST', ''],
  ['GCLOUD_PROJECT', 'jiran-mad'], ['GOOGLE_CLOUD_PROJECT', 'jiran-mad'],
  ['FIREBASE_CONFIG', '{"projectId":"jiran-mad"}'],
])('rejects unsafe environment %s', (key, value) => {
  expect(() => assertEmulator({...localEnv, [key]: value}, [])).toThrow();
});
