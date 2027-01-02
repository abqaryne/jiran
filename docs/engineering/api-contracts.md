# API contracts

Status: **DRAFT for team agreement**, updated 28 Dec 2026. This is the single contract between the app and the server.

| Path | Transport | State |
|---|---|---|
| Production: every route in the table of [backend/worker/README.md](../../backend/worker/README.md) | HTTPS routes of the Cloudflare Worker `jiran-api` | Live on 28 Dec 2026 (commit `4b26f8e`). What was tried with signed-in test students is in [the same file](../../backend/worker/README.md#what-was-tried-live) |
| `sessionCheck`, fixture `getCommuteOptions`, fixture `computeMatchScores` | Firebase callables, emulator only (`demo-jiran`) | Developer previews; never used in production |
| `parseSearchRequest` and `checkContract` | Worker routes `/search-request` and `/contract-checks` | Both live and tried with test data on 28 Dec 2026. Contract results are written only by the Worker. |
| `explainMatch`, `splitRoomPrices` | Server modules or shared rules | No Worker route of their own |
| `computeMatchScores` | Worker route `/matches/refresh` | Live; the app reads the stored result |

Numbers in the JSON are examples, not approved fares, weights or prices.

## Shared conventions

**Worker routes:** `POST`, JSON in and out (photos are raw bytes), `Authorization: Bearer <Firebase ID token>`. Success is the plain
object below; an error is `{"error":"<code>"}` with an HTTP status (table under the commute routes). **Local callables** wrap the same objects in
`data` and `result` and use the Firebase error codes.

- The caller's UID comes from the token, never from the body. The Worker reads and writes Firestore with the caller's own token, so the
  Security Rules decide; a UM email that is not verified is refused.
- Money is integer MYR **sen** and ends in `Sen`; durations are seconds, distances metres, CO₂ grams.
- Times are ISO 8601 with an offset or `Z`; schedules are in `Asia/Kuala_Lumpur`.
- Unknown fares, factors and schedules stay null or unavailable, never zero.
- Unknown body fields are refused. Provider errors, tokens and private data never appear in an answer or a log.

## sessionCheck — local diagnostic only

Request: `{}`. Response: `{"uid":"local-user-id","status":"ok"}`.
Missing auth → `unauthenticated`; email not verified → `permission-denied`.
No production export. This check does not validate UM affiliation.

## getCommuteOptions — implemented local fixture interface (per-trip)

Per-trip format since 11 Nov 2026 (PRD Module 4). The old monthly / before-class response is gone from the code.

Availability: **only** the `demo-jiran` Functions emulator with the expected
loopback Firestore emulator. Requires authenticated, email-verified caller.
No live export, listing/profile reads, Maps calls or user-specific data.

```json
{"scenarioId":"per-trip"}
```

The only accepted body field is `scenarioId`; valid IDs are `per-trip`,
`no-known-fare` and `missing-data`. Unknown IDs, production listing/unit
requests, `userId` and fare overrides return `invalid-argument`. Missing auth
returns `unauthenticated`; unverified email returns `permission-denied`.

Response: `dataSource: "fixture"`, `assumptionVersion: "fixture-v1"`, `scenarioId`,
`isEstimate: true`, `status` (`ok` or `no_known_fare`), exactly four ordered `options`
(walking, transit, e_hailing, driving), `selectedMode` (or null) and
`comparisonLimited`. Example summary:

```json
{
  "scenarioId":"per-trip","dataSource":"fixture","assumptionVersion":"fixture-v1",
  "isEstimate":true,"status":"ok","selectedMode":"walking","comparisonLimited":false
}
```

Available options contain `durationSeconds`, `distanceMetres`, `perTripCostSen`
(one way, integer sen, or null), `fareStatus` (`known` or `unavailable`), nullable
`co2GramsPerTrip`/`emissionSource` and optional `routeSource`, `costSource`, `warnings`
and `trafficFallback`. Unavailable options contain `mode`, `status: "unavailable"` and
a reason: `missing_route`, `missing_schedule`, `missing_fare_assumption`,
`provider_unavailable` or `vehicle_unavailable`.

Rules verified by tests (`calculatePerTripCommute`, `functions/src/commute.js`):

- Estimates are one way and for leaving now. There is no rent, utilities, class
  time, campus-day count, monthly trips, arrival time or "on time" logic.
- `selectedMode` is the lowest known one-way fare among available modes (walking
  counts); ties prefer shorter duration, then walking/transit/e_hailing/driving order.
- A mode with an unknown fare keeps its time (`fareStatus: "unavailable"`,
  `perTripCostSen: null`); it is never ranked as free. `comparisonLimited` is true when
  a known fare was compared while another available mode has an unknown fare.
- No known fare on any mode → `status: "no_known_fare"`, `selectedMode: null`.
- CO₂ = distance in km × explicitly supplied grams/km (or a leg profile), rounded to
  whole grams, with a required source. Unknown factors stay null and do not become zero.
  The fixture's synthetic factor is **not** a published source or verified assumption.
- Inputs must have safe nonnegative integer units. Invalid calculations fail rather
  than emitting NaN or imprecise numbers.

The `per-trip` fixture also exercises optional display metadata: walking has a
synthetic route source and warning, transit a synthetic cost source, and driving
a synthetic route source and `trafficFallback: true`. Their labels do not imply
actual Google data or a verified fare source. Android validates sources up to
500 UTF-16 units, up to 20 string warnings of 2000 units each, and boolean fallback
(`CommuteSummary`). Absent metadata stays absent/empty; present null/wrong types are rejected.

### Internal service (not exported)

`createCommuteService` (`functions/src/commute-service.js`) takes `{listingId, roomId}`
and an optional reference `departTime` (default: the server clock, "leaving now"). It
needs only the origin, destination and `drivingAllowed` from the authorized context and
returns the same per-trip shape plus `departTime`, `assumptionVersion` and
`partialProviderFailure`. It reads no rent, utilities, class time or trips per month.

### Implemented configurable pricing layer

`priceRoutes({routes,assumptions})` in `functions/src/commute-pricing.js` bridges
normalized provider facts to `calculatePerTripCommute` inputs; it makes no external calls.
Returns `{assumptionVersion,modes}`. Routes use calculator mode names and integer
metres/seconds; transit may include nullable `transitFareSen` from the MYR adapter.
At most four unique known modes; absent routes stay `missing_route`.

`assumptions.version` is required. Each supplied mode configuration needs a source;
no configuration/rates are implicitly loaded or considered approved. Fields:

| Mode | Required values when configured | Per-trip sen formula |
|---|---|---|
| walking | No fare configuration needed | 0 |
| transit | Optional sourced `perTripCostSen` fallback | Known route fare (including explicit zero) with its `transitFareSource`, otherwise fallback; otherwise unknown |
| e_hailing | `baseSen`, `rateSenPerKm`, positive `multiplierBasisPoints`, `pickupSeconds`, `source` | (baseSen + metres × rateSenPerKm / 1000) × multiplierBasisPoints / 10000 |
| driving | `fuelMillilitresPerKm`, `fuelSenPerLitre`, `parkingSenPerTrip`, `tollsSenPerTrip`, `source` | metres × fuelMillilitresPerKm × fuelSenPerLitre / 1000000 + parkingSenPerTrip + tollsSenPerTrip |

All numeric inputs are safe nonnegative integers. Required zero pickup/parking/
toll values must be explicit. Without a fare or config the mode stays available with
`perTripCostSen: null` and its known time (23 Dec 2026). E-hailing pickup seconds are added to the duration. Round the final per-trip rational amount half-up using BigInt,
including the multiplier before rounding. Overflow/malformed inputs fail. Missing
road config is an unknown fare, not free travel. No live Grab fare
or hidden surge default is claimed. This module prices one one-way trip only; there is no
monthly composition (PRD, 11 Nov 2026).

Each mode may carry an explicitly sourced `emissionFactor` for the calculator.
Transit can configure a factor without inventing a fallback fare. The caller must
substantiate distance/factor coverage, including mixed bus/rail/shuttle legs and
e-hailing occupancy/deadheading; the module cannot infer that evidence.

Pricing emits `costSource`; route `source` becomes separate `routeSource` for
provider attribution. Bounded `warnings` and boolean `trafficFallback` are copied.
The per-trip calculator validates/preserves these optional fields in available
options. Consumers must display them as appropriate before provider activation;
the fixture preview exercises synthetic metadata, not the real provider/pricing path.
No production configuration loader, authorization reader or live orchestration
has been wired to this module. See the [pricing plan](../plans/2026-10-27-commute-pricing.md).

### Implemented published-factor emission profile

Available normalized route facts may supply `emissionProfile` instead of a legacy
`emissionFactor`. Pricing validates/copies the profile; per-trip calculation uses
the route's own `distanceMetres` as the required coverage total. Both methods
together are invalid. Example profile (UK proxy explicitly selected):

```json
{"allowUkProxy":true,"legs":[
  {"factorId":"walking-operational-zero","distanceMetres":1000},
  {"factorId":"uk-average-local-bus","distanceMetres":2000},
  {"factorId":"uk-light-rail","distanceMetres":3000}
]}
```

This 6 km example produces 264 g CO2 after one final rounding step, with a named
CO2-only operational UK proxy source. Vehicle-based factors require explicit
`occupants` (travellers to allocate the vehicle among); passenger factors reject
that field. UK proxies are unavailable unless `allowUkProxy` is explicitly true.
At most 50 legs; safe nonnegative integer metres; exact full-distance coverage.

Standalone `calculateTripEmissions` also returns `gas`, `factorVersion`, `isProxy`
for available results, or null grams/source with `reason` for unavailable data:
`missing_legs`, `unknown_factor`, `proxy_not_enabled`, `missing_occupancy`,
`incomplete_distance_coverage`. Malformed inputs fail `invalid-argument`. The
`legs` array is required; an omitted/non-array field is malformed, whereas an empty
array returns `missing_legs`. The
per-trip DTO keeps the CO2/source fields; unknown emissions preserve
the known-cost route and its timing and fare. The existing synthetic fixtures stay
synthetic, and no live callable/route-leg mapper is activated by this library.

See [source values and boundaries](../research/emission-methodology.md). The caller must verify
factor-to-mode mapping, actual occupancy and any provider distance-rounding mismatch.
This is not a Malaysian emissions measurement or total lifecycle CO2e estimate.

## Commute routes of the `jiran-api` Worker, FR4.1–4.3 (built 23 Dec 2026, live on 28 Dec 2026)

Code: `backend/worker/commute.js`. Android: `CommuteApi.options` (every mode for one Room, for E4.2) and `WorkerCommuteLookup` (Room cards, E3.4).
Both are `POST`, JSON in and out, with `Authorization: Bearer <Firebase ID token>`. The faculty comes from the caller's profile
and the origin from the Listing, so the app sends only IDs. Any other body field is refused.

`POST /commute`, request `{"listingId":"l1","roomId":"r1"}`. Response (example values, not real estimates):

```json
{"dataSource":"estimate","isEstimate":true,"status":"ok","selectedMode":"walking","comparisonLimited":true,
 "faculty":"law","originPrecision":"area_center","departTime":"2026-12-24T00:00:00.000Z",
 "assumptionVersion":"2026-12-23","partialProviderFailure":false,
 "options":[
  {"mode":"walking","status":"available","durationSeconds":1500,"distanceMetres":1900,"perTripCostSen":0,"fareStatus":"known",
   "co2GramsPerTrip":0,"emissionSource":"...","routeSource":"...","costSource":"..."},
  {"mode":"transit","status":"unavailable","reason":"missing_schedule"},
  {"mode":"e_hailing","status":"available","durationSeconds":420,"distanceMetres":2600,"perTripCostSen":566,"fareStatus":"known","costSource":"...",
   "warnings":["Waiting for pickup is not included."]},
  {"mode":"driving","status":"unavailable","reason":"vehicle_unavailable"}]}
```

- Always four options in that order. An available transit option also has `steps`: `{type:"walk",from,to,durationSeconds,distanceMetres}` (`from`/`to` null at the origin and destination) or
  `{type:"bus"|"rail"|"shuttle",line,from,to,departTime,arriveTime,waitSeconds,durationSeconds,distanceMetres,isEstimated}`.
- `originPrecision`: `area_center` (the Listing uses the centre of its area) or `unspecified`. Never the exact Unit.
- Driving is offered only when the caller's private profile has `hasCar: true`.

`POST /commute/cards`, request `{"listingIds":["l1","l2"]}` (1 to 30, no repeats). Response, in request order:

```json
{"dataSource":"estimate","isEstimate":true,"faculty":"law","routeSource":"...","cards":[
  {"listingId":"l1","status":"available","mode":"walking","durationSeconds":1500,"distanceMetres":1900,"perTripCostSen":0},
  {"listingId":"l2","status":"unavailable","reason":"missing_route"}]}
```

The selected mode is the lowest known fare. Walking costs RM 0, so it is the selected mode whenever a walking path exists and cards need no other lookup.
**A far Room therefore shows a long walk on its card.** If that is not wanted, Ary changes the selection rule in the PRD first.

| HTTP | `error` | When |
|---|---|---|
| 400 / 415 | `invalid-request` / `json-required` | Wrong body or content type |
| 401 | `authentication-required` | No token or a token Firestore refuses |
| 403 | `access-denied` | Email not verified, a Listing or Room the caller may not read or that does not exist, a Room of another Listing. One such Listing refuses the whole `cards` request |
| 409 | `faculty-required` | No faculty in the caller's profile |
| 429 | `limit-reached` | Per-user request limit |
| 503 / 504 | several | Routing or database not available, or not configured / too slow |

Access: the Worker has no admin key. It reads with the caller's own token, so the Security Rules decide, and nothing is sent to
openrouteservice before that read succeeds. `backend/scripts/worker-smoke.cjs` tests each refusal on the emulators.
Cache: route facts are shared in Workers KV for 7 days. The key holds the data version, the profile and both points rounded to 4 decimals; no user, Listing, Room or time.
A cache failure only costs a new lookup. Timetable answers are not cached because they depend on the time of asking.

## `POST /connections` of the `jiran-api` Worker, FR3.3 (E5.1, built 23 Dec 2026, live on 28 Dec 2026)

Creates `connections/{pairId}` (ADR-0007), the document that opens the first name, the opted-in phone and the chat. Code: `backend/worker/connections.js`; app: `WorkerConnectionGateway`.

Request, after the accept is saved: `{"source":"listingRequest","id":"<listingId>_<requesterUid>"}` or `{"source":"match","id":"<uidA>_<uidB>"}`.
Response `{"pairId":"<uidA>_<uidB>","status":"active"}`; the chat has the same ID. Either of the two people may call it, and calling again gives the same answer, so a failed call can be repeated.

| HTTP | `error` | When |
|---|---|---|
| 400 / 401 | `invalid-request` / `authentication-required` | Wrong body / no valid token |
| 403 | `access-denied` | Email not verified, not one of the two people, unknown request, or the Listing has another Host now |
| 409 | `not-accepted` | The request is not `accepted`, or the Match is not one side `requested` and the other `accepted` |
| 409 | `connection-ended` | One of them ended this Connection; asking again never reopens it |
| 503 | `server-key-not-configured` and others | Server key missing or refused, or the database failed |

Every fact is read with the caller's own token, so Rules prove who asks. Only the final create uses the server key (Worker secret
`FIREBASE_SERVICE_ACCOUNT`), with a precondition that it cannot overwrite. The combined field `matches.status` is not changed.

