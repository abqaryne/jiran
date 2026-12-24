# AI usage log: Aly

Add one entry per task, right after you finish it, in the same PR as the work. Copy the template from
[README.md](README.md). Do not guess or invent: write `not recorded` when something was not kept.

## 2026-12-23 · E7.5 Recurring chores · FR5.2

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Start recurring chores on an isolated feature branch.
- **Prompts (exact):**
  > Okay, let's start E7.5 Chores. Follow the master prompt and Figma design, and make sure my T2.1 changes are safe when you update the repo. Does my team says anything about pushing in branch?
- **Output used:** ChoreRotation.java, ChoreRotationTest.java, TASK.md, TASKS/E7/E7.5.md. Local branch feature/e7-5-chores based on 229be4f.
- **How it was tested or checked:** Eight rotation tests passed including roster changes and overdue reassignment. Android lintDebug (0 errors, 141 warnings), testDebugUnitTest, checkstyleMain and assembleDebug passed. Node 22 npm test passed 566 tests. Checked T2.1 file hashes.
- **What the human changed or rejected:** TODO (Aly)
- **What the human understands and can explain:** TODO (Aly)
- **Limits:** Java scheduling only. No screen, persistence integration or push delivery yet. No emulator or device verification.

## 2026-12-23 · E7.5 Chores UI, Firestore and reminders · FR5.2

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Complete the local Chores implementation on feature/e7-5-chores.
- **Prompts (exact):**
  > Okay, let's continue with the complete E7.5 Chores implementation, including the Figma UI, Firestore integration and reminders. Follow the master prompt and don't push anything yet.
- **Output used:** Unit tab, ChoresActivity, ChoresViewModel, ChoreStore, ChoreMessagingService, XML and build files, scheduled Worker and dependencies, emulator scripts, Android and JS tests, TASK.md, E7.5 task and docs/team/aly/e7-5 evidence.
- **How it was tested or checked:** Added missing Espresso dependency, corrected a test that only inspected the first row, and fixed offline handling after the loading test exposed a premature error. On Android 17 both final integration tests passed twice. Compared five screenshots against the Figma layout and corrected low-contrast icons. Android lintDebug (0 errors, 138 warnings), testDebugUnitTest including eight rotation cases, checkstyleMain and assembleDebug passed. Node 22 passed 576 tests. Local auth and Firestore passed 60 additional access cases, the existing rules suite and the reminder transaction smoke test. Checked that the scheduled entry refuses local activation.
- **What the human changed or rejected:** TODO (Aly)
- **What the human understands and can explain:** TODO (Aly)
- **Limits:** No physical device, full Unit walkthrough, live FCM, deployment or production credentials. Team review needed for activation and delivery limits. No push.

## 2026-12-23 · E7.5 Local commit and PR draft

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Prepare the recurring chores change for review.
- **Prompts (exact):**
  > Okay, let's commit E7.5 following the team's format and prepare the draft PR. Don't push anything yet, show me the PR description first.
- **Output used:** E7.5 local commit and a local draft following the repository PR template.
- **How it was tested or checked:** Reviewed branch, changed paths, existing test output and T2.1 checksums. No feature changes in this step.
- **What the human changed or rejected:** TODO (Aly)
- **What the human understands and can explain:** TODO (Aly)
- **Limits:** No push or GitHub PR. Human review and live delivery verification pending.

## 2026-12-24 · E7.5 review follow-up · FR5.2

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Address the five comments on PR #94 in the Chores worktree.
- **Prompts (exact):**
  > Okay, let's start with E7.5 and fix all five issues from PR #94. Follow the master prompt, keep my T2.1 and E7.6 changes safe, and don't push anything yet.
