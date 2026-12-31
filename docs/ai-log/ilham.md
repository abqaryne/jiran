# AI usage log: Ilham

This version includes selected task excerpts. Full prompts and conversation history are excluded at the owner’s request. Appendix 2(b) still needs team review.

Add one entry per task, right after you finish it, in the same PR as the work. Copy the template from
[README.md](README.md). Do not guess or invent: write `not recorded` when something was not kept.

## 2026-12-06 · E8.1 Choose and set up the AI provider · AI (supports FR6.1, FR6.2, FR3.2)

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5); a web-fetch helper agent from the same tool read the Google pages
- **Task:** Read the project docs, then help pick the AI provider, record the Gemini free-tier terms, and write a small Worker-side Gemini client with unit tests.
- **Prompt (verbatim excerpt):**
  > use gemini api free tier
- **Output used:** On branch `feature/e8.1-ai-provider`, committed and pushed on 9 Dec 2026. New: `backend/functions/src/gemini-client.js`, `backend/functions/test/gemini-client.test.js`, `docs/research/ai-provider.md`. Changed: ADR-0011 in `ADR.md`, row #10 in `docs/product/ASSUMPTIONS.md`, `TASKS/E8/E8.1.md`, the E8.1 row in `TASK.md`. PR: not opened.
- **How it was tested or checked:** `npm test` in `backend/functions` on 6 Dec 2026: 18 suites, 394 tests passed (17 of them are the new Gemini client tests). Android checks not run (no Android change). The tests use a fake provider; no live Gemini call was made and no key was used. The Google facts (terms, pricing, models, regions) were read from the official pages on 6 Dec 2026 by the helper agent. The free-tier quota page needs sign-in and was not read.
- **What the human changed or rejected:** Recorded by the AI from the session, at Ilham's request (ADR-0012): Ilham chose the Gemini API free tier. Ilham pointed out that the key had not been given to the AI or the project, so the key stays out of the chat and the repository and the client takes it only from the Worker. No hand edits to the code were seen in this session. On 21 Dec 2026 Ilham asked the AI to finish this field and added nothing else.
- **What the human understands and can explain:** Not written by Ilham: on 21 Dec 2026 Ilham asked the AI to complete the log, so what Ilham understands is not verified. Topics Ilham should be able to explain: why only the Worker calls Gemini and the app never does; why the key goes in the `x-goog-api-key` header and not the URL; what `{ok, data, aiGenerated}` and `{ok: false, reason}` are for and what the app does on `ok: false`.
- **Limits:** No live call, so 3 request fields and the key header are not confirmed against the current API reference. Free quota, latency and Malay quality not measured. The free-tier data terms conflict with the private contract check (ADR-0005); Ary had not decided yet (Ary answered on 8 Dec 2026, see the next entry). The Claude column is not measured (no free plan).

## 23 Dec 2026 · Publication follow-up

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Submit the prepared draft pull requests and ask Ary to confirm the AI response format.
- **Prompt (verbatim excerpt):**
  > now pr finished tasks. also check comments
- **Output used:** Opened drafts #83–#87 for the provider, Match reasons, contracts and reports, then #88–#92 for assumptions, API formats, video, report and log review. Posted [the E0.6 question](https://github.com/abqaryne/jiran/pull/62#issuecomment-7988470878).
- **How it was tested or checked:** Confirmed the ten draft numbers, source and target branches, open status and comment URL with GitHub CLI. No product code changed.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** Drafts await review. No merge, deployment or human approval is implied.

## 2026-12-09 · E8.1 Write Ary's Gemini answers into the docs · AI (supports FR6.1, FR6.2, FR3.2)

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5)
- **Task:** Write the Gemini free-tier issue up for Ary, commit and push it, pull Ary's answers, and write them into the docs.
- **Prompt (verbatim excerpt):**
  > put this issue in docs then i will send to ary
- **Output used:** `docs/team/ilham/2026-12-06-gemini-free-tier-questions.md` (commit 7d6daac, pushed to `feature/e8.1-ai-provider`; Ary added the answers in 48672aa). Then, committed and pushed on 9 Dec 2026, together with `backend/scripts/gemini-smoke.cjs`: ADR-0011 update, PRD section 6, the section 9 stack table and open question 3, the Constraints of E3.5 (plus subtask 4 on retry and timeout), E6.3, E8.1, E8.2, E8.3 and T4.1, and `docs/research/ai-provider.md`.
- **How it was tested or checked:** Docs only. The wording was compared with Ary's answer table; `npm test` rerun on 9 Dec 2026: 18 suites, 394 tests passed. No live Gemini call; the key is not set.
- **What the human changed or rejected:** Recorded by the AI from the session, at Ilham's request (ADR-0012): Ilham asked for the issue doc and sent it to Ary. Ilham asked why not `gemini-3.8-flash`; Flash-Lite stayed the default after the smoke test. Ilham created the key, read the free limits in AI Studio and shared the chart; Ilham's first figure of 250k RPD was corrected to TPM from that chart. Ilham replaced the key after it was exposed in the chat. Ilham asked whether the HTTP-status fix belonged to E8.1 and moved it to E3.5 subtask 4 instead. On 21 Dec 2026 Ilham asked the AI to finish this field and added nothing else.
- **What the human understands and can explain:** Not written by Ilham: on 21 Dec 2026 Ilham asked the AI to complete the log, so what Ilham understands is not verified. Topics Ilham should be able to explain: why only sample agreements go to Gemini (free-tier data terms, ADR-0005); what 15 RPM and 500 RPD mean for the evaluation and for a real launch; what the smoke test showed and why 3 requests are not an evaluation.
- **Limits:** The recommended options in the questions doc were drafted by the AI; Ary chose from them. The free quota (15 RPM, 250K TPM, 500 RPD) was read by the AI from where the Limit line sits on Ilham's AI Studio chart; Ilham's first guess of 250k RPD was the TPM. The AI wrote `backend/scripts/gemini-smoke.cjs` and ran it once on 9 Dec 2026 (6 live requests): Flash-Lite 3 of 3 correct, 3.8 Flash 1 of 3 (2 `provider-error`). The key Ilham saved in `.dev.vars` was shown to the AI by the tool's file-change notice; Ilham replaced the key; a second Flash-Lite run with the new key gave 2 of 3 correct and 1 `provider-error`. The on-screen wording for the E8.3 "sample agreements only" notice is not decided.

## 2026-12-23 · E0.6 format decision update · AI contracts

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-5.6-luna)
- **Task:** Apply Ary's recorded decision to retain the tested direct response formats and remove the stale wrapper constraint.
- **Prompt summary (abridged):** `Resume E0.6 ... Apply Ary's decision to your E0.6 task constraint and stale AI notes in your branch. Match the three tested response formats including failure/fallback flags.`
- **Output used:** Updated `TASKS/E0/E0.6.md`, `docs/engineering/api-contracts.md` and the E0.6 row in `TASK.md`.
- **How it was tested or checked:** Compared `e936a6f` task, contract and `ai-contract-examples.test.js` evidence. Codex (GPT-6) checked the function name and retained the three-sentence limit against the original constraint. Existing contract test result and final Android result were not rerun in this resumed session.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** Aaron and Ilham's agreement remains not recorded. No live claims, deployment or external comments.

## 2026-12-21 · E3.5 plain-language search function (mock filters) · FR6.1

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5), in a session started from Ilham's E8.1 session
- **Task:** Read the E3.5 task and docs, report the story, what exists and the next step; then build subtask 1, the server function that turns English or Malay text into Room filters, against mock filters, with Jest tests.
- **Session brief (verbatim excerpt):**
  > First tell me the story and FR it belongs to, what exists now, and the smallest useful next step.
