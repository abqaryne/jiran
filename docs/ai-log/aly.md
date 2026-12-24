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
