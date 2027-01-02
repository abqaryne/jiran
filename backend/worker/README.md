# `jiran-api`: the Jiran Worker

One Worker serves every route; `index.mjs` sends each path to its file.

| Routes | File | Contract |
|---|---|---|
| `/search-request` | `search.js` (with `firebase-token.js`) | [E3.5](#e35-plain-language-search-route) |
| `/commute`, `/commute/cards`, `/commute/unit`, `/commute/unit/transit-route`, `/commute/evaluation`, `/transit-route` | `commute.js` | [api-contracts.md](../../docs/engineering/api-contracts.md) |
| `/connections` | `connections.js` (with `admin-token.js`) | [api-contracts.md](../../docs/engineering/api-contracts.md) |
| `/groups` | `groups.js` (with `firebase-token.js`, `admin-token.js`) | [api-contracts.md](../../docs/engineering/api-contracts.md) |
| `/notifications` | `notify.js` (with `admin-token.js`) | [api-contracts.md](../../docs/engineering/api-contracts.md) |
| `/matches/refresh` | `matches.js` (with `admin-token.js`) | [api-contracts.md](../../docs/engineering/api-contracts.md) |
| `/contract-checks` | `contracts.js` (with `contract-pdf.js`, `admin-token.js`) | [api-contracts.md](../../docs/engineering/api-contracts.md) |
| `/chats/{pairId}/photos` | `chat-photos.js` | [api-contracts.md](../../docs/engineering/api-contracts.md) |
| `/listings/{id}/publish` | `publish.js` (with `admin-token.js`) | [api-contracts.md](../../docs/engineering/api-contracts.md) |
| `/listings`, `/listings/{id}/photos` | `listings.js` | below |
| Hourly chore reminders, no route | `chore-reminders.js` and `admin-token.js` | [E7.5](../../TASKS/E7/E7.5.md) |
| `/households/join`, `/households/from-move-in`, `/households/from-group`, `/households/{id}/leave`, `/households/{id}/invite-code` | `household-api.js` (with `household-lifecycle.js`, `admin-token.js`) | [E7.2](../../TASKS/E7/E7.2.md) |
| `/households/{id}/rules` | `house-rules.js` (with `admin-token.js`) | [E7.6 actions and quotas](../../docs/team/aly/e7-6/README.md#integration) |
| Nightly Cron run, no route, **paused** | `scheduled.js` (with `chat-cleanup.js`, `draft-photo-cleanup.js`, `household-cleanup.js`, `cloudinary-delete.js`, `admin-token.js`) | [E7.2](../../TASKS/E7/E7.2.md) |

`http.js` holds what they share: sign-in header, reads with the caller's own token, errors.

## Deploy (free plan)

Needs the team's Cloudflare account **on the Free plan** and an openrouteservice key. From this directory:

```powershell
npx wrangler@4.153.0 login
npx wrangler@4.153.0 deploy --env production
npx wrangler@4.153.0 secret put ORS_API_KEY --env production
npx wrangler@4.153.0 secret put FIREBASE_SERVICE_ACCOUNT --env production
```

1. The first deploy creates the KV namespace and prints the URL `https://jiran-api.<account>.workers.dev`. Until the key is set, commute routes answer 503.
   `FIREBASE_SERVICE_ACCOUNT` is the JSON key of a **new** service account in `jiran-mad` with *Cloud Datastore User* and, for reminder delivery, permission to send FCM messages. It bypasses the Security Rules, so keep the file outside the repository and delete it after `secret put`. Without it `/matches/refresh`, `/connections` and `/listings/{id}/publish` answer 503 and the nightly cleanup fails.
   The cleanup also needs its index: from `backend`, `firebase deploy --only firestore:indexes --project jiran-mad`.
2. Listing and chat photos also need the four `CLOUDINARY_*` secrets below; the contract check needs `GEMINI_API_KEY` and the server key (`secret put`, as above).
3. Check it: `curl -i -X POST <URL>/commute` must answer 401.
4. Write the URL in [E0.2](../../TASKS/E0/E0.2.md) and build the app with `-PlistingApiBaseUrl=<URL>` (the property serves all routes).
5. After first use, look at the CPU time in the Cloudflare dashboard: the free plan allows 10 ms a request.

Never write a key in a file of this repository, a command line or a log; `secret put` asks for it.

### Checklist for each deployment

1. Ary has merged and says so. Export the exact commit of `main` to an empty folder (`git archive`), so no local change is deployed.
2. In the export: `npm test` and `npm run check` in `backend/functions`, and CI is green on that commit.
3. Dry runs: `firebase deploy --only firestore:rules --project jiran-mad --dry-run`, then `npx wrangler@4.153.0 deploy --dry-run --env production`.
4. If the Rules or indexes changed, deploy them first. Then deploy the Worker. Run the two tools one after the other.
5. Check: every route answers 401 without a token and never 200 with a fake one; an anonymous Firestore read gets 403.
6. Write the commit and the Worker version in [E0.2](../../TASKS/E0/E0.2.md) and tell Aly.
7. If something is wrong: `npx wrangler@4.153.0 rollback --env production` brings back the previous Worker. It does not bring back Rules or data; deploy the Rules of the earlier commit again.

### What was tried live

28 Dec 2026, two temporary test students, commit `4b26f8e` ([evidence](../../docs/team/aly/evidence/2026-12-28/README.md)):

| Result | Routes |
|---|---|
| Worked | `/commute/unit/transit-route`, `/commute/evaluation`, `/listings`, `/listings/{id}/photos`, `/listings/{id}/publish`, `/search-request`, `/connections`, `/notifications`, `/matches/refresh`, `/contract-checks`, `/households/from-move-in`, `/households/{id}/rules`, `/households/{id}/leave` |
| Failed, fixed in PR #124, then worked | `/commute`, `/commute/cards`, `/transit-route`, `/commute/unit` |
| `not verified` with a signed-in student | `/groups`, `/chats/{pairId}/photos`, `/households/join`, `/households/{id}/invite-code`, push messages |

## Turn on the nightly cleanup (needs Gathan's review)

**Paused on purpose: it deletes data for good.** It removes:

| What | When | Code |
|---|---|---|
| Contract check results | their `deleteAfter` date has passed (30 days) | `scheduled.js` |
| Unit evaluations that no Group uses | their `expiresAt` date has passed (90 days) | `scheduled.js` |
| Chats with their photos | 30 days after the Connection ended | `chat-cleanup.js` |
| Photos of a draft Listing | the draft is unchanged for 30 days | `draft-photo-cleanup.js` |
| Closed Households with expenses and chores | six months after closing | `household-cleanup.js` |

- Evidence: `scheduled-cleanup.test.js`, `household-cleanup.test.js` and `backend/scripts/worker-smoke.cjs` on the emulators (passed on 28 Dec 2026). It never ran on `jiran-mad`.
- Gathan checks: the periods match assumption #8, an active chat or Household is never touched, and an evaluation of a Group is kept.
- Then change one line in `wrangler.toml` and deploy: `crons = ["0 * * * *", "*/10 18 * * *"]` (02:00 to 02:50 in Kuala Lumpur; `index.mjs` sends every other schedule than the hourly one to the cleanup).
- After the first night, read the counts in the Worker log. To stop it, take the second entry out and deploy again.

# E2.1 subtask 1: Listing drafts and photos

**Needs human review.** JavaScript Worker for FR2.1/NFR2, live. Existing Functions and the feasibility experiment are unchanged.

## Contract

Both routes require `Authorization: Bearer <Firebase ID token>`.

| Route | Input | Success |
|---|---|---|
| `POST /listings` | JSON: `areaId`, `buildingName`, optional `placeId`, general Building `lat`/`lng`, integer `totalRentSen`/`depositSen`, `genderPref`, `amenities`, `exactAddress` | 201 `{listingId, status: "draft"}` |
| `POST /listings/{listingId}/photos` | Raw JPEG/PNG bytes and matching Content-Type | 201 `{photoUrl}` after upload **and** Firestore save |

Draft creation atomically commits `listings/{id}` and its `private/location`.
The manual picker also sends `coordinateSource: "area_center_estimate"`.
It persists beside `lat`/`lng`; these are estimated Area-centre coordinates,
not a verified Building location. The source cannot be removed/changed by an
update. Legacy documents without the field have unspecified provenance.
The Host types `exactAddress` only for the private location document (Gathan
approved this fallback on 9 Nov 2026).
The decoded JWT subject is an **untrusted hint**, not authentication. Firestore
verifies the caller's token and enforces `ownerUid == request.auth.uid` before
accepting the commit. No service account or Admin SDK bypasses Rules.

Draft reads are Host-only. Query own Listings with `ownerUid == currentUid`;
public search must constrain `status == active`. Drafts cannot receive
Connection requests or become active yet. Publication with a priced vacant Room
and 30-day expiry belongs to E2.2. Residency changes, deletion and later status
transitions await their lifecycle stories.

Uploads first read the draft using the caller's token. Only a successful
Host-only draft read permits a provider call. Fixed parameters are signed with
SHA-256; only local image bytes are uploaded, and only the returned HTTPS URL
is saved. An update-time precondition prevents concurrent writes overwriting
each other. Provider and persistence failures return errors, never success.

## Run and configure

From `backend/functions`: `npm test` and `npm run check`.
From `backend`, with a supported JDK:

```powershell
npx --yes firebase-tools@15.34.1 emulators:exec --project demo-jiran --only auth,firestore "node scripts/firestore-rule-check.cjs"
```

From this directory, bundle without deploying:

```powershell
npx --yes wrangler@4.153.0 deploy --dry-run --outdir build
```

Default config uses `demo-jiran`, loopback requests only, and Firestore at
`127.0.0.1:8080`. Production is pinned to `jiran-mad`. Emulator must load these
Rules. Automated upload tests intercept provider requests and need no keys.
**A local Worker with real Cloudinary credentials would upload real assets.**

Before live use, Aaron reviews the gateway and configures the existing Free
account's `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`,
`CLOUDINARY_API_SECRET`, and `CLOUDINARY_UPLOAD_PRESET` as Worker secrets.
No values belong in the app, tracked config or logs. Use a signed preset
limited to JPEG/PNG, with size limits and metadata stripping; disable paid
add-ons. Configure free-account abuse/quota controls before release.
Local `.dev.vars` files are ignored by Git.

Engineering bounds for review (not market assumptions): 2 MiB/photo,
5 photos/Listing, 10 amenities of 40 characters, Building name 200 characters,
exact address 500 characters. Header checks are preliminary; Cloudinary must
decode the image and enforce its preset. Coordinates are general Building
coordinates, never the Unit's precise door location.

## Limits and human review

- Cloudinary photo URLs are public assets; draft document privacy does not make
  a known image URL private. Never send contracts through this route.
- When the database refuses a photo that was just uploaded, the Worker deletes the
  image again (23 Dec 2026). After a timeout or a 5xx nobody knows whether it was
  saved, so the image stays; it can be an orphan. There is no automatic retry.
- One student can upload 10 photos a minute, Listing and chat together (`PHOTO_LIMITER`).
- Drafts that a Host never publishes, and their photos, are kept: no retention
  period is decided for them.
- Live tokens, actual Cloudinary preset/Free-account behavior, Worker CPU,
  device integration and NFR1 load are **not verified**.
- E1.3 readiness is not established. Building picker, screens, Rooms, price
  rules and publication are outside this subtask.
- Read the two `listing-*.js` domain files, `listings.js` and Listing rules.
  Explain atomic writes, whole-document privacy, ownership checks, the untrusted
  JWT hint, server timestamps and failed-upload behavior before merge.

## E3.5: plain-language search route

**Needs human review (Aaron).** Live. `POST /search-request` (`search.js`) turns a typed request into filters.
Contract: `docs/engineering/api-contracts.md`. Access table: `TASKS/E3/E3.5.md`.

- This route makes no Firestore call, so nothing else checks the caller. `firebase-token.js` verifies the ID token itself.
  Do not copy the untrusted JWT hint of `listings.js` for a route like this.
- Unsigned emulator tokens work only in local mode, for `demo-jiran`, on a loopback address.
- The secret `GEMINI_API_KEY` is set (never in tracked config) and `AI_LIMITER` allows 5 requests a minute for each student.
- Try the app without a key or a deploy: `node scripts/search-worker-local.cjs` in `backend/` (fake AI, steps in the file).

References: [Firestore REST authentication](https://firebase.google.com/docs/firestore/use-rest-api)
and [Cloudinary signatures](https://cloudinary.com/documentation/authentication_signatures).

## E7.5 scheduled chore reminders

The production hourly trigger runs in `jiran-api`. The nightly cleanup remains paused.
The scheduler uses `admin-token.js` and the shared FIREBASE_SERVICE_ACCOUNT secret. Only the
reminder token requests the additional firebase.messaging scope. The account needs the role
Firebase Cloud Messaging API Admin (roles/firebasecloudmessaging.admin; Aaron added it on 28 Dec 2026). Local demo-jiran checks never send FCM.

The date boundary is midnight in Kuala Lumpur. From 08:00, an inbox item keyed by chore,
date and assignee prevents duplicate pushes. Each transaction rechecks the Household and
chore. A closed Household keeps the original date in closedDueDate in place of dueDate,
so those records leave the query while remaining readable until retention cleanup.

Each run handles up to eight chores and looks ahead one record. The server-only
`workerState/choreReminders` document stores the due date and document path of the last
processed chore. The following run resumes after it, including when dates tie. At the end,
the cursor clears. Failed entries count towards the page and retry on the next sweep.
One token exchange, cursor read, query and cursor write plus eight sets of five requests
(transaction read, commit or rollback, device lookup and up to two pushes) cost at most
44 of 50 requests. Additional devices rely on the inbox. A backlog can delay reminders.

Only type and targetId go into the [FCM HTTP v1](https://firebase.google.com/docs/cloud-messaging/send/v1-api)
data payload. Android checks the signed-in user's membership and assignment again before
displaying a generic notification. Permission and token registration happen on opening Chores
in a live build. The debug build never requests an FCM token. The emulator cannot demonstrate
device push delivery. Delivery is best effort after the inbox write. A transport failure after
that write leaves the inbox item and is not automatically retried. Check free-tier limits
before increasing the test population.
