# AI usage log: Aly

Add one entry per task, right after you finish it, in the same PR as the work. Copy the template from
[README.md](README.md). Do not guess or invent: write `not recorded` when something was not kept.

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
