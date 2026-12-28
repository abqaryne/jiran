// NFR1 on the real search path: options, fictional data and answer checks. No k6 imports, so Node can test it.
export const TARGET_MS = 3000;
export const LISTINGS = 50;
export const ROOM_TYPES = ['small', 'medium', 'master'];
export const IN_LIMIT = 10; // FirestoreRoomsRepository.WHERE_IN_LIMIT
export const CARD_LIMIT = 30; // CommuteCards.MAX_LISTINGS
const AREAS = [['pantai_dalam', 'Pantai Dalam', 3.1016, 101.6689], ['kerinchi', 'Kerinchi', 3.11297, 101.66673],
  ['bangsar_south', 'Bangsar South', 3.10628, 101.66761], ['section_17_pj', 'Section 17 PJ', 3.12522, 101.63524]];

/** 5 users warm the system up, then 50 and 100 users for `seconds` each. */
export function searchOptions(seconds = 60) {
  if (!Number.isInteger(seconds) || seconds < 1 || seconds > 300) throw new Error('Invalid phase duration');
  const phase = (name, vus, duration, startTime) => [name, {executor: 'constant-vus', exec: 'searchPage', vus,
    duration: `${duration}s`, startTime: `${startTime}s`, gracefulStop: '30s', tags: {phase: name}}];
  const thresholds = {checks: ['rate==1'], http_req_failed: ['rate==0']};
  for (const [name, users] of [['users50', 50], ['users100', 100]]) {
    thresholds[`search_page_ms{phase:${name}}`] = [`p(95)<${TARGET_MS}`];
    thresholds[`completed_users{phase:${name}}`] = [`count==${users}`];
  }
  for (const name of ['search_page_ms{phase:warmup}', 'rooms_ms{phase:users50}', 'rooms_ms{phase:users100}',
    'commute_ms{phase:users50}', 'commute_ms{phase:users100}']) thresholds[name] = ['p(95)>=0']; // Only to print them.
  return {maxRedirects: 0, summaryTrendStats: ['count', 'min', 'med', 'p(90)', 'p(95)', 'max'],
    scenarios: Object.fromEntries([phase('warmup', 5, 10, 0), phase('users50', 50, seconds, 45),
      phase('users100', 100, seconds, 80 + seconds)]), thresholds};
}

/** 50 active fictional Listings at different points, three vacant Rooms each. Nothing here comes from a real advert. */
export function searchDataset() {
  const areas = AREAS.map(([areaId, name, lat, lng]) => ({areaId, name, lat, lng}));
  const listings = Array.from({length: LISTINGS}, (_, index) => {
    const area = areas[index % areas.length], step = Math.floor(index / areas.length);
    return {listingId: `load-listing-${String(index + 1).padStart(2, '0')}`, ownerUid: `load-host-${index + 1}`,
      areaId: area.areaId, buildingName: `Fictional Load Home ${index + 1}`,
      buildingAddress: 'Fictional location, load test data', lat: area.lat + step * 0.0003, lng: area.lng + step * 0.0003,
      coordinateSource: 'area_center_estimate', totalRentSen: 210000, depositSen: 0,
      genderPref: ['any', 'female_only', 'male_only'][index % 3], amenities: ['wifi', 'washing_machine'],
      photoUrls: [], isSample: true, status: 'active'};
  });
  const rooms = listings.flatMap(({listingId}) => ROOM_TYPES.map((type, index) => ({roomId: `${listingId}-${type}`,
    listingId, type, priceSen: [55000, 70000, 85000][index], status: 'vacant'})));
  return {areas, listings, rooms};
}

export function groupsOf(items, size) {
  return Array.from({length: Math.ceil(items.length / size)}, (_, index) => items.slice(index * size, (index + 1) * size));
}
/** Document IDs of a Firestore REST runQuery answer; null when it is not one. */
export function queryIds(status, body) {
  return status === 200 && Array.isArray(body)
    ? body.filter(row => row.document).map(row => row.document.name.split('/').pop()) : null;
}
/** Every Listing of the group has a usable commute estimate, in request order. */
export function cardsComplete(status, body, listingIds) {
  return status === 200 && body?.dataSource === 'estimate' && Array.isArray(body.cards)
    && body.cards.length === listingIds.length && body.cards.every((card, index) => card.listingId === listingIds[index]
      && card.status === 'available' && Number.isInteger(card.durationSeconds));
}
export function searchAccounts(value, now, minimumLifetimeSeconds) {
  if (value?.mode !== 'local-search' || value.projectId !== 'demo-jiran' || !Array.isArray(value.users)
      || value.users.length !== 100 || new Set(value.users.map(user => user.uid)).size !== 100
      || new Set(value.users.map(user => user.token)).size !== 100
      || !value.users.every(user => user.uid && user.token)
      || !(value.expiresAt - now >= minimumLifetimeSeconds * 1000)) throw new Error('Invalid or expired local accounts');
  return value.users;
}
