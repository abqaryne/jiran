# E7.5 · Recurring chores · FR5.2

Open **Unit → Chores** in an active Household. Use **+** or **Add a chore**. Choose daily, weekly or every two weeks, choose the first due date and tap a member to move them up in the order. The first member starts. Tap a row to view its rotation. Only the current member sees **Mark done**. A closed Household is read-only.

## Design and evidence

[Chores · Figma 40:982](https://www.figma.com/design/kjYgovwDJBU9ArWSfMa3OD/Jiran?node-id=40-982) · Android 17 Medium_Phone AVD · fictional accounts

| This week | After completion |
|---|---|
| <img src="chores-active.png" width="280" alt="Current and upcoming chores"> | <img src="chores-done.png" width="280" alt="Done badge and next assignment"> |

| Loading | Empty | Access denied |
|---|---|---|
| <img src="chores-loading.png" width="190" alt="Loading"> | <img src="chores-empty.png" width="190" alt="Empty list"> | <img src="chores-error.png" width="190" alt="Retry after failure"> |

The screen follows the frame's header, This week, assignee actions, Rotation and fixed footer. Android uses system bars and 48 dp controls. Public initials replace private first names. Rows show the next due date on completion because the existing document stores the next assignee, not a completion history. Upcoming separates tasks beyond seven days. Creation uses a Material dialog. The active and done screenshots show separate moments in the same run.

## Behaviour and checks

Dates follow Kuala Lumpur time. Completion advances once from the completion date and the Done badge remains until the next due day. Refresh skips expired days in one calculation. Joiners follow the existing order. A departing assignee is replaced without skipping the successor. The Firestore transaction checks the current member, roster, Household status and displayed turn before writing. E7.2 permits valid edits by any active member at the database level. The assignee restriction is enforced in the Android completion flow.

On 23 Dec 2026, eight rotation tests, two Android integration tests, 60 chore access cases and the local reminder smoke check passed. The project rules suite also passed. The UI test opens Chores directly, creates a chore, rejects a stale completion and checks the next assignment from another account. It also tests offline loading and a non-member error. No live Firebase, physical device or production push was tested. The scheduled [Worker setup](../../../../backend/worker/README.md#e75-scheduled-chore-reminders) requires Aaron's review. A simulated FCM response verifies the payload only.

## Reproduce locally

Use a disposable demo-jiran emulator, Node 22, installed backend/functions dependencies, and an Android emulator. Start from backend/ in the first terminal.

    npx -y firebase-tools@15.34.1 emulators:start --only auth,firestore --project demo-jiran

From the repository root in another terminal, seed before each Android run. The fixture resets chores only for the fictional chores-demo Household.

    export FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099
    export FIRESTORE_EMULATOR_HOST=127.0.0.1:8080
    node backend/scripts/chores-fixture.cjs
    (cd android && ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.jiran.app.ChoresFlowTest -Pandroid.testInstrumentationRunnerArguments.choresFixture=true)
    node backend/scripts/chores-reminder-smoke.cjs
    node backend/scripts/chores-access.cjs
    node backend/scripts/firestore-rule-check.cjs
    (cd android && ./gradlew lintDebug testDebugUnitTest checkstyleMain assembleDebug)
    (cd backend/functions && npm test)

## PR #94 follow-up · 24 December 2026

On main db9ff8c plus the local E7.5 changes, Android lint, Checkstyle, both debug APKs and 518 unit tests passed. The first device attempt timed out and the AVD reported insufficient space. After space became available and boot completed, all three Android 17 ChoresFlowTest cases passed with zero skips, including reading an archived chore without edit controls.

The 971 backend tests passed. The simulated crowded run used at most 44 requests including token acquisition. On demo-jiran, an invalid first item did not block seven valid notifications. The next run delivered three more, and a replay produced zero new notifications. After closure the archived record kept the date and required no further transaction reads. All 60 chore access cases passed. The general rules suite recorded 789 denials and 302 permissions.

The shared Worker bundled with `npx --yes wrangler@4.153.0 deploy --dry-run --env production`. No deployment, real device delivery or live credentials were tested. Review the shared account's FCM permission and the hourly trigger before deployment.
