# AI usage log: Ilham

Add one entry per task, right after you finish it, in the same PR as the work. Copy the template from
[README.md](README.md). Do not guess or invent: write `not recorded` when something was not kept.

## 2026-12-06 · E8.1 Choose and set up the AI provider · AI (supports FR6.1, FR6.2, FR3.2)

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5); a web-fetch helper agent from the same tool read the Google pages
- **Task:** Read the project docs, then help pick the AI provider, record the Gemini free-tier terms, and write a small Worker-side Gemini client with unit tests.
- **Prompts (exact):**
  > (1) The team master prompt (see `docs/team/master-prompt.md`), ending with "My role and stories: E8.1". Whether it matched that file word for word: not verified.
  > (2) "use gemini api free tier, i have the key in hand"
  > (3) "bro i havent give the key to you or to the project"
- **Output used:** On branch `feature/e8.1-ai-provider`, committed and pushed on 9 Dec 2026. New: `backend/functions/src/gemini-client.js`, `backend/functions/test/gemini-client.test.js`, `docs/research/ai-provider.md`. Changed: ADR-0011 in `ADR.md`, row #10 in `docs/product/ASSUMPTIONS.md`, `TASKS/E8/E8.1.md`, the E8.1 row in `TASK.md`. PR: not opened.
- **How it was tested or checked:** `npm test` in `backend/functions` on 6 Dec 2026: 18 suites, 394 tests passed (17 of them are the new Gemini client tests). Android checks not run (no Android change). The tests use a fake provider; no live Gemini call was made and no key was used. The Google facts (terms, pricing, models, regions) were read from the official pages on 6 Dec 2026 by the helper agent. The free-tier quota page needs sign-in and was not read.
- **What the human changed or rejected:** Recorded by the AI from the session, at Ilham's request (ADR-0012): Ilham chose the Gemini API free tier. Ilham pointed out that the key had not been given to the AI or the project, so the key stays out of the chat and the repository and the client takes it only from the Worker. No hand edits to the code were seen in this session. On 21 Dec 2026 Ilham asked the AI to finish this field and added nothing else.
- **What the human understands and can explain:** Not written by Ilham: on 21 Dec 2026 Ilham asked the AI to complete the log, so what Ilham understands is not verified. Topics Ilham should be able to explain: why only the Worker calls Gemini and the app never does; why the key goes in the `x-goog-api-key` header and not the URL; what `{ok, data, aiGenerated}` and `{ok: false, reason}` are for and what the app does on `ok: false`.
- **Limits:** No live call, so 3 request fields and the key header are not confirmed against the current API reference. Free quota, latency and Malay quality not measured. The free-tier data terms conflict with the private contract check (ADR-0005); Ary had not decided yet (Ary answered on 8 Dec 2026, see the next entry). The Claude column is not measured (no free plan).

## 2026-12-09 · E8.1 Write Ary's Gemini answers into the docs · AI (supports FR6.1, FR6.2, FR3.2)

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5)
- **Task:** Write the Gemini free-tier issue up for Ary, commit and push it, pull Ary's answers, and write them into the docs.
- **Prompts (exact):**
  > "put this issue in docs then i will send to ary"
  > "how about commit and push the issue doc?"
  > "pull"
  > "Yes, write them in"
  > "now what should i do? because i think i havent set the api key yet"
  > "why not use gemini 3.8 flash?"
  > "free limit rpm is i believe 15, and rpd i believe 250k"
  > (a screenshot of the AI Studio "Peak usage trends" charts for Gemini 3.5 Flash Lite)
  > "where can i store the api key, i cant found it"
  > "create the file for me, ill set the api key"
  > "done"
  > "i pasted the new key"
  > "what is that for? is that part of the work? or is it some issue that appear and i must fix?"
  > "yes do reccommendation"
  > "fetch"
  > "what ary say about our last pr?"
  > "so ary said okay right?"
  > "i pr then ask ary to acc.
  >
  > you do the AI log. bcs ary is using AI also for the log"
  > "do 1 and 2 fo rme"
