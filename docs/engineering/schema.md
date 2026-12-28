# Firestore Database Schema Specification

This document defines the complete Cloud Firestore database schema for Jiran, covering all core collections, subcollections, privacy subdocuments, and system configurations.

> **Infrastructure Note:** The project operates on free tier plans only (no paid Firebase Cloud Functions and no Firebase Storage). Server-side operations run on a **Cloudflare Worker** server `[DRAFT]`, external media assets (such as listing photos) use **Cloudinary Free** URLs `[DRAFT]`, and route/transit planning uses **openrouteservice** (walking and road) and **Prasarana GTFS timetables** (bus and rail) `[DRAFT]`. All unconfirmed tech stack choices are explicitly tagged as `[DRAFT]`.

---

## 1. Privacy Architecture & Stage-Based Visibility

Firestore Security Rules evaluate permissions on the **entire document**, not on individual fields. To protect user privacy in compliance with Malaysia's **Personal Data Protection Act 2010 (PDPA 2010)** and **NFR2**, sensitive data is strictly isolated into separate subcollections and subdocuments.

### Access baseline (UM only)

Only UM students may use Jiran (PRD FR1.1 and NFR2, decided 30 Oct 2026). Every read and write in every collection needs `request.auth.token.email_verified == true` and a `request.auth.token.email` on a UM domain, matched exactly (`siswa.um.edu.my` only: students, no staff mail, decided 30 Oct 2026; a postgraduate domain, if one exists, is still to confirm with UM). The rules below are checked on top of this baseline.

### Stage Visibility Matrix

| Stage | What is visible | What is NOT visible | Isolated Storage Path |
|---|---|---|---|
| **Match** | `initials`, `gender`, `faculty`, `year`, `lifestyleTags`, match `score`, `reasons` | Full legal name, photo, phone number, exact unit address, budget, email | `users/{uid}` (Public profile), `matches/{matchId}` |
| **Connection Request** | Match profile + short request message (`message` in `listingRequests` or `matches`) | Full name, photo, phone number, exact unit address | `matches/{matchId}`, `listingRequests/{listingId}_{requesterUid}` |
| **Connection** (Host accepts `listingRequests` for THAT listing, or pairwise `matches` connected) | Chat, `firstName`, exact unit address (for viewing with Host), `phoneNumber` (if opted in) | Profile photo | `listings/{listingId}/private/location`, `connections/{pairId}`, `users/{uid}/private/contact`, `users/{uid}/private/phone` |
| **Household** | Shared expenses, chores, rules, profile photo (`photoUrl`), exact unit address | Private contract check results | `users/{uid}/private/photo`, `users/{uid}/private/contact`, `users/{uid}/private/phone`, `users/{uid}/private/membership`, `households/{householdId}`, `listings/{listingId}/private/location` |

### Proof of Connection (Single Source of Truth)

When Rules read `users/{targetUid}/private/contact` they know only the two UIDs, not which listing the Connection came from, so they cannot build the path `listingRequests/{listingId}_{uid}` there. Every Connection, student to student or student to Host, is therefore also recorded as one `connections/{pairId}` document. Its ID is the two UIDs sorted and joined with `_`, so Rules can build it from `request.auth.uid` and `targetUid` without a query (`pairId = request.auth.uid < targetUid ? request.auth.uid + "_" + targetUid : targetUid + "_" + request.auth.uid`).

1. **Student and Host:** the Host sets `listingRequests/{listingId}_{requesterUid}` to `"accepted"` (only while the Listing is `active` and `expiresAt` is in the future, because accepting unlocks the exact address; rejecting is always allowed, Ary 8 Dec 2026), then a `connections/{pairId}` document is created with `source: "listingRequest"`. The `listingRequests` document stays the proof for the exact address, because the address document's path contains the `listingId`.
2. **Student and student:** one side is `"requested"` and the other `"accepted"` in `matches/{matchId}` (E6.4: the student who connects first requests, the other accepts), then a `connections/{pairId}` document is created with `source: "match"`.
3. **Active co-household members:** `users/{uid}/private/membership` document where `householdId` matches `households/{householdId}.memberUids`.

Contact and phone checks use `connections/{pairId}.status == "active"` for 1 and 2, in both directions, because the document is the same for both people.

### Rules Lookup Map

Firestore Security Rules cannot execute queries across collections; they can only evaluate permissions by reading specific documents at paths constructed directly from the request context (`request.auth.uid`, resource parameters, or document data). The table below specifies the target document path, lookup document path, and exact condition evaluated for each access rule.

| Access Rule / Data | Protected Target Document Path | Lookup Document Path(s) | Field Checked & Condition |
|---|---|---|---|
| **Timetable** | `users/{targetUid}/private/timetable` | `users/{targetUid}/private/membership`, `users/{request.auth.uid}/private/membership` | `request.auth.uid == targetUid` OR (`targetMembership.householdId != null` AND `targetMembership.householdId == requestMembership.householdId`) |
| **Photo** | `users/{targetUid}/private/photo` | `users/{targetUid}/private/membership`, `users/{request.auth.uid}/private/membership` | `request.auth.uid == targetUid` OR (`targetMembership.householdId != null` AND `targetMembership.householdId == requestMembership.householdId`) |
| **Contact (`firstName`)** | `users/{targetUid}/private/contact` | `connections/{pairId}` (`pairId` = the two UIDs sorted), `users/{targetUid}/private/membership`, `users/{request.auth.uid}/private/membership` | `request.auth.uid == targetUid` OR `connection.status == "active"` OR (`targetMembership.householdId != null` AND `targetMembership.householdId == requestMembership.householdId`) |
| **Phone (`phoneNumber`)** | `users/{targetUid}/private/phone` | `users/{targetUid}/private/profile`, `connections/{pairId}`, `users/{targetUid}/private/membership`, `users/{request.auth.uid}/private/membership` | `request.auth.uid == targetUid` OR (`targetProfile.privacy.showPhoneToConnections == true` AND (`connection.status == "active"` OR (`targetMembership.householdId != null` AND `targetMembership.householdId == requestMembership.householdId`))) |
| **Exact Address** | `listings/{listingId}/private/location` | `listings/{listingId}` (fields `ownerUid`, `status`), `listings/{listingId}/private/location` (field `residentUids`), `listingRequests/{listingId}_{request.auth.uid}` | (`request.auth.uid == listing.ownerUid` AND `listing.status != "closed"`) OR `request.auth.uid in location.residentUids` OR `listingRequest.status == "accepted"` |
| **Chat Channel & Messages** | `chats/{chatId}`, `chats/{chatId}/messages/{messageId}` | `chats/{chatId}` (field `participantUids`) | `request.auth.uid in chat.participantUids` |
| **Household Data** (Expenses, Chores, Rules) | `households/{householdId}`, `expenses/{expenseId}`, `chores/{choreId}` | `households/{householdId}` (field `memberUids`) | `request.auth.uid in household.memberUids` |

---

## 2. Collections Specification

> **Monetary Standardization Note:** All monetary values across all collections, subdocuments, and API contracts are stored in safe integer **sen** (MYR cents, e.g., 45000 = RM 450.00) to eliminate floating-point rounding errors in room price splits, expense calculations, and budget comparisons.

### 2.1 Collection: `users`
- **Source:** PRD Section 8 (`users` collection) and PRD Module 1 (FR1.1, FR1.2, FR1.3).
- **Purpose:** Primary student user profile. Stores non-sensitive public metadata accessible at Match/Request stage (`initials`, `faculty`, `year`, `lifestyleTags`).
- **Document ID:** `{uid}` (Firebase Auth UID).
- **Used by:** Module 1 (FR1.1, FR1.2, FR1.3), Module 3 (FR3.2), all modules.

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `uid` | string | Yes | Owner (on create) | Firebase Auth UID. `E1.3` |
| `initials` | string | Yes | Owner | Student initials for Match stage display (e.g., `"M.L."`). `FR1.3`, `E1.3` |
| `gender` | string | Yes | Owner | Required at profile creation: `"male"` or `"female"`. Public on profile for room and housemate filtering. `FR1.3`, `E1.3`, `Decided 31 Oct 2026` |
| `faculty` | string | Yes | Owner | UM Faculty (e.g., `"FSKTM"`, `"FBL"`). `FR1.3`, `E1.3` |
| `year` | number | Yes | Owner | Academic year 1–4, or 5 for a postgraduate (the Figma "Postgraduate" chip, 10 Nov 2026). `FR1.3`, `E1.3` |
| `lifestyleTags` | array<string> | Yes | Owner | Array of tags e.g. `["quiet", "non_smoker", "early_riser"]`. `FR1.3`, `E1.3` |
| `createdAt` | timestamp | Yes | Owner (on create) | Profile creation timestamp. `[PROPOSED]` |
| `updatedAt` | timestamp | Yes | Owner | Last update timestamp. `[PROPOSED]` |

