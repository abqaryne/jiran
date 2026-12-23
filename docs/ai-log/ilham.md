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