- **Output used:** subtask 4: `gemini-client.js` returns the HTTP `status` on a failure and can retry once after a 503; search uses a 6 s timeout per try and one retry. Subtask 1: `backend/functions/src/search-request.js` (`parseSearchRequest`, `normalizeFilters`), `backend/functions/test/search-request.test.js`, E3.5 task file (status, subtasks 1, 5, 6, Files and tests) and its `TASK.md` row, on branch `claude/e3-5-ai-search-fb526d`. PR: see the E3.5 pull request to Ary (21 Dec 2026).
- **How it was tested or checked:** `npm test` in `backend/functions` on 21 Dec 2026: 21 suites, 455 tests passed after subtask 1 (24 new), 464 after subtask 4. Tests use a fake fetch. No live Gemini call; the Android checks were not run because no Android code changed.
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** The filter field names (`minRentSen`, `maxRentSen`, `roomTypes`, `areaIds`, `forGender`, `amenities`, `maxTravelSeconds`) are a proposal by the AI, not agreed with Gathan (E3.2). Area and amenity lists copy the E2.4 fictional seed data. The input guards (300 characters, 10 unmatched words of 80 characters), the 6 s search timeout and the single 503 retry were chosen by the AI after Ilham said "just do it"; Ilham has not checked the values. A 13.7 s reply like the one in the E8.1 smoke test would now time out and show the manual filters. The prompt to Gemini was never run live, so accuracy is not verified. There is no Worker route and no sign-in check yet (Aaron's area). The 50 test requests "written by surveyed students" do not exist.

## 2026-12-22 · E6.3 Match reasons (server module) · FR3.2

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5), in a session started from Ilham's E8.1 session
- **Task:** Read the project docs and the E6.3 task file, check whether E6.2 is on main, then build the server side of the match reasons: Gemini writes 2 or 3 sentences from the score breakdown, with rule-generated reasons as the fallback, plus unit tests.
- **Session brief (verbatim excerpt):**
  > Task: E6.3 Match reasons (FR3.2, P0)
- **Output used:** On branch `feature/e6.3-match-reasons`. New: `backend/functions/src/match-reasons.js`, `backend/functions/test/match-reasons.test.js`. Changed: `backend/functions/package.json` (syntax check), `TASKS/E6/E6.3.md`, the E6.3 row in `TASK.md`, the `explainMatch` note in `docs/engineering/api-contracts.md`. PR: see the PR for this branch.
- **How it was tested or checked:** `npm test` in `backend/functions` on 22 Dec 2026: 21 suites, 460 tests passed (29 new). The tests run the real `rankMatches` on the fictional fixture profiles and use a fake fetch: no key, no live Gemini call. Android checks not run (no Android change).
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** No live Gemini call, so Gemini's real answers, their quality in Malay, and whether they pass `checkAiReasons` are not measured. The Malay rule text and factor names were written by the AI and are not checked by a Malay speaker. The guard values (160 characters, 6 s limit) were proposed by the AI and accepted by Ilham on 22 Dec 2026. The check that a `different` factor is named is a word list, so a correct AI sentence that uses other words falls back to rule reasons. Not built: the Worker route, the write to `matches`, the Android display with the AI-generated label and rating.

## 2026-12-23 · E8.4 discard saved report note

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-5.6-luna)
- **Task:** Add an explicit local discard action for a saved report note whose remote acceptance is unknown, without deleting remote reports.
- **Prompts (exact):**
  > finish everything you can without waiting for the others.
- **Output used:** Added account- and storage-gated discard behavior to `AiReportViewModel` and `ReportNotes`, a confirmed Material dialog in `AiReportSheet`, design-system button resources, tests, and E8.4 tracker updates.
- **How it was tested or checked:** Android offline lint, unit tests, Checkstyle and debug assembly passed after adding discard safeguards and tests. Backend Jest passed 24 suites and 610 tests using the installed sibling dependency.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** Device UI, Rules, remote report deletion and QA acceptance were not verified. Discard removes only the private local copy.

## 2026-12-22 · E8.2 Sample agreements and the contract function · FR6.2, FR6.3

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5), in a session started by another Claude Code session
- **Task:** Write 10 fictional tenancy agreements and their reference answers, and the server function `checkContract` that marks each clause Red flag, Check or OK with a plain-language summary, with a failure reason and no result when the AI fails.
- **Session brief (verbatim excerpt):**
  > This session's story: E8.2
- **Output used:** On branch `feature/e8.2-contract-check` (cut from `feature/e8.1-ai-provider`, merges after PR #29). New: `backend/functions/fixtures/contracts/` (10 agreements, `references.json`, `README.md`), `backend/functions/src/contract-check.js`, `backend/functions/test/contract-check.test.js`. Changed: the `checkContract` stub in `docs/engineering/api-contracts.md`, `TASKS/E8/E8.2.md`, the E8.2 row in `TASK.md`. PR: not opened.
- **How it was tested or checked:** `npm test` in `backend/functions` on 22 Dec 2026: 21 suites, 483 tests passed (52 new). The tests use a fake Gemini reply; no live call was made and no key was used. Android checks not run (no Android change).
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** The open choices were taken from the written docs, at Ilham's request: the name `flags` from schema 2.14 and PRD Section 8, the samples-only rule from ADR-0011. That code splits the clauses was chosen by the AI because the docs say nothing about it. The agreements and reference answers were written by the AI, not by hand by Ilham; Ilham and Aly have not checked them. Rents and other amounts in them are invented, not estimates. The guard values (text length, 40 clauses, summary lengths) are proposed by the AI. The number check accepts any number that appears somewhere in the agreement, so it misses a real number used in the wrong clause. The Worker upload route is not built (proposed to Aaron). The retention conflict (PRD file deletion vs schema "not retained") is flagged to Gathan, not decided. Flags found and false alarms are not counted (E8.5).

## 2026-12-22 · E3.5 filter names follow RoomFilter · FR6.1

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5), in the E3.5 session, on a request relayed by Ilham's E8.1 session
- **Task:** Check PR #34 and its comments, and fix what is needed: Ary's comment asked for the search output fields to match Gathan's `RoomFilter` (#33).
- **Prompt (verbatim excerpt):**
  > check all the pr and the comments first. fix whats needed
- **Output used:** `backend/functions/src/search-request.js` and its tests: `minRentSen`, `maxRentSen`, `forGender`, `maxTravelSeconds` renamed to `minBudgetSen`, `maxBudgetSen`, `genderFilter`, `maxTravelMinutes` (whole minutes, no seconds conversion); the keys Gemini answers with were renamed the same way. `parseSearchRequest` section in `docs/engineering/api-contracts.md`; E3.5 subtask 5 marked done. Branch `feature/e3.5-roomfilter-names`, not pushed.
- **How it was tested or checked:** `npm test` in `backend/functions` on 22 Dec 2026: 23 suites, 556 tests passed (26 in `search-request.test.js`). The area and amenity values were compared by eye with `FiltersBottomSheet.java` on `main`: they are the same. No live Gemini call.
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** The Android side does not call `parseSearchRequest` yet, so the JSON-to-`RoomFilter` mapping is not tested end to end. The renamed prompt keys were not tried on the live API.

## 2026-12-22 · E8.1 Speed and Malay/English quality on 20 sample requests · supporting work (FR6.1)

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.6)
- **Task:** Do the follow-up Ary asked for on PR #29: measure Gemini's speed and Malay quality on 20 sample requests.
- **Prompt (verbatim excerpt):**
  > have you fixed everything asked from arys comments