## `POST /groups` of the `jiran-api` Worker, FR3.3 (E9.2, built 25 Dec 2026, live on 28 Dec 2026)

The server alone decides who is in a Group. Code: `backend/worker/groups.js`. The app does not call it yet.

| Body | Who | Response |
|---|---|---|
| `{"action":"create","name":"","maxMembers":4}` | a student in no Group | `{"groupId","inviteCode","inviteExpiresAt"}` |
| `{"action":"newCode","groupId"}` | creator | the same; the old code stops working |
| `{"action":"join","code":"ABC123"}` | a student in no Group | `{"groupId","createdByUid"}`; repeating it changes nothing |
| `{"action":"answer","groupId","uid","accept":true}` | creator | `{"groupId"}` |
| `{"action":"leave","groupId"}` | member | `{"groupId","dissolved"}` |

| HTTP | `error` | When |
|---|---|---|
| 400 / 401 | `invalid-request` / `authentication-required` | Wrong body / no valid token |
| 403 | `um-student-required`, `access-denied` | No verified UM student email / not a member, or not the creator |
| 404 | `wrong-code` | No forming Group has this code |
| 409 | `code-expired`, `group-full`, `already-in-group`, `group-confirmed`, `no-such-request`, `too-many-join-requests` | The rule in the name |
| 409 | `try-again` | Five attempts met other changes at the same moment |
| 429 | `too-many-requests` | More than 10 a minute (`GROUP_LIMITER`); code attempts are counted apart |
| 503 | `database-unavailable` and others | Server key, limiter or database problem |

