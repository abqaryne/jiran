# T2.1 retest on the deployed commit · 28 December 2026 MYT

Run by Claude Code on Aaron's Windows computer, on `main` `4b26f8e` (the live version). **Aly has not reviewed these results yet.** Android 17 Medium_Phone virtual device, local `demo-jiran` emulators, fictional students only.

## Results

| Check | Result |
|---|---|
| Android lint, Checkstyle, unit tests, builds | Passed, 573 unit tests |
| Backend `npm test` | Passed, 1,117 tests |
| Security Rules suite and E7.2 (80 allowed, 153 denied) | Passed |
| `t21-privacy.cjs` | Passed, 12 allowed and 25 denied |
| `t21-ai.test.cjs`, simulated provider | Passed, 6 of 6 |
| Android device tests | 43 passed, 3 skipped, 0 failed on the last run of each class |
| Live app (`liveDebug` with the live server URL) | Installs and opens Welcome, no crash. Not signed in |

| Device test class | Passed |
|---|---:|
| StartingFlowTest | 2 |
| StudentAccountFlowTest | 6 |
| EmailPasswordFlowTest | 1 |
| RoommateMatchFlowTest | 4 |
| HouseholdFlowTest | 5 |
| ChoresFlowTest | 3 |
| HouseRulesFlowTest | 3 |
| HousingListingFlowTest | 3 |
| RoomPricesPersistenceTest, RoomPricesScreenTest, PostListingScreenTest, SampleRoomCardTest | 4 |
| VerifiedHostScreenTest | 4 |
| UnitEvaluationPersistenceTest | 1 |
| CommuteFlowTest | 4 |
| ContractPhotoReaderTest | 3 |

Skipped by their own conditions: CommutePreviewTest, MatchPreviewTest, FirebaseConnectionTest. Not run: AiReportIntegrationTest, SearchRequestIntegrationTest, MatchIntegrationTest, CommuteIntegrationTest, LiveFirebaseConnectionTest.

## Earlier attempts

- HousingListingFlowTest (new Rooms) and ContractPhotoReaderTest each ended once with "Process crashed" while the computer was very low on memory. No cause was found. Later complete runs passed: 5 of 5 for housing, 1 of 1 for photos. Two other housing runs were cut off by a 40-second limit. Repeat both on a real phone.
- HouseRulesFlowTest first failed 1 of 3 because the local Worker on port 8787 was not started. With it, 3 of 3 passed.
- The first Rules run timed out while the Android build was running. The rerun passed.

## Change since 24 December

A Household member without a Connection can read another member's phone only when the owner has turned on phone sharing. The test owner had not turned it on: 403 (it was 200). The case with sharing on was not part of this run.

## Two-student walk-through on the local server

A script signed in two fictional students and followed the steps below through the Worker (`4b26f8e`, run by `wrangler dev`) and the Rules on the `demo-jiran` emulators. It calls the server directly, so it does not test the screens. **37 checks passed, 8 did not.**

- Passed: private profiles, draft and publication of a Listing with three Rooms, request, acceptance, Connection, chat, in-app notifications, Match score, move-in, Household, RM60 expense, chore, house rule, and leaving (the exact Unit and the expenses close again).
- Not passed, because the local server has no provider keys: photo upload, four commute routes, two AI searches and the agreement check. A sample photo address was put in the database so that the Listing could be published.

## Two-student walk-through on the live server

The same script ran once on `jiran-mad` and the live `jiran-api` (`4b26f8e`) with two fictional test accounts, added by Aaron's Firebase login without sending an email. **42 checks passed, 4 failed.** It calls the server directly, so screens, sign-up and the verification email are not tested.

- Passed: everything of the local run, and also the photo upload, two AI searches (English and Malay) and the check of one fictional agreement.
- **Failed: all four commute checks** (Room, card, public transport route, own Unit) with 503. Cause: openrouteservice closed `api.openrouteservice.org` on 24 Nov 2026 (HTTP 410) and moved to `api.heigit.org/openrouteservice`.
- CPU time stayed under 10 ms except `/commute` (11 ms, failed request) and `/matches/refresh` (13 ms, answered normally). One request each.
- Afterwards the 29 test documents and both accounts were deleted. One small blue test image stayed in Cloudinary; Aaron deleted it later the same day.

## Still open: live test with two students

Needs two real verified `@siswa.um.edu.my` accounts (A and B) and preferably a real phone. Use fictional Listing data and never put a real address, phone number or agreement in it. Note the time, screen and error of every failure.

| # | Step | Expected | Case |
|---|---|---|---|
| 1 | A and B sign up, open the email link and finish the profile | Home with four tabs | S01, S03 |
| 2 | A posts a Listing with a photo and three Rooms, then publishes | B finds it, without the exact Unit | L01, L02 |
| 3 | B opens the Room and its commute | One-way times and fares, or "unavailable" | C01 to C03 |
| 4 | B sends a request, A accepts | Chat opens for both, contact only now visible | M03 |
| 5 | Both send a message | The other student sees an item in the in-app notification list, without the message text. Requests and messages send no push; only chore reminders do | E5.4 |
| 6 | A and B answer the questions and open Housemates | Score and reasons appear | M01, M02 |
| 7 | A and B join one Household, A adds RM60 shared equally | B owes A RM30 | H01 |
| 8 | A adds a chore and a house rule, B accepts the rule | Both see the change | H02, H03 |
| 9 | A checks a fictional agreement | Summary with the label AI-generated | A02, A03 |
| 10 | B leaves the Household | B can no longer read the exact Unit | E7.2 |

Also open: a real phone, NFR1 search under load (T2.2), the usability test (T2.4).

## Commute again, after the fix

Run by Aaron's AI tool on 28 Dec 2026 with one new fictional student, on the live server (commit `052e828`, Worker version `5bf69519`). **14 passed, 0 failed.** Journey: Kerinchi to FSKTM.

| Way | Time, one way | Fare |
|---|---|---|
| Walking | 44 min | RM0 |
| Public transport (walk, T789, walk) | 43 min | RM1.00 |
| E-hailing, driving | 12 min | unknown, not RM0 |

| Route | Result |
|---|---|
| `/commute` | 1.4 s the first time, 0.15 s from the cache |
| `/commute/cards`, `/transit-route` | 0.83 s, 0.09 s |
| `/commute/unit`, `/commute/unit/transit-route`, `/commute/evaluation` | worked; 14, 17 and 17 ms CPU, above the free 10 ms, none refused |

The student and all eight documents were deleted afterwards.

### Repeated on the current version

Same day, commit `479ba14` (Worker version `9253752f`, with the lighter planner of PR #125), two new fictional students, Pantai Dalam to FSKTM. **20 passed, 0 failed.** Walking 67 min, public transport 64 min and RM2.00, e-hailing and driving 17 min with an unknown fare.

| Route | CPU, free limit 10 ms |
|---|---|
| `/commute` | 15 ms first, 9 ms the second time |
| `/commute/unit` | 16 ms |
| `/commute/unit/transit-route`, `/transit-route` | 5 ms, 5 ms |
| `/commute/evaluation`, `/commute/cards` | 4 ms, 2 ms |
| `/matches/refresh`, with one other student | 15 ms first, then 3 and 4 ms |

One request each unless stated, so these are single readings. Three went above 10 ms and Cloudflare refused none. With more students `/matches/refresh` needs more; that is `not verified`. To check by hand: the route rides T789, then T789 again, and counts two fares. Both students and all 12 documents were deleted afterwards.