- **Output used:** New: `backend/functions/fixtures/search-sample-requests.json`, `backend/scripts/gemini-measure.cjs`, `backend/functions/test/search-sample-requests.test.js`. Changed: `docs/research/ai-provider.md`, `docs/product/ASSUMPTIONS.md` row #10, `TASKS/E8/E8.1.md`. Branch `feature/e8.1-measure-samples`.
- **How it was tested or checked:** Two live runs of the 20 requests on `gemini-3.5-flash-lite` with Ilham's free-tier key (44 calls): 19 and 17 right, all answered, median 1,326 ms and 1,277 ms. Between the runs only the waiting time between requests was changed. `npm test` in `backend/functions`: 24 suites, 579 tests passed (23 new). Android checks not run (no Android change).
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** The requests and expected answers were written by the AI before the first run and are not checked by a human. They are not survey answers and not the E8.5 evaluation. Times were measured from a laptop, not the Worker. The three misread requests are reported, not fixed.

## 2026-12-22 · E8.5 AI evaluation for the report · FR6.1, FR6.2, FR3.2

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.6), in a session started by another Claude Code session. Model under test: `gemini-3.5-flash-lite`
- **Task:** Measure search accuracy on 50 requests and flags found and false alarms on the 10 sample agreements, and prepare the match reason rating sheet.
- **Session brief (verbatim excerpt):**
  > This session's story: E8.5 AI evaluation for the report.
- **Output used:** On branch `feature/e8.5-ai-evaluation`. New: `backend/functions/fixtures/search-evaluation-requests.json`, `backend/functions/fixtures/match-rating-pairs.json`, `backend/scripts/ai-evaluate.cjs`, `backend/scripts/ai-evaluation-score.cjs`, `backend/scripts/rating-sheet.cjs`, `backend/functions/test/ai-evaluation.test.js`, `docs/research/ai-evaluation.md` and the folder `docs/research/ai-evaluation/`. Changed: `TASKS/E8/E8.5.md`, its row in `TASK.md`, `docs/README.md`. PR: the pull request of this branch.
- **How it was tested or checked:** One live run on 22 Dec 2026 with Ilham's free-tier key, 81 calls (61 search, 10 contracts, 10 match reasons): search 44 of 50 correct (88%, target 90% not met), contracts 17 of 29 risky clauses found and 3 false alarms with 4 agreements unanswered, 9 of 10 match explanations written by the AI. The requests, expected answers and scoring were committed (9bac4ff) before the run. `npm test` in `backend/functions`: 25 suites, 637 tests passed (58 new). Android checks not run (no Android change).
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** The AI wrote the 50 requests, the expected filters, the 10 pairs and the scoring rules; no human has checked them. They are not survey answers, although PRD section 6 asks for survey-written requests. The contract results are provisional because the AI also drafted the reference answers. The parent session, not Ilham, cleared the 10 match reason calls from the written rules (Q2 in the Gemini questions document). No Malay speaker has checked the Malay reasons. No student has rated the reasons, so the mean is not recorded. One run from a laptop, not the Worker.

## 2026-12-22 · E8.3 Upload and result screens · FR6.2, FR6.3

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5), in a session started by another Claude Code session; Figma read through the Figma connector
- **Task:** Build the private Contract check upload and result screens (Figma 31:562 and 31:588) with loading, empty and error states and early deletion, a ViewModel and a repository for the `checkContract` result shape, the entry points from a chat and Profile, and JUnit tests.
- **Session brief (verbatim excerpt):**
  > This session's story: E8.3 Upload and result screens (FR6.2, P0, due 20 Dec, waits for E5.2)
- **Output used:** On branch `feature/e8.3-contract-screens` (cut from `feature/e8.2-contract-check`, merges after PR #29 and PR #37). New: `domain/contract/` (`ContractFlag`, `ContractResult`, `ContractFile`, `ContractProblem`), `data/ContractCheckRepository`, `data/PendingContractCheckRepository`, `ui/contract/` (upload and result fragments, ViewModel, `ContractCheckEntry`, `ContractUi`), three layouts, `strings_contract.xml`, two drawables, `xml/contract_file_paths.xml`, the debug `ContractCheckPreviewActivity` with its sample repository and fragments, three test classes, `docs/team/ilham/e8.3-screens/`. Changed: `nav_main.xml`, `ShellActivity` (tab bar hidden on the two screens), `AndroidManifest.xml` (FileProvider), `InfoBannerView.setIcon`, the component gallery, `TASKS/E8/E8.3.md`. Then, in the parent session: main merged in (three conflicts, both sides kept: `ComponentGalleryActivity`, its layout, `ShellActivity`), E8.3 task file corrected, PR opened from `feature/e8.3-contract-screens`.
- **How it was tested or checked:** `./gradlew lintDebug testDebugUnitTest checkstyleMain assembleDebug` in `android/` on 22 Dec 2026: BUILD SUCCESSFUL, 252 unit tests, 0 failures (27 new: `ContractResultTest` 11, `ContractFileTest` 4, `ContractCheckViewModelTest` 12). The worktree has no `local.properties`, so the run used `ANDROID_HOME` set to the local SDK. The debug preview was installed on the `Medium_Phone_API_37.0` emulator and each state was captured (`docs/team/ilham/e8.3-screens/`) and compared by the AI with the two Figma frames. `npm test` not run (no backend change). After merging main, the same Android checks were rerun: BUILD SUCCESSFUL, 344 unit tests, 0 failures; the screenshots were not retaken.
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** Choices were taken by the AI from the written docs, as the task asked; each one and its source is in the E8.3 task file (*Constraints*, "Settled while building"). The AI chose 5,000,000 bytes for "5 MB", the PDF/JPEG/PNG list, refusing a whole result when one flag is malformed, the confirm step before delete, and the wording of the no-file, sample-only warning, empty and error texts; none of these wordings is in Figma or reviewed by Ary. The check is a stub that always answers "not available right now" because the Worker upload route is not built (Aaron). No real screen calls the entry points yet (the chat is on main since PR #28 but still shows "later"; Profile E10.1 is not built). Not verified: the file picker, camera and PDF page count on a device; delete against Firestore or the emulator; the Rules and the Access table rows (`product-rules-smoke.cjs`, new on main, covers own create, own read and another student's read; not run for this story). The result-screen sample text is copied from the Figma frame, not produced by the AI service.

## 2026-12-22 · E8.4 AI labels and reporting a wrong result · FR6.3

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.6), in a session started by another Claude Code session; Figma read through the Figma connector
- **Task:** Build one shared "AI-generated" label with a help text, a "Report a wrong result" sheet that never loses the note, and the `aiReports` collection with Security Rules and emulator tests; connect them to the contract result.
- **Session brief (verbatim excerpt):**
  > Task: E8.4 AI labels and reporting a wrong result (FR6.3, P0)
- **Output used:** On branch `feature/e8.4-ai-labels` (cut from `feature/e8.3-contract-screens`). New: `AiLabelView`, `AiReportSheet`, `AiReportViewModel`, `AiFeature`, `AiReport`, `AiReportRepository`, `FirestoreAiReportRepository`, `sheet_ai_report.xml`, `strings_ai.xml`, `backend/scripts/ai-report-rules.cjs`, four test classes, the debug `SampleAiReportRepository`, `docs/team/ilham/e8.4-screens/`. Changed: `backend/firestore.rules`, `product-rules-smoke.cjs`, `ContractResultFragment` and its layout, `schema.md`, `DESIGN.md`, the E8.3 and E8.4 task files, `TASK.md`. The official Firebase skill `firestore-rules-creation` was read before the Rules were written. PR: see the PR for this branch.
- **How it was tested or checked:** On 22 Dec 2026: `./gradlew lintDebug testDebugUnitTest checkstyleMain assembleDebug`: BUILD SUCCESSFUL, 364 unit tests, 0 failures (20 new). `npm test`: 23 suites, 556 tests passed. Firebase emulator smoke (`demo-jiran`): passed, 539 denials and 168 permissions, of which `aiReports` 23 and 5. `AiReportIntegrationTest` on the Android emulator against the Auth and Firestore emulators: a report was sent, one was refused by the Rules, one was queued offline and sent after reconnecting. Its first run failed because the first connection took longer than 5 seconds; the test now accepts "queued" before "sent" there. The preview was walked through and compared with Figma `31:588` by the AI; the note stayed after closing the sheet and after rotating.
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** The Rules are a prototype and need Gathan's review; they are not deployed. The AI chose: no reporter UID, an ID only for contract checks, a required note of at most 500 characters, the 5-second wait, the info icon, and all help and error texts. The label is on the contract result only, because no Android screen shows AI search filters or AI match reasons yet. The contract check is still a stub, so the real app cannot reach the label or the report link. Not verified: TalkBack, large fonts, a docked keyboard, a real device, and a queued report after the app restarts. No live Gemini call was made.

## 2026-12-22 · E3.5 AI search screen and Worker route · FR6.1

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.6), in a session started by another Claude Code session; Figma read through the Figma connector
- **Task:** Build E3.5 subtasks 2 and 6: the search screen that shows the AI's filters for editing before rooms load, with manual filters when the AI is down, and the Worker route that verifies the Firebase ID token itself.
- **Session brief (verbatim excerpt):**
  > a student types a request in English or Malay on the Rooms screen, sees and edits the AI-generated filters, and only then runs the search