- Accepting or leaving empties `roomSplit` and `acceptedBy` and sets `splitOption` to `room_type`; the app then offers the default split again. Leaving also returns a confirmed Group to `forming`, and fewer than two members make it `dissolved`.
- When the creator leaves, the member who joined first becomes `createdByUid`.
- The student's own Group of one with an expired, unused code dissolves when they create or join another one.
- Each action is one Firestore transaction. The token is verified before the server key is used.

## `POST /notifications` of the `jiran-api` Worker (E5.4, built 25 Dec 2026, live on 28 Dec 2026)

Writes one `notifications` document for the other person after the app has saved a step. Code: `backend/worker/notify.js`; app: `WorkerNotifier`, which ignores a failure because the step itself is saved.

| Body | Sent when | Recipient and type |
|---|---|---|
| `{"source":"listingRequest","id":"<requestId>"}` | requester, status `pending` | Host, `connection_request` |
| the same | Host, status `accepted` or `rejected` | requester, `request_accepted` or `request_declined` |
| `{"source":"match","id":"<uidA>_<uidB>"}` | own side `requested`, other side `none` | the other student, `connection_request` |
| the same | own side `accepted` or `rejected`, other side `requested` | the other student, `request_accepted` or `request_declined` |
| `{"source":"message","id":"<chatId>","messageId":"<id>"}` | own message, under 10 minutes old, Connection active | the other person, `chat_message` |