- **Output used:** Local main integration, Unit navigation, shared Worker scheduling and credentials, bounded paging, closed chore history, per-item error handling, tests and schema notes. [Review](https://github.com/abqaryne/jiran/pull/94#issuecomment-8019892714).
- **How it was tested or checked:** [Test evidence](../team/aly/e7-5/README.md). Android lint, build, Checkstyle, 518 unit tests, 3 device tests after retry, 971 backend tests, emulator access and reminder suites and Wrangler dry run passed.
- **What the human changed or rejected:** Not recorded.
- **What the human understands and can explain:** TODO(Aly) confirm the request budget, cursor, archive and failure handling after review.
- **Limits:** Simulated push only. Deployment and real FCM delivery unverified. The local main integration remains uncommitted.

## 2026-12-24 · E7.5 shared Worker compatibility · FR5.2

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Publish E7.5 review fixes and verify shared Worker compatibility.
- **Prompts (exact):**
  > Okay, go ahead and commit and push the E7.5 fixes to PR #94 following the team's format, then let's continue with the four issues from PR #99 for E7.6. Don't push E7.6 yet.
- **Output used:** [PR #94](https://github.com/abqaryne/jiran/pull/94). The local Worker rejected redirect mode error. Chore Firestore and FCM calls now use manual mode and reject redirects without forwarding credentials.
- **How it was tested or checked:** 972 backend tests passed including the request options regression. Local reminder smoke passed for paging, closure and isolation.
- **What the human changed or rejected:** Not recorded.
- **What the human understands and can explain:** TODO(Aly) confirm after review.
- **Limits:** No deployment or live push delivery.

## 2026-12-24 · E7.5 Unit tab review · FR5.2

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Integrate main and update the Chores row.
- **Prompts (exact):**
  > Aly, I left comments on your PRs abqaryne/jiran#94, abqaryne/jiran#99 and abqaryne/jiran#104. Please do them in this order:\
  > \
  > #94: update your branch with main, fix the conflict in strings_unit.xml, and replace "Coming soon" on the Chores row.\
  > #99: do the same for the House rules row, after I merge abqaryne/jiran#94.\
  > abqaryne/jiran#104: update your branch, run the two room tests again, and update the log.\
  > \
  > Mark each PR as ready when it is done, and I will merge it. We also need the survey results for the report.
- **Output used:** PR #94, UnitFragment.java and strings_unit.xml. Kept the existing chore details and tap action, removed obsolete Chores placeholders and added a fallback inviting users to view chores and turns.
- **How it was tested or checked:** Android lintDebug, testDebugUnitTest, checkstyleMain and assembleDebug passed. All 972 backend tests passed.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** No on-device UI check or deployment. Notification permissions still need review before Worker deployment.

## 2026-12-24 · House rules · FR5.3

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Publish the separate Chores draft and implement House rules locally.
- **Prompts (exact):**
  > Okay, go ahead and push E7.5 to my feature branch and create the Draft PR targeting main. Send me the PR link, then let's continue with E7.6 House Rules on a separate branch.

  > Yes, implement the full feature locally

  > Okay, let's commit E7.6 following the team's format and prepare the draft PR. Don't push anything yet, show me the PR description first.
- **Output used:** [Chores draft #94](https://github.com/abqaryne/jiran/pull/94). Separate local E7.6 Android screen, model, Worker, fixtures and tests listed in [the task](../../TASKS/E7/E7.6.md).
- **How it was tested or checked:** [Commands and screenshots](../team/aly/e7-6/README.md). Build, lint, Checkstyle, 368 unit tests, 3 device tests, Worker smoke, Firestore checks and 566 Functions tests passed locally.
- **What the human changed or rejected:** Aly approved full local implementation. Other changes not recorded.
- **What the human understands and can explain:** TODO(Aly) confirm after reviewing the acceptance reset, membership check and atomic inbox update.
- **Limits:** Local emulators only. No E7.6 push or deployment. Release configuration and human review pending.

## 2026-12-24 · E7.6 review follow-up · FR5.3

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Resolve the four House rules review points locally.
- **Prompts (exact):**
  > Okay, go ahead and commit and push the E7.5 fixes to PR #94 following the team's format, then let's continue with the four issues from PR #99 for E7.6. Don't push E7.6 yet.
- **Output used:** Shared Worker route, Android endpoint and validation, separate rate buckets, six resolved conflicts and regression tests. [Review](https://github.com/abqaryne/jiran/pull/99#issuecomment-8019893236).
- **How it was tested or checked:** [Local evidence](../team/aly/e7-6/README.md). Android build, lint, Checkstyle, 526 unit tests, six emulator tests after fixing Wrangler redirect handling, 975 backend tests, Firestore checks and Worker dry run passed.
- **What the human changed or rejected:** Not recorded.
- **What the human understands and can explain:** TODO(Aly) confirm the shared endpoint, validation and rate limits.
- **Limits:** No E7.6 publication, deployment or live limiter test.

## 2026-12-24 · E7.6 Unit tab review · FR5.3

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Integrate main after #94 and finish the House rules row.
- **Prompts (exact):**
  > Aly, I left comments on your PRs abqaryne/jiran#94, abqaryne/jiran#99 and abqaryne/jiran#104. Please do them in this order:\
  > \
  > #94: update your branch with main, fix the conflict in strings_unit.xml, and replace "Coming soon" on the Chores row.\
  > #99: do the same for the House rules row, after I merge abqaryne/jiran#94.\
  > abqaryne/jiran#104: update your branch, run the two room tests again, and update the log.\
  > \
  > Mark each PR as ready when it is done, and I will merge it. We also need the survey results for the report.
- **Output used:** PR #99, UnitFragment.java and strings_unit.xml. Preserved Chores, both log histories and existing rule details. The fallback now reads “View house rules” and uses the existing House rules action.
- **How it was tested or checked:** Inspected the click path. Android lintDebug, testDebugUnitTest, checkstyleMain and assembleDebug passed. All 975 backend tests passed.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** No device test or deployment in this run.

## 2026-12-21 · T2.1 test plan and Starting Flow · FR1.1 and FR1.2

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Start T2.1 from the latest main while preserving local work.
- **Prompts (exact):**
  > Okay, let's start T2.1. Follow the master prompt and make sure my local changes are safe when you update the repo.
- **Output used:** docs/team/aly/test-plan.md and test-runs.csv, Espresso dependency in android/app/build.gradle, StartingFlowTest.java, TASK.md and TASKS/T2/T2.1.md. Local branch feature/t2-1-qa based on 521a114. No PR.
- **How it was tested or checked:** Compared 22 unique cases with all 20 PRD IDs. Gradle lintDebug (0 errors, 126 warnings), testDebugUnitTest (225 passed), checkstyleMain, assembleDebug and assembleDebugAndroidTest succeeded. Filtered connectedDebugAndroidTest passed both navigation tests on Medium_Phone AVD Android 17. Backend npm test passed 414 tests on Node 26.14.0. Original files matched backup SHA-256 hashes.
- **What the human changed or rejected:** TODO (Aly)
- **What the human understands and can explain:** TODO (Aly)
- **Limits:** Project targets Node 22. Physical device, account verification, full main flows, NFR runs and human review not verified.

## 2026-12-22 · T2.1 student account integration · FR1.1 and FR1.2

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Exercise registration, verification and login using Android and Firebase emulators.
- **Prompts (exact):**
  > Okay, let's continue T2.1 with the registration, verification and login integration tests. Do you need anything from me?
- **Output used:** StudentAccountFlowTest.java, docs/team/aly/test-plan.md, docs/team/aly/test-runs.csv and TASKS/T2/T2.1.md on feature/t2-1-qa. No PR.
- **How it was tested or checked:** The first login assertion targeted the banner container. After matching its child text, connectedDebugAndroidTest passed StudentAccountFlowTest (2/2) and StartingFlowTest (2/2) separately on Medium_Phone Android 17 with demo-jiran Auth and Firestore. Gradle lintDebug (0 errors, 126 warnings), testDebugUnitTest (up to date), checkstyleMain and assembleDebug passed. Backend npm test passed 414 tests on Node 22.24.0.
- **What the human changed or rejected:** TODO (Aly)
- **What the human understands and can explain:** TODO (Aly)
- **Limits:** Local verification code consumed by SDK. No real inbox, physical device, password change or UI logout tested.

## 2026-12-22 · T2.1 password reset and logout · FR1.2

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Extend the account suite and explain team Git conventions.
- **Prompts (exact):**
  > Okay, let's continue T2.1 with the password reset and logout integration tests. Oh yeah before that, do you know the format on comitting a push to the project?
- **Output used:** StudentAccountFlowTest.java, docs/team/aly/test-plan.md, docs/team/aly/test-runs.csv and TASKS/T2/T2.1.md on feature/t2-1-qa. No PR.
- **How it was tested or checked:** StudentAccountFlowTest passed 4/4 with no skips on Medium_Phone Android 17 using demo-jiran. Gradle lintDebug (0 errors, 126 warnings), testDebugUnitTest (up to date), checkstyleMain and assembleDebug succeeded. npm test passed 414 backend tests on Node 22.24.0.
- **What the human changed or rejected:** TODO (Aly)
- **What the human understands and can explain:** TODO (Aly)
- **Limits:** Reset requested in app and completed through the SDK with the emulator code. Real inbox, hosted reset page and physical device not verified.

## 2026-12-22 · T2.1 profile setup and first local commit · FR1.3

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Test profile setup, persistence and privacy. Commit T2.1 locally.
- **Prompts (exact):**
  > Okay, let's continue T2.1 with FR1.3 profile setup integration tests, then make our first commit following the team's format. Don't push yet, tell me first all the things that you've done.
- **Output used:** Extended StudentAccountFlowTest.java, docs/team/aly/test-plan.md, docs/team/aly/test-runs.csv and TASKS/T2/T2.1.md. First T2.1 commit on feature/t2-1-qa includes the earlier plan and authentication work. No push or PR.
- **How it was tested or checked:** Fixed an ambiguous tab_bar matcher by checking each tab, then corrected the test's hide/show inversion. Final Android 17 AVD runs passed 6 account/profile and 2 navigation tests with no skips. Server denied both unrelated private reads. Gradle lintDebug (0 errors, 126 warnings), testDebugUnitTest (up to date), checkstyleMain and assembleDebug passed. Node 22 npm test passed 414 tests. Checked 22 cases against 20 PRD IDs and validated CSV rows.
- **What the human changed or rejected:** TODO (Aly)
- **What the human understands and can explain:** TODO (Aly)
- **Limits:** Activity relaunch only. Device, process death, legacy profiles and connected-user privacy changes not verified.

## 2026-12-22 · T2.1 housing listing tests · FR2.1–FR2.3

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Push the first QA commit and continue with housing integration tests.
- **Prompts (exact):**
  > Okay, go ahead and push the first commit to my feature branch, then let's continue T2.1 with Module 2 housing listing integration tests.
- **Output used:** Verified remote feature/t2-1-qa at 1b9cc04. Local changes to HousingListingFlowTest.java, DemoStudentFixture.java, StudentAccountFlowTest.java, backend/scripts/room-prices-fixture.cjs, TASKS/T2/T2.1.md and Aly's test plan, CSV and fr2-1-room-save.md. No second push.
- **How it was tested or checked:** On Android 17, 2/3 housing tests passed. Adding Rooms returned to Home. RoomPricesPersistenceTest also failed (expected ok, got AUTH). Existing edits and access denials passed. PostListingScreenTest, RoomPricesScreenTest, SampleRoomCardTest and six StudentAccountFlowTest cases passed. Fixed test import issues and replaced the fixture's unsupported custom credential with emulator defaults. Verified fixture seeding and rejection of both unexpected ports. Gradle lint (0 errors, 126 warnings), unit test task, Checkstyle and debug builds passed. Node 22 npm test passed 414 tests.
- **What the human changed or rejected:** TODO (Aly)
- **What the human understands and can explain:** TODO (Aly)
- **Limits:** Android emulator and demo-jiran only. Draft injected at editor handoff. Worker upload, publication, search, filters, Evaluate Unit and physical device not verified. ClickUp issue pending.

## 2026-12-22 · T2.1 Housemates · FR3.1–FR3.3

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Continue roommate matching tests locally while the E2.2 issue is open.
- **Prompts (exact):**
  > Okay, let's continue T2.1 with Module 3 roommate matching integration tests while waiting for Gathan to fix E2.2. Don't push anything yet.
- **Output used:** RoommateMatchFlowTest.java, backend/scripts/t21-match-fixture.cjs, TASKS/T2/T2.1.md and Aly's test plan and CSV. Local only.
- **How it was tested or checked:** First retake timed out. Waited for the saved snackbar to clear before retaking. Final filtered connectedDebugAndroidTest passed all four cases on Android 17 with demo-jiran Auth and Firestore. Lint (0 errors, 126 warnings), testDebugUnitTest (up to date), checkstyleMain and assembleDebug succeeded. Node 22 npm test passed 414 tests. Fixture syntax and both emulator host guards checked.
- **What the human changed or rejected:** TODO (Aly)
- **What the human understands and can explain:** TODO (Aly)
- **Limits:** Synthetic weights and server data seeded with rankMatches. No automatic rescoring, Connection creation, chat unlock, Host request, Group screens or physical-device run. Recipient decisions via repository.

## 2026-12-22 · T2.1 Commute · FR4.1–FR4.3

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Test the available commute preview locally.
- **Prompts (exact):**
  > Okay, let's continue T2.1 with Module 4 commute integration tests while waiting for Gathan to fix E2.2. Don't push anything yet.
- **Output used:** CommuteFlowTest.java, TASKS/T2/T2.1.md, Aly's test plan and test-runs.csv. Local only.
- **How it was tested or checked:** Android 17 Medium_Phone AVD with demo-jiran Auth, Firestore and Functions. Four connected tests passed without skips. lintDebug (0 errors, 126 warnings), testDebugUnitTest (up to date), checkstyleMain and assembleDebug succeeded. Node 22 npm test passed 414 tests.
- **What the human changed or rejected:** TODO (Aly)
- **What the human understands and can explain:** TODO (Aly)
- **Limits:** Synthetic preview only. Real Listing and faculty, Room cards, route instructions, transit map and physical device remain untested.

## 2026-12-22 · T2.1 Household · FR5.1–FR5.3

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Local Household integration tests.
- **Prompts (exact):**
  > Okay, let's continue T2.1 with Module 5 household integration tests while waiting for Gathan to fix E2.2. Don't push anything yet.
- **Output used:** HouseholdFlowTest.java, backend/scripts/t21-household-fixture.cjs, TASKS/T2/T2.1.md, Aly's plan and CSV. Local only.
- **How it was tested or checked:** Removed a stray shell line after a compile error. Five tests passed on Android 17 Medium_Phone AVD with demo-jiran Auth and Firestore. Repeated after reseeding. Checked both emulator host guards and script syntax. lintDebug (0 errors, 126 warnings), testDebugUnitTest (up to date), checkstyleMain and assembleDebug succeeded. Node 22 npm test passed 414 tests.
- **What the human changed or rejected:** TODO (Aly)
- **What the human understands and can explain:** TODO (Aly)
- **Limits:** Android repository with seeded membership. No physical device, Unit UI, invite redemption, Group conversion, calculated balances, reminders, automatic rotation or rule acceptance.

## 2026-12-22 · T2.1 AI features · FR6.1–FR6.3

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Integration coverage for Module 6 without pushing.
- **Prompts (exact):**
  > Okay, let's continue T2.1 with Module 6 AI features integration tests while waiting for Gathan to fix E2.2. Don't push anything yet.
- **Output used:** backend/scripts/t21-ai.test.cjs, TASKS/T2/T2.1.md, Aly's test plan and CSV.
- **How it was tested or checked:** Fetched main and tested 589897a in an isolated snapshot. Node 22 with simulated responses and demo-jiran Auth and Firestore passed five cases. Pending E8.4 assertion got HTTP 403 instead of 200. The isolated backend initially lacked the reference price document. Restoring docs/product from the same revision resolved all 17 fixture failures and 556 tests passed. QA branch backend passed 414 tests. Android lintDebug (0 errors, 126 warnings), testDebugUnitTest, checkstyleMain and assembleDebug succeeded.
- **What the human changed or rejected:** TODO (Aly)
- **What the human understands and can explain:** TODO (Aly)
- **Limits:** No live Gemini calls, accuracy evaluation, UI tests or real agreements. The QA branch needs the newer modules or the isolated test instructions. No merge or push.

## 2026-12-23 · T2.1 Shared commute and NFR1–2

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Check Module 7 availability and exercise performance and privacy locally.
- **Prompts (exact):**
  > Okay, let's continue T2.1 with Module 7 shared commute integration tests while waiting for Gathan and Ilham. If it's not implemented yet, let's move on to NFR1 and NFR2 testing. Don't push anything yet.
- **Output used:** backend/scripts/t21-privacy.cjs, TASKS/T2/T2.1.md, Aly's test plan, CSV and evidence/2026-12-23.
- **How it was tested or checked:** Fetched bd2d79f in isolation. Verified k6 2.4.0 checksum. Local commute simulation passed 9022 checks. Auth and Firestore rules suites and 35 additional controls passed. The separate Household phone probe returned 200. The initial load cleanup regression lacked Git metadata in the archive. All seven passed in an isolated Git checkout. Backend tests passed 556 on main and 414 on the QA branch. Android lintDebug (0 errors, 126 warnings), testDebugUnitTest, checkstyleMain and assembleDebug succeeded on QA.
- **What the human changed or rejected:** TODO (Aly)
- **What the human understands and can explain:** TODO (Aly)
- **Limits:** No shared commute flow. Synthetic timings only. Privacy wording needs review. No live project, device or Storage testing. No merge or push.

## 2026-12-24 · T2.1 integration retest · FR1–6 and NFR2

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Prepare the local draft, integrate main and refresh outdated test expectations and evidence.
- **Prompts (exact):**
  > Okay, go ahead and commit and push the E7.6 fixes to PR #99 following the team's format, then let's get back to T2.1 and prepare the Draft PR. Don't push T2.1 yet.

  > Okay, let's safely update T2.1 with the latest main, fix the outdated integration tests, then rerun them and update the execution log. Follow the master prompt and don't push anything yet.
  > Okay, go ahead and commit T2.1 following the team's format, push it to my feature branch and create the Draft PR targeting main. Include the remaining issues and send me the PR link.
- **Output used:** StudentAccountFlowTest, HousingListingFlowTest, AI and privacy checks, test plan, CSV, T2.1 task and FR2.1 findings. Prepared the T2.1 draft for review against main with both FR2.1 failures and the NFR2 policy question.
- **How it was tested or checked:** [Retest](../team/aly/evidence/2026-12-24/README.md) on db9ff8c plus local QA. Build, lint, Checkstyle, 509 unit tests, 958 Jest tests and six AI tests passed. The first commute run lacked the Functions callable. A combined session passed. Two of 28 Android tests still reproduced FR2.1.
- **What the human changed or rejected:** TODO (Aly).
- **What the human understands and can explain:** TODO (Aly).
- **Limits:** Emulator only. Synthetic provider replies. Household phone policy and ClickUp link pending.

## 2026-12-24 · T2.1 room retest after #105 · FR2.1

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Integrate main after #99 and verify the Room fixes for #104.
- **Prompts (exact):**
  > Aly, I left comments on your PRs abqaryne/jiran#94, abqaryne/jiran#99 and abqaryne/jiran#104. Please do them in this order:\
  > \
  > #94: update your branch with main, fix the conflict in strings_unit.xml, and replace "Coming soon" on the Chores row.\
  > #99: do the same for the House rules row, after I merge abqaryne/jiran#94.\
  > abqaryne/jiran#104: update your branch, run the two room tests again, and update the log.\
  > \
  > Mark each PR as ready when it is done, and I will merge it. We also need the survey results for the report.
  > Can you check again if he’s merged #99 yet? If he has, go ahead and proceed with #104.
- **Output used:** PR #104, both AI log histories, T2.1 task, test plan, execution CSV, room finding and evidence summary.
- **How it was tested or checked:** Android 17 temporary Medium_Phone and demo-jiran. RoomPricesPersistenceTest 1/1 and HousingListingFlowTest 3/3 passed with a 3000 ms long-press timeout. Both debug builds, lintDebug, testDebugUnitTest, checkstyleMain and 983 backend tests passed.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Only the two requested instrumentation classes reran. No physical device, publication, deployment or phone policy retest.
- **Main refresh:** Merged 5fea9dd after #51 and kept both task updates in TASK.md. Android checks and 986 backend tests passed. Android sources, Firestore rules and the room fixture were unchanged since the device run.