- **Output used:** On branch `feature/e3.5-search-screen` (cut from `feature/e8.4-ai-labels`, with `feature/e3.5-roomfilter-names` merged in). New: `backend/worker/search.js`, `firebase-token.js`, `backend/scripts/search-worker-local.cjs`, `search-worker.test.js`; `PlainSearchFragment`, `PlainSearchViewModel`, `SearchFiltersSheet`, `SearchReading`, `RequestLanguage`, `WorkerEndpoint`, `SearchRequestRepository`, `WorkerSearchRequestRepository`, two layouts, `strings_search.xml`, a debug preview, five test classes, `docs/team/ilham/e3.5-screens/`. Changed: `index.mjs`, `wrangler.toml`, `gemini-client.js` (redirect setting), `RoomsFragment`, `FiltersBottomSheet`, `SearchBarView`, `nav_main.xml`, the E3.5 task file, `api-contracts.md`, `DESIGN.md`, the Worker README. PR: see the PR for this branch.
- **How it was tested or checked:** On 22 Dec 2026: `./gradlew lintDebug testDebugUnitTest checkstyleMain assembleDebug`: BUILD SUCCESSFUL, 383 unit tests, 0 failures. `npm test`: 24 suites, 610 tests passed; `npm run check` passed. The bundled Worker was run in Cloudflare's local runtime with a test signing key and no network: signed token accepted, unsigned tokens refused in production mode. `SearchRequestIntegrationTest` passed on the Android emulator against the Auth emulator and the real route with a fake AI. The AI then logged in to the real app with a fictional student and walked through: type a request, remove the travel time, show rooms, AI failure, Worker not reachable, back. Screens were compared with Figma `31:326` and `41:1278` by the AI.
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** The Worker is not deployed and has no key, so the installed app shows "AI search is not available". No live Gemini call was made for this work, and no real Firebase token was used. The token check and the route need Aaron's review; `SearchReading` and `PlainSearchViewModel` need Ilham's. There is no limit per student yet. The AI chose the route path, the body limit, the language word list, the same-amount warning, and the texts not drawn in Figma; each is marked in the E3.5 task file. Subtask 3 (50 requests by surveyed students) is not done. Not verified: a real phone and TalkBack.

## 2026-12-23 · E8.5 report tables · FR6.1, FR6.2, FR3.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Prepare the Section 5 contribution and verify scoring from the saved run.
- **Session brief (verbatim excerpt):**
  > Goal: Complete Ilham’s required dated evaluation tables for the report using the original run and verify scoring.
- **Output used:** docs/team/ilham/e8.5-report.md, backend/functions/test/ai-evaluation.test.js, TASK.md and TASKS/E8/E8.5.md. No PR opened.
- **How it was tested or checked:** Offline report and ratings commands reproduced 44/50 correct searches, 17/29 detections, 3/63 false alarms and zero completed rating sheets. `npm.cmd test` passed all 640 tests in 25 suites using the existing sibling Jest installation. Android checks passed 317 tests with zero failures or errors, lint reported no errors, Checkstyle was clean, and the debug APK was produced.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** AI-drafted requests differ from the survey-written set required by the PRD. Reference review, Malay review, student ratings, report assembly and QA are not verified. No live calls or changes to the original data.

## 2026-12-23 · E8.3 manifest review resolution · FR6.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-5.6-luna)
- **Task:** Resolve Ary's review request while preserving both debug contract and post previews.
- **Prompt:** Omitted by owner request. See the task description above.
- **Output used:** Moved only the existing `ContractCheckPreviewActivity` manifest block below `PostPreviewActivity`. Updated `TASKS/E8/E8.3.md` with the review resolution.
- **How it was tested or checked:** LF-normalized disposable `git merge-file -p` using base `589897a`, this branch, and `bd2d79f` exited 0 with no conflicts and found exactly one each of `MoveInPreviewActivity`, `ContractCheckPreviewActivity` and `PostPreviewActivity`. `gradlew.bat --offline --max-workers=2 lintDebug testDebugUnitTest checkstyleMain assembleDebug` passed with `BUILD SUCCESSFUL`.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** Device screenshots and QA were not rerun. No merge or push was performed.

## 2026-12-23 · E8.4 smoke-check ordering review

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-5.6-luna)
- **Task:** Continue the E8.4 review by preserving both report Rules checks in the smoke script.
- **Prompt:** Omitted by owner request. See the task description above.
- **Output used:** Moved the existing `checkAiReportRules` invocation intact to immediately before `checkReportRules` in `backend/scripts/product-rules-smoke.cjs`. Updated `TASKS/E8/E8.4.md` with the review follow-up.
- **How it was tested or checked:** `node --check` and `npm test` run after the change.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No Rules, Android, merge, deployment or live operation changes. Exact test output is recorded by the coordinating session.

## 2026-12-23 · E8.4 import conflict review

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-5.6-luna)
- **Task:** Continue E8.4 queue work and preserve the AI report import while Aaron's Worker contract repository changes are integrated.
- **Prompt (verbatim excerpt):**
  > commit, push, and pr for every finished task
- **Output used:** Moved only `FirestoreAiReportRepository` above `ContractCheckRepository` in `ContractResultFragment.java`. No functionality or teammate code was changed.
- **How it was tested or checked:** Android Gradle checks requested by the coordinating session. Backend checks reused unchanged.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** PR #76 integration and push are handled by the coordinator. No merge or live operation was performed.