Response `{"ok":true}`. A repeated request writes nothing new. A chat has one item per recipient, which moves up and becomes unread again.

| HTTP | `error` | When |
|---|---|---|
| 400 / 401 | `invalid-request` / `authentication-required` | Wrong body / no valid token |
| 403 | `access-denied` | Email not verified, not one of the two people, or an unknown document |
| 409 | `nothing-to-send` | The stored state is none of the rows above, for example passing on a Match who never asked |
| 429 | `too-many-requests` | More than 30 a minute for one student (`NOTIFY_LIMITER`) |
| 503 | `database-unavailable` and others | Server key, limiter or database problem |

The caller names a document, never a recipient or a text. Facts are read with the caller's own token, so Rules prove that they take part. No push is sent.

## `POST /listings/{id}/publish` of the `jiran-api` Worker, FR2.1 (E2.2, built 23 Dec 2026, live on 28 Dec 2026)

Makes a draft public for 30 days. Code: `backend/worker/publish.js`; app: `WorkerListingPublisher`. Request: `{}`. Response: `{"listingId":"<id>","status":"active"}`.
Publishing an active Listing again gives the same answer and does not extend it.

| HTTP | `error` | When |
|---|---|---|
| 400 / 401 | `invalid-request` / `authentication-required` | Body is not `{}` / no valid token |
| 403 | `access-denied` | Email not verified, not the Host, or unknown Listing |
| 409 | `photo-required` | No photo |
| 409 | `vacant-room-required` | No vacant Room with a price above zero |
| 409 | `rent-exceeded` | All Room prices, vacant and occupied, add up to more than the Unit rent |
| 409 | `too-many-rooms` | More than 100 Rooms |
| 409 | `draft-required` | The Listing is closed or expired; that is a reopen in My Listing |
| 409 | `listing-changed` | The Listing changed during the check; ask again |
| 503 | `server-key-not-configured` and others | Server key missing or refused, or the database failed |

The Listing and its Rooms are read with the Host's own token. Only the final write uses the server key; it changes `status`, `expiresAt` and `updatedAt`, and fails if the Listing changed after it was read.

## `POST /chats/{pairId}/photos` of the `jiran-api` Worker, FR3.3 (E5.2, built 23 Dec 2026, live on 28 Dec 2026)

Stores one chat photo and returns its address; the app then sends it as a `photo` message. Code: `backend/worker/chat-photos.js`; app: `WorkerChatPhotoGateway`.
Request: raw JPEG or PNG bytes, at most 2 MB, with the matching `Content-Type`. Response: `{"photoUrl":"https://res.cloudinary.com/..."}`.

| HTTP | `error` | When |
|---|---|---|
| 400 / 413 | `invalid-photo` / `body-too-large` | The bytes are not a JPEG or PNG / more than 2 MB |
| 401 / 403 | `authentication-required` / `access-denied` | No valid token / not one of the two people, email not verified, or no Connection |
| 409 | `connection-ended` | The Connection has ended |
| 429 | `too-many-requests` | More than 10 photos a minute from one student |
| 503 | `service-unavailable` and others | Cloudinary is not configured or refused the photo, or the database failed |

The photo's name is random, so the address shows neither person. Anyone who has the full address can open the photo.

## getCommuteOptions — target production contract, FR4.1–4.3

