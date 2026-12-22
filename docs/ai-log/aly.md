# AI usage log: Aly

Add one entry per task, right after you finish it, in the same PR as the work. Copy the template from
[README.md](README.md). Do not guess or invent: write `not recorded` when something was not kept.

No entries yet.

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