## 2026-12-23 · Plain-language search verification · FR6.1

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-5.6)
- **Task:** Compare E3.5 with E3.2 filter definitions and verify English and Malay manual fallback.
- **Prompt:** Omitted by owner request. See the task description above.
- **Output used:** `PlainSearchViewModelTest.java`, `TASKS/E3/E3.5.md`, and `TASK.md`.
- **How it was tested or checked:** Compared `RoomFilter`, `FiltersBottomSheet`, `SearchReading`, and the draft confirmation flow. Existing Android XML reports show 8 `PlainSearchViewModelTest` tests with 0 failures, including English and Malay fallback. `npm.cmd test` passed 24 suites and 610 tests. `git diff --check` passed.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** Aaron review and Worker deployment remain pending. Survey-written requests remain unavailable. Live Gemini, real Firebase tokens, device interaction, and TalkBack were not verified.

## 2026-12-23 · Search AI limiter review · FR6.1

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-5.6)
- **Task:** Apply the review request to use the shared `AI_LIMITER` on `/search-request`.
- **Prompt:** Omitted by owner request. See the task description above.
- **Output used:** `backend/worker/search.js`, `backend/worker/wrangler.toml`, `backend/functions/test/search-worker.test.js`, and E3.5 task record.
- **How it was tested or checked:** `npm.cmd test -- --runInBand` passed 24 suites and 612 tests. Android checks were reused from the prior verified run with 384 passing tests, clean lint/Checkstyle and APK. `git diff --check` was run.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No deployment or live limiter was verified. The quota values are the shared PR-74 binding values and were not invented in this change.

## 2026-12-23 · E8.1 provider evidence · FR6.1, FR6.2, FR3.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Reconcile provider documentation with the saved E8.5 evaluation.
- **Session brief (verbatim excerpt):**
  > Goal: Complete outstanding Ilham-owned provider documentation with existing E8.5 evidence only.
- **Output used:** `docs/research/ai-provider.md`, `TASKS/E8/E8.1.md`, `TASK.md` and this entry. Local branch `feature/e8.1-evidence`. PR not recorded.
- **How it was tested or checked:** Compared ff156d5 with the saved contract timings and ran `node scripts/ai-evaluate.cjs report` offline. `npm.cmd test` passed 637 tests across 25 suites with the sibling worktree's Jest dependencies. The sandbox could not see the SDK. With local SDK access, `gradlew.bat --offline --max-workers=2 lintDebug testDebugUnitTest checkstyleMain assembleDebug` passed (53 tasks). Gradle packaged libdatastore_shared_counter.so unstripped.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No credentials accessed, deployment, live calls or Claude run. Production secret and review pending with Aaron. Survey inputs, human reference review, student ratings and QA not verified.

## 2026-12-23 · Android Match reasons · E6.3 / FR3.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Display validated AI reasons with the shared AI-generated label and report action, preserve score and rule fallback.
- **Prompt:** Omitted by owner request. See the task description above.
- **Output used:** Android Match reader, `MatchReasons`, UI wiring, tests, E6.3 task records. No PR or external send.
- **How it was tested or checked:** Existing reports show 388 Android tests with 0 failures/errors, 0 lint errors, clean Checkstyle, APK present, and 610 backend tests passed. `git diff --check` is run before commit.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** Device rendering, Figma comparison, live Gemini, production writes, report submission, Malay speaker review and user ratings are not verified. Aaron’s E6.2 writer and an agreed Android rating contract remain pending.

## 2026-12-23 · PR #81 compatibility check · E6.3 / FR3.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-5.6-luna)
- **Task:** Continue E6.3 only, compare Android reader fallback behavior with Aaron's open E6.2 writer, add focused tests for scored rule-only and null-score fields, update stale task wording, and commit locally.
- **Session brief (verbatim excerpt):**
  > Check Ilham's Android reader
- **Output used:** One Android unit test, E6.3 task wording and this log entry. No Aaron code was edited.
- **How it was tested or checked:** Existing Android and backend results were retained from the prior unchanged build. `git diff --check` was run before the local commit.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** PR #81 remains open. Gemini integration, language/quota decisions, device rendering and rating submission are not verified.

### E6.3 follow-up · 23 Dec 2026

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Confirm the fallback decision and verify the test result for 285e09d.
- **Prompt (verbatim excerpt):**
  > Keep rule text only until Ary and Aaron decide.
- **Output used:** Keep rule text until Ary and Aaron decide. The separate E0.6 format question is pending. The longer prompt above was a session instruction.
- **How it was tested or checked:** Inspected the diff and test XML. One new test covers two cases. Android reported 389 tests with zero failures or errors. Git diff check passed.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No live verification. GitHub CLI signed out. No message posted.

## 2026-12-23 · E8.2 sample evidence · FR6.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Reconcile E8.2 with the saved ten-agreement evaluation.
- **Session brief (verbatim excerpt):**
  > Goal: Check the written FR6.2 requirements and reconcile the task record with the measured ten samples.
- **Output used:** Updated `TASKS/E8/E8.2.md` and `TASK.md` with provisional counts and the missing upload route. No PR opened.
- **How it was tested or checked:** Recomputed the saved ff156d5 results via `node scripts/ai-evaluate.cjs report` in backend. Found 17/29 risky clauses and 3/63 false alarms across ten agreements. `npm.cmd test` passed 637 tests across 25 suites using the supplied sibling dependencies. The separate contract suite passed 52 tests. After a Gradle cache lock denial, the offline Android rerun with Android Studio Java and two workers passed lintDebug, testDebugUnitTest, checkstyleMain and assembleDebug. Gradle packaged libdatastore_shared_counter.so unstripped.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No new live calls. Four recorded HTTP 503 responses. Human checks of the draft references, upload and access checks, retention decision and QA remain unverified.

## 2026-12-23 · Sample agreement verification · E8.2 FR6.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6 and GPT-5.6-luna)
- **Task:** Compare the evaluation inputs with the sample PDFs in Aaron’s open PRs and correct the E8.2 status.
- **Prompt:** Omitted by owner request. See the task description above.
- **Output used:** Updated TASKS/E8/E8.2.md. Archived idle project sessions.
- **How it was tested or checked:** Ran the project PDF parser offline against PRs #74 and #76. All ten sample texts matched in each after whitespace normalisation. Compared source agreements, references.json and contract-check.js byte for byte with 64e7a52. Git diff check passed. No application code changed.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No deployment, live request, phone test or human reference review.

## 2026-12-23 · E8.3 upload and result states · FR6.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Check Ilham's Android screens against E8.3 and fix failure and privacy gaps.
- **Session brief (verbatim excerpt):**
  > Goal: Finish only concrete unmet requirements assigned to Ilham for FR6.2 screens.
- **Output used:** ContractFile, ContractUi, ContractUploadFragment, ContractResultFragment, ContractCheckViewModel and four ContractCheckViewModelTest cases. Updated TASK.md and TASKS/E8/E8.3.md. Local changes only.
- **How it was tested or checked:** Compared the screen code with the E8.3 states and PRD. npm.cmd test passed 610 tests across 24 suites using the existing sibling dependencies. The Gradle wrapper lock initially returned Access is denied. With cache access, gradlew --offline --max-workers=2 lintDebug testDebugUnitTest checkstyleMain assembleDebug passed (387 tests including 31 contract tests, 0 lint errors, 141 warnings). git diff --check passed.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** Device file access, camera cleanup, Figma comparison, live integration, Rules and automatic deletion not verified. No human signoff recorded.