#### Subcollection: `users/{uid}/private/profile`
- **Source:** PRD FR1.1 (UM email verification), FR1.3 (profile settings & privacy toggles), and PRD Section 5 (NFR2 Privacy).
- **Purpose:** Consolidated private user profile document. Stores student full legal name, room search budget (in integer `sen`), vehicle ownership, and privacy toggles. Readable strictly by the owner. Firebase Auth already stores and verifies the user's email address (`request.auth.token.email`), so the email is not duplicated in Firestore or exposed on the public user document. Only UM emails may register (PRD FR1.1, decided 30 Oct 2026), so Rules check the domain from the token for every access (see the access baseline in section 1).
- **Document ID:** `profile` (single document).
- **Access Rule:** Readable strictly by the owner (`uid == request.auth.uid`).

| Field Name | Type | Required | Who May Write | Notes |
|---|---|---|---|---|
| `fullName` | string | Yes | Owner | Full legal name for verifications/contracts. `[PROPOSED]` |
| `budgetMinSen` | number | Yes | Owner | Minimum monthly room budget in integer sen (e.g. 30000 = RM 300). `FR1.3` |
| `budgetMaxSen` | number | Yes | Owner | Maximum monthly room budget in integer sen (e.g. 60000 = RM 600). `FR1.3` |
| `hasCar` | boolean | Yes | Owner | Car ownership flag. `FR1.3` |
| `campusDaysPerWeek` | number | No (deprecated) | Owner | Deprecated by Ary, 11 Nov 2026: Android no longer requires or writes it. Existing values remain private and unused; no destructive deletion or Rules change. Compatibility is covered by local progress tests; live persistence not verified. |
| `homeAreaId` | string | No | Owner | Foreign key to `areas/{areaId}`. `E1.3` |
| `privacy` | map | Yes | Owner | `{ showPhoneToConnections: boolean, showBudgetToConnections: boolean, showPhotoToHouseholdOnly: boolean }`. The setup screen shows switches that mean "hidden" (all on by default), so the defaults are `false`, `false`, `true`. The Rules read only `showPhoneToConnections`; no screen shows the budget or photo to others yet. `FR1.3` |

#### Subcollection: `users/{uid}/private/contact`
- **Source:** PRD Section 5 Stage Table (Connection stage visibility) and PRD FR1.3.
- **Purpose:** Stores stage-accessible first name (`firstName`).
- **Document ID:** `contact` (single document).
- **Access Rule:** `firstName` is readable by accepted connections (through an active `connections` document, in both directions) and household members (`users/{uid}/private/membership`).

| Field Name | Type | Required | Who May Write | Notes |
|---|---|---|---|---|
| `firstName` | string | Yes | Owner | First name for chat and viewing stage. `PRD Stage Table` |

#### Subcollection: `users/{uid}/private/phone`
- **Source:** PRD Section 5 Stage Table (Connection stage opt-in phone) and PRD FR1.3.
- **Purpose:** Stores user's phone number for opt-in connection sharing.
- **Document ID:** `phone` (single document).
- **Access Rule:** Readable strictly by the owner (`uid == request.auth.uid`), and by users with an active `connections` document (in both directions) or in the same Household, ONLY when `privacy.showPhoneToConnections == true` (the rule reads `users/{uid}/private/profile` with `get()`).

| Field Name | Type | Required | Who May Write | Notes |
|---|---|---|---|---|
| `phoneNumber` | string | Yes | Owner | Phone number (opt-in share). `FR1.3`, `NFR2` |

#### Subcollection: `users/{uid}/private/membership`
- **Source:** PRD Section 5 Stage Table (Household stage permissions) and Security Rules lookup requirements.
- **Purpose:** Links user to their active household ID for Security Rules lookups without collection queries.
- **Document ID:** `membership` (single document).
- **Access Rule:** Readable strictly by the owner (`uid == request.auth.uid`). Written by the server, except an atomic solo Household creation may claim the owner pointer (E7.2). Note: Backend Firestore Security Rules evaluating `get()` on target membership documents still operate with rule evaluation privileges to verify household membership during cross-user permission checks.

| Field Name | Type | Required | Who May Write | Notes |
|---|---|---|---|---|
| `householdId` | string | No | Server / atomic solo creator | Active Household pointer. Solo creation atomically writes the new Household and this document. Replacement requires the old Household to be closed or the student removed by the server. No standalone client reassignment or deletion. |
| `updatedAt` | timestamp | Yes | Server / atomic solo creator | Server timestamp of membership update. |

#### Subcollection: `users/{uid}/private/timetable` (removed 10 Nov 2026)
- **Status:** the app no longer writes this document: Ary removed the class timetable from the product on 10 Nov 2026 (campus-day collection was also removed from the target product on 11 Nov 2026; existing code migration pending). The Security Rules for it are still in `backend/firestore.rules` and can be deleted with E7.2.
- **Source:** PRD FR1.3 (class timetable) and PRD Section 5 (NFR2 timetable privacy).
- **Purpose:** Stores exact weekly class timetable (building, exact start/end times). Isolated because timetable details reveal daily physical presence.
- **Document ID:** `timetable` (single document).
- **Access Rule:** Readable strictly by the owner or household members (`users/{uid}/private/membership`).

| Field Name | Type | Required | Who May Write | Notes |
|---|---|---|---|---|
| `entries` | array<map> | Yes | Owner | `[{ day: number (1..7, where 1=Mon, 7=Sun), start: string ("09:00"), end: string ("11:00"), building: string }]`. Stored as ISO weekday 1–7 to match `match.js`. `FR1.3`, `Decided 31 Oct 2026` |

#### Subcollection: `users/{uid}/private/photo`
- **Source:** PRD FR1.3 ("profile shows initials, not a photo, by default") and Section 5 Stage Table (Household stage photo access).
- **Purpose:** Stores profile photo Cloudinary URL `[DRAFT]`.
- **Document ID:** `photo` (single document).
- **Access Rule:** Readable strictly by the owner and household members (`users/{uid}/private/membership`).

| Field Name | Type | Required | Who May Write | Notes |
|---|---|---|---|---|
| `photoUrl` | string | No | Owner | Cloudinary image URL `[DRAFT]`. `[PROPOSED]` |

#### Subcollection: `users/{uid}/fcmTokens/{tokenId}`
- **Source:** PRD FR3.3, E5.4 (Notifications).
- **Purpose:** Stores private per-user FCM device registration tokens for push delivery; deleted on logout so signed-out devices no longer receive pushes.
- **Document ID:** `{tokenId}` (SHA-256 hex digest of the FCM token, matching `[A-Za-z0-9_.:-]{1,256}`).
- **Access Rule:** Readable, creatable, updatable, and deletable strictly by the owner (`isOwner(uid)`).

| Field Name | Type | Required | Who May Write | Notes |
|---|---|---|---|---|
| `token` | string | Yes | Owner | FCM device registration token (1–4096 chars). `E5.4` |
| `platform` | string | Yes | Owner | Device platform (`"android"`). `E5.4` |
| `updatedAt` | timestamp | Yes | Owner | Server timestamp of token registration/refresh. `E5.4` |
#### Subcollection: `users/{uid}/savedRooms/{roomId}`
- **Source:** PRD FR2.2, E3.1 (Saved rooms).
- **Purpose:** Stores a student's bookmarked vacant rooms for quick access on the Saved rooms screen.
- **Document ID:** `{roomId}` (matches `rooms/{roomId}`).
- **Access Rule:** Readable and writable strictly by the owner (`isOwner(uid)`).

| Field Name | Type | Required | Who May Write | Notes |
|---|---|---|---|---|
| `roomId` | string | Yes | Owner | Foreign key to `rooms/{roomId}`. `E3.1` |
| `listingId` | string | Yes | Owner | Foreign key to `listings/{listingId}`. `E3.1` |
| `savedAt` | timestamp | Yes | Owner | Server timestamp when saved. `E3.1` |

---

### 2.2 Collection: `areas`
- **Source:** PRD Section 8 (`areas` collection) and PRD Module 2 / 4 (FR2.2, FR4.1).
- **Purpose:** Pre-seeded geographic area reference data around UM for searching and route planning.
- **Document ID:** `{areaId}` (e.g., `"pantai_dalam"`, `"kerinchi"`, `"bangsar_south"`).
- **Used by:** Module 2 (FR2.2), Module 4 (FR4.1, FR4.2).

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `areaId` | string | Yes | Seed / Admin | Unique slug identifier. `PRD Section 8` |
| `name` | string | Yes | Seed / Admin | Area display name (e.g., "Pantai Dalam"). `FR2.2` |
| `lat` | number | Yes | Seed / Admin | Latitude of area center. `FR4.1` |
| `lng` | number | Yes | Seed / Admin | Longitude of area center. `FR4.1` |
| `nearestStations` | array<map> | Yes | Seed / Admin | `[{ stationName: string, mode: string ("LRT"/"MRT"/"Bus"), distanceMeters: number }]`. `FR4.1` |
| `coordinateSource` | string | Sample seed | Seed / Admin | `area_center_estimate` in E2.4: approximate area reference point, never a Unit location. |
| `stationDistanceBasis` | string | Sample seed | Seed / Admin | `straight_line_estimate` in E2.4: distances to selected reference stops, not walking routes or proof of globally nearest stations. |