- **Output used:** `docs/team/ilham/2026-12-06-gemini-free-tier-questions.md` (commit 7d6daac, pushed to `feature/e8.1-ai-provider`; Ary added the answers in 48672aa). Then, committed and pushed on 9 Dec 2026, together with `backend/scripts/gemini-smoke.cjs`: ADR-0011 update, PRD section 6, the section 9 stack table and open question 3, the Constraints of E3.5 (plus subtask 4 on retry and timeout), E6.3, E8.1, E8.2, E8.3 and T4.1, and `docs/research/ai-provider.md`.
- **How it was tested or checked:** Docs only. The wording was compared with Ary's answer table; `npm test` rerun on 9 Dec 2026: 18 suites, 394 tests passed. No live Gemini call; the key is not set.
- **What the human changed or rejected:** Recorded by the AI from the session, at Ilham's request (ADR-0012): Ilham asked for the issue doc and sent it to Ary. Ilham asked why not `gemini-3.8-flash`; Flash-Lite stayed the default after the smoke test. Ilham created the key, read the free limits in AI Studio and shared the chart; Ilham's first figure of 250k RPD was corrected to TPM from that chart. Ilham replaced the key after it was exposed in the chat. Ilham asked whether the HTTP-status fix belonged to E8.1 and moved it to E3.5 subtask 4 instead. On 21 Dec 2026 Ilham asked the AI to finish this field and added nothing else.
- **What the human understands and can explain:** Not written by Ilham: on 21 Dec 2026 Ilham asked the AI to complete the log, so what Ilham understands is not verified. Topics Ilham should be able to explain: why only sample agreements go to Gemini (free-tier data terms, ADR-0005); what 15 RPM and 500 RPD mean for the evaluation and for a real launch; what the smoke test showed and why 3 requests are not an evaluation.
- **Limits:** The recommended options in the questions doc were drafted by the AI; Ary chose from them. The free quota (15 RPM, 250K TPM, 500 RPD) was read by the AI from where the Limit line sits on Ilham's AI Studio chart; Ilham's first guess of 250k RPD was the TPM. The AI wrote `backend/scripts/gemini-smoke.cjs` and ran it once on 9 Dec 2026 (6 live requests): Flash-Lite 3 of 3 correct, 3.8 Flash 1 of 3 (2 `provider-error`). The key Ilham saved in `.dev.vars` was shown to the AI by the tool's file-change notice; Ilham replaced the key; a second Flash-Lite run with the new key gave 2 of 3 correct and 1 `provider-error`. The on-screen wording for the E8.3 "sample agreements only" notice is not decided.