## 2026-12-23 · E8.3 compatibility review · FR6.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-5.6-luna)
- **Task:** Compare Ilham's screen fixes with Aaron's open PR #76 without merging or changing Aaron's source.
- **Prompt:** Omitted by owner request. See the task description above.
- **Output used:** Compatibility review only. No production source changes. Updated the E8.3 status note with the branch distinction and comparison result.
- **How it was tested or checked:** LF-normalized disposable `git merge-file -p` comparisons used base `645db56`, this branch and `origin/pr-76`. `ContractUploadFragment.java` retained Worker repository and photo URI changes with Ilham's fixes. `ContractResultFragment.java` had one expected import-only conflict because this branch still uses `PendingContractCheckRepository`; the method body from Aaron's side retained `WorkerContractCheckRepository`. Previous Android checks were reused as documented and were not rerun for this docs-only review.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** PR #74 and PR #76 remain open. This isolated branch still uses the pending repository stub and makes no deployment claim. No merge, push, UI run or live call was performed.

## 2026-12-23 · Offline AI report recovery · E8.4 / FR6.3

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Preserve submitted AI report notes across restart and rejection, isolate accounts and check labels.
- **Session brief (verbatim excerpt):**
  > Goal: Meet FR6.3 including the written requirement that an offline report note is never lost.
- **Output used:** Android ReportNotes, AiReportSheet, AiReportViewModel, repository and resources, label and report tests, TASK.md and TASKS/E8/E8.4.md. Local branch feature/e8.4-reports. No PR opened.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** Restart and accounts simulated in JUnit. Device, emulator, live delivery and human verification not verified. A lost acknowledgement leaves a local unconfirmed copy. Gathan owns Rules and retention review. E6.3 match UI remains separate.

- **How it was tested or checked:** Offline Gradle lintDebug (0 errors, 141 warnings), testDebugUnitTest (including 14 report ViewModel, 6 report domain and 4 label tests), checkstyleMain and assembleDebug passed after allowing access to the Gradle cache lock. npm.cmd test passed 610 tests across 24 suites using sibling dependencies. Inspected search and contract label wiring and c9908b4.

## 2026-12-23 · T1.3 assumption #10 · Research

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Reconcile Gemini free-tier cost, estimated project limits and saved sample evidence.
- **Session brief (verbatim excerpt):**
  > Goal: Reconcile only #10 provider cost and quota with the existing evidence.
- **Output used:** #10 in `docs/product/ASSUMPTIONS.md`, `TASKS/T1/T1.3.md`, the T1.3 row in `TASK.md` and this entry. Local work only.
- **How it was tested or checked:** Compared ADR-0011 and the PRD with the provider study and E8.5. Offline `node scripts/ai-evaluate.cjs report` reproduced 44/50, 17/29 and 3/63. `npm.cmd test` passed 637 tests in 25 suites using the supplied sibling dependencies. Offline Android lintDebug, testDebugUnitTest, checkstyleMain and assembleDebug passed on retry (53 tasks).
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No live calls or paid comparison. Exact limits, Worker latency, human review of samples and QA are not verified.

## 2026-12-23 · E0.6 AI function contracts · FR6.1, FR6.2, FR3.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Compare the three AI interfaces with E0.6 and document differences for Aaron.
- **Session brief (verbatim excerpt):**
  > Goal: Verify only Ilham’s three AI function shapes against existing agreements and implementations.
- **Output used:** AI section of `docs/engineering/api-contracts.md`, `TASKS/E0/E0.6.md` and the E0.6 row of `TASK.md`. No PR opened.
- **How it was tested or checked:** Compared the implementations and fixtures at `c9908b4` with evaluation calls at `ff156d5`. `npm.cmd test` passed all 610 tests across 24 suites using the sibling search worktree's Jest dependencies. Parsed 14 JSON examples and ran git diff --check successfully. Android gradlew --offline --max-workers=2 lintDebug testDebugUnitTest checkstyleMain assembleDebug started, final result not verified.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** Aaron and Ilham's agreement is not recorded. Android stub parity, QA acceptance, live provider and deployment are not verified.

## 2026-12-23 · T3.1 video rehearsal · FR6.1, FR6.2, FR6.3 and FR2.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Prepare the AI demo and technical handoff for Ilham to record.
- **Session brief (verbatim excerpt):**
  > Goal: Prepare Ilham’s assigned AI data flow script and required FR-labelled demonstration material.
- **Output used:** [Script and capture references](../team/ilham/t3.1.md), [demo captions](../team/ilham/t3.1-demo.srt), [flow captions](../team/ilham/t3.1-flow.srt), T3.1 task file and TASK.md. Local branch only, no PR.
- **How it was tested or checked:** Compared the nine fictional reference screens, Aaron’s slot, search route, contract stub and ff156d5 evaluation. Local script checked links and all 11 contiguous caption ranges against script rows (00:00–01:00 and 00:50–01:10). npm.cmd test passed 610 tests in 24 suites with sibling Jest dependencies. After a silent initial launch and a sandbox cache lock denial, the offline Gradle retry passed lintDebug (0 errors, 141 warnings), testDebugUnitTest (383 passed), checkstyleMain and assembleDebug. Gradle packaged libdatastore_shared_counter.so unstripped.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** One-minute demo split proposed. Personal recordings, spoken timing, team approval, integration and QA not verified. No live operations. Simulated search, separate contract previews and a Node evaluation on AI-drafted requests do not demonstrate live app integration or survey-based accuracy.

## 2026-12-23 · T4.1 · Report sections 4 and 6

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Draft Ilham’s report passages and check evidence and word budgets.
- **Session brief (verbatim excerpt):**
  > Goal: Draft only Ilham’s section 4 AI statement and section 6 impact, limitations and future work.
- **Output used:** [Draft](../team/ilham/report-draft.md), TASK.md, TASKS/T4/T4.1.md and this entry. No PR opened.
- **How it was tested or checked:** Compared with ADR-0011, PRD, git show ff156d5 and c9908b4. Counted 52 and 147 words excluding headings and notes. Checked four local links. Backend npm.cmd test passed (637 tests across 25 suites, sibling dependencies). Offline Gradle lintDebug testDebugUnitTest checkstyleMain assembleDebug passed with local SDK (native library strip warning). Survey aggregate supplied by coordinator, 11 + 14 = 25, workbook not independently checked.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** Human review, final evidence, student ratings, live integration, assembly and QA not verified. Aaron’s section needs shortening for the insert.

## 2026-12-23 · Ilham jobdesk progress review · AI and report

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Check progress after Claude's handoff against the eight lead stories and six supporting tasks.
- **Prompt (verbatim excerpt):**
  > check progress for the tasks.
- **Output used:** Progress summary in chat and this log entry. No story changes or new PR.
- **How it was tested or checked:** Compared the owner file, task records, handoff, branches, evaluation report and GitHub PRs #41–45 and #49. npm test passed on #49 (610) and #45 (637). On #49 the offline Gradle run passed lintDebug, testDebugUnitTest (383), checkstyleMain and assembleDebug after the sandboxed run stalled.
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** ClickUp, survey distribution, live deployment and device behaviour not verified. Evaluation results read from #45, not rerun.

## 2026-12-23 · Coordinate Ilham’s story sessions and check survey evidence · AI and report

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Separate the remaining assigned work by story and check the supplied survey against the evaluation requirements.
- **Prompt (verbatim excerpt):**
  > start with the master prompt on each task
- **Output used:** Filled master and task prompts for separate local sessions on E6.3, E8.4, E8.1, E8.2, E8.3, E8.5, E3.5, T1.3, E0.6, T3.1, T4.1 and T4.2. Sent only aggregate evidence to the T4.1 session. No workbook copied into the repository.
- **How it was tested or checked:** Compared the owner list and Ary’s task files. Inspected survey headers and counted the 31 responses. Of 30 current UM students (column B), 11 rated search importance 4 and 14 rated it 5 (column X). Individual story checks are recorded separately.
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** Survey feature preferences cannot replace written search requests or ratings of specific explanations. Personal survey distribution, team approvals, production deployment and human verification are not verified.