---

### 2.3 Collection: `listings`
**E2.1 implementation (9 Nov 2026):** new Listings are private drafts, readable
only by their verified UM Host. Create the Listing and `private/location` in one
atomic commit. Client creation of active Listings and draft publication remain denied
to clients; only the Worker publishes, after the checks of E2.2 (`publish.js`). Query own Listings by `ownerUid`;
future public search must filter `status == active` and `expiresAt > now`. Drafts have no expiry timestamp.
Listing writes validate allowed fields, integer sen, coordinates, immutable
identity/creation time and server update time. Photo URLs must use the Listing's
Cloudinary path. Initial `residentUids` is `[ownerUid]`; since E5.3 the Host may append
one eligible person at a time. Live provider verification remains pending.

**E2.3 Subtask 3 (23 Nov 2026, prototype for review):** verified UM Hosts may edit
their published Listings without changing identity, creation time, sample flag or
coordinate provenance. Lifecycle writes change only `status`, `expiresAt` and
server `updatedAt`: active/expired/closed → active needs a changed expiry within
30 days ± 5 minutes of server request time (compatibility tolerance for the
client clock/network, not a different product duration); published → closed keeps
expiry unchanged; active → expired is allowed only at/after expiry. Draft → active
is still denied. Rules authorize closure but cannot query/count all vacant Rooms;
zero-vacancy detection remains in the repository/E5.3. Changes are local, not deployed.

- **Source:** PRD Section 8 (`listings` collection) and PRD Module 2 (FR2.1, FR2.2).
- **Purpose:** Property listings posted by student Hosts. Public document contains general property metadata and search attributes.
- **Document ID:** `{listingId}` (auto-generated ID).
- **Used by:** Module 2 (FR2.1, FR2.2), Module 4 (FR4.2).
- **Access Rule:** Readable by verified UM students. Writable only by the Host (`ownerUid == request.auth.uid`). On update, `ownerUid` cannot be modified (`request.resource.data.ownerUid == resource.data.ownerUid`).

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `listingId` | string | Yes | Host (on create) | Unique listing ID. `PRD Section 8` |
| `ownerUid` | string | Yes | Host (on create) | Firebase Auth UID of the Host. `FR2.1`, `E2.1` |
| `areaId` | string | Yes | Host | Foreign key to `areas/{areaId}`. `FR2.1`, `E2.1` |
| `buildingName` | string | Yes | Host | Building/Property name (picked via place search / Cloudflare Worker place search proxy `[DRAFT]`). `FR2.1`, `E2.1` |
| `buildingAddress` | string | Yes | Host | Street address of the Building, public so students know where it is (decided 11 Nov 2026, Ary). In the Rules (optional, up to 300 characters), the Worker (required) and the Post form since 11 Nov 2026; needs review by Gathan (E2.1 subtask 8). `[PROPOSED]` `FR2.1`, `E2.1` |
| `placeId` | string | No | Host | Optional place ID `[DRAFT]`. `FR2.1` |
| `coordinateSource` | string | Manual picker | Host on create | `area_center_estimate`: `lat`/`lng` describe the selected Area centre, not a verified Building. Immutable in current clients. Absent legacy values have unspecified provenance. Gathan approved 9 Nov 2026; FR2.1. |
| `lat` | number | Yes | Host | General latitude for commute calculations. `FR4.1` `[PROPOSED]` |
| `lng` | number | Yes | Host | General longitude for commute calculations. `FR4.1` `[PROPOSED]` |
| `totalRentSen` | number | Yes | Host | Total monthly rent for entire unit in integer sen (RM). Price Rule: sum of all room prices <= `totalRentSen`. `FR2.1`, `E2.1` |
| `depositSen` | number | Yes | Host | Deposit amount required in integer sen (RM). `FR2.1`, `E2.1` |
| `genderPref` | string | Yes | Host | Preference: `"male_only"`, `"female_only"`, `"any"`. `FR2.1`, `E2.1` |
| `amenities` | array<string> | Yes | Host | Amenities list e.g. `["wifi", "aircon", "washing_machine"]`. `FR2.1`, `E2.1` |
| `photoUrls` | array<string> | Yes | Host | Cloudinary image URLs `[DRAFT]`. `FR2.1`, `E2.1` |
| `isSample` | boolean | Yes | Host / Seed | True for fictional seed listings; app labels them as sample data. `[PROPOSED]`, `E2.4` |
| `status` | string | Yes | Host / Server | `"draft"` (Host-only; Gathan approved 9 Nov 2026), `"active"`, `"closed"`, `"expired"`. E2.2 owns publication, E2.3 later lifecycle. |
| `activeHouseholdId` | string \| null | No | Server | Active Household ID linked to this Listing (set atomically on move-in Household creation). Immutable to clients. `FR5.1`, `E7.2` |
| `createdAt` | timestamp | Yes | Host (on create) | Creation timestamp. `E2.1` |
| `updatedAt` | timestamp | Yes | Host | Last update timestamp. `[PROPOSED]` |
| `expiresAt` | timestamp | Published only | Host / Server | Absent for drafts; 30 days from publication/renewal. E2.2/E2.3. |

#### Subcollection: `listings/{listingId}/private/location`
- **Source:** PRD Section 5 (NFR2 Privacy) and PRD Section 5 Stage Table (Connection stage).
- **Purpose:** Stores exact street address, unit number, and active resident UIDs. Isolated so public search cannot expose exact locations prior to an accepted connection.
- **Document ID:** `location` (single document).
- **Access Rule:** Readable by the Listing Host (`ownerUid`) unless the Listing is closed, by residents in `residentUids`, or by users whose request for THAT listing the Host has accepted (`listingRequests/{listingId}_{requesterUid}` status == `"accepted"`). Everyone else sees only building name and area.

| Field Name | Type | Required | Who May Write | Notes |
|---|---|---|---|---|
| `exactAddress` | string | Yes | Host | The exact Unit: block, floor and door number (e.g. "A-12-03"). Since 11 Nov 2026 the Building's street address is the public `buildingAddress`. `NFR2`, `E2.1` |
| `residentUids` | array<string> | Yes | Host / Server | Array of Auth UIDs of residents of this listing unit (including the Host), at most 10. The Host may append one eligible person at a time when marking a Room occupied (same condition as `rooms.occupiedByUid`); Household leave removes the leaver atomically on the server (E7.4). `NFR2` |

---