**Per-trip (Ary, 11 Nov 2026).** The fixture preview and the internal service above already use this shape; the production wire format is not frozen and Aaron owns producer/parser agreement. See [PRD](../product/PRD.md#module-4-apartment-to-faculty-commute-guide) and [file migration](../plans/2026-11-11-commute-per-trip.md).

| Contract part | Target |
|---|---|
| Request | Authorized Listing/Room identity and an optional reference departure/scenario. Resolve faculty from the caller's profile; validate Room belongs to Listing. No caller-selected UID, current-device location, class time, campus-day count, monthly trips, rent or utilities input. Evaluation variant still needs owner/coordinate validation with Gathan. |
| Origin | Candidate Listing location at its permitted precision; Area-centre fallback explicitly approximate. Public result does not reveal the private exact address. |
| Response options | Keep mode, availability, `durationSeconds`, `distanceMetres`, `perTripCostSen`, optional `co2GramsPerTrip`/source and warnings. Range and travel-instruction fields are to be agreed by Aaron; do not invent a working endpoint. State whether e-hailing pickup wait is included. |
| Missing data | Distinguish unavailable route, schedule or fare; preserve known time when fare is missing. Unknown cost never becomes zero. No invented fare, shuttle leg, emissions or provider quote. |
| Selection | `selectedMode` uses lowest known one-way cost among applicable available modes; ties by duration and stable mode order. No class eligibility. State comparison limits when another mode has missing data. |
| Removed product fields | `monthlyCostSen`, `monthlyTrips`, `trueMonthlyCostSen`, `utilitiesShareSen`, `classStartTime`, `arrivesOnTime` and `no_on_time_route` must not be required, calculated or displayed by the new flow. Room rent is separate Listing data. The emulator DTO, the service and the Android parser no longer carry them. |
| Metadata | Estimate label, route/fare source, assumption version, origin precision, destination faculty and reference departure/scenario. No implied live Grab quote/traffic or booking. |
| P0 / P1 | P0 one-way estimates and basic transit instructions. P1 switches Peak / Off-peak rows and opens the complete map/timeline on demand. No arrival-before-class filtering. |

The scalar fare uses integer sen; any fare range must retain explicit sen units and bounds. Prices need sourced assumptions; no numeric production sample is supplied while these remain unverified.

## getTransitRoute — P1

### Implemented server provider boundary (not a callable)

`createRoutesClient({apiKey, fetchImpl?, timeoutMs?, now?}).computeRoute(input)`
in `functions/src/routes-client.js` performs one Routes Compute Routes request.
The caller must authenticate/authorize resources before invoking it and inject a
managed server credential. The module reads no environment credentials itself,
exports no live endpoint, caches/logs nothing and does not retry.

Input: `origin` and `destination` each `{latitude,longitude}`, `travelMode`
(`WALK`, `TRANSIT`, `DRIVE`), `departTime` (explicit-offset ISO timestamp), optional
boolean `trafficAware` (true only for DRIVE). Unknown top-level fields are rejected.
Times normalize to UTC; TRANSIT allows the documented -7/+100 day window, other
modes reject past departure. Input time precision is at most milliseconds.

The fixed HTTPS endpoint gets a narrow mask for duration/distance/warnings/transit
fare/fallback. Region MY, metric units and English labels are explicit. Alternatives,
waypoints, toll computation and arrive-by requests are not enabled. Explicit
traffic-aware DRIVE uses the relevant paid SKU; no call runs without caller action.
See [official request reference](https://developers.google.com/maps/documentation/routes/reference/rest/v2/TopLevel/computeRoutes)
and [readiness/pricing gates](../research/maps-readiness.md).

Available result example:

```json
{"status":"available","durationSeconds":1800,"distanceMetres":6000,
 "transitFareSen":250,"warnings":[],"trafficFallback":false,"source":"Google Maps"}
```

Duration rounds upward to whole seconds; local commuter-route sanity limit is 48h.
MYR Money converts to integer sen using exact half-up rounding. Absent/foreign
currency fare returns null; an explicit MYR zero remains zero. The adapter returns
route facts even with unknown fare; the cost layer must preserve missing-fare state.
No raw addresses, tokens, polylines or provider diagnostics are projected.

Empty routes return `{status:"unavailable",reason:"missing_route",source:"Google Maps"}`.
Malformed provider data/network/HTTP errors reject with sanitized `unavailable`;
HTTP 429 uses `resource-exhausted`, deadline uses `deadline-exceeded` and bad inputs
use `invalid-argument`. Missing credential/bad client config use `failed-precondition`.
The 2500ms default includes response streaming; configurable 1..10000ms, max 128KiB.
Cancellation is requested on timeout/oversize/non-success bodies; no raw error body
or credential is attached to thrown errors. Upstream request/candidate rate limits
still belong in the authorized callable before production activation.

Warnings must be displayed downstream, as plain text with the appropriate provider
attribution. `trafficFallback: true` must not be labelled a fully traffic-aware
result. This adapter has contract tests, not live API acceptance/coverage evidence.
Initial transit waiting/timing semantics and fares must be inspected in the five
real probes before feeding real class-time selections. Step-by-step transit and
seeded UM shuttle composition remain separate P1/data work.

### `POST /transit-route` (built 23 Dec 2026, live on 28 Dec 2026)

Request `{"listingId":"l1","roomId":"r1"}`; the same sign-in, access checks and errors as `POST /commute`. For leaving now.
Response (example values, not a real trip):

```json
{"dataSource":"estimate","isEstimate":true,"status":"available","faculty":"law","originPrecision":"area_center",
 "departTime":"2026-12-24T00:00:00.000Z","arriveTime":"2026-12-24T00:30:00.000Z","durationSeconds":1800,"distanceMetres":3100,
 "perTripCostSen":100,"fareStatus":"known","costSource":"...","transferCount":0,"routeSource":"...","warnings":[],
 "origin":{"latitude":3.1,"longitude":101.6},"destination":{"latitude":3.12,"longitude":101.65},
 "steps":[
  {"type":"walk","from":null,"to":"Stop A","durationSeconds":300,"distanceMetres":350},
  {"type":"bus","line":"T000","from":"Stop A","to":"Stop B","departTime":"...","arriveTime":"...","waitSeconds":300,
   "durationSeconds":900,"distanceMetres":2400,"isEstimated":false,
   "stops":[{"name":"Stop A","latitude":3.1,"longitude":101.6},{"name":"Stop B","latitude":3.12,"longitude":101.65}]},
  {"type":"walk","from":"Stop B","to":null,"durationSeconds":300,"distanceMetres":350}]}
```

- `type`: `walk`, `bus`, `rail` or `shuttle`. `from`/`to` are null at the origin and the destination. Board at the first stop, alight at the last.
- `warnings` says when the LRT is left out because its timetable has ended for that date. `/commute` carries the same text on the transit option.
- No trip: `{"status":"unavailable","reason":"missing_schedule","steps":[], ...}` (or another reason of the commute list). A provider failure is 503, never "no route".
- `perTripCostSen` null with `fareStatus: "unavailable"` when any leg has no known fare.
- `origin` is the Listing's own point (often the centre of its area), never the Unit.
- There is no road shape: the map can only join the stops with straight lines and should say so. Times are scheduled, not live.

### `POST /commute/unit` and `POST /commute/unit/transit-route` (E7.3, built 25 Dec 2026, live on 28 Dec 2026)

The guide from the student's own Unit. Request `{"householdId":"h1"}` and nothing else. The responses are those of `POST /commute` and
`POST /transit-route`. The start is the building of the Household's Listing, or the centre of its `areaId` when it has no Listing; never
the exact Unit. The errors are those of `POST /commute`, and:

| HTTP | `error` | When |
|---|---|---|
| 403 | `access-denied` | Not a member of the Household, or it does not exist |
| 409 | `household-closed` | The Household is closed |
| 409 | `area-required` | The Household has neither a Listing nor an area |

App: `WorkerUnitCommuteGateway` and `WorkerTransitRouteGateway.loadForUnit`. The access table is in [E7.3](../../TASKS/E7/E7.3.md).

### `POST /commute/evaluation` (E9.1, built 26 Dec 2026, live on 28 Dec 2026)

The student's own trip from an Evaluation. Request `{"evaluationId":"e1"}` and nothing else; the response and errors are those of
`POST /commute`. The start is the `lat` and `lng` of the Evaluation, which the app fills with the centre of its area. Only the creator and
the members of its Group (`groupId`), while it is their Target Unit, may ask; anyone else, or an unknown Evaluation, gets 403 `access-denied`. 409 `area-required` means the
saved place cannot exist. App: `FirestoreUnitEvaluationRepository.commute`. There is no route map for an Evaluation.

## computeMatchScores — implemented local fixture interface, FR3.2

Availability: only the safe `demo-jiran` emulator environment, same verified-auth
policy as `getCommuteOptions`. Request has exactly one field:

```json
{"scenarioId":"ranked"}
```

Valid scenarios: `ranked`, `missing-answers`, `empty`. No `userId`, candidate IDs,
profile answers or weight overrides are accepted. These are synthetic profiles,
not recommendations from the live user pool. No Firestore access occurs.

Response fields: `dataSource: "fixture"`, `scenarioId`, `status: "ok"`,
`formulaVersion: "normalized-v1"`, `weightVersion: "synthetic-v1"`, `matches`.
Example match (actual result also has seven factor records and reason codes):

```json
{
  "candidateId":"sample-a","status":"scored",
  "scoreBasisPoints":10000,"score":100,"missingFactors":[],
  "factors":[{"factor":"sleep","weightBasisPoints":2000,"similarityBasisPoints":10000}],
  "reasons":[{"factor":"sleep","code":"similar"}]
}
```

The pure `rankMatches({subject,candidates,config})` engine requires explicit
versioned weights. Seven named integer weights, each 0..10000, must sum to 10000.
There is no production default. Input profiles have `id` and normalized
`answers`; any other field is ignored. There is no class timetable since 10 Nov 2026. Proposed normalization:

| Factor | Input | Similarity before basis-point rounding |
|---|---|---|
| sleep | Minutes after midnight, 0..1439 | 1 − shortest cyclic difference / 720 |
| cleanliness, noise, cooking | Ordinal integer 0..4 | 1 − absolute difference / 4 |
| smoking, pets | Boolean | 1 for agreement, otherwise 0 |
| budget | `{minSen,maxSen}`, safe nonnegative integers, min ≤ max | Interval intersection / union; identical point intervals = 1; other zero overlap = 0 |

Each similarity is rounded half-up to 0..10000 basis points. Overall basis points
are the weighted sum divided by 10000, rounded half-up using integer arithmetic.
`score` = overall basis points / 100. Positive-weight missing answers on either
profile yield `status: "insufficient_data"`, null score/basis points, and the
missing factor names. Zero-weight missing answers do not block scoring. Invalid
present values fail even if their weight is zero; absence is never incompatibility.

Sort scored candidates by descending score, then ASCII candidate ID; unscored
candidates sort last by ID. Exclude the subject, reject duplicate IDs, cap the
candidate array at 100. IDs use 1..128 ASCII letters, digits, underscore or hyphen.

Factor output contains weight and similarity only, never raw answers. Rule reason
codes for known positive-weight factors are `similar` (≥7500), `different`
(≤2500), otherwise `partial_overlap`. These codes support deterministic fallback
rendering and Ilham's explanation; they do not unlock contact access. No
addresses, phone/email or other profile fields are projected.

Questionnaire mapping, interpretation of preferences, visibility of each factor
breakdown, survey-derived weights and candidate eligibility need
Ary/Gathan/Aly/Ilham agreement before production use. Similarity is not a hard
smoking/pet preference filter. The production reader is
`POST /matches/refresh` below. The core is not an authorization boundary.

## computeMatchScores — Android fixture handoff, FR3.2

The implemented local Android handoff uses `MatchRepository.preview(scenarioId)`
and `MatchSummary` for the fixture contract above. The repository and developer
activity are gated to emulator builds; liveDebug/release do not invoke fixture
Functions. The parser accepts the current `normalized-v1` envelope, validates
bounded integer basis points and score percentage consistency, seven canonical
factors with weights summing 10000, missing-answer/reason membership and unique IDs. It preserves server order and copies typed immutable lists;
it does not compute new scores or retain raw maps/contact fields. Native labels
identify synthetic unapproved weights and rule-generated reasons without AI.
This is a tested developer handoff, not the final Match product screen or an
approved production questionnaire/privacy schema.

## Match scores — `POST /matches/refresh` (E6.2, FR3.2)

Built 23 Dec 2026 in `backend/worker/matches.js`; **needs human review**; deployed the same day, but without the server key it answers 503. The app calls it once when a student
leaves the questions with all seven answers saved, and once when the Match list is empty. The list itself is read from Firestore.

- Request: `{}` with the student's token. No user ID is accepted.
- Answer: `{"status":"ok","matches":12,"changed":3}`. Counts only; no profile and no score of another student.
- The student's own answers are read with their token, so Rules prove who asks. The server key (`FIREBASE_SERVICE_ACCOUNT`) then reads
  the `answers` of the 100 most recently updated other profiles and writes `matches/{uidA_uidB}`.
- A new Match starts with both sides `none`. On an existing one only the score fields change: requests, messages and dates stay.
  An unchanged score is not written again, and a Match that one of the two ended (`rejected`, or an ended Connection) gets no new score.
- Stored for both students: the score in whole percent and one level for each factor (`reasons`). `factors` holds names and weights, not `similarityBasisPoints`.
- A missing answer of the other student: no `score` and no `scoreBasisPoints`, never zero. A profile without answers is left out.
- `aiReasons` holds the rule sentences in English with `aiGenerated: false`, `fallbackUsed: true` until E6.3 adds the AI call.
- Weights: `backend/functions/config/match-weights.json`, `survey-2026-12` (assumption #9). A new version makes every
  Match change at the next refresh.
- Errors: 401 no token, 403 unverified, 409 `answers-incomplete`, 429 more than 5 a minute (`MATCH_LIMITER`), 503 no server key or database.

## splitRoomPrices — shared utility, FR2.1 / FR2.3

Fixture request:

```json
{"totalRentSen":150000,"rooms":[{"id":"r1","type":"master"},{"id":"r2","type":"medium"},{"id":"r3","type":"small"}]}
```

Fixture response using current draft 1.3/1.0/0.7 weights:

```json
{"rooms":[{"id":"r1","priceSen":65000},{"id":"r2","priceSen":50000},{"id":"r3","priceSen":35000}],"totalRentSen":150000,"assumptionVersion":"draft-room-weights"}
```

PRD rounds suggested prices to RM1 and assigns remainder to master. Gathan approved
the following deterministic handling on 15 Nov 2026: use the first master in input
order; without a master, use the highest configured weight (first on ties). Round
half up to 100 sen, then add the signed remainder to that recipient. If this would
make its price negative, reduce other rounded prices in input order by the deficit
(each no lower than zero), then assign the corrected recipient price. Correction
can produce prices that are not multiples of 100 sen. Explicit allocations
must not exceed Unit rent for Listings; Evaluation/group splits must equal it.
Weights stay configurable. This function does not create listings or households.

The E2.2 plain Java rule reads a supplied `config/app` map on every call. Missing
config/weight entries use the draft defaults; supplied weights must be positive,
finite numbers. Negative rent/prices, unknown room types and duplicate room IDs
are rejected. Zero rent gives zero prices; no rooms leaves all rent unallocated.
The validator accepts all room prices regardless of occupancy and returns remaining
sen, rejecting over-allocation. Loading Firestore config and adapting the fixture
response metadata (`assumptionVersion`) remain caller/integration responsibilities.

## AI functions (E3.5, E6.3, E8.2)

The examples below are tested by `ai-contract-examples.test.js`. Ary confirmed the direct response fields on [#62](https://github.com/abqaryne/jiran/pull/62#issuecomment-7993085244). Internal functions can return `invalid-input`, `unchecked-output`, `not-a-sample` or a Gemini client failure.

**Difference from the starting shape in E0.6:** the fields sit directly in the answer, not inside `data`, and `explainMatch` has no `ok`,
because it always has rule reasons to fall back on. The app checks `aiGenerated` to show the **AI-generated** label.

### `parseSearchRequest` (`search-request.js`)

`language` is `en` or `ms`, `text` at most 300 characters. The filters are always shown for editing before the search runs.

<!-- example: parseSearchRequest request -->
```json
{"text":"quiet room in Kerinchi with wifi, max RM600","language":"en"}
```
<!-- example: parseSearchRequest response -->
```json
{"ok":true,
 "filters":{"minBudgetSen":null,"maxBudgetSen":60000,"roomTypes":[],"areaIds":["kerinchi"],"genderFilter":"any","amenities":["wifi"],"maxTravelMinutes":null},
 "unmatched":["quiet"],"requiresConfirmation":true,"aiGenerated":true}
```
On failure the app opens the manual filters. `status` is present only after an HTTP error of the provider.
<!-- example: parseSearchRequest failure -->
```json
{"ok":false,"reason":"quota","status":429,"aiGenerated":false}
```

Worker route (E3.5, `backend/worker/search.js`, **needs human review by Aaron**, live on 28 Dec 2026): `POST /search-request` with
`Authorization: Bearer <Firebase ID token>` and JSON holding exactly `text` (1 to 300 characters) and `language` (`en` or `ms`), at most
2,048 bytes. The Worker verifies the token and applies the shared AI_LIMITER per student. Every answer is `no-store`.

| Status | Body | Meaning |
|---|---|---|
| 200 | the success response above | filters to confirm |
| 503 | `{"ok":false,"reason":"timeout","aiGenerated":false}` | the AI failed; Gemini's own status is not returned |
| 401 / 403 | `{"error":"authentication-required"}` / `{"error":"um-student-required"}` | no valid token / not a verified UM student |
| 400, 404, 405, 408, 413, 415 | `{"error":"..."}` | the request is not as described |
| 429 | `{"error":"too-many-requests"}` | student rate limit reached |
| 503 | `{"error":"..."}` | Google's public keys could not be loaded, or the environment is wrong |

### `explainMatch` (`match-reasons.js`)

Input is one match of `rankMatches`, loaded by the server; the app will send only the match ID. Gemini gets only the `{factor, code}` pairs. No answer can change a score.

<!-- example: explainMatch input -->
```json
{"language":"en","match":{"status":"scored","reasons":[{"factor":"sleep","code":"similar"},{"factor":"smoking","code":"different"}]}}
```
<!-- example: explainMatch response -->
```json
{"reasons":["You both go to sleep at a similar time.","You differ on smoking, so talk about it first."],"aiGenerated":true,"fallbackUsed":false}
```
When the AI fails, rules write the reasons:
<!-- example: explainMatch fallback -->
```json
{"reasons":["You are alike on sleep time.","You differ on smoking, so talk about it before you move in."],"aiGenerated":false,"fallbackUsed":true,"reason":"quota"}
```
A match without a score gives `reasons: []`, `aiGenerated: false`, `fallbackUsed: false`, `reason: "invalid-input"`. Stored fields: `aiReasons`, `aiGenerated`, `fallbackUsed`.

### `checkContract` (`contract-check.js`)

Input is the agreement text. Only the team's fictional samples are accepted (ADR-0011); any other text is `not-a-sample` and nothing is sent to Gemini.
Names follow [schema 2.14](schema.md#214-collection-contractchecks): every clause gets one flag, `level` is `red_flag`, `check` or `ok`.

<!-- example: checkContract input -->
```json
{"text":"1. Parties\nLandlord A and Tenant A.\n2. Deposit\nThe deposit is not refundable in any case."}
```
<!-- example: checkContract response -->
```json
{"ok":true,"summary":"A short room agreement. The deposit clause needs a closer look.",
 "flags":[{"level":"ok","clause":"1. Parties","text":"Names the landlord and the tenant."},
  {"level":"red_flag","clause":"2. Deposit","text":"The deposit is never returned."}],
 "aiGenerated":true,"notLegalAdvice":true}
```
On failure there is no summary and no flags; the app shows a message and "Try again".
<!-- example: checkContract failure -->
```json
{"ok":false,"reason":"not-a-sample","notLegalAdvice":true}
```
`contractCheckFields()` gives the stored fields; the caller adds `checkId`, `uid`, `createdAt`, `deleteAfter`.

**Route `POST /contract-checks`** (E8.2, built 23 Dec 2026, live on 28 Dec 2026; `backend/worker/contracts.js`). Request, one of:

- a PDF: its bytes, at most 64 KB, with `Content-Type: application/pdf`;
- a photo: the text that the phone read from it, at most 8 KB, with `Content-Type: text/plain; charset=utf-8`. The photo itself is never sent; `image/*` answers `invalid-input`.

| HTTP | Answer | When |
|---|---|---|
| 200 | the success object above plus `checkId` | Checked, and saved in `contractChecks/{checkId}` for 30 days |
| 200 | `{"ok":false,"reason":"...","notLegalAdvice":true}` | No result: `not-a-sample`, `invalid-input` (neither of the two), `unchecked-output`, or a reason of the AI provider. Nothing is saved |
| 401 / 403 | `{"error":"..."}` | No valid token / email not verified |
| 429 | `{"error":"too-many-requests"}` | More than 5 checks a minute from one student |
| 503 | `{"error":"..."}` | The result could not be saved, or the Worker or its server key is not configured |

The phone reads a photo with ML Kit (`ContractPhotoReader`), because Gemini may not see a file before anyone knows that it is a sample (ADR-0011). The Worker recognises the ten samples in
`backend/functions/fixtures/contracts/` by their text; it is not a general PDF reader. Photo text must follow one sample from start to end; only single misread letters may differ, never a digit, a "no" or a whole word. Gemini always gets the team's own copy of the sample, not the text that was sent. The file is never stored. The result is written with the server key; Rules let no student write one (#95).

### Adding an AI route to the Worker

The existing search route verifies the Firebase ID token directly in production and checks `AI_LIMITER` before calling Gemini. The following guidance covers routes that use the Firestore gateway.

Reuse `backend/worker/http.js`: `firebaseGateway` checks the header and `claimedUid` reads the UID from the token **without verifying it**.
Before any Gemini call, a `readDocuments` of `users/{uid}/private/profile` with the caller's token must succeed: only then has Firestore verified the token.
Then add the path in `index.mjs`, a limiter like `COMMUTE_LIMITER`, and refusal rows in `worker-smoke.cjs`. The key is the Worker secret `GEMINI_API_KEY`.

## Agreement checklist

- Ary: UI DTOs/states and Android application ID.
- Gathan: resource IDs/ownership, fields, UM policy and privacy projection.
- Aaron/Aly: formula configuration and source evidence.
- Ilham: names, AI payloads, limits, jobs and fallback format.
- Team: error limits, currency rounding, region and contract version.


## E7.2 Household persistence hand-over (6 December 2026)

Contract: [schema sections 2.11-2.13](schema.md#211-collection-households). Java `HouseholdRepository` / `FirestoreHouseholdRepository` provide standalone creation, member reads, close, expense/chore CRUD and own balance-history reads. Reads use `Source.SERVER`; session changes invalidate results. No Household HTTP route, Group conversion, invite redemption or UI is introduced.

| Recipient | Integration contract |
|---|---|
| Dafi | Solo creation atomically writes Household + membership pointer. Joining/Group conversion remains server-only; transact each member pointer and roster together. Validate six-character code, initial expiry `createdAt + 7 days`, collision ambiguity and attempts. Follow schema leave-snapshot contract; E7.1 supplies deterministic balance calculation. |
| Aaron | Built 23 Dec 2026, deployed but **paused** until Gathan's review: `backend/worker/scheduled.js` is made to run the cleanup every 10 minutes from 02:00 to 02:50 Kuala Lumpur time (Cron `*/10 18 * * *`, UTC) with the server key. The free plan allows 50 requests a run and each deleted expense or chore costs two, so a run stops at 48 and the next one continues. The log holds counts only. |

### `POST /households/from-group` (E7.2, built 28 Dec 2026, live on 29 Dec 2026)

Body `{"groupId"}`, sent by any member of a confirmed Group. Answer: `{"householdId","inviteCode","hostUid","memberUids"}`. One commit creates the Household, moves the pointer of every member and sets the Group to `dissolved`; it fails when the Group changed after it was read.

| HTTP | `error` | When |
|---|---|---|
| 400 / 401 | `invalid-argument` / authentication | Wrong ID / no valid token |
| 403 / 404 | `permission-denied` / `not-found` | Not a member / no such Group |
| 409 | `failed-precondition` | Not confirmed, not accepted by all, or changed meanwhile |
| 409 | `already-exists` | A member is in an active Household |
| 429 | `resource-exhausted` | Too many attempts |

Cleanup selects `status == closed AND closedAt <= cutoff` using the composite index in `firestore.indexes.json`. Subtract six UTC calendar months, clamping month-end. At most 25 Households per call; subsequent calls drain more. Delete top-level expenses/chores and **all** nested descendants (including missing intermediate documents) before the Household. Remove obsolete member pointers with update-time preconditions; preserve pointers to a new Household. `incomplete: true` means deletion budget reached; false does not guarantee the database queue is empty. Quota/precondition/database failures throw and preserve the parent for retry. Admin writers must never reopen or add descendants to closed Households. Deploy the index with Aaron's release, separately from this review-only work.

Returns `{deletedDocuments, deletedHouseholds, incomplete}`; no personal data/token logging. Production credentials, Cron, free-plan runtime/quota capacity, live index deployment and live cleanup are **not verified**. Rules cannot constrain admin credentials.