## 2026-12-23 · Sequential task scheduling · Project process

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Pause parallel work and coordinate one story at a time around usage limits.
- **Prompt (verbatim excerpt):**
  > do one by one start from first one and finish it first
- **Output used:** Local queue automation and sequential resumption of E3.5 after the E8.1 local work.
- **How it was tested or checked:** Checked usage and confirmed all twelve sessions were idle before resuming E3.5 alone. E8.1 session reported local commit f354e53.
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** Future scheduler execution not verified. No product changes in this coordination entry.

### 23 Dec 2026 · Scheduled continuation of the sequential queue

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6), GPT-5.6-Luna for routine session follow-ups
- **Task:** Resume paused work after the usage reset.
- **Prompt:** Omitted by owner request. See the task description above.
- **Output used:** Verified E8.1 and E3.5 first. Resumed E6.3 (3abe29e) and then E8.5 (f0ab983) separately. All twelve task worktrees are clean. No push or deployment.
- **How it was tested or checked:** Read existing Android XML reports and verified APK files. E3.5 had 384 tests, E6.3 388, E8.5 and T4.2 317 each, E0.6 383. No test failures, test errors, lint errors or Checkstyle violations in those reports. E6.3 and E8.5 sessions recorded 610 and 640 backend tests respectively. Checked local commit diffs and the section 6 survey aggregate.
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** Existing reports were checked separately, no integrated build. Human checks, ratings, video recording, appendix prerequisites, approvals, deployment and team integration remain pending.

## 2026-12-23 · Pull and PR comment check · Project process

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Update local Git references and check feedback, then stop for the Codex update.
- **Prompt (verbatim excerpt):**
  > pull new changes
- **Output used:** Fast-forwarded local main to bd2d79f. Current feature branch was already up to date. Reviewed GitHub feedback in chat only.
- **How it was tested or checked:** Verified main and origin/main differ by zero commits, checked branch status, discussion, inline comments and open PR reviews.
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** No application changes or build. Local review fixes remain unpublished.

## 2026-12-23 · T4.2 Appendix 2(b) prerequisite check · Report

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Check whether the six AI Usage Logs are ready for compilation.
- **Session brief (verbatim excerpt):**
  > Goal: Check whether all human fields and prompts are complete as required before compilation. Ary explicitly forbids adding logs to the appendix before every owner fills TODOs. If blocked, report missing items in chat only and log the check. No draft appendix, scripts or extra files.
- **Output used:** Readiness findings in chat only. Appended this entry to `docs/ai-log/ilham.md`. No appendix or PR.
- **How it was tested or checked:** Compared all six files with the log template, T4.2 constraints and acceptance criteria. Checked the story order against Ilham's README and TASK.md. Backend Jest passed 637 tests in 25 suites using the sibling worktree's installed dependencies.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** Original conversation exports, personal verification and human authorship not verified. Compilation remains blocked.

## 2026-12-23 · PR publication and log review · T4.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6 and GPT-5.6-luna)
- **Task:** Publish finished changes, check PR feedback and retain only task-related prompt excerpts in Ilham’s log.
- **Prompt (verbatim excerpt):**
  > now pr finished tasks. also check comments
- **Output used:** Updated branches for PRs #43, #44, #45 and #49 and pushed follow-up branches. Kept the task records and marked abbreviated or omitted prompts.
- **How it was tested or checked:** Compared local and remote revisions, reviewed open comments and checked the prompt and output fields. No changes to other members’ records.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** The GitHub connector initially refused new PRs and comments. The team must decide how to meet Appendix 2(b)’s prompt requirement before submission. Earlier Git revisions may contain longer prompts.

## 2026-12-24 · E8.1 / E8.5 · Branch coordination

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Sync Ilham's dependent branches in Ary's order after #98.
- **Prompt (exact):** ry told me to fic branch conflicts and sequence. also dont merge the pr
- **Output used:** Preserved the provider measurements and the updated free-plan limits for #42 and its dependent evaluation branches.
- **How it was tested or checked:** Compared both sides of conflicts and checked branch ancestry. See the PR checks for test results.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No PR merged or deployed. Human review remains with the team.

## 2026-12-24 · E8.3 / E8.4 / E3.5 · Branch coordination

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Sync Ilham's dependent branches in Ary's order after #98.
- **Prompt (exact):** ry told me to fic branch conflicts and sequence. also dont merge the pr
- **Output used:** Synced #43, #44 and #49 with #98, preserved the debug activities and server-only contract results, and kept both sets of routes, syntax checks and Rules tests. The combined search branch passed 874 Jest tests and the demo-jiran emulator suite. The Rules runtime printed an exception on shutdown after the script exited successfully.
- **How it was tested or checked:** Compared both sides of conflicts and checked branch ancestry. See the PR checks for test results.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No PR merged or deployed. Human review remains with the team.

## 2026-12-24 · T4.2 · Follow-up on #98 · Branch coordination

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Resume Ilham's branch conflict fixes after #84, following Ary's order on #49.
- **Prompt (exact):** continue
- **Output used:** Reconciled the #85–#92 task and log entries with the upstream contract writer, Match UI, tested API examples and updated team drafts. Preserved the QA decision from #62. All three AI contract example tests passed locally.
- **How it was tested or checked:** Compared both sides of conflicts and checked branch ancestry. See the PR checks for test results.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No PR merged or deployed. Human review remains with the team.
## 2026-12-23 · E8.5 ratings validation · FR3.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-5.6-luna)
- **Task:** Fix blank rater-code handling and prepare offline review materials.
- **Prompt (verbatim excerpt):**
  > finish everything you can without waiting for the others.
- **Output used:** `backend/scripts/ai-evaluation-score.cjs` and `backend/functions/test/ai-evaluation.test.js`. Local review copies for the owner and raters stayed outside the repository.
- **How it was tested or checked:** 642 backend tests passed. Offline report reproduced 44/50. No ratings mean was reported. Checked 162 reference items and 10 rating items in the local copies.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** Student ratings and human reference review are pending.

## 2026-12-24 · Ilham’s project decisions and review confirmations · T4.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6). GPT-6-luna checked the 20 E8.1 examples.
- **Task:** Record Ilham’s instructions and distinguish his decisions from AI-generated task prompts, checks and recommendations.
- **Prompts (selected verbatim excerpts from Ilham):**
  > Keep rule text only until Ary and Aaron decide.

  > ask ary about this

  > review the search samples

  > so my prompts go into the ai logs.
