# T2.1 local retest · 24 December 2026 MYT

## Follow-up after #105 and #99

On main d11aef4 plus T2.1, AndroidJUnitRunner passed all four room cases on a temporary Android 17 Medium_Phone AVD. The local demo-jiran Auth and Firestore emulators used the named room fixture and roomPricesEmulator=true. The AVD used a 3000 ms long-press timeout to avoid accidental long presses on Post.

- RoomPricesPersistenceTest passed 1/1 in 11.578 s. Saving new Rooms, rejecting over-allocation and detecting stale editors passed.
- HousingListingFlowTest passed 3/3 in 17.877 s. New Rooms persisted, existing prices reopened and unrelated student reads were denied.
- Both debug APKs built. Lint, Checkstyle, Android unit tests and all 983 Jest tests passed.

Only these two instrumentation classes were rerun. Physical devices, publication and the separate Household phone policy were outside this run.

## Earlier run

Tested main db9ff8c plus local T2.1 work on Android 17 Medium_Phone, Node 22 and demo-jiran. Counts use the last run of each class. Earlier attempts are excluded.

## Android · 26 passed, 2 failed

| Test class | Passed | Failed |
| --- | ---: | ---: |
| StartingFlowTest | 2 | 0 |
| StudentAccountFlowTest | 6 | 0 |
| RoommateMatchFlowTest | 4 | 0 |
| HouseholdFlowTest | 5 | 0 |
| RoomPricesPersistenceTest | 0 | 1 |
| CommuteFlowTest | 4 | 0 |
| HousingListingFlowTest | 2 | 1 |
| SampleRoomCardTest | 1 | 0 |
| RoomPricesScreenTest | 1 | 0 |
| PostListingScreenTest | 1 | 0 |

Both failures reproduce [FR2.1 new Room saving](../../fr2-1-room-save.md). HousingListingFlowTest returned to Home before confirming Save. RoomPricesPersistenceTest expected ok and received AUTH. The Firestore emulator logged null values on reads at lines 442 and 444. Repricing existing Rooms, reopening the private draft and unrelated-student denials passed.

The old test expected Done. The revised test asserts the saved draft message and Publish Listing action, then uses Back without publishing. The first commute run lacked its callable. All four cases passed after starting Auth, Firestore and Functions together.

## Build and backend

- Android debug and instrumentation builds, lint, Checkstyle and 509 unit tests passed.
- All 958 Jest tests and all six T2.1 AI tests passed. Provider responses were simulated. Feedback creation succeeded, read and overwrite were denied. Client contract creation was denied. The test seeded a server result locally for privacy checks.
- Firestore suite passed 302 allowed and 789 denied cases. Supplemental N02 passed 13 allowed and 25 denied cases. [Privacy results](privacy.txt)
- Active Household phone access without a Connection returned 200, separately from the assertions. Unrelated and closed Household reads returned 403. Confirm the policy with Ary and Gathan.

## Reproduction

Follow the [test plan](../../test-plan.md) using one disposable emulator suite with Auth, Firestore and Functions. Install both debug APKs and run each class separately with AndroidJUnitRunner. Seed matching and household fixtures before those classes. For RoomPricesPersistenceTest use the named fixture and roomPricesEmulator flag in the bug report. Run the Node checks with the emulator hosts set to loopback and GCLOUD_PROJECT set to demo-jiran. No live Firebase operations, real email delivery, physical device tests or new NFR1 measurements were performed.
