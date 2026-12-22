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

## 2026-12-22 · E8.3 Upload and result screens · FR6.2, FR6.3

- **Human owner:** Ilham
- **AI tool and model:** Claude Code desktop app (Claude Opus 5.5), in a session started by another Claude Code session; Figma read through the Figma connector
- **Task:** Build the private Contract check upload and result screens (Figma 31:562 and 31:588) with loading, empty and error states and early deletion, a ViewModel and a repository for the `checkContract` result shape, the entry points from a chat and Profile, and JUnit tests.
- **Prompts (exact):**
  > (1) The task message from the parent session, built from the team master prompt ("You are helping ilham ... This session's story: E8.3 Upload and result screens (FR6.2, P0, due 20 Dec, waits for E5.2)", with "Build it by following the requirements written on GitHub main ... only stop to ask me when they truly conflict or are silent"). Whether it matched `docs/team/master-prompt.md` word for word: not verified.
  > No other prompt from Ilham in this session.
- **Output used:** On branch `feature/e8.3-contract-screens` (cut from `feature/e8.2-contract-check`, merges after PR #29 and PR #37). New: `domain/contract/` (`ContractFlag`, `ContractResult`, `ContractFile`, `ContractProblem`), `data/ContractCheckRepository`, `data/PendingContractCheckRepository`, `ui/contract/` (upload and result fragments, ViewModel, `ContractCheckEntry`, `ContractUi`), three layouts, `strings_contract.xml`, two drawables, `xml/contract_file_paths.xml`, the debug `ContractCheckPreviewActivity` with its sample repository and fragments, three test classes, `docs/team/ilham/e8.3-screens/`. Changed: `nav_main.xml`, `ShellActivity` (tab bar hidden on the two screens), `AndroidManifest.xml` (FileProvider), `InfoBannerView.setIcon`, the component gallery, `TASKS/E8/E8.3.md`. PR: not opened.
- **How it was tested or checked:** `./gradlew lintDebug testDebugUnitTest checkstyleMain assembleDebug` in `android/` on 22 Dec 2026: BUILD SUCCESSFUL, 252 unit tests, 0 failures (27 new: `ContractResultTest` 11, `ContractFileTest` 4, `ContractCheckViewModelTest` 12). The worktree has no `local.properties`, so the run used `ANDROID_HOME` set to the local SDK. The debug preview was installed on the `Medium_Phone_API_37.0` emulator and each state was captured (`docs/team/ilham/e8.3-screens/`) and compared by the AI with the two Figma frames. `npm test` not run (no backend change).
- **What the human changed or rejected:** TODO (ilham)
- **What the human understands and can explain:** TODO (ilham)
- **Limits:** Choices were taken by the AI from the written docs, as the task asked; each one and its source is in the E8.3 task file (*Constraints*, "Settled while building"). The AI chose 5,000,000 bytes for "5 MB", the PDF/JPEG/PNG list, refusing a whole result when one flag is malformed, the confirm step before delete, and the wording of the no-file, sample-only warning, empty and error texts; none of these wordings is in Figma or reviewed by Ary. The check is a stub that always answers "not available right now" because the Worker upload route is not built (Aaron). The chat (E5.2) and Profile (E10.1) are not on main, so no real screen calls the entry points yet. Not verified: the file picker, camera and PDF page count on a device; delete against Firestore or the emulator; the Rules (the repository has no emulator test for `contractChecks`, contrary to the task brief); the Access table rows. The result-screen sample text is copied from the Figma frame, not produced by the AI service.
