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
2. Run `npm ci --prefix backend/worker/house-rules && node backend/scripts/house-rules-local.mjs`.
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

- Android build, Checkstyle, lint and 368 unit tests passed. Lint flags the invariant word “accepted” as a possible plural.
- Three instrumentation tests passed via AndroidJUnitRunner. They exercise the screen directly, including denied access, roster, closed controls and add → accept → edit → accept button returns → remove.
- The Worker smoke test passed for every access table row, forged and duplicate votes, former member filtering, stale text, reset, recipient-only notification and removal. Existing Firestore suite passed 752 denials and 289 permissions. All 566 Functions tests passed.

## Integration

The Worker authenticates with Identity Toolkit, reads under the caller’s Firestore permissions and checks active membership. The update uses a document version precondition. Editing atomically clears that rule’s votes and writes generic rule_change inbox entries for the other current members. No FCM delivery. Existing Firestore rules still block direct changes. The emulator uses a loopback HTTP adapter and owner commits. Production OAuth and Cloudflare runtime remain untested.

Before release the team needs to configure FIREBASE_WEB_KEY, GOOGLE_CLIENT_EMAIL and GOOGLE_PRIVATE_KEY as Worker secrets, deploy the production environment and set the Android Gradle property houseRulesApiBaseUrl to its HTTPS origin without a trailing slash. Never put server secrets in Android or Git. Recheck both Unit tab links after integrating E7.5.