## 2026-12-21 · E3.5 plain-language search function (mock filters) · FR6.1

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5), in a session started from Ilham's E8.1 session
- **Task:** Read the E3.5 task and docs, report the story, what exists and the next step; then build subtask 1, the server function that turns English or Malay text into Room filters, against mock filters, with Jest tests.
- **Prompts (exact):**
  > (the session brief from Ilham's E8.1 session: "You are helping ilham, a member of the Jiran team ... My role and stories: E3.5 ... First tell me the story and FR it belongs to, what exists now, and the smallest useful next step. Wait for my OK before large changes." Full text not copied here; not recorded in the repository)
  > "Yes, start it"
  > "bro just do it and pr to ary" (answering whether to do subtask 4 next)
- **Output used:** subtask 4: `gemini-client.js` returns the HTTP `status` on a failure and can retry once after a 503; search uses a 6 s timeout per try and one retry. Subtask 1: `backend/functions/src/search-request.js` (`parseSearchRequest`, `normalizeFilters`), `backend/functions/test/search-request.test.js`, E3.5 task file (status, subtasks 1, 5, 6, Files and tests) and its `TASK.md` row, on branch `claude/e3-5-ai-search-fb526d`. PR: see the E3.5 pull request to Ary (21 Dec 2026).
- **How it was tested or checked:** `npm test` in `backend/functions` on 21 Dec 2026: 21 suites, 455 tests passed after subtask 1 (24 new), 464 after subtask 4. Tests use a fake fetch. No live Gemini call; the Android checks were not run because no Android code changed.
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** The filter field names (`minRentSen`, `maxRentSen`, `roomTypes`, `areaIds`, `forGender`, `amenities`, `maxTravelSeconds`) are a proposal by the AI, not agreed with Gathan (E3.2). Area and amenity lists copy the E2.4 fictional seed data. The input guards (300 characters, 10 unmatched words of 80 characters), the 6 s search timeout and the single 503 retry were chosen by the AI after Ilham said "just do it"; Ilham has not checked the values. A 13.7 s reply like the one in the E8.1 smoke test would now time out and show the manual filters. The prompt to Gemini was never run live, so accuracy is not verified. There is no Worker route and no sign-in check yet (Aaron's area). The 50 test requests "written by surveyed students" do not exist.

## 2026-12-22 · E6.3 Match reasons (server module) · FR3.2

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5), in a session started from Ilham's E8.1 session
- **Task:** Read the project docs and the E6.3 task file, check whether E6.2 is on main, then build the server side of the match reasons: Gemini writes 2 or 3 sentences from the score breakdown, with rule-generated reasons as the fallback, plus unit tests.
- **Prompts (exact):**
  > (1) The team master prompt, sent to this session by Ilham's E8.1 session, ending with "My role and stories: AI Engineer. This session's story: E6.3 Match reasons (FR3.2, P0, due 10 Dec, waits for E6.2)." Whether it matched `docs/team/master-prompt.md` word for word: not verified.
  > (2) A task header for E6.3 relayed by the same session ("Task: E6.3 Match reasons (FR3.2, P0) ... Keep following the master prompt: first tell me the story, FR, what exists and the smallest next step, and wait for my OK.").
  > (3) "bro do it until pr" (typed in this session)
  > (4) "Yes, build it" (relayed by the E8.1 session after the work was already done and the PR open)
  > (5) "Accept, start E8.2" (relayed by the E8.1 session, in answer to "Accept E6.3's 160-character and 6-second limits?")
- **Output used:** On branch `feature/e6.3-match-reasons`. New: `backend/functions/src/match-reasons.js`, `backend/functions/test/match-reasons.test.js`. Changed: `backend/functions/package.json` (syntax check), `TASKS/E6/E6.3.md`, the E6.3 row in `TASK.md`, the `explainMatch` note in `docs/engineering/api-contracts.md`. PR: see the PR for this branch.
- **How it was tested or checked:** `npm test` in `backend/functions` on 22 Dec 2026: 21 suites, 460 tests passed (29 new). The tests run the real `rankMatches` on the fictional fixture profiles and use a fake fetch: no key, no live Gemini call. Android checks not run (no Android change).
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** No live Gemini call, so Gemini's real answers, their quality in Malay, and whether they pass `checkAiReasons` are not measured. The Malay rule text and factor names were written by the AI and are not checked by a Malay speaker. The guard values (160 characters, 6 s limit) were proposed by the AI and accepted by Ilham on 22 Dec 2026. The check that a `different` factor is named is a word list, so a correct AI sentence that uses other words falls back to rule reasons. Not built: the Worker route, the write to `matches`, the Android display with the AI-generated label and rating.

## 2026-12-22 · E8.2 Sample agreements and the contract function · FR6.2, FR6.3

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5), in a session started by another Claude Code session
- **Task:** Write 10 fictional tenancy agreements and their reference answers, and the server function `checkContract` that marks each clause Red flag, Check or OK with a plain-language summary, with a failure reason and no result when the AI fails.
- **Prompts (exact):**
  > (1) The task message from the parent session, built from the team master prompt ("You are helping ilham ... This session's story: E8.2 ..."). Whether it matched `docs/team/master-prompt.md` word for word: not verified.
  > (2) Relayed by the parent session as Ilham's exact words: "bro just do what the requirements say on the github. its written"
  > (3) "Yes, build it"
  > (4) "buid FROM WHAT IS IN THE RQUIREMENTS ON THE GITHUB
  > D"
