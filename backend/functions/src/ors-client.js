const BASE = 'https://api.heigit.org/openrouteservice/v2'; // The old host closed on 24 Nov 2026 (410).
const SOURCE = '© openrouteservice by HeiGIT | Data from OpenStreetMap'; // Wording required by its terms (account.heigit.org/info/tos).
const PROFILES = ['foot-walking', 'driving-car'];
const MAX_BYTES = 128 * 1024;
const MAX_CELLS = 3500; // Published per-request matrix limit, read 23 Dec 2026.
const NO_ROUTE = [2009, 2010]; // "Route could not be found", "Point was not found".

class OrsError extends Error {
  constructor(code, message) { super(message); this.code = code; }
}
const fail = (code, message) => { throw new OrsError(code, message); };
const malformed = () => fail('unavailable', 'Routing response invalid');
const object = value => value !== null && typeof value === 'object' && !Array.isArray(value);
const amount = value => typeof value === 'number' && Number.isFinite(value) && value >= 0 && value < 1e9;

function lonLat(point) {
  if (!object(point) || !Number.isFinite(point.latitude) || Math.abs(point.latitude) > 90
      || !Number.isFinite(point.longitude) || Math.abs(point.longitude) > 180) fail('invalid-argument', 'Invalid route request');
  return [point.longitude, point.latitude];
}
function profileName(value) {
  if (!PROFILES.includes(value)) fail('invalid-argument', 'Invalid route request');
  return value;
}
async function readBounded(body) {
  const reader = body.getReader(), chunks = [];
  let size = 0;
  while (true) {
    const {done, value} = await reader.read();
    if (done) break;
    size += value.byteLength;
    if (size > MAX_BYTES) { reader.cancel().catch(() => {}); malformed(); }
    chunks.push(value);
  }
  const bytes = new Uint8Array(size);
  let offset = 0;
  for (const chunk of chunks) { bytes.set(chunk, offset); offset += chunk.byteLength; }
  try { return JSON.parse(new TextDecoder().decode(bytes)); } catch { return malformed(); }
}

/** Server only. Free Standard plan; typical times, no live traffic. Never logs keys, coordinates or upstream text. */
function createOrsClient({apiKey, fetchImpl = globalThis.fetch, timeoutMs = 2500} = {}) {
  if (typeof apiKey !== 'string' || !/^[\x21-\x7e]{1,500}$/.test(apiKey)) fail('failed-precondition', 'Routing key required');
  if (typeof fetchImpl !== 'function' || !Number.isInteger(timeoutMs) || timeoutMs < 1 || timeoutMs > 10000) {
    fail('failed-precondition', 'Invalid routing configuration');
  }
  async function post(path, body, signal) {
    if (signal?.aborted) fail('cancelled', 'Routing request cancelled');
    const timeout = AbortSignal.timeout(timeoutMs);
    try {
      const response = await fetchImpl(BASE + path, {method: 'POST', redirect: 'manual',
        headers: {Authorization: apiKey, 'Content-Type': 'application/json', Accept: 'application/json'},
        body: JSON.stringify(body), signal: signal ? AbortSignal.any([signal, timeout]) : timeout});
      if (response.status === 404) {
        const code = (await readBounded(response.body))?.error?.code;
        if (NO_ROUTE.includes(code)) return null;
      }
      if (!response.ok) {
        response.body?.cancel().catch(() => {});
        fail(response.status === 429 ? 'resource-exhausted' : 'unavailable', 'Routing provider unavailable');
      }
      return await readBounded(response.body);
    } catch (error) {
      if (signal?.aborted) fail('cancelled', 'Routing request cancelled');
      if (timeout.aborted) fail('deadline-exceeded', 'Routing provider timed out');
      if (error instanceof OrsError) throw error;
      return fail('unavailable', 'Routing provider unavailable');
    }
  }
  return {
    async route(profile, origin, destination, {signal} = {}) {
      const coordinates = [lonLat(origin), lonLat(destination)];
      const payload = await post(`/directions/${profileName(profile)}/json`,
        {coordinates, instructions: false, geometry: false}, signal);
      if (payload === null) return {status: 'unavailable', reason: 'missing_route', source: SOURCE};
      const summary = payload?.routes?.[0]?.summary;
      if (!object(summary)) malformed();
      const {distance = 0, duration = 0} = summary; // Both are left out for a zero-length route.
      if (!amount(distance) || !amount(duration)) malformed();
      return {status: 'available', durationSeconds: Math.ceil(duration), distanceMetres: Math.round(distance), source: SOURCE};
    },
    /** One request for every origin x destination pair; null where no path exists. */
    async matrix(profile, origins, destinations, {signal} = {}) {
      if (!Array.isArray(origins) || !Array.isArray(destinations) || !origins.length || !destinations.length
          || origins.length * destinations.length > MAX_CELLS) fail('invalid-argument', 'Invalid route request');
      const locations = [...origins, ...destinations].map(lonLat);
      const payload = await post(`/matrix/${profileName(profile)}`, {locations,
        sources: origins.map((_, index) => index), destinations: destinations.map((_, index) => origins.length + index),
        metrics: ['duration', 'distance'], units: 'm'}, signal);
      const {durations, distances} = payload ?? {};
      if (![durations, distances].every(table => Array.isArray(table) && table.length === origins.length
          && table.every(row => Array.isArray(row) && row.length === destinations.length))) malformed();
      return durations.map((row, i) => row.map((duration, j) => {
        const distance = distances[i][j];
        if (duration === null || distance === null) return null;
        if (!amount(duration) || !amount(distance)) malformed();
        return {durationSeconds: Math.ceil(duration), distanceMetres: Math.round(distance)};
      }));
    },
  };
}
module.exports = {createOrsClient, ORS_SOURCE: SOURCE};
