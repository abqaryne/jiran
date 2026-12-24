# E7.6 House rules · local review

[Compare with Figma frame 40:1035](https://www.figma.com/design/kjYgovwDJBU9ArWSfMa3OD/Jiran?node-id=40-1035). Captured on Android 17 with fictional demo-jiran members.

| List | Pending | Accepted | Closed |
| --- | --- | --- | --- |
| ![List](rules-list.png) | ![Pending](rules-pending.png) | ![Accepted](rules-accepted.png) | ![Closed](rules-closed.png) |

| Loading | Empty | Access error |
| --- | --- | --- |
| ![Loading](rules-loading.png) | ![Empty](rules-empty.png) | ![Error](rules-error.png) |

The header, list, selected rule, reset warning and fixed add button follow the frame. The panel adds edit and remove buttons and a waiting list for FR5.3. The roster uses public initials, You and numbered fallbacks because public profiles do not supply full names. Up to three circles appear alongside the full accepted list. Closed households have disabled controls. Empty households offer editable examples.

## Reproduce locally

Use the project’s Android debug setup, JDK from Android Studio, Node 22 and a disposable emulator. From the repository root, start each service in a separate terminal.

1. Run `cd backend && firebase emulators:start --only auth,firestore --project demo-jiran`.
2. Run `cd backend/worker && npx --yes wrangler@4.153.0 dev --local --ip 127.0.0.1 --port 8787`.
3. With backend/functions dependencies installed, run the following from the root. Select the disposable emulator with ANDROID_SERIAL if multiple devices are connected. The fixture resets only its own demo accounts and households.

```sh
export FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099 FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 GCLOUD_PROJECT=demo-jiran
adb reverse tcp:8787 tcp:8787
node backend/scripts/house-rules-fixture.cjs
node backend/scripts/house-rules-smoke.cjs
node backend/scripts/firestore-rule-check.cjs
(cd backend/functions && npm test)
cd android
./gradlew lintDebug testDebugUnitTest checkstyleMain assembleDebug
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.jiran.app.HouseRulesFlowTest -Pandroid.testInstrumentationRunnerArguments.rulesFixture=true
```

## Results · 24 Dec 2026 MYT

- Android build, Checkstyle, lint and 526 unit tests passed. Lint flags the invariant word “accepted” as a possible plural.
- Three instrumentation tests passed via AndroidJUnitRunner. They exercise the screen directly, including denied access, roster, closed controls and add → accept → edit → accept button returns → remove.
- The Worker smoke test passed for every access table row, forged and duplicate votes, former member filtering, stale text, reset, recipient-only notification and removal. Existing Firestore suite passed 789 denials and 302 permissions. All 975 Functions tests passed.

## Integration

The shared jiran-api Worker verifies Firebase tokens, reads the Household as the caller and checks membership. The write uses a document version precondition, resetting votes and adding generic rule_change inbox notices atomically. Existing Firestore rules block direct changes. No FCM delivery for House rules.

POST /households/{id}/rules accepts add, edit, remove and accept. Add and edit accept at most 200 Unicode code points after trimming. HOUSE_RULES_LIMITER permits five changes per student per minute and five separate acceptances. The app shows a retry message on 429. The smoke test simulates rejection and confirms no vote reset. The production dry run verified the binding. Live quota enforcement and service credentials remain untested.

The Android app uses listingApiBaseUrl for the shared server. Emulator builds default to loopback port 8787 when unset. The production Worker uses the existing FIREBASE_SERVICE_ACCOUNT secret. No extra server or key is required.

All three ChoresFlowTest cases also passed on the integrated build. The initial House Rules run returned 503 because Wrangler rejected redirect mode error. Switching to manual without following redirects fixed the issue. The retry passed all three House Rules tests via the local shared Worker.