- **Output used:** On branch `feature/e8.2-contract-check` (cut from `feature/e8.1-ai-provider`, merges after PR #29). New: `backend/functions/fixtures/contracts/` (10 agreements, `references.json`, `README.md`), `backend/functions/src/contract-check.js`, `backend/functions/test/contract-check.test.js`. Changed: the `checkContract` stub in `docs/engineering/api-contracts.md`, `TASKS/E8/E8.2.md`, the E8.2 row in `TASK.md`. PR: not opened.
- **How it was tested or checked:** `npm test` in `backend/functions` on 22 Dec 2026: 21 suites, 483 tests passed (52 new). The tests use a fake Gemini reply; no live call was made and no key was used. Android checks not run (no Android change).
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** The open choices were taken from the written docs, at Ilham's request: the name `flags` from schema 2.14 and PRD Section 8, the samples-only rule from ADR-0011. That code splits the clauses was chosen by the AI because the docs say nothing about it. The agreements and reference answers were written by the AI, not by hand by Ilham; Ilham and Aly have not checked them. Rents and other amounts in them are invented, not estimates. The guard values (text length, 40 clauses, summary lengths) are proposed by the AI. The number check accepts any number that appears somewhere in the agreement, so it misses a real number used in the wrong clause. The Worker upload route is not built (proposed to Aaron). The retention conflict (PRD file deletion vs schema "not retained") is flagged to Gathan, not decided. Flags found and false alarms are not counted (E8.5).

## 2026-12-22 · E3.5 filter names follow RoomFilter · FR6.1

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5), in the E3.5 session, on a request relayed by Ilham's E8.1 session
- **Task:** Check PR #34 and its comments, and fix what is needed: Ary's comment asked for the search output fields to match Gathan's `RoomFilter` (#33).
- **Prompts (exact):**
  > "check all the pr and the comments first. fix whats needed" (Ilham's words, relayed by the E8.1 session with the field list from `RoomFilter.java`)
- **Output used:** `backend/functions/src/search-request.js` and its tests: `minRentSen`, `maxRentSen`, `forGender`, `maxTravelSeconds` renamed to `minBudgetSen`, `maxBudgetSen`, `genderFilter`, `maxTravelMinutes` (whole minutes, no seconds conversion); the keys Gemini answers with were renamed the same way. `parseSearchRequest` section in `docs/engineering/api-contracts.md`; E3.5 subtask 5 marked done. Branch `feature/e3.5-roomfilter-names`, not pushed.
- **How it was tested or checked:** `npm test` in `backend/functions` on 22 Dec 2026: 23 suites, 556 tests passed (26 in `search-request.test.js`). The area and amenity values were compared by eye with `FiltersBottomSheet.java` on `main`: they are the same. No live Gemini call.
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** The Android side does not call `parseSearchRequest` yet, so the JSON-to-`RoomFilter` mapping is not tested end to end. The renamed prompt keys were not tried on the live API.

## 2026-12-22 · E8.1 Speed and Malay/English quality on 20 sample requests · supporting work (FR6.1)

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.6)
- **Task:** Do the follow-up Ary asked for on PR #29: measure Gemini's speed and Malay quality on 20 sample requests.
- **Prompts (exact):**
  > (1) "have you fixed everything asked from arys comments"
  > (2) "bro fix it first"
  > (3) "everything"
- **Output used:** New: `backend/functions/fixtures/search-sample-requests.json`, `backend/scripts/gemini-measure.cjs`, `backend/functions/test/search-sample-requests.test.js`. Changed: `docs/research/ai-provider.md`, `docs/product/ASSUMPTIONS.md` row #10, `TASKS/E8/E8.1.md`. Branch `feature/e8.1-measure-samples`.
- **How it was tested or checked:** Two live runs of the 20 requests on `gemini-3.5-flash-lite` with Ilham's free-tier key (44 calls): 19 and 17 right, all answered, median 1,326 ms and 1,277 ms. Between the runs only the waiting time between requests was changed. `npm test` in `backend/functions`: 24 suites, 579 tests passed (23 new). Android checks not run (no Android change).
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** The requests and expected answers were written by the AI before the first run and are not checked by a human. They are not survey answers and not the E8.5 evaluation. Times were measured from a laptop, not the Worker. The three misread requests are reported, not fixed.

## 2026-12-22 · E8.5 AI evaluation for the report · FR6.1, FR6.2, FR3.2

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.6), in a session started by another Claude Code session. Model under test: `gemini-3.5-flash-lite`
- **Task:** Measure search accuracy on 50 requests and flags found and false alarms on the 10 sample agreements, and prepare the match reason rating sheet.
- **Prompts (exact):**
  > (1) The task message from the parent session, built from the team master prompt ("You are helping ilham ... This session's story: E8.5 AI evaluation for the report."). Whether it matched `docs/team/master-prompt.md` word for word: not verified. Full text not copied here.
  > (2) Relayed in that message as Ilham's words: "bro just do what the requirements say on the github. its written"
  > (3) Relayed in that message as Ilham's words: "bro pr every task thatas finished"