### 2.4 Collection: `listingRequests` `[PROPOSED]`
- **Source:** `[PROPOSED]` (Needs Ary's confirmation for E4.3 / E5.1).
- **Purpose:** Stores listing-specific connection requests sent to a Host to request a viewing and unlock exact address. Proves Connection between applicant and Host when status is `"accepted"`.
- **Document ID:** `{listingId}_{requesterUid}` (deterministic ID combining `listingId` and applicant's Auth UID).
- **Used by:** Module 3 (FR3.3), Module 2 (FR2.1).
- **Access Rule:** Requester (`request.auth.uid == requesterUid`) may only create a request with `status == "pending"`, and may cancel it (`status == "cancelled"`). On create, `hostUid` must equal `listings/{listingId}.ownerUid` and must not equal `request.auth.uid` (preventing self-acceptance to unlock private address). Only the Host (`request.auth.uid == hostUid`) may set `status` to `"accepted"` or `"rejected"`.

**E2.3 request validation (23 Nov 2026, prototype for review):** the exact fields
below are required, with no extras. IDs must match the deterministic document
path; `hostUid` must match the current parent owner and differ from the requester.
The non-empty message is bounded at 1,000 characters (operational input bound).
Creation requires a currently active, unexpired Listing and server creation/update
timestamps. Only pending → accepted/rejected (Host) or pending → cancelled
(requester) is permitted; only status and server update time may change.
Accepted/rejected/cancelled are terminal in this flow. Stale-Host or orphan
requests fail closed on update; E7.4 must migrate requests during Host transfer.
Existing pending requests may be decided after Listing expiry/closure. Reads stay
participant-only; acceptance unlocks that Listing's address but does not create a
Worker-owned Connection document.

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `requestId` | string | Yes | Requester (on create) | Deterministic ID `{listingId}_{requesterUid}`. `[PROPOSED]` |
| `listingId` | string | Yes | Requester (on create) | Foreign key to `listings/{listingId}`. `[PROPOSED]` |
| `hostUid` | string | Yes | Requester (on create) | Auth UID of listing Host. Must equal `listings/{listingId}.ownerUid` and must not equal `requesterUid`. `[PROPOSED]` |
| `requesterUid` | string | Yes | Requester (on create) | Auth UID of applicant (`request.auth.uid`). `[PROPOSED]` |
| `message` | string | Yes | Requester | Short introduction message sent with the viewing request. `FR3.3` `[PROPOSED]` |
| `status` | string | Yes | Host / Requester | Status: `"pending"`, `"accepted"`, `"rejected"`, `"cancelled"`. Requester creates as `"pending"` or sets `"cancelled"`; Host sets `"accepted"` or `"rejected"`. `FR3.3` `[PROPOSED]` |
| `createdAt` | timestamp | Yes | Requester (on create) | Creation timestamp. `[PROPOSED]` |
| `updatedAt` | timestamp | Yes | Host / Requester | Last status change timestamp. `[PROPOSED]` |

---

### 2.4.1 Collection: `connections` `[PROPOSED]`
- **Source:** `[PROPOSED]` (Needs Ary's confirmation). Rules cannot find the listing from a user's contact document, so one document per pair of people is the proof of a Connection (see Proof of Connection in section 1).
- **Purpose:** Records that two people are connected: a student and a Host after the Host accepted a request, or two students after both accepted a Match. Opens `contact`, `phone` and chat for both.
- **Document ID:** `{pairId}` (the two Auth UIDs sorted alphabetically and joined with `_`, as in `matchId`).
- **Used by:** Module 3 (FR3.3), Module 2 (FR2.1).
- **Access Rule:** Readable only by the two people in it (`request.auth.uid == uidA || request.auth.uid == uidB`). Either person may set `status` to `"ended"`; nobody else may change it.

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `pairId` | string | Yes | On create | Same as the document ID. `[PROPOSED]` |
| `uidA` | string | Yes | On create | The smaller UID of the two. `[PROPOSED]` |
| `uidB` | string | Yes | On create | The larger UID of the two. `[PROPOSED]` |
| `source` | string | Yes | On create | `"listingRequest"` or `"match"`. `FR3.3` |
| `listingId` | string | No | On create | Set when `source == "listingRequest"`. `FR3.3` |
| `hostUid` | string | No | On create | Set when `source == "listingRequest"`; must equal `listings/{listingId}.ownerUid`. `FR3.3` |
| `status` | string | Yes | On create / either person | `"active"` or `"ended"`. `FR3.3` |
| `createdAt` | timestamp | Yes | On create | Creation timestamp. `[PROPOSED]` |
| `endedAt` | timestamp | No | Either person | Set once, with the server's time, when `status` becomes `"ended"`; starts the chat retention period in section 3. `[PROPOSED]` |

> **Worker-Created (ADR-0007, Accepted 31 Oct 2026):** Only the Cloudflare Worker creates `connections` documents with admin access after verifying that the Host accepted the listing request or that both match statuses are accepted. Client-side `create` and `delete` are denied by Security Rules. Clients may only update `status` to `"ended"` and `endedAt` to close the connection.

---

### 2.5 Collection: `rooms`
- **Source:** PRD Section 8 (`rooms` collection) and PRD Module 2 (FR2.1, FR2.2).
- **Purpose:** Individual rooms within a posted listing. Room search operates on vacant room cards.
- **Document ID:** `{roomId}` (auto-generated ID).
- **Used by:** Module 2 (FR2.1, FR2.2), Module 4 (FR4.2).
- **Access Rule:** Same visibility as the parent Listing: Rooms of a draft are readable only by its Host; Rooms of an active, closed or expired Listing by verified UM students. The named occupant may also query their Room by `occupiedByUid` and write `movedInAt` once (E5.3). Otherwise writable only by the Host of the associated listing (`isListingHost(listingId)`), with field checks (`validRoom`, 21 Nov 2026): exact fields, type and status values, `priceSen` an integer from 0 to the Unit's `totalRentSen`, `occupiedByUid` only on an occupied Room, `listingId` and `createdAt` unchanged on update, `updatedAt` = request time. The sum over all Rooms is not checked by Rules (section 5).

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `roomId` | string | Yes | Host (on create) | Unique room ID. `PRD Section 8` |
| `listingId` | string | Yes | Host (on create) | Foreign key to `listings/{listingId}`. `FR2.1`, `E2.2` |
| `type` | string | Yes | Host | Room type: `"master"`, `"medium"`, `"small"`. `FR2.1`, `E2.2` |
| `priceSen` | number | Yes | Host | Monthly room rent price in integer sen (RM). Price Rule: sum of all room prices for listing <= `listings.totalRentSen`. `FR2.1`, `E2.2` |
| `status` | string | Yes | Host | Room status: `"vacant"`, `"occupied"`. `FR2.1`, `E2.3` |
| `occupiedByUid` | string | No | Host | Auth UID of the person the Host named (E5.3). Only the Host, or a person with an active Connection with the Host, or with an accepted request for this Listing while no Connection document exists yet; never on a draft. Absent when the occupant has no Jiran account. |
| `movedInAt` | timestamp | No | Named occupant only | E5.3 move-in confirmation, server time, written once by `occupiedByUid`. The Host cannot write or keep it for another person; it goes away when the Room changes occupant. **Household membership needs `status = 'occupied'`, `occupiedByUid` and `movedInAt` together** (E7.2, server). |
| `createdAt` | timestamp | Yes | Host (on create) | Creation timestamp. `[PROPOSED]` |
| `updatedAt` | timestamp | Yes | Host | Last update timestamp. `[PROPOSED]` |

---

### 2.6 Collection: `reviews` — removed

Removed on 11 Nov 2026 (Ary): the area page and building reviews (old FR2.3, E9.4) were dropped because their data only exists once the app has residents. The old FR2.4 (Evaluate unit) is now FR2.3. The `reviews` collection and the `areas.rentLowSen` / `rentHighSen` fields are not part of the schema; the section number is kept so the others stay stable.

---

### 2.7 Collection: `matchProfiles`
- **Source:** PRD Section 8 (`matchProfiles` collection) and PRD Module 3 (FR3.1). Aligned with `backend/functions/src/match.js`.
- **Purpose:** Roommate compatibility questionnaire answers using 7 standardized factors (`sleep`, `cleanliness`, `noise`, `cooking`, `smoking`, `pets`, `budget`).
- **Document ID:** `{uid}` (Firebase Auth UID).
- **Used by:** Module 3 (FR3.1, FR3.2).
- **Access Rule (E6.1, 14 Dec 2026):** readable and writable only by its owner; the server reads every profile with admin access to compute scores. Writes hold exactly `uid`, `answers` and `updatedAt` (= request time). Any answer may be missing (a draft); a present answer must be in range (sleep 0 to 1439, cleanliness / noise / cooking 0 to 4, smoking and pets yes/no, budget `minSen` 0 or more and not above `maxSen`, `maxSen` above 0). The app maps the three sleep choices to 22:30 (1350), 00:00 (0) and 02:00 (120).

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `uid` | string | Yes | Owner | Firebase Auth UID. `PRD Section 8` |
| `answers` | map | Yes | Owner | Map of 7 standardized factors: `{ sleep: number (minutes after midnight 0..1439), cleanliness: number (0..4), noise: number (0..4), cooking: number (0..4), smoking: boolean, pets: boolean, budget: { minSen: number, maxSen: number } }`. `FR3.1`, `E6.1` |
| `updatedAt` | timestamp | Yes | Owner | Last update timestamp. `PRD Section 8` |

---

### 2.8 Collection: `matches`
- **Source:** PRD Section 8 (`matches` collection) and PRD Module 3 (FR3.2, FR3.3). Aligned with `backend/functions/src/match.js` and `docs/engineering/api-contracts.md`.
- **Purpose:** Pairwise compatibility score, factor similarities, AI/rule match reasons, and Connection request status. Proves Connection between roommate matches when `status == "connected"`.
- **Document ID:** `{matchId}` (Alphabetically sorted `"{uidA}_{uidB}"`).

> **Deterministic Document ID Note:** The document ID `{matchId}` is constructed by sorting the two participant Firebase Auth UIDs lexicographically/alphabetically (`uidA < uidB ? "${uidA}_${uidB}" : "${uidB}_${uidA}"`). This ensures a deterministic path for Security Rules lookups via `get()` without querying collections.

- **Used by:** Module 3 (FR3.2, FR3.3).

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `matchId` | string | Yes | Server / User | Unique pairwise ID (`"{uidA}_{uidB}"`). `PRD Section 8` |
| `uidA` | string | Yes | Server / User | First user Auth UID. `FR3.2`, `E6.2` |
| `uidB` | string | Yes | Server / User | Second user Auth UID. `FR3.2`, `E6.2` |
| `status` | string | Yes | Server | Combined state: `"match"`, `"requested"`, `"connected"`, `"rejected"`. `[PROPOSED]` |
| `scoreBasisPoints` | number | Yes | Server | Deterministic weighted compatibility basis points (0–10000). Stored in whole percent (multiples of 100); absent when an answer is missing. Server-written. `FR3.2` |
| `score` | number | Yes | Server | Compatibility score percentage (0.00–100.00, derived: `scoreBasisPoints / 100`). Server-written. `FR3.2` |
| `formulaVersion` | string | Yes | Server | Formula version string (e.g. `"normalized-v1"`). `FR3.2` |
| `weightVersion` | string | Yes | Server | Weight version string (e.g. `"synthetic-v1"` or `"draft-v1"`). `FR3.2` |
| `factors` | array<map> | Yes | Server | `[{ factor: string, weightBasisPoints: number }]` for all 7 factors. The similarity of one answer is not stored: it would show how the other student answered (E6.2). `FR3.2` |
| `reasons` | array<map> | Yes | Server | Deterministic rule reason codes: `[{ factor: string, code: string ("similar"/"different"/"partial_overlap") }]`. `FR3.2` |
| `aiReasons` | array<string> | No | Server | AI-generated explanation strings (if AI call succeeded). `FR3.2` |
| `aiGenerated` | boolean | Yes | Server | `true` if `aiReasons` are AI-generated; `false` if rule fallback was used. `FR3.2`, `FR6.3` |
| `fallbackUsed` | boolean | Yes | Server | `true` if rule-generated fallback reasons were used. `FR3.2` |
| `statusA` | string | Yes | User A | User A side: `"none"`, `"requested"`, `"accepted"`, `"rejected"`. Rules (E6.4): `"requested"` only from `"none"` while the other side is `"none"`; `"accepted"` only from `"none"` when the other side is `"requested"`; `"rejected"` (Pass, decline or withdraw) only from `"none"` or `"requested"` while the other side has not accepted. Nothing reopens. `FR3.3`, `E5.1`, `E6.4` |
| `statusB` | string | Yes | User B | User B side, same rules as `statusA`. `FR3.3`, `E5.1`, `E6.4` |
| `messageA` | string | No | User A | Request message, 1 to 300 characters, written only together with `statusA: "requested"`. `FR3.3`, `E6.4` |
| `messageB` | string | No | User B | Request message, 1 to 300 characters, written only together with `statusB: "requested"`. `FR3.3`, `E6.4` |
| `createdAt` | timestamp | Yes | Server / User | Creation timestamp. `PRD Section 8` |
| `updatedAt` | timestamp | Yes | Server / User | Last state change timestamp. `[PROPOSED]` |

---

### 2.9 Collection: `groups`
- **Source:** PRD Section 8 (`groups` collection) and PRD Module 3 (FR3.3) / Module 2 (FR2.3).
- **Purpose:** Group of 2 to 8 students (the creator sets the maximum) forming a rental group to rent a whole unit together. Created by one student; others join with a code or link and the creator accepts them (Ary, 12 Nov 2026).
- **Document ID:** `{groupId}` (auto-generated ID).
- **Used by:** Module 3 (FR3.3), Module 2 (FR2.3).

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `groupId` | string | Yes | Member (on create) | Unique group ID. `PRD Section 8` |
| `memberUids` | array<string> | Yes | Creator | Starts as `[createdByUid]`; the creator accepts or declines join requests and is the only client allowed to change the roster. A student's first Group membership is not client-added at creation. At most `maxMembers`; 2 or more to confirm. `FR3.3`, `E9.2` |
| `targetListingId` | string | No | Member | Foreign key to `listings/{listingId}` if targeting a Jiran listing. `FR3.3` |
| `targetEvalId` | string | No | Member | Foreign key to `unitEvaluations/{evalId}` if targeting an evaluated unit; the Rules require that it exists when it is set. `[PROPOSED]` |
| `maxMembers` | number | Yes | Creator | Maximum group size, integer 2 to 8, never below the current number of members. Replaces `spots`. `FR3.3`, `E9.2` `[PROPOSED]` |
| `createdByUid` | string | Yes | Creator (on create) | Immutable client-side. The creator, who accepts or declines join requests and alone may change `memberUids`. `E9.2` `[PROPOSED]` |
| `name` | string | No | Creator | Optional group name, up to 60 characters. `[PROPOSED]` |
| `inviteCode` | string | Yes | Server | 6-character code that lets a student send a join request. Not readable by non-members; checked by the server. `[PROPOSED]` |
| `inviteExpiresAt` | timestamp | Yes | Server | The code is valid for 7 days; the creator can make a new one. A Group of one is dissolved when the code expires unused. `[PROPOSED]` |
| `joinRequests` | array<map> | No | Server | `[{ uid: string, requestedAt: timestamp }]`, set by the server when a student sends the code; the creator accepts or declines. `[PROPOSED]` |
| `roomSplit` | array<map> | Yes | Member | `[{ memberUid: string, roomType: string, priceSen: number }]`. Sum must equal unit total rent in sen. `FR3.3`, `E9.2` |
| `splitOption` | string | Yes | Member | Option: `"equal"`, `"room_type"`, `"custom"`. `FR3.3`, `E9.2` |
| `memberStatus` | array<map> | Yes | Member | `[{ uid: string, status: string ("in"/"not_sure"/"needs_changes"), note: string }]`. `FR3.3`, `E9.2` |
| `checklist` | map | Yes | Member | Decision checklist e.g. `{ contractChecked: boolean, depositDiscussed: boolean, signerUid: string }`. `FR3.3`, `E9.2` |
| `acceptedBy` | array<string> | Yes | Member | Array of member UIDs who accepted the room price split. Reset when any price changes. `FR3.3` |
| `status` | string | Yes | Member | Group state: `"forming"`, `"confirmed"`, `"dissolved"`. `FR3.3` |
| `createdAt` | timestamp | Yes | Member (on create) | Creation timestamp. `[PROPOSED]` |
| `updatedAt` | timestamp | Yes | Member | Last update timestamp. `[PROPOSED]` |

---

### 2.10 Collection: `unitEvaluations`
- **Source:** PRD Section 8 (`unitEvaluations` collection) and PRD Module 2 (FR2.3).
- **Purpose:** Private evaluation of any unit (internal or external) by an individual student or a group.
- **Document ID:** `{evalId}` (auto-generated ID).
- **Used by:** Module 2 (FR2.3), Module 3 (FR3.3).

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `evalId` | string | Yes | Creator (on create) | Unique evaluation ID. `PRD Section 8` |
| `createdByUid` | string | Yes | Creator (on create) | Auth UID of creator. `[PROPOSED]` |
| `groupId` | string | No | Creator / Member | Foreign key to `groups/{groupId}` if attached to a group. Its members may read it only while the Group has it as `targetEvalId` and is not dissolved. `FR2.3`, `E9.1` |
| `buildingName` | string | Yes | Creator | Building name (picked via place search / Cloudflare Worker place search proxy `[DRAFT]`). `FR2.3`, `E9.1` |
| `areaId` | string | No | Creator | Foreign key to `areas/{areaId}`. `FR2.3` |
| `lat` | number | Yes | Creator | Latitude for commute calculation. `FR2.3` |
| `lng` | number | Yes | Creator | Longitude for commute calculation. `FR2.3` |
| `referenceUrl` | string | No | Creator | Text note typed by user (e.g., PropertyGuru note; never fetched by server). `FR2.3` |
| `totalRentSen` | number | Yes | Creator | Total monthly unit rent in integer sen (RM). `FR2.3`, `E9.1` |
| `depositSen` | number | No | Creator | Deposit amount in integer sen (RM). `FR2.3`, `E9.1` |
| `rooms` | array<map> | Yes | Creator | `[{ type: string ("master"/"medium"/"small"), priceSen: number, assignedUid?: string }]`. `assignedUid` may be absent, null, or empty until assigned; each non-empty UID may occur once. Sum must equal `totalRentSen`. `FR2.3`, `E9.1` |
| `createdAt` | timestamp | Yes | Creator (on create) | Creation timestamp. `PRD Section 8` |
| `expiresAt` | timestamp | Yes | Creator / Server | Auto-deletion timestamp (90 days if not attached to a Group). `PRD Section 8` `[PROPOSED]` |

---

### 2.11 Collection: `households`
- **Source:** PRD Section 8 (`households` collection) and PRD Module 5 (FR5.1, FR5.2, FR5.3).
- **Purpose:** Active shared household created when a group tenancy starts, created directly by students who already live together, or joined via invite code. Proves Connection between active co-residents.
- **Document ID:** `{householdId}` (auto-generated ID).
- **Used by:** Module 5 (FR5.1, FR5.2, FR5.3).

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `householdId` | string | Yes | Member (on create) | Unique household ID. `PRD Section 8` |
| `memberUids` | array<string> | Yes | Solo creator / Server | 1-8 distinct student UIDs; solo create is exactly `[auth.uid]`. Later roster changes are server-only. Frozen on closure for retained reads. `FR5.1`, `E7.2` |
| `hostUid` | string \| null | Yes | Solo creator / Server | Designated Host; creator for standalone Household, or `null` after Host leaves with no successor. Later client Host changes denied. |
| `name` | string | No | Member | Unit name typed by the creator when the Household is created directly (up to 100 characters). `FR5.1` `[PROPOSED]`, 11 Nov 2026 |
| `areaId` | string | No | Member | Optional area, only for the commute to the faculty in the Unit tab. `FR5.1` `[PROPOSED]`, 11 Nov 2026 |
| `listingId` | string | No | Member | Associated listing ID (if converted from a Jiran listing). `PRD Section 8` |
| `roomPrices` | map<uid, number> | No | Server | Accepted Room price in sen per member when a Group became this Household; the default for the "Room price" split. Immutable to clients. `FR5.1`, `E7.2` `[PROPOSED]` |
| `inviteCode` | string | Yes | Solo creator / Server | Six uppercase letters/digits generated securely. Immutable to clients. Initial validity is 7 days from `inviteCodeCreatedAt` (or `createdAt`); redemption/renewal are server-only. |
| `inviteCodeCreatedAt` | timestamp | No | Server | Server timestamp when the current `inviteCode` was generated or renewed (7-day TTL). Immutable to clients. `FR5.1`, `E7.2` |
| `rules` | array<map> | Yes | Server until FR5.3 | `[{ text: string, acceptedBy: array<string> }]`. Solo create initializes `[]`. Future editing must reset acceptance; client mutation currently denied. `FR5.3`, `E7.2` |
| `status` | string | Yes | Host / Server | Status: `"active"`, `"closed"`. Only the Host closes from the app (tenancy ends); the server closes when the last member leaves (Ary, 8 Dec 2026). `FR5.1` |
| `closedAt` | timestamp | Closed only | Host / Server | Server timestamp on active-to-closed transition; absent while active, immutable once closed. Six UTC calendar months retention (month-end clamped). |
| `createdAt` | timestamp | Yes | Member (on create) | Creation timestamp. `PRD Section 8` |
| `updatedAt` | timestamp | Yes | Member | Last update timestamp. `[PROPOSED]` |

---

#### E7.2 write and retention contract (6 December 2026; needs human review)

- Standalone creation requires `name` (1-100 characters), optional nonempty `areaId`, no `listingId`, `hostUid == auth.uid`, `memberUids == [auth.uid]`, `rules == []`, and server `createdAt` / `updatedAt`. Atomically claim `users/{uid}/private/membership`; either write alone is denied. Concurrent creates cannot both claim membership.
- Roster/Host, identity, invite code and `createdAt` are immutable to clients. Members can update name/area; only the Host can close (Ary, 8 Dec 2026). Rule editing/acceptance stays locked until FR5.3 has its validated protocol; no trusted client `acceptedBy` writes.
- Closure preserves the roster for retained reads. All client writes to the parent, linked expenses/chores and nested documents are denied. Private co-resident sharing requires an active Household and both UIDs in its roster, not just matching pointers.
- `expenses` and `chores` remain **top-level collections**, queried by `householdId == id`. Immutable IDs, `householdId` and `createdAt`; member CRUD while active; no reparenting. Unknown fields denied.
- Expense descriptions/chore tasks: 1-200 characters. Amount: positive safe integer sen; 1-8 distinct splits, nonnegative integer shares, exact sum. Payer/splits reference current members on financial edits. A non-account occupant split includes its actual `roomId`; Rules require that Room to be occupied, belong to the Household's Listing, and have no `occupiedByUid`. Each Room can appear only once in an expense. Unchanged split entries are not revalidated on an edit, but list size and the exact share sum are still checked. Settled-only edits preserve historical splits after someone leaves. Rotations: 1-8 distinct current members, `currentUid` in rotation; `daily`/`weekly`/`biweekly`; server `updatedAt`.
- On Household leave, the server atomically removes the leaver from `listings/{listingId}/private/location.residentUids`, cancels their accepted request for that Listing, and vacates their Room. A Host handover transfers `listings.ownerUid` only when the departing Host owns the Listing. The server closes a linked Listing on final-member departure or Host departure without a successor only when the departing Host owns it; a tenant Host leaving does not alter a different owner's Listing. An active Listing owner retains exact-address access until ownership changes or the Listing closes.
- Dafi's admin flow must transactionally enforce one active Household for **every** joining/Group member, maintain pointers, and never mutate closed records. Admin bypasses Rules. Code redemption requires an unambiguous active code, age <7 days, and rate limiting; client code queries are denied.

#### Subcollection: `households/{householdId}/balanceHistory/{uid}`

Approved by Gathan in this chat on 6 December 2026. Server-written snapshot, readable **only by that verified UM student** while the parent exists. No other member's identity, expenses or balance. Clients cannot create, edit or delete snapshots; leaving does not revoke own snapshot access.

| Field | Type | Writer | Meaning |
|---|---|---|---|
| `balanceSen` | safe signed integer | Server | Student's deterministic E7.1 net balance at departure; positive = owed to student, negative = student owes. |
| `capturedAt` | timestamp | Server | Snapshot time. |

The Worker leave workflow captures this snapshot atomically with roster removal using E7.1's balance calculation. It also vacates the leaving member's Room, removes their UID from private Listing residents, and cancels their accepted Listing request. Listing ownership is transferred on Host handover, or the Listing is closed on final-member/Host departure, only when the departing UID is its `ownerUid`. Firestore update-time preconditions make the Household, Listing, address-resident list, Room, accepted request and balance snapshot writes atomic. Cleanup deletes the nested tree, including snapshots, after retention.

### 2.12 Collection: `expenses`
- **Source:** PRD Section 8 (`expenses` collection) and PRD Module 5 (FR5.1).
- **Purpose:** Shared household expenses and debt tracking in integer sen.
- **Document ID:** `{expenseId}` (auto-generated ID).
- **Used by:** Module 5 (FR5.1).

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `expenseId` | string | Yes | Member (on create) | Unique expense ID. `PRD Section 8` |
| `householdId` | string | Yes | Member (on create) | Foreign key to `households/{householdId}`. `FR5.1`, `E7.1` |
| `description` | string | Yes | Member | Expense title (e.g., "Electricity Bill"). `FR5.1`, `E7.1` |
| `amountSen` | number | Yes | Member | Total expense amount in integer MYR sen (RM). `FR5.1`, `E7.1` |
| `paidByUid` | string | Yes | Member | Auth UID of member who paid. `FR5.1`, `E7.1` |
| `splitAmong` | array<map> | Yes | Member | `[{ uid: string, shareSen: number, roomId?: string \| null }]`. A non-account UID is `occupant_<roomType>__<roomId>` and carries the matching `roomId`; Rules require that Room to be occupied, belong to the Household's Listing, and have no `occupiedByUid`. The UI numbers repeated anonymous room-type labels (for example, “Small 2”) from the stable room-ID ordering; the UID remains tied to the Room. Member entries omit `roomId` or store `null`. Sum of `shareSen` must equal `amountSen`. `FR5.1`, `E7.1` |
| `date` | timestamp | Yes | Member | Expense date. `FR5.1`, `E7.1` |
| `settled` | boolean | Yes | Member | True when marked settled across all members. `FR5.1`, `E7.1` |
| `createdAt` | timestamp | Yes | Member (on create) | Creation timestamp. `[PROPOSED]` |

---

### 2.13 Collection: `chores`
- **Source:** PRD Section 8 (`chores` collection) and PRD Module 5 (FR5.2).
- **Purpose:** Household recurring chore assignments and rotation schedules.
- **Document ID:** `{choreId}` (auto-generated ID).
- **Used by:** Module 5 (FR5.2).

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `choreId` | string | Yes | Member (on create) | Unique chore ID. `PRD Section 8` |
| `householdId` | string | Yes | Member (on create) | Foreign key to `households/{householdId}`. `FR5.2`, `E7.2` |
| `task` | string | Yes | Member | Chore name (e.g., "Kitchen Cleaning"). `FR5.2`, `E7.2` |
| `frequency` | string | Yes | Member | Frequency: `"daily"`, `"weekly"`, `"biweekly"`. `FR5.2`, `E7.2` |
| `rotation` | array<string> | Yes | Member | Ordered array of member Auth UIDs in rotation. `FR5.2`, `E7.2` |
| `currentUid` | string | Yes | Member | Auth UID of member currently assigned. `FR5.2`, `E7.2` |
| `dueDate` | timestamp | Until archived | Member while active | Next due timestamp. Required on every client write. `FR5.2`, `E7.2` |
| `closedDueDate` | timestamp | Once archived | Worker only | On a closed Household the reminder transaction moves dueDate here to preserve history outside the due query. `E7.5` |
| `done` | boolean | Yes | Member | Marked done flag. `FR5.2`, `E7.2` |
| `createdAt` | timestamp | Yes | Member (on create) | Creation timestamp. `[PROPOSED]` |
| `updatedAt` | timestamp | Yes | Member | Last update timestamp. `[PROPOSED]` |

---

### 2.14 Collection: `contractChecks`
- **Source:** PRD Section 8 (`contractChecks` collection) and PRD Module 6 (FR6.2, FR6.3).
- **Purpose:** Private tenancy agreement check metadata, AI summary, and clause risk flags. Uploaded contract files (PDF or photo) are sent directly to the check service (Cloudflare Worker), processed ephemerally in memory, and **NOT retained** on disk, database, or storage.
- **Document ID:** `{checkId}` (auto-generated ID).
- **Used by:** Module 6 (FR6.2, FR6.3).

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `checkId` | string | Yes | Server | Unique contract check ID. `PRD Section 8` |
| `uid` | string | Yes | Server | Auth UID of uploader. Accessible strictly by owner (`uid == request.auth.uid`). `FR6.2`, `NFR2` |
| `summary` | string | Yes | Server | AI-generated plain-language summary. Server-written. `FR6.2`, `E8.3` |
| `flags` | array<map> | Yes | Server | `[{ level: string ("red_flag"/"check"/"ok"), clause: string, text: string }]`. Server-written. `FR6.2` |
| `aiGenerated` | boolean | Yes | Server | `true`. Always flagged as AI-generated per FR6.3. `FR6.3` |
| `createdAt` | timestamp | Yes | Server | Check submission timestamp. `PRD Section 8` |
| `deleteAfter` | timestamp | Yes | Server | Auto-deletion timestamp: 30 days from creation; the nightly Worker run deletes it (`scheduled.js`). `FR6.2`, `PRD Section 8` |

---

### 2.15 Collection: `chats` `[PROPOSED]`
- **Source:** `[PROPOSED]` (Addresses PRD Open Question 5: "A store for chat is still missing").
- **Purpose:** Private messaging channels between connected users or Host/applicant pairs.
- **Document ID:** `{pairId}`, the same ID as `connections/{pairId}` (the two UIDs sorted and joined with `_`); one chat per Connection (E5.2, 16 Dec 2026).
- **Used by:** Module 3 (FR3.3), Module 6 (FR6.2).
- **Access Rule:** Readable strictly by the two people named in the ID and `participantUids`. Creation is permitted strictly for exactly two participants who have an active Connection (`connections/{pairId}` with status `"active"`), with only `chatId`, `participantUids`, `createdAt` and `lastMessageAt` (server times). Strangers without an active Connection cannot create a chat channel. Sending moves only `lastMessageAt`, and only while the Connection is active; after it ends the chat is read-only.

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `chatId` | string | Yes | Participant | Unique chat channel ID. `E5.2` `[PROPOSED]` |
| `participantUids` | array<string> | Yes | Participant | UIDs of the two chat participants. `FR3.3`, `E5.2` `[PROPOSED]` |
| `createdAt` | timestamp | Yes | Participant | Channel creation timestamp. `E5.2` `[PROPOSED]` |
| `lastMessageAt` | timestamp | Yes | Participant | Timestamp of latest message. `E5.2` `[PROPOSED]` |

#### Subcollection: `chats/{chatId}/messages`
- **Source:** `[PROPOSED]` (PRD FR3.3 / FR6.2 chat messaging).
- **Purpose:** Chat messages between connected users.

| Field Name | Type | Required | Who May Write | Notes |
|---|---|---|---|---|
| `messageId` | string | Yes | Sender (on create) | Unique message ID. `E5.2` `[PROPOSED]` |
| `senderUid` | string | Yes | Sender (on create) | Auth UID of sender. `E5.2` `[PROPOSED]` |
| `kind` | string | Yes | Sender (on create) | `"text"`, `"photo"`, `"viewing"` or `"viewingAccepted"`. `E5.2` |
| `text` | string | Yes | Sender | Up to 2000 characters; 1 or more (trimmed) for `text`, empty for the viewing kinds. `E5.2` |
| `attachmentType` | string | Yes | Sender | `"photo"` for a photo, else `"none"`. Contract files are processed ephemerally from local file selection and never stored as chat attachments. `FR6.2` |
| `attachmentUrl` | string | Photo only | Sender | `https://res.cloudinary.com/...` image URL. `FR6.2` |
| `viewingAt` | timestamp | Viewing only | Sender | Proposed viewing time; later than the server time when sent. `FR3.3`, `E5.2` |
| `replyTo` | string | No | Sender | On `viewing`: the proposal it changes. On `viewingAccepted` (required): the other person's proposal being confirmed. `E5.2` |
| `sentAt` | timestamp | Yes | Sender (on create) | Server time. Messages are never updated or deleted by clients. `E5.2` |

---

### 2.16 Collection: `config` `[PROPOSED]`
- **Source:** `[PROPOSED]` (PRD FR2.1 / FR2.3 default room price weights, ASSUMPTIONS #1, #7).
- **Purpose:** Read-only global system application configuration parameters in integer sen.
- **Document ID:** `app` (single document in `config`).
- **Used by:** Module 2 (FR2.1, FR2.3), Module 4 (FR4.2).

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `roomPriceWeights` | map | Yes | Admin / Seed | `{ master: 1.3, medium: 1.0, small: 0.7 }`. Default price split weights. `ASSUMPTIONS #1` `[PROPOSED]` |
| `updatedAt` | timestamp | Yes | Admin / Seed | Configuration update timestamp. `[PROPOSED]` |

---

### 2.17 Optional Collections `[PROPOSED]` & Deferred Collections

#### `reports`
- **Source:** PRD Module 2 acceptance criteria ("users can report a listing or review"); listing reports built in E4.1.
- **Purpose:** User reporting mechanism for inappropriate listings. Other target types (reviews, users) stay `[PROPOSED]` and are denied by Rules until a story adds them.
- **Document ID:** `{listingId}_{reporterUid}`, so one student reports a Listing once.
- **Fields:** `reporterUid` (string, the signed-in user), `targetType` (`"listing"`), `targetId` (string, the Listing ID), `reason` (`"not_real"`/`"money_before_viewing"`/`"not_a_room"`/`"other"`), `note` (optional string, 1 to 500 characters, trimmed), `resolved` (boolean, `false` on create), `createdAt` (server timestamp).
- **Access:** create only, by a verified student who is not the Host, on a Listing that exists and is not a draft. Nobody reads, updates or deletes from the app; moderators use the console (E4.1 Access table).

#### `aiReports` (E8.4, needs human review: Gathan)
- **Source:** FR6.3 (the user can report a wrong AI result), `TASKS/E8/E8.4.md`.
- **Purpose:** A student's note that an AI output was wrong. Ilham reads it in the Firebase console.
- **Document ID:** `{reportId}` (automatic 20-character ID, made on the phone).
- **Fields:** `feature` (`"search_filters"`/`"match_reasons"`/`"contract_check"`), `outputId` (optional string, only for `contract_check`: the student's own `checkId`), `reason` (string, the note, 1 to 500 characters, trimmed), `createdAt` (server timestamp).
- **Privacy:** no reporter UID. No ID for match reasons, because a match ID holds two UIDs.
- **Access:** create only, by a verified student. Nobody reads, updates or deletes from the app (E8.4 Access table).

#### `notifications` (E5.4)
- **Source:** PRD Open Question 5, E5.4 (Notifications).
- **Purpose:** Worker-created in-app notification inbox and FCM push log. Payloads carry only `type` and `targetId` so lock screens and notification logs never expose chat message bodies, phone numbers, or other private contact details.
- **Document ID:** `{notificationId}`: random, or fixed so that a repeat makes no second item (`{type}_{targetId}` for a request, `chat_{chatId}_{recipientUid}` for a chat).
- **Access Rule:** Readable strictly by the recipient (`isVerifiedUmUser() && resource.data.recipientUid == request.auth.uid`). Recipient may update only the `read` boolean flag (`affectedKeys().hasOnly(['read'])` and `read is bool`). Client create and delete are denied (`false`); only the server-side Cloudflare Worker creates notification documents.

| Field Name | Type | Required | Who May Write | Notes & FR / Story Reference |
|---|---|---|---|---|
| `notificationId` | string | Yes | Cloudflare Worker | Unique notification document ID. `E5.4` |
| `recipientUid` | string | Yes | Cloudflare Worker | Auth UID of the recipient student. `E5.4` |
| `title` | string | Yes | Cloudflare Worker | Short generic title (never private message text or contact details). `E5.4` |
| `body` | string | Yes | Cloudflare Worker | Short generic summary (never chat message body or phone numbers). `E5.4` |
| `type` | string | Yes | Cloudflare Worker | One of `"connection_request"`, `"request_accepted"`, `"request_declined"`, `"chat_message"`, `"chore_reminder"`, `"rule_change"`. `E5.4`, `E7.5`, `E7.6` |
| `data` | map | Yes | Cloudflare Worker | `{ type: string, targetId: string }` — deep-link target ID + type only; never message text or phone numbers. `E5.4` |
| `read` | boolean | Yes | Recipient (update `read` only) | `false` on creation; recipient marks `true` when read. `E5.4` |
| `createdAt` | timestamp | Yes | Cloudflare Worker | Server creation timestamp. `E5.4` |

#### Deferred: `commuteGroups` & `commuteMembers` (Module 7 - P2)
- **Scope Note:** Shared commute group collections (`commuteGroups` and `commuteMembers`) described in Module 7 are deferred to P2 and excluded from the core P0/P1 database schema.

---

## 3. Data Retention & Deletion Schedule `[DRAFT]`

In compliance with the **Retention Principle of PDPA 2010** (personal data must not be retained longer than necessary for its purpose), automated cleanup schedules are specified below:

| Collection / Data | PRD / ASSUMPTIONS Value | Schema Retention Policy Value | Deletion Mechanism `[OPEN QUESTION]` | PDPA 2010 Justification `[DRAFT]` |
|---|---|---|---|---|
| `contractChecks` | **30 days** (PRD FR6.2 / Section 8, ASSUMPTIONS #8) | **30 days** | Aaron: nightly Worker run | Analysis result is temporary. Tenancy agreements contain highly confidential terms; 30 days allows sufficient time for student review before permanent purge. |
| Unattached `unitEvaluations` | **90 days** (PRD FR2.3 acceptance criteria, ASSUMPTIONS #8) | **90 days** | Aaron: nightly Worker run (`backend/worker/scheduled.js`) | Evaluations that are not the Target Unit of a Group expire after 90 days as market prices change and search intent ends. |
| Closed `listings` | **30 days** (PRD FR2.2 acceptance criteria: listing closes after 30 days if not renewed; ASSUMPTIONS #8) | **30 days** after closing/expiry | `[OPEN QUESTION for Aaron]` | Inactive/closed listings are purged 30 days after closing unless renewed by Host, preventing stale search results. |
| Photos of a draft Listing | Decided by Ary on 23 Dec 2026 (PR #75) | **30 days** after the last change of a draft that was never published | Aaron: nightly Worker run (`backend/worker/draft-photo-cleanup.js`) | Photos of a home that nobody else will see are not kept. The draft itself stays, without photos. |
| `aiReports` | *Not specified in PRD* | *Not decided* | `[OPEN QUESTION for Gathan]` | The note is free text, so a student may type personal data even though the sheet asks them not to. |
| Closed `households` | **6 months** (PRD FR5.1 acceptance criteria, ASSUMPTIONS #8) | **6 calendar months** after closure | Gathan: query/service; Aaron: Cron/admin token | Retained read-only for 6 months after household dissolution so former housemates can verify and settle lingering debt balances before complete purge. |
| `chats` & messages | *Not explicitly specified in PRD* | **Duration of Connection + 30 days** (counted from `connections.endedAt`) | Aaron: nightly Worker run (`backend/worker/chat-cleanup.js`), with the photos on Cloudinary; counted from the last change of the ended Connection | Chat channels and messages are retained for 30 days after a Connection is closed/terminated to allow users to resolve pending viewing arrangements, deposit queries, or safety concerns before permanent purge in compliance with the PDPA 2010 Retention Principle. |

> **Retention Deletion Mechanism Open Question:** Scheduled Cloud Functions are unavailable on the free Firebase tier. Options for Aaron/Gathan to evaluate:
> 1. Client-triggered cleanup on query/write.
> 2. Scheduled Cloudflare Worker cron job calling Firestore REST API using Admin credentials.
> 3. Native Firestore TTL policy (if supported on free plan).

---

## 4. Document Conflicts & Ambiguities

During schema synthesis across `PRD.md`, `ASSUMPTIONS.md`, and `docs/team/work-breakdown.md`, the following conflicts were identified:

1. **Profile Photo Field Missing in PRD Table:**
   - *Conflict:* PRD Section 1.3 & Stage Table state profile photos are shown in the Household stage, but PRD Section 8 `users` table lists NO photo field.
   - *Resolution:* Added `users/{uid}/private/photo` (`photoUrl`), readable strictly by the owner and household members (`users/{uid}/private/membership`).

2. **`reviews`: removed (11 Nov 2026).** The area page and building reviews were dropped; there is no `reviews` collection.

3. **`unitEvaluations` Ownership (`groupId` vs. Individual Creator):**
   - *PRD Section 8:* Lists `unitEvaluations` with `groupId`.
   - *FR2.3:* Mentions an evaluation can be made by an individual student before joining/forming a group, or attached to a group later.
   - *Resolution:* Added `createdByUid` as required, with `groupId` marked optional.

4. **Contract Check Shared Attachment Access & Storage:**
   - *PRD FR6.2:* States Host shares tenancy agreement in Connection chat, and applicant checks it from chat.
   - *Free Plan Constraint:* Firebase Storage is unavailable.
   - *Resolution:* Contract files/photos are uploaded directly to the Cloudflare Worker server for processing and immediately discarded (`filePath` removed). The server returns `summary` and `flags` saved to `contractChecks`. No contract file is retained on disk or database.

---

## 5. Security Rules Enforceability & Server (Cloudflare Worker) Requirements

Firestore Security Rules cannot execute multi-document aggregations, complex arithmetic across subcollections, or third-party API calls. The following logic **cannot** be enforced by rules alone and MUST be performed by the server (Cloudflare Worker):

1. **Room Price Cap Rule Validation (FR2.1):**
   - *Rule:* Sum of room prices (`rooms` collection) for a listing must not exceed `listings.totalRentSen`.
   - *Why Rules fail:* Security Rules cannot aggregate prices across multiple `rooms` documents when individual room documents are created or updated.
   - *Server Task:* Cloudflare Worker validates or writes room collections atomically (`splitRoomPrices`). Until publication exists, the Android editor checks the sum in its save transaction and Rules cap each Room at the Unit rent; the server check must run before a Listing becomes `active` (E2.2 subtask 3).

2. **Deterministic Match Score, AI Reasons (`computeMatchScores`):**
   - *Server Task:* Reads `matchProfiles`, calculates weighted score formula, calls Gemini/Claude API for reasons (or uses rule fallback), and writes or returns results for `matches`.
   - *Resolution (23 Dec 2026):* the Worker writes them with the server key (`POST /matches/refresh`, E6.2); the app only reads. A Match with a missing answer has no `score` and no `scoreBasisPoints`.

3. **AI Contract Analysis (`checkContract`):**
   - *Server Task:* Accepts contract PDF/image upload, processes text via Gemini/Claude API, and writes or returns `summary` and `flags` for `contractChecks`.
   - *Open Question for Aaron:* Does the Cloudflare Worker write `summary` and `flags` directly to Firestore, or return the result to the app?

4. **Household Invite Code Lookup (`joinHousehold`):**
   - *Server Task:* Validates secret household `inviteCode` and adds applicant's UID to `households.memberUids`.
   - **Built 25 Dec 2026 as `POST /groups` (E9.2), which also creates a Group, answers requests and handles leaving; see [api-contracts.md](api-contracts.md).** Original proposal, **Group Invite Code Lookup (`requestToJoinGroup`):** validates the `groups.inviteCode`, refuses an expired code, a full Group or a student already in a Group, and adds the student to `joinRequests`. The creator's accept adds the UID to `memberUids` (Rules: only the creator, never above `maxMembers`).

5. **Commute Calculation & Route Directions (FR4.1, FR4.2):**
   - *Server Task:* `getCommuteOptions` and `getTransitRoute` endpoints use openrouteservice for walking and road travel times/distances, and Prasarana GTFS timetables for bus and rail schedules/routes, calculating peak/off-peak fares and CO2 estimates, and returning cached results.

6. **Connection documents `[OPEN QUESTION for Aaron]`:**
   - *Server Task:* when a Host accepts a `listingRequests` request or both students accept a `matches` document, create `connections/{pairId}`; or let Rules allow the app to create it after checking the accepted request (see section 2.4.1).

7. **Moderation & Listing Expiry:**
   - *Server Task:* manages automated status updates for expired listings. (Review moderation was removed with the reviews, 11 Nov 2026.)
