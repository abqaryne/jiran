# FR2.1 • New Rooms disappear on Save

**Verified fixed after #105 on 24 Dec 2026.** All four room checks passed on d11aef4 plus T2.1. See [the targeted retest](evidence/2026-12-24/README.md).

## Original QA finding

**QA finding for E2.2 (Gathan), 22 Dec 2026.** ClickUp link pending. Observed on Android 17 Medium_Phone AVD, debug build based on 1b9cc04 with local T2.1 tests. Only demo-jiran Auth and Firestore were used.

## Retest · 24 Dec 2026

Still reproducible on db9ff8c plus local T2.1 changes. The new Room flow returned to Home and the independent persistence test returned AUTH. Existing Room repricing, reopening the private draft, and access denials passed. After a successful save the action changes to Publish Listing. Use Back to leave the draft unpublished.

## Reproduce

1. From backend/ start the disposable services with the command in the [test plan](test-plan.md#integration-evidence).
2. From android/ run the command below. The test creates its own verified Host and private RM1,500 draft. It opens Post and supplies the draft ID at the Room editor handoff. No upload or publication is involved.

       ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.jiran.app.HousingListingFlowTest

3. In the new-Room case the Host adds master, medium and small Rooms, confirms the suggested split and tries increasing the first price by RM0.01. Save correctly disables. Restore the amount and tap Save.

**Expected** — Save confirms, the Listing stays private, and reopening shows three vacant Rooms at RM650, RM500 and RM350.

**Observed** — The app returns to Home before confirming the save. The same editor succeeds when all three Rooms already exist. A separate unrelated student cannot read the draft or its exact Unit location.

## Independent reproduction

In the same disposable environment, run from backend/ and then android/ respectively. The fixture resets only the named test listing's Rooms and sets the local test weights.

    FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099 FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 node scripts/room-prices-fixture.cjs

    ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.jiran.app.RoomPricesPersistenceTest -Pandroid.testInstrumentationRunnerArguments.roomPricesEmulator=true

The existing test fails at its first save with `expected:<[ok]> but was:<[AUTH]>`. This fixture starts with one occupied Room and adds two new ones.

## Diagnosis for review

[FirestoreRoomRepository.java](../../../android/app/src/main/java/com/jiran/app/data/FirestoreRoomRepository.java#L143) reads every proposed Room ID inside the transaction, including new IDs. The [Room read rule](../../../backend/firestore.rules#L440) needs the stored listingId. The emulator reported null values on reads at lines 442 and 444 for the missing document. The repository maps permission denial to AUTH and the editor exits. A verified Host can still save edits to existing Rooms.

The follow-up verified stale-editor protection and Host-only draft access. No Rules or product code changed in this QA work.