- **Output used:** On branch `feature/e8.5-ai-evaluation`. New: `backend/functions/fixtures/search-evaluation-requests.json`, `backend/functions/fixtures/match-rating-pairs.json`, `backend/scripts/ai-evaluate.cjs`, `backend/scripts/ai-evaluation-score.cjs`, `backend/scripts/rating-sheet.cjs`, `backend/functions/test/ai-evaluation.test.js`, `docs/research/ai-evaluation.md` and the folder `docs/research/ai-evaluation/`. Changed: `TASKS/E8/E8.5.md`, its row in `TASK.md`, `docs/README.md`. PR: the pull request of this branch.
- **How it was tested or checked:** One live run on 22 Dec 2026 with Ilham's free-tier key, 81 calls (61 search, 10 contracts, 10 match reasons): search 44 of 50 correct (88%, target 90% not met), contracts 17 of 29 risky clauses found and 3 false alarms with 4 agreements unanswered, 9 of 10 match explanations written by the AI. The requests, expected answers and scoring were committed (9bac4ff) before the run. `npm test` in `backend/functions`: 25 suites, 637 tests passed (58 new). Android checks not run (no Android change).
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** The AI wrote the 50 requests, the expected filters, the 10 pairs and the scoring rules; no human has checked them. They are not survey answers, although PRD section 6 asks for survey-written requests. The contract results are provisional because the AI also drafted the reference answers. The parent session, not Ilham, cleared the 10 match reason calls from the written rules (Q2 in the Gemini questions document). No Malay speaker has checked the Malay reasons. No student has rated the reasons, so the mean is not recorded. One run from a laptop, not the Worker.

## 2026-12-23 · E8.2 sample evidence · FR6.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6)
- **Task:** Reconcile E8.2 with the saved ten-agreement evaluation.
- **Prompts (exact):** Orchestrator prompt. Original human requests logged separately by the coordinating session.