- **Output used:**
  - **E6.3 · Match reasons.** Ilham kept rule-based text in the writer while the team decides how to handle two language preferences on one Match and up to 100 Matches per refresh. The Android work in [#84](https://github.com/abqaryne/jiran/pull/84) handles validated AI reasons if available.
  - **E0.6 · Response formats.** Ilham referred the proposed response wrapper to Ary. [Ary confirmed the tested formats](https://github.com/abqaryne/jiran/pull/62#issuecomment-7993085244). Search and contract checks return fields directly. Match reasons use `aiGenerated` and `fallbackUsed` without `ok`. [#89](https://github.com/abqaryne/jiran/pull/89) records the decision.
  - **E8.1 · Search samples.** The AI reviewer compared 20 requests with their expected filters. It flagged ambiguous budget boundaries and found no clear reference error. Ilham later confirmed completion with “e8.1 done”. Individual decisions and corrections were not supplied.
  - **T1.1 · Survey.** Ilham confirmed “survey is distributed.” The distribution date, channels and reach were not recorded. This confirmation covers Ilham’s contribution only.
- **How it was tested or checked:** Compared the quotations with Ilham’s messages and the contract decision with #62. All three AI contract example tests passed on #89. The [combined CI run](https://github.com/abqaryne/jiran/actions/runs/51524680436) passed Android, backend including emulator tests, and Worker checks.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** This entry identifies selected messages from Ilham. Task instructions generated for AI sessions elsewhere in the log remain distinct from his own words. Retention of a full conversation export is not verified. Appendix 2(b) still requires the owners’ reflections and a prompt completeness check.

## 2026-12-24 · E8.1 · Provider reference review

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** E8.1 · Provider reference review
- **Prompts (exact):**
  > e8.1 done

  > let ary answer

- **Output used:** Updated the provider evidence and task status. Preserved the filters and historical scores.
- **How it was tested or checked:** Matched the 20 exported provider IDs and decisions against the source examples.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No replacement answer supplied for #5 or #15. No personal export committed.

## 2026-12-24 · #107 · Launch scope and reference decision

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** #107 · Launch scope and reference decision
- **Prompts (exact):**
  > read pr #107 comment

- **Output used:** Resolved the two main conflicts, kept the E7 rows and sample app notes, and retained Ilham’s E8 evidence and video plan. Updated the Match launch wording in E6.3 and the report. Aligned Ilham’s 20-second script and caption cues with Aaron’s 0:55–1:15 slot. Clarified unmatched phrases for provider examples 5 and 15.
- **How it was tested or checked:** Compared Ary’s comment with matches.js and the original fixture. Added mocked search cases for both languages.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No live provider call, new score or PR merge.

## 2026-12-24 · E3.5 · English and Malay rent limits

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** E3.5 · English and Malay rent limits
- **Prompts (exact):**
  > do everything for me

- **Output used:** Revised the search instructions based on four incorrect filter sets in the original E8.5 run. Added mocked request tests.
- **How it was tested or checked:** Compared the recorded misses with the system text. Tests inspect the request and returned filter bounds.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No provider call. The historical accuracy does not measure this change.

## 2026-12-24 · E8.2 · Independent clause review

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6), independent review by GPT-6.3 Astra (high)
- **Task:** E8.2 · Independent clause review
- **Prompts (exact):**
  > you review e8.2 and e8.5 for me also

  > for review use smarter agent

- **Output used:** Added docs/research/contract-reference-review.md and linked the review from the task.
- **How it was tested or checked:** Compared the independent classifications to the original 15 Red flag, 14 Check and 63 OK labels. Read the 11 disputed clauses against their original text.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** AI review only. No changes to original references or scores.

## 2026-12-24 · E8.5 · Review 50 search references

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6), independent review by GPT-6.3 Astra (high)
- **Task:** E8.5 · Review 50 search references
- **Prompts (exact):**
  > you review e8.2 and e8.5 for me also

  > for review use smarter agent

- **Output used:** Documented the limitations of the closest available filters in docs/research/ai-evaluation.md.
- **How it was tested or checked:** Derived filters from the 50 requests before seeing the key. Compared the key and saved responses, then ran the offline report and ratings commands.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** 44/50 on the original run. Zero complete raters. No human approval or new provider run.

## 2026-12-24 · E8.5 · Align the two report evaluations with ADR-0011

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** E8.5 · Align the two report evaluations with ADR-0011
- **Prompts (exact):**
  > read pr #107 comment

- **Output used:** Applied the subsequent #111 decision. Removed the Match rating request and updated the evaluation tables, launch checklist and report draft.
- **How it was tested or checked:** Checked the new main branch, report word count and both offline evaluations.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** Archived experimental responses remain available. No new student data collected.

## 2026-12-25 · T4.2 · Evidence and appendix preparation

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Prepare Appendix 2(b) by tracing each AI-assisted contribution to its source and identifying evidence that still needs owner confirmation.
- **Prompt (exact):**
  > my lead told me to do the log (t4.2). do it for me

- **Output used:** [Review index](../team/ilham/t4.2-review.md) for the six original logs. It distinguishes instructions, AI-generated material, automated checks and decisions recorded by the team.
- **How it was tested or checked:** Compared the index with the dated headings and owner fields in each source. Checked the October record, follow-up headings and prompt omissions separately.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** A heading or test result alone cannot demonstrate personal review. Earlier prompts remain in their original form. The final appendix awaits owner completion.

### Decisions and evidence for Ilham’s entries

| Work | Recorded direction or decision | Evidence and limits |
|---|---|---|
| E8.1 · Provider selection | Ilham selected Gemini’s free tier and referred its usage restrictions to Ary. | [Provider comparison](../research/ai-provider.md) records the original measurements. Of 20 proposed references, Ilham accepted 18. [Ary confirmed the remaining two](https://github.com/abqaryne/jiran/pull/107#issuecomment-8030461324). Neither request gave a rent limit or travel time. |
| E0.6 · API contract | Ilham requested a decision on the difference between the original requirement and the tested response formats. | [Ary retained the tested fields](https://github.com/abqaryne/jiran/pull/62#issuecomment-7993085244). Search and contract responses expose their fields directly. Match reasons use the generation and fallback flags. |
| E3.5 and E8.5 · Search quality | Ilham requested a separate review of the search samples. | The [original evaluation](../research/ai-evaluation.md) counted four incorrect answers and two timeouts. The result remains 44/50. [Revised instructions](https://github.com/abqaryne/jiran/pull/108) distinguish lower bounds from spending limits. Tests with simulated responses do not establish a new accuracy score. |
| E8.2 · Contract evaluation | Ilham requested an independent AI review of the fictional agreements. | [The comparison](../research/contract-reference-review.md) covers all 92 clauses. Seven differences concern severity and four concern utility allocation. The original key remains unchanged for reproducibility. Human verification remains open. |
| E6.3 · Match explanations | Ilham retained rule sentences while the team considered the quota. | [Ary confirmed rule sentences for launch](https://github.com/abqaryne/jiran/pull/111). Earlier entries about generated reasons describe experiments. Search and contract checking are the two AI features in the report. |

## 2026-12-31 · T3.1 · Video script matched to the working AI

- **Human owner:** Ilham
- **AI tool and model:** Claude Code (desktop app), Claude Opus 5.6
- **Task:** Correct Ilham’s two video parts and their captions, which still described a simulated search answer and a contract check stub.
- **Prompts (exact):**
  > Yes, fix it

  This answered the assistant’s offer to check what works now, correct the script and captions, and open a pull request for Ary. While it worked:
  > dont make conflict

  > DONT CHNAGE ANYTHING IN MAIN YO

- **Output used:** [Script](../team/ilham/t3.1.md), [demo captions](../team/ilham/t3.1-demo.srt), [data flow captions](../team/ilham/t3.1-flow.srt) and one sentence in [T3.1](../../TASKS/T3/T3.1.md). The words, set-up steps and evidence table were written by the AI. Pull request: branch `feature/t3.1-live-script`.
- **How it was tested or checked:** On 31 December the AI sent only fictional inputs to Gemini, on commit `09d01b3`. Search “quiet room under RM550”: two of four tries answered, both the same, and two timed out. Agreement 02: three of three checks marked clauses 3, 5 and 8 Red flag and clause 4 Check. One search (timed out) and one agreement check went through the local Worker with the Auth and Firestore emulators; the owner could read the saved result. A script checked caption times, words per second and file links.
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** The app was not run, so the recording steps on the Android emulator and the screens with real answers are not verified. The linked pictures show fixed answers from 22 December. Documents only: Android checks and `npm test` were not run. Final timing and QA remain open.