```text
You are helping Ilham, a member of the Jiran team (WIA2007 Mobile Application Development, Universiti Malaya).
My role and stories: AI Engineer, E8.1, E3.5, E6.3, E8.2, E8.3, E8.4, E8.5, T4.2 and assigned supporting subtasks.

Before changing anything, read AGENTS.md, docs/team/ilham/README.md, docs/team/TEAM_PLAN.md, docs/product/PRD.md
(the single source of truth), docs/product/GLOSSARY.md and docs/design/DESIGN.md. Use the glossary words in code,
UI and text. For the story I work on, read its task file
TASKS/E8/E8.2.md, for example TASKS/E1/E1.1.md (what to build, constraints, what is out of scope). If the file does not exist, copy
a finished one such as TASKS/E1/E1.1.md and write it with me before any code. Check git status and keep other people's uncommitted work.

Stack (fixed, do not change it): native Android in Java with XML layouts and Material Components (MVVM);
Firebase Auth and Firestore; a Cloudflare Worker in JavaScript for server code (free plan only);
JUnit for Java tests and Jest for JavaScript tests. No Kotlin app code, Flutter or new backend.
Free only: never enable billing, upgrade a plan or use a paid service. Keys never go in the app or the repo.

How we work together:
1. First tell me the story and FR it belongs to, what exists now, and the smallest useful next step.
   Wait for my OK before large changes. If something conflicts with the PRD, say so; do not decide alone.
2. Build one story per pull request. Explain the design of core logic (match score, price split, balances,
   commute, Security Rules, AI evaluation) in the PR and add unit tests.
3. Never invent numbers (fares, prices, emission factors, survey results). Use docs/product/ASSUMPTIONS.md and
   label estimates as estimates.
4. Product rules: privacy by default (PDPA 2010): no real personal data in examples or tests; addresses and phone
   numbers hidden until a Connection; the contract check is private. AI only where rules cannot do the job, always
   labelled "AI-generated", always with a fallback. The match score and CO2 are computed by code, never by the AI.
   UI uses only design system tokens, 48 dp touch targets, status shown with a word and an icon.
5. Run the checks before you say a task is done and show me any failure with its output.
   android/: ./gradlew lintDebug testDebugUnitTest checkstyleMain assembleDebug
   backend/functions: npm test
6. Git: work on feature/<short-name>. Commit messages are "[Story] short description" (for example
   "[E7.1] Add balance calculation"); use [Infra], [Docs] or [Design] when there is no story. Do not add
   Co-Authored-By lines for AI tools. Do not push, merge or force-push unless I ask. Ary does the final merge.
7. AI Usage Log (mandatory): before you finish, add an entry to docs/ai-log/ilham.md using the template in
   docs/ai-log/README.md, in the same PR as the work: date, tool and model, task, my exact prompts, output used,
   how it was tested, limits. Write "not recorded" or "not verified" when that is the truth. Leave "what the human
   changed" and "what the human understands" as TODO (Ilham) for me to fill in. Do not touch other people's
   entries.

Finish every answer with: what changed, which checks ran and their results, what is not verified, and what I
should read or try myself next.

Task: E8.2 Sample agreements and contract function
Goal: Check the written FR6.2 requirements and reconcile the task record with the measured ten samples.
Files or area: Contract function tests and E8.2 task evidence
Waiting for: Aly and Ilham for human check, Aaron for upload
Done when: Report existing counts and tests. No new retry policy, changes to reference answers or human claims.

Session scope from Ilham: finish everything assigned to Ilham strictly within Ary’s written requirements. Work ONLY inside .claude/worktrees/il-e82 relative to the Jiran root (use explicit workdir on every command, including first reads). This is your isolated worktree. No edits in the root or other sessions. Read owner file first. Do not spawn sessions. Check against TASKS/E8/E8.2.md and master checklist. Do all authorised work, no speculative features, no live operations or external sends, no push/merge. No human signoff by proxy. If only others’ work remains, report the dependency. Preserve previous work. Record this full session prompt as an orchestrator prompt, not as human speech. The original human requests are logged by the coordinating session. Local story commit for your own changes only if possible. Reference existing evidence from ff156d5 (evaluation) and c9908b4 (screens) with git show as needed. For checks use local Android SDK at LOCALAPPDATA/Android/Sdk and gradlew --offline --max-workers=2, npm.cmd test (installed Jest dependencies in sibling e3-5-search-screen-751f7d/backend/functions/node_modules if needed). Finish with changes, checks and results, unverified items and next owner action.
```

- **Output used:** Updated `TASKS/E8/E8.2.md` and `TASK.md` with provisional counts and the missing upload route. No PR opened.
- **How it was tested or checked:** Recomputed the saved ff156d5 results via `node scripts/ai-evaluate.cjs report` in backend. Found 17/29 risky clauses and 3/63 false alarms across ten agreements. `npm.cmd test` passed 637 tests across 25 suites using the supplied sibling dependencies. The separate contract suite passed 52 tests. After a Gradle cache lock denial, the offline Android rerun with Android Studio Java and two workers passed lintDebug, testDebugUnitTest, checkstyleMain and assembleDebug. Gradle packaged libdatastore_shared_counter.so unstripped.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No new live calls. Four recorded HTTP 503 responses. Human checks of the draft references, upload and access checks, retention decision and QA remain unverified.

## 2026-12-23 · Sample agreement verification · E8.2 FR6.2

- **Human owner:** Ilham
- **AI tool and model:** Codex (GPT-6 and GPT-5.6-luna)
- **Task:** Compare the evaluation inputs with the sample PDFs in Aaron’s open PRs and correct the E8.2 status.
- **Prompts (exact):**
  > CONTINEUE THE WORK AND THE QUEUE
  > turn off sessions that are unused.
- **Output used:** Updated TASKS/E8/E8.2.md. Archived idle project sessions.
- **How it was tested or checked:** Ran the project PDF parser offline against PRs #74 and #76. All ten sample texts matched in each after whitespace normalisation. Compared source agreements, references.json and contract-check.js byte for byte with 64e7a52. Git diff check passed. No application code changed.
- **What the human changed or rejected:** TODO (Ilham)
- **What the human understands and can explain:** TODO (Ilham)
- **Limits:** No deployment, live request, phone test or human reference review.
