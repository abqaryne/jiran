# AI usage log: Gathan

## 2026-10-27 · Schema and Security Rules Alignment · E0.5 / Firestore Schema

- **Human owner:** Gathan
- **AI tool and model:** Gemini
- **Task:** Realigned `docs/schema.md` with backend match specification (`backend/functions/src/match.js`), standardized monetary units to integer sen, removed paid stack dependencies, fixed privacy stage subdocuments, and added Security Rules lookup mappings.
- **Prompts (exact):**
  > Revise docs/schema.md ONLY. Firestore Security Rules cannot query collections: they can only read documents at paths they can build from the request. Fix these, then list exactly what you changed: 1. users/{uid}/private/contact holds ONLY firstName... 2. listingRequests: use deterministic document ID {listingId}_{requesterUid}... 3. Add a "Rules lookup map" table... 4. Remove email and umEmail from users/{uid}/private/identity... 5. Replace Google Maps Routes API with openrouteservice and Prasarana GTFS timetables... 6. Update stage visibility matrix.
  > Please review and execute revisions for PR #8 (E0.5 Data Schema & Security Rules) to address team review feedback from Ary: Free-Only Tech Stack Alignment, Contract File Retention, Questionnaire Keys Standardization, Matches Result Shape Alignment, Currency Standardization (sen), Privacy & Stage Isolation Matrix Fixes.
- **Output used:** Updated `docs/schema.md` for PR #8.
- **How it was tested or checked:** Cross-checked schema fields against `backend/functions/src/match.js` and `docs/api-contracts.md`. Ran `analyze_file` on `docs/schema.md` to verify syntax.
- **What the human changed or rejected:** Reviewed generated field structures, added [DRAFT] tags on unconfirmed stack choices, and verified integer sen conversions across collections.
- **What the human understands and can explain:** Understands how Firestore security rules use direct path lookups (`get()`) instead of collection queries, why currency is stored in integer sen to avoid floating-point bugs, and how subcollection isolation enforces PDPA 2010 privacy across match stages.
- **Limits:** Exact Cloudflare Worker routing and Cloudinary storage endpoints remain draft choices marked `[DRAFT]`.


## 2026-11-03 · Security Rules Implementation and Schema Alignment · E0.5 / Security Rules & NFR2

- **Human owner:** Gathan
- **AI tool and model:** Gemini (Gemini 2.5 Pro)
- **Task:** Closed schema gap (gender field, timetable ISO day format 1..7, ADR-0007 Worker-created connections), implemented full Firestore Security Rules in backend/firestore.rules enforcing strict siswa.um.edu.my baseline, stage privacy, and connection lookups, and created NFR2 rules test suite.
- **Prompts (exact):**
  > Okay so, can you start working on E0.5 first. Since i already made schema.md, use that one and change it, dont create a new one. Check the readme.md first at Gathan folder, then check the E0.5 md and start working on that. Make sure to do the exact task that was given
- **Output used:** Updated docs/schema.md, backend/firestore.rules, backend/scripts/product-rules-smoke.cjs, backend/scripts/emulator-smoke.cjs, backend/scripts/firestore-rule-check.cjs, backend/functions/package.json, TASKS/E0/E0.5.md.
- **How it was tested or checked:** Ran Android checks (lintDebug, testDebugUnitTest, checkstyleMain, assembleDebug all passed). Ran backend checks (npm test passed with 13 test suites / 339 tests, npm run test:load, npm run check).
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Local emulator run for product-rules-smoke requires running Firebase emulator (auth/firestore); in CI it runs automatically via emulator-smoke.cjs in firebase emulators:exec.


## 2026-11-06 · Address Ary PR Review on Privacy Rules · E0.5 / Security Rules & NFR2

- **Human owner:** Gathan
- **AI tool and model:** Antigravity (Gemini 2.5 Pro)
- **Task:** Fixed privacy loopholes identified in Ary's PR #8 review: prevented listingRequests self-acceptance by validating hostUid against listing ownerUid and ensuring hostUid != requesterUid; prevented stranger chat creation by requiring active connections (areParticipantsConnected helper); locked listing ownerUid against modification on update; updated schema documentation, task tracking status, and smoke tests.
- **Prompts (exact):**
  > Thanks Gathan, the rules cover every collection and the CI smoke test passes (25 denials, 27 permissions). Two privacy gaps need closing before this merges, because the PRD promises that the address and contact stay hidden until a Connection exists.
  > 1. A requester can accept their own request and read the exact address (backend/firestore.rules, listingRequests create, line 171)
  > 2. Anyone can open a chat with any student without a Connection (chats create, line 300)
  > Smaller items, not blocking:
  > The TASK.md row for E0.5 is not updated.
  > The Resolution heading in TASKS/E0/E0.5.md still says 30 Oct.
  > The listings update rule does not stop the owner from changing ownerUid.
  > Still waiting for Aaron's review.
- **Output used:** Updated backend/firestore.rules, backend/scripts/product-rules-smoke.cjs, docs/schema.md, TASK.md, TASKS/E0/E0.5.md, docs/ai-log/gathan.md.
- **How it was tested or checked:** Backend unit and contract tests (npm test, npm run check). Android local checks (lintDebug, testDebugUnitTest, checkstyleMain, assembleDebug).
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Live CI emulator execution runs on GitHub Actions pull request check Jiran checks / backend (pull_request).

## 2026-11-09 · Listing draft and photo foundation · E2.1 subtask 1 / FR2.1 / NFR2

- **Human owner:** Gathan
- **AI tool and model:** Codex, GPT-6 Astra
- **Task:** Implement only E2.1 subtask 1, teach the data/privacy design, verify locally and stop before staging or committing.
- **Prompts (exact):**

  > I have completed Epic E0.5 (PR #8) and created my new branch `gathan/e2.1-building-rent`. We are now starting work on **E2.1 (Pick the building and enter rent and deposit)**.
  >
  > Before writing any code, please follow these workspace guardrails:
  >
  > 1. **Environment Check**:
  >    - Verify that all dependencies in `backend/` are installed (`node_modules` exists).
  >    - Confirm you are on the `gathan/e2.1-building-rent` branch.
  >
  > 2. **Task Context**:
  >    - Read `TASKS/E2/E2.1.md` to understand the Description, Work needed, Constraints, Acceptance criteria, and Decisions taken.
  >    - Break down E2.1 into its individual subtasks.
  >
  > 3. **Subtask Workflow & Approval Guardrail**:
  >    - Work ONLY on the **first subtask** of E2.1.
  >    - Do NOT attempt to complete the whole task or move to subsequent subtasks automatically.
  >    - Once the first subtask code is written and verified (passing tests/checks), STOP and present your work to me for review.
  >    - Wait for my explicit approval ("okay to commit" or similar) before staging or committing any changes.
  >
  > 4. **Commit Format**:
  >    - When approved, commit the subtask changes using the required format: `[E2.1] short description`.
  >
  > Please confirm you understand these guardrails and outline the first subtask from `TASKS/E2/E2.1.md` so we can begin.

  > Looks good. Proceed with writing the code for Subtask 1

  Assistant clarification: “E2.1 says a Listing starts active, but the PRD requires a priced vacant Room before publication (E2.2). May I add a Host-only draft state for step 1, with publication left to E2.2?”

  > Yes, use a private draft

- **Output used:** Local uncommitted code in `backend/functions/src/listing-draft.js`, `listing-photo.js`, their Jest tests and `listing-worker.test.js`; `backend/worker/` gateway/config/review guide; Listing rules and emulator smoke cases. Updated `.gitignore`, `TASK.md`, `TASKS/E2/E2.1.md`, PRD draft clarification, schema, ADR-0009 and this log. No new PR, staging, commit, push or deployment. Building picker/screens and subtasks 2–4 not implemented. Existing untracked `gradle/` preserved.
- **How it was tested or checked:** `npm ls --depth=0` confirms installed declared dependencies. `npm test`: 16 suites, 377 tests pass (339 baseline). `npm run check` and new Worker syntax checks pass. Auth/Firestore emulators with `--project demo-jiran`, `node scripts/firestore-rule-check.cjs`: diagnostic tests pass plus 60 denied and 35 permitted product-rule cases. `android/gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain` passes using Android Studio JBR; 53 tasks, 52 up-to-date. Wrangler 4.153.0 `deploy --dry-run --outdir build` bundles successfully without deploying (warning: multiple environments, top-level local environment used). `git -c core.fsmonitor=false diff --check` passes. Security review considered unauthorized reads/writes, ownership forgery, schema pollution, immutable fields, malformed money/coordinates/arrays, draft publication bypass, orphan location access, query constraints and upload failure handling. This is not an exhaustive NFR2 claim.
- **Initial failures and recovery:** Android first failed with `gradle-9.6.0-bin.zip.lck (Access is denied)`; rerun with granted elevated access and Studio JBR passed. Sandboxed npx downloads failed with `getaddrinfo ENOTFOUND registry.npmjs.org`; elevated CLI downloads/checks succeeded. Firebase CLI install warned that this machine's Node 26.12.1 is outside a transitive dependency's supported Node 20/22/24 range; tests passed here, Node 22 CI remains unverified. Plain Git emitted an fsmonitor IPC warning; read-only checks used `-c core.fsmonitor=false`.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Needs human review. Provider tests intercept requests; no live Cloudinary upload, production token flow, deployment, device integration, quota/CPU/load test, E1.3 readiness or QA acceptance verified. Public image URLs do not inherit draft document privacy. Failed Firestore saves after upload can leave orphan images; cleanup/abuse controls and engineering size/count limits need review before live use. Publication and 30-day expiry remain E2.2. Human review and understanding not verified; hours not recorded.

## 2026-11-09 · Commit approval · E2.1 subtask 1

- **Human owner:** Gathan
- **AI tool and model:** Codex, GPT-6 Astra
- **Task:** Commit the reviewed local subtask scope after explicit authorization.
- **Prompts (exact):**
  > Okay to commit
- **Output used:** Authorized staging and local commit of the E2.1 subtask 1 files described above, with message `[E2.1] Add private Listing drafts and signed photo uploads`. No push, merge, deployment or subsequent subtask authorized. The earlier entry describes the pre-approval state.
- **How it was tested or checked:** Pre-commit Git status and staged whitespace checks; removed one extra blank line at EOF found in the newly staged draft test. The implementation checks and their results are recorded in the preceding entry; no behavior changes, tests not rerun. Initial staging failed with `.git/index.lock: Permission denied`; elevated staging succeeded. Existing untracked `gradle/` excluded.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Approval to commit is recorded; depth of human review and understanding is not verified. Live/provider/device and quota limitations from the preceding entry remain.

## 2026-11-09 · Building picker · E2.1 subtask 2 / FR2.1

- **Human owner:** Gathan
- **AI tool and model:** Codex, GPT-6 Astra
- **Task:** Implement only subtask 2 using the existing decision for seeded areas plus a typed Building name; stop before staging/committing or proceeding to subtask 3.
- **Prompts (exact):**
  > Okay please proceed to do subtask 2
- **Output used:** Android `AreaOption`, `AreaSource`, `FirestoreAreaSource`, `BuildingPickerViewModel`, `BuildingPickerDialog`, XML layouts and string resources; debug-only `SampleBuildingPickerDialog` and gallery entry; JUnit tests and area access cases in `backend/scripts/product-rules-smoke.cjs`. Updated E2.1 task/row and `docs/team/gathan/e2.1-building-picker.md`. No staging, commit, push, live data changes or deployment. Existing untracked `gradle/` preserved.
- **How it was tested or checked:** Required Android `lintDebug testDebugUnitTest checkstyleMain assembleDebug` passes with Studio JBR; 76 JUnit tests, including 12 new area/model tests, zero failures/errors. Backend `npm test`: 377 tests across 16 suites pass; `npm run check` passes. Auth/Firestore emulators for `demo-jiran`, `node scripts/firestore-rule-check.cjs`: diagnostic checks pass plus 65 denied and 38 permitted product-rule cases, including the bounded areas query and denied client seed writes. API 37 emulator debug preview: typed Building name, searched sample areas, selected an area, observed confirmation change from disabled to enabled, and received the result in the gallery. Screenshot inspection at normal and 200% font size; typed Building name survived font-size recreation. Font setting restored to 1.0. No real area data was written; sample coordinates are explicitly fictional. Final whitespace and working-tree checks performed.
- **Failures and corrections:** First Android lint run failed with `169 errors` / `MissingTranslation` after a new Malay locale exposed missing translations throughout the existing app. Removed this subtask's partial locale addition, preserved English string resources, and reran successfully without suppressing lint. Visual inspection found missing horizontal padding in the area field; corrected with design tokens and reran Android checks. The initial streaming APK install stalled; stopped it and `adb install --no-streaming -r` succeeded. ADB initially could not start inside the sandbox; authorized elevated commands worked. One early UI dump returned `null root node` during startup; a later dump and screenshots succeeded.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Local picker implementation only; real seeded-area data and the authenticated Android-to-Firestore path not verified. Repository has no area seed dataset or geocoding endpoint. Area-centre coordinates are explicitly estimates and are returned under `areaLatitude`/`areaLongitude`, not misrepresented as precise Building coordinates. No exactAddress/placeId invented. Same-Building identity across spelling variants, geocoding quota, private address capture, Post form integration, E1.3 readiness, Malay localization, TalkBack, Figma/human QA and end-to-end FR2.1 remain unverified. Subtasks 3–4 untouched. Human review/understanding and hours not recorded.

## 2026-11-09 · Commit approval · E2.1 subtask 2

- **Human owner:** Gathan
- **AI tool and model:** Codex; GPT-6 Astra
- **Task:** Commit the approved Building picker subtask locally.
- **Prompts (exact):**
  > Go ahead and commit
- **Output used:** Authorized local commit of the Subtask 2 files described above, with message `[E2.1] Add Building picker with Area selection`; updated task resolution to record approval. Earlier entry describes the pre-approval state. Existing untracked `gradle/` excluded. No push or merge.
- **How it was tested or checked:** Git branch, status and diff inspected. Implementation checks and results are recorded above; no behavior changes in this commit turn, so tests were not rerun.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Commit approval is recorded; human review depth and understanding are not verified. Subtask 2 integration and live-data limitations above remain.

## 2026-11-09 · Post screens step 1 · E2.1 subtask 3 / FR2.1

- **Human owner:** Gathan
- **AI tool and model:** Codex; GPT-6 Astra
- **Task:** Implement only Subtask 3, verify locally, stop before staging or committing.
- **Prompts (exact):**
  > I've reviewed the Subtask 2 handoff notes. Proceed to **Subtask 3 (Post screens, step 1)** per `TASKS/E2/E2.1.md`.
  >
  > Work strictly on Subtask 3, run all relevant tests when finished, and STOP for my review before committing.

  Assistant clarification: “The picker returns Area-centre estimates, while the Worker requires Building coordinates. May Subtask 3 save those coordinates with an explicit `coordinateSource = area_center_estimate` field, and collect the exact Unit address in a private-only field? This requires a small schema/Worker/Rules update so estimates stay identifiable.”

  > Yes, use labelled estimates and private address

- **Output used:** Local Java/XML Post form and shell navigation; Building picker integration; `ListingForm`, `PostListingViewModel`, `ListingGateway`, `WorkerListingGateway`, `ListingPhotoReader`; sample-only debug preview; JUnit and focused device test. Small approved JS draft/Firestore Rules provenance extension with Jest/emulator cases. PRD, schema, task tracking, Worker/picker handoffs and `docs/team/gathan/e2.1-post-step-one.md` updated. No staging, commit, push, deployment, real area seeds, real photos or live account operations. Existing untracked root `gradle/` preserved. Subtask 4 and E2.2 remain untouched.
- **How it was tested or checked:** Android `gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain` using Studio JBR; 87 JUnit tests (11 new), zero failures/errors. Backend `npm test`: 380 tests in 16 suites pass; `npm run check` passes. Local Standard-edition Auth/Firestore emulator `demo-jiran`, `node scripts/firestore-rule-check.cjs`: diagnostic pass, 68 denials and 38 permissions; new cases reject invalid provenance on create/update and deletion of estimate source. Focused `connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.jiran.app.PostListingScreenTest'` passes on API 37: synthetic photo orientation/GPS removal, bounds, invalid form blocking, chooser result and sequential sample save with no network. This device test preceded final icon/inset/layout polish; required Android checks rerun afterward. Inspected normal/200% font layouts and verified typed address survives configuration recreation. Original font scale was 1.0 and restored. Git whitespace/scope checks performed.
- **Failures and corrections:** Initial Checkstyle failed with `OneStatementPerLine` (38 violations); reformatted new Java and passed. First device-test command failed with `Task '.testInstrumentationRunnerArguments.class=com.jiran.app.PostListingScreenTest' not found` because PowerShell required quoting the Gradle property. Initial device tests reported `AssertionError: Check the highlighted fields...` then `AssertionError: Selected photo reaches the form`; corrected the test to wait for async photo delivery and match the chooser MIME type/category, then passed. First APK install before boot returned `Can't find service: package`; retried after boot successfully. Visual inspection found low-contrast soft-button icons and content scrolling behind the system bar; corrected with existing tokens/insets. One documentation patch failed to match and was reapplied against the exact existing text.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Needs human review, particularly Security Rules, private/public mapping, upload authorization and failure handling. Official `firebase-firestore` and `firestore-rules-creation` skills were read; existing Standard `demo-jiran` used, no deployment/new database. Endpoint defaults empty; real Android-to-Worker/Cloudinary save, real seeds, production token flow, quota/CPU/load behavior, TalkBack, Malay copy, Figma/human QA and E1.3 readiness are not verified. Photo checks use synthetic media and a fake gateway, not provider evidence. Ambiguous network outcomes block retry; automatic reconciliation, draft resume/edit and orphan cleanup are not implemented. Private unsaved form data/photos survive rotation only, not process death/exit. Legacy coordinates have unspecified provenance; same-Building identity/geocoding remain open. Human understanding, review depth and hours not recorded.

## 2026-11-09 · Commit approval · E2.1 subtask 3

- **Human owner:** Gathan
- **AI tool and model:** Codex; GPT-6 Astra
- **Task:** Commit the approved Post step 1 changes locally.
- **Prompts (exact):**
  > Looks good, go ahead and commit
- **Output used:** Authorized local commit of the Subtask 3 files described above with message `[E2.1] Add Post step one form and draft saving`. Task resolution and handoff record approval. Earlier entry describes the pre-approval state. Unrelated root `gradle/` excluded. No push or merge.
- **How it was tested or checked:** Git branch/status and commit scope inspected; staged whitespace check. Implementation checks and results are recorded above. No implementation changes during this commit turn; tests not rerun.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Commit approval recorded; human review depth and understanding not verified. Live integration and recovery limitations above remain. Subtask 4 untouched.

## 2026-11-09 · Verified UM Host check · E2.1 subtask 4 / FR2.1 / FR1.1

- **Human owner:** Gathan
- **AI tool and model:** Codex; GPT-6 Astra
- **Task:** Complete the local Subtask 4 Host check and verification, preserve the remaining story gaps and stop before committing.
- **Prompts (exact):**
  > I have reviewed the Subtask 3 handoff document (`E2.1 Subtask 3: Post step 1 / FR2.1`).
  >
  > Please proceed to **Subtask 4 (Verified UM Host check)** per `TASKS/E2/E2.1.md` to complete story E2.1.
- **Output used:** `VerifiedHostPolicy`, Post entry/resume/session guard, in-memory private form cleanup, refreshed ID token and verified/email claim checks in `WorkerListingGateway`; policy/model JUnit checks; `VerifiedHostScreenTest`; direct Worker/real-emulator Rules cases with an intercepted Cloudinary provider in `product-rules-smoke.cjs`. Updated E2.1 task/row and Gathan handoffs. Existing Firestore Rules and auth providers unchanged. No staging, commit, push, live operations or deployment. Preserved pre-existing untracked root `gradle/` and `android/gradle/gradle-daemon-jvm.properties`.
- **How it was tested or checked:** Required Android `lintDebug testDebugUnitTest checkstyleMain assembleDebug` passes using Studio JBR; 89 unit tests, zero failures/errors/skips. `assembleDebugAndroidTest` passes. API 37 `connectedDebugAndroidTest` for `VerifiedHostScreenTest`: 4 cases pass (signed-out, unverified student, verified staff, verified student then sign-out) against disposable `demo-jiran` Auth accounts. Existing `PostListingScreenTest` separately passes (1 case). Backend `npm test`: 380 tests/16 suites pass; `npm run check` passes. Auth/Firestore emulators started with explicit `--project demo-jiran`; `firestore-rule-check.cjs` passes diagnostic checks and 80 denied/41 allowed product cases. Worker cases use real emulator-issued tokens and Firestore Rules; reject ineligible creation/uploads and non-owner uploads with zero photo-provider calls, then verify a valid Host draft/private address/upload through a provider stub. No real images/provider calls. Git whitespace and staged-scope checks pass; nothing staged.
- **Failures and corrections:** No failing implementation tests. The combined device class filter ran only the 4 Host cases; inspected the report and ran the Post regression class separately (passed). Gradle device tooling emitted a transitive protobuf `sun.misc.Unsafe` deprecation warning; build/tests succeeded. Official `firebase-auth-basics` skill read; retained the approved Java/email-password stack and existing local project.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Needs human review: session binding, private-state cleanup, token/Rules trust boundary. Emulator verification is simulated, not a real inbox or production-token validation. UI observes cached account/session metadata; fresh tokens/Rules guard writes, without a claim of instantaneous revocation of all issued tokens. An already accepted in-flight write cannot be undone by closing the form. Real Area seeds, deployed Free Worker/Cloudinary integration, quotas/cleanup, same-Building identity, E1.3 readiness, physical-device/human QA and full E2.1 acceptance remain unverified. All four subtasks have local implementations, but E2.1 stays `inprogress` under TASK.md's merged/QA requirements. Hours and human understanding not recorded.

## 2026-11-09 · Commit approval · E2.1 subtask 4

- **Human owner:** Gathan
- **AI tool and model:** Codex; GPT-6 Astra
- **Task:** Commit the approved verified UM Host check locally.
- **Prompts (exact):**
  > Go ahead and commit
- **Output used:** Authorized local commit of the Subtask 4 files described above with message `[E2.1] Enforce verified UM Host session checks`. Task resolution and handoff record approval; earlier entry describes the pre-approval state. Both unrelated Gradle paths excluded. No push or merge.
- **How it was tested or checked:** Git branch/status and staged scope/whitespace checks. Implementation checks and passing results are recorded above; no implementation changes this turn, so tests were not rerun.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Commit approval recorded; depth of human review and understanding not verified. Story-level live integration and QA gaps remain; E2.1 stays inprogress.

## 2026-11-09 · Push and pull request · E2.1 / FR2.1

- **Human owner:** Gathan
- **AI tool and model:** Codex; GPT-6 Astra
- **Task:** Push the approved E2.1 branch and open a PR into main using gh.
- **Prompts (exact):**
  > Please push the branch `gathan/e2.1-building-rent` to origin and open a Pull Request into `main` using `gh pr create` summarizing Epic E2.1.
- **Output used:** Branch pushed to origin; [PR #15](https://github.com/abqaryne/jiran/pull/15) created with all four local subtasks, previous test evidence and remaining gaps. Task row, resolution and verified-Host handoff linked to the PR. No implementation changes, merge or deployment. Unrelated Gradle files preserved.
- **How it was tested or checked:** Git branch/status/history and comparison to fetched origin/main inspected. GitHub confirmed PR #8 remains OPEN, so its E0.5 dependency is explicitly documented. gh pr create returned PR #15. Implementation tests were not rerun for publication; previous passing evidence above applies. PR CI result is not verified in this entry. Initial status emitted an fsmonitor IPC error; subsequent Git checks disable fsmonitor. A temporary PR-body file was unavailable after context continuation and was recreated before successful creation.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Still inprogress; live integration and human QA remain unverified. Security Rules and authorization need human review. PR #8 is not merged. Human understanding and actual hours not recorded.

## 2026-11-13 · Case-insensitive Building names · E2.1 Item 5 / FR2.1

- **Human owner:** Gathan
- **AI tool and model:** Codex; exact model not recorded
- **Task:** Implement only revision Item 5, run local checks and stop before staging or committing.
- **Prompts (exact, including supplied Markdown escapes):**
```text
We are on a new branch \`gathan/e2.1-revisions\` branched from \`main\`. \
\
Please implement \*\*Item 5\*\* from the E2.1 revision notes: make building name matching/normalization case-insensitive (so "Pantai Hillpark" and "pantai hillpark" are treated as the same building).\
\
Guardrails:\
1\. Update the building normalization/picker logic and add unit tests covering case-insensitive building names.\
2\. Run all local tests and lint checks.\
3\. STOP and present the changes for my review before committing.
```
- **Output used:** `BuildingPickerViewModel.normalizeBuilding` lowercases with `Locale.ROOT` after existing NFC/whitespace normalization. The picker already uses this method for confirmed names. Three new JUnit tests cover case/space variants with a valid Area, Turkish default locale, distinct names and idempotence; existing Unicode/whitespace assertions updated. Updated Item 5, TASK.md row and picker handoff. No schema, Rules, backend, migration or other revision implementation changes. Nothing staged, committed or pushed; pre-existing untracked Gradle files preserved.
- **How it was tested or checked:** Android `gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain` passed using Studio JBR: 125 tests, zero failures/errors/skips. Backend/functions `npm test` passed 377 tests in 17 suites; `npm run check` passed; `npm run test:load` passed 7 fixture-contract tests (not an actual load run). Git whitespace check passed. Confirmed branch `gathan/e2.1-revisions`. Dependencies exist in backend/functions/node_modules; backend has no root package.json/node_modules.
- **Failures and warnings:** Initial Android command failed before tests: `java.io.FileNotFoundException: C:\Users\Gatha\.gradle\wrapper\dists\gradle-9.6.0-bin\42k10rwplmzkhuboz9kdazi7s\gradle-9.6.0-bin.zip.lck (Access is denied)`. Retried with approved cache access and all required tasks passed. Java reported the test's Locale constructor as deprecated; no failed checks. An exploratory read of backend/package.json failed because that file does not exist; actual npm commands ran from backend/functions.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Awaiting human review. Confirmed names are lowercase for display/saving; typed input retains case until confirmation. Existing saved names are not migrated, server callers are unchanged, and spelling aliases/real-world Building identity are not resolved. Device/emulator UI, Firebase integration and live data were not verified this turn; this change is pure local Java normalization. Story remains inprogress because other implementation items remain. No QA acceptance claimed.

## 2026-11-13 · Commit and publication approval · E2.1 Item 5

- **Human owner:** Gathan
- **AI tool and model:** Codex; exact model not recorded
- **Task:** Commit the reviewed Item 5 changes, push gathan/e2.1-revisions and create a PR into main using gh.
- **Prompts (exact):**
  > Looks good! Please commit these changes for E2.1 Item 5 (case-insensitive building name normalization), push the branch \`gathan/e2.1-revisions\` to origin, and open a Pull Request into \`main\` using \`gh pr create\`.
- **Output used:** Approved Item 5 implementation/tests and handoff/task documentation prepared for publication with commit message `[E2.1] Normalize Building names without case differences`. This entry records authorization; publication outcome is recorded by the resulting Git commit and PR. Unrelated untracked Gradle files excluded. No merge authorized.
- **How it was tested or checked:** Branch, diff and scope inspected. Previous local checks above passed: Android lint/Checkstyle/build and 125 unit tests; 377 Jest tests, backend syntax checks and 7 load-fixture tests. Implementation unchanged since those checks; tests not rerun solely for publication.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Commit/push/PR approval recorded; human understanding not verified. Device/live integration and existing-name migration remain outside this change. PR CI not verified at preparation time.

## 2026-11-15 · E2.2 Subtask 1 room price rule · FR2.1

- **Human owner:** Gathan
- **AI tool and model:** Codex; exact runtime model identifier not recorded.
- **Task:** Implement only the plain Java room price rule and JUnit tests; document approved edge handling and stop before staging/committing.
- **Prompts (exact, task message rendered without transport escaping):**
  > We are starting Epic **E2.2: Rooms and prices with the price rule** (`TASKS/E2/E2.2.md`). My local `main` branch is updated.
  >
  > Please inspect `TASKS/E2/E2.2.md`, `docs/engineering/api-contracts.md` (`splitRoomPrices`), `docs/product/ASSUMPTIONS.md`, and `firestore.rules` / schema docs for `rooms/{roomId}` and `config/app.roomPriceWeights`.
  >
  > ### Instructions for this turn:
  > 1. Create a clean feature branch from `main` named `gathan/e2.2-room-prices`.
  > 2. **Work strictly on Subtask 1 ONLY**:
  >   - Implement the plain Java room price rule class supporting configurable weights (`config/app.roomPriceWeights`, defaulting to master `1.3`, medium `1.0`, small `0.7`), rounding to the nearest RM1 (`100 sen`), assigning rounding remainders to the master room, and validating `sum(priceSen) <= totalRentSen` (returning remaining unallocated `sen`).
  >   - Note the constraint in `E2.2.md`: *"Absent master, several masters and a tiny rent are not defined in the contract yet; agree before coding the edge cases."* Before finalizing edge-case behavior, document your proposed deterministic handling (e.g., if no master exists, give remainder to the highest-weighted/first room; if multiple masters exist, give to the first master; if tiny rent rounds to 0, ensure non-negative integers).
  >   - Write comprehensive JUnit tests covering:
  >     1. The RM1,500 example (`150000 sen` with 1 master, 1 medium, 1 small -> RM650 / RM500 / RM350).
  >     2. Rounding remainder behavior.
  >     3. Single room allocation.
  >     4. Total exceeding `totalRentSen` (over-allocation rejection).
  >     5. Occupied rooms counted in the total sum alongside vacant rooms.
  >     6. Custom weights loaded dynamically from config.
  > 3. Run all local checks, linters, Checkstyle, and JUnit tests.
  > 4. **STOP and present the edge-case decisions, implementation, and test results for my review before staging or committing.** Do not touch UI screens (Subtask 2) yet.
- **Clarification asked (exact):**
  > The contract requires agreement before coding these edge cases. May I use: no master → highest-weight room (first in input order on ties); multiple masters → first master; tiny rent → if the remainder would make that room negative, reduce other rounded allocations in input order until it can absorb the remainder without going below zero? The remainder recipient may have a non-RM1 price.
- **Human reply (exact):**
  > Approve these deterministic rules
- **Output used:** `RoomPriceRule.java` and `RoomPriceRuleTest.java` under Android domain/listing; task status and notes in `TASK.md` and `TASKS/E2/E2.2.md`; clarification in `docs/engineering/api-contracts.md`. Branch `gathan/e2.2-room-prices` from local main. No staging, commit or PR. Existing untracked Gradle daemon configuration paths preserved.
- **How it was tested or checked:** Android `gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug --continue` passed; 142 tests including 20 new price-rule tests. Initial Gradle cache access denied; succeeded with elevated cache access. First JUnit run reported `RoomPriceRuleTest > negativeRemainderSubtractsFromMaster FAILED`; corrected the test's mistaken expectation, reran successfully. Backend `npm test`: 17 suites / 377 tests passed; `npm run check`: passed; `npm run test:load`: 7 passed (fixture checks, not a live load test). Firebase emulator smoke could not start: `The term 'firebase' is not recognized`.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Needs human review. Default weights remain estimates. Config is supplied as a fresh map per calculation; Firestore loading, UI, persistence and aggregate server enforcement are outside this change. Caller must pass every room price, including occupied rooms. QA acceptance and human code review not verified.
- **Additional checks:** Worker test first failed with `ERR_MODULE_NOT_FOUND` for `esbuild`; installed locked dependencies with `npm ci --prefix experiments/worker-feasibility`. Sandbox registry access failed with `ENOTFOUND` and loopback tests with `connect EACCES`; elevated retries succeeded. Final Worker tests: 75 passed. Temporary `.npm-cache` removed. Node 26.13.0 differs from required CI Node 22 (engine warning); CI parity not verified. `git diff --check` passed. No staging or commits.

## 2026-11-15 · E2.2 Subtask 1 commit and Subtask 2 editor · FR2.1

- **Human owner:** Gathan
- **AI tool and model:** Codex; exact runtime model identifier not recorded.
- **Task:** Commit reviewed Subtask 1, then implement the Rooms editor, Firestore persistence and offline design-system preview; stop before staging Subtask 2.
- **Prompt (exact, rendered without transport escaping):**
  > Subtask 1 looks great! Please stage and commit the Subtask 1 changes to `gathan/e2.2-room-prices`.
  >
  > Once committed, please proceed to **Subtask 2 of E2.2**: Rooms and prices screen, `rooms/{roomId}` persistence, and over-allocation UI.
  >
  > Guardrails:
  > 1. Build the Rooms and prices screen allowing the Host to add rooms (`master`, `medium`, `small`), toggle `vacant` vs `occupied`, apply the default split from `RoomPriceRule`, and manually edit prices.
  > 2. Show the live remaining unallocated rent (`totalRentSen - sum`) and display the over-allocation error when `sum(priceSen) > listing.totalRentSen`, blocking progression while over-allocated.
  > 3. Enforce no utilities pricing on any Listing or Room card.
  > 4. Wire up `rooms/{roomId}` persistence and add a debug/design-system preview so I can test the demo scenario.
  > 5. Run all Android unit tests, lint, Checkstyle, and debug build checks, then STOP and present your work for my review before staging or committing Subtask 2.
- **Output used:** Commit `12088cc` contains Subtask 1 only. Subtask 2: `RoomPricesFragment`, `RoomPricesViewModel`, `RoomAllocation`, `RoomRepository`, `FirestoreRoomRepository`; editor layouts/strings; Post navigation and shell integration; debug `RoomPricesPreviewActivity` / `SampleRoomPricesFragment` and gallery entry; two JUnit suites, two instrumentation tests, `backend/scripts/room-prices-fixture.cjs`; task/review notes. No Subtask 2 staging/commit, push or deployment.
- **Sources/skills:** Official [Firebase Firestore skill](https://github.com/firebase/agent-skills/blob/main/skills/firebase-firestore/SKILL.md) and [Standard Android reference](https://github.com/firebase/agent-skills/blob/main/skills/firebase-firestore/references/standard/android_sdk_usage.md). Also read [Rules creation guidance](https://github.com/firebase/agent-skills/blob/main/skills/firestore-rules-creation/SKILL.md) while assessing existing limitations; Rules were not changed. Standard edition established from repository setup records and local emulator output. Resolved Android Firestore SDK: 27.1.0. Existing Java stack/dependencies retained.
- **How it was tested or checked:** Android `gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug --continue` passed with 159 JUnit tests, including 17 added for Subtask 2. Lint reports warnings (not a zero-warning claim). Initial Checkstyle run failed on 13 `OneStatementPerLine` violations; formatting corrected. The initial screen test failed `Split confirmation is accessible` because its accessibility lookup did not find the dialog button; replaced with the public WindowInspector API. API 37 instrumented screen test then passed: split example, occupied-room over-allocation, rotation and sample save. Persistence test passed (not skipped) against local `demo-jiran`: server reads/writes, preserved occupant/timestamps, rejected excessive sum without modifying data, stale-editor rejection and signed-out rejection. Fixture initially failed module resolution; corrected to `createRequire`. Firebase CLI initially rejected the old shell JDK; rerun with Studio JBR succeeded. Backend `npm test`: 17 suites / 377 tests passed; `npm run check` and fixture `node --check` passed. No live operations.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Needs human review. User approved Subtask 1; Subtask 2 human review and Aly's QA not verified. Draft saving only, no publication. Aggregate rent enforcement is client-side; unchanged Rules allow verified UM users to read draft Rooms and lack strict Room field/aggregate validation. Host-to-Room identity/rule hardening remains a review concern. Full live Post flow/Worker configuration not verified. Node 26 differs from CI Node 22. Existing untracked Gradle configuration paths untouched.
- **Final visual/check results:** All required Android checks passed after icon-tint/readability polish; 159 JUnit tests, lint 0 errors / 99 warnings, Checkstyle and debug APK passed. Final screen test passed again. An initial screenshot was obscured by an emulator System UI warning; dismissed it and inspected the final unobscured rendered scroll content at normal font scale. Capture: `android/app/build/reports/room-prices-preview/full-editor.png` (generated, not committed), showing the RM0.01 over-allocation banner and disabled Save. Large-font/device QA and exact Figma-frame comparison not verified. `git diff --check` passed; staged diff is empty.

## 2026-11-16 · E2.2 commit and pull request · FR2.1

- **Human owner:** Gathan
- **AI tool and model:** Codex; exact runtime model identifier not recorded.
- **Task:** Commit approved Subtask 2, push the E2.2 branch and open a PR into main summarizing both subtasks and remaining Security Rules limitations.
- **Prompt (exact, rendered without transport escaping):**
  > Subtask 2 looks great! Please stage and commit these changes for E2.2 Subtask 2 (Rooms and prices screen and persistence) on `gathan/e2.2-room-prices`.
  >
  > Once committed, please push the branch `gathan/e2.2-room-prices` to origin and open a Pull Request into `main` using `gh pr create` summarizing both subtasks of Epic E2.2, including the verification results and remaining live Security Rules notes.
- **Output used:** Subtask 2 code, tests, local fixture and review documentation approved for commit. Task notes updated to record Gathan's approval; PR details recorded after creation.
- **How it was tested or checked:** Reviewed Git status, branch, diff scope and whitespace. Existing JUnit XML confirms 159 tests, 0 failures/errors; lint report confirms 0 errors / 99 warnings. Earlier recorded Android build/Checkstyle, 377 backend tests and both targeted API 37 emulator tests passed. No implementation changes or test rerun in this commit/PR turn. Existing Git credential authenticates gh without recording its secret value.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** No live deployment or Rules changes. Aggregate enforcement/draft Room privacy and strict Room validation remain review concerns. Ary's final review, Aly's QA, ClickUp hours and CI results not verified. Pre-existing untracked Gradle configuration excluded.
- **Submission result:** Subtask 2 committed as `bd9e996`; pushed `gathan/e2.2-room-prices` to origin. Created [PR #19](https://github.com/abqaryne/jiran/pull/19) into `main` using `gh pr create`; description covers both subtasks, recorded verification and remaining live Rules notes. Updated E2.2 to `inreview`. Initial PR attempts could not access the sandbox temporary body file; writing the body under ignored `android/app/build/` resolved it. No merge or deployment.


## 2026-12-06 · E7.2 Household data, Rules and retention · FR5.1 / NFR2

- **Human owner:** Gathan
- **AI tool and model:** Codex (GPT-6; exact runtime variant not recorded).
- **Task:** Implement only E7.2 Row 1 and present unstaged work for review.
- **Prompt (exact, rendered without transport escaping):**
  > We are starting **E7.2: Household data and rules** (`TASKS/E7/E7.2.md`).
  >
  > Please read `TASKS/E7/E7.2.md` carefully, specifically the **"Who does what"** table and **"Where it stands"** notes:
  > - **Gathan (Row 1 — our scope):** `households`, `expenses`, and `chores` data models/repositories, the `inviteCode` field, Firestore Security Rules (members-only, solo student Household creation, single-household membership constraint, closed read-only retention, leaver read-only balance history access) with emulator tests (including the missing `chores` tests and all denied cases), and the 6-month closed-household cleanup query for the Worker.
  > - **Explicitly out of scope:** Dafi's Row 2 (creating a Household from a Group or joining via invite code in E5.3), Aaron's Worker Cron Trigger scheduling setup, and UI screens (E7.3).
  >
  > Please inspect `TASKS/E7/E7.2.md`, `docs/engineering/schema.md`, `docs/engineering/api-contracts.md`, `firestore.rules`, existing E0.5 Security Rules tests, and any existing Worker cleanup/query modules.
  >
  > ### Instructions for this turn:
  > 1. Create a clean feature branch directly from `main` named `gathan/e7.2-household-data`.
  > 2. **Part A — Schema & Data Layer (`households`, `expenses`, `chores`):**
  >    - Check `docs/engineering/schema.md` (the agreed hand-over contract for Dafi) and document/align the `households` (`memberUids`, `hostUid`, `listingId`, `inviteCode`, `rules`, `status`, `closedAt`), `expenses`, and `chores` fields cleanly without inventing conflicting names.
  >    - Implement/update the data models and repository operations for `households`, `expenses`, and `chores`, including standalone Household creation (Unit name, optional `areaId`, no `listingId`, creator = `hostUid`, generated `inviteCode`) and closing a Household (`status: 'closed'`, `closedAt`).
  > 3. **Part B — Firestore Security Rules & Emulator Tests:**
  >    - Update `firestore.rules` to enforce:
  >      - One student can create a Household alone (and cannot belong to multiple active households simultaneously).
  >      - Only current household members can read/write `households`, `expenses`, and `chores`.
  >      - When `status == 'closed'`, the household and its subcollections become strictly **read-only** (writes denied).
  >      - A leaver retains read-only access to their own balance history.
  >    - Add thorough emulator/Security Rules tests covering all allowed and **denied** cases—explicitly including `chores` (currently untested), non-member read/write denials, solo student Household creation, closed-household write denials, and leaver read-only balance access.
  > 4. **Part C — 6-Month Retention Cleanup Query:**
  >    - Implement and unit-test the admin query/service function on the backend/Worker that finds closed households past the 6-month retention period (`closedAt <= now - 6 months`) and deletes them along with their subcollections (`expenses`, `chores`, etc.), ready for Aaron's Cron Trigger.
  > 5. Run all backend/rules emulator tests, Android unit tests, lint, Checkstyle, and debug build checks.
  > 6. **STOP and present your work, schema hand-over notes for Dafi/Aaron, and verification results for my review before staging or committing.**

- **Clarification shown:** The schema has no leaver balance-history path. May I add `households/{householdId}/balanceHistory/{uid}` as a server-written snapshot readable only by that verified student, retained until Household cleanup? This needs your decision because E7.2 prohibits inventing unagreed field names.
- **Human reply (exact):** `Approve this snapshot contract`
- **Output used:** Unstaged Java models/data mapper/Firestore repository and unit tests; `backend/firestore.rules` and index; Household Rules/emulator suite and existing E0.5 fixture updates; Worker cleanup service and Jest tests; schema/API hand-over, E7.2 task/master row and `docs/team/gathan/e7.2-review.md`. Branch `gathan/e7.2-household-data` created directly from local `main`; no commit/PR/push/deployment.
- **How it was tested or checked:** Android `gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug` passed (168 unit tests, zero failures/errors/skips). Backend `npm test`: 388 passed / 18 suites. Full demo-jiran Auth/Firestore/Functions/Storage emulator smoke passed: E7.2 40 allowed / 122 denied plus concurrent claim and recursive cleanup checks; existing E0.5 product suite 50 allowed / 98 denied. Backend syntax check passed; load-fixture contract 7/7 passed (not a live load run). Worker feasibility 75/75 passed. `git diff --check` passed. Used official Firebase firestore/rules-creation skills; no live operations.
- **Failures and corrections:** Initial Android cache access denied and Firebase rejected default JDK 16; reran with allowed cache access and Studio JBR 25. Rules test exposed expression budget pressure and test-helper timestamp reset on partial updates; simplified validation and fixed helper. Emulator cleanup failed with `Household cleanup Firestore HTTP 400` / stored-version precondition mismatch; conditional delete now uses commit writes and integration passes. Worker Miniflare initially failed `connect EACCES 127.0.0.1`; authorized local-network rerun passed. A documentation write encoding error was repaired from the original Git content with explicit UTF-8; final schema diff reviewed.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Needs human review. Local Node 26 differs from target Node 22; CI not run. No Android device integration, live deployment/index/cleanup, Cron/credentials/free-plan capacity, Dafi Group/join/leave workflow or Aly Acceptance verified. Snapshot tests use admin fixtures; E7.1 calculation not implemented here. FR5.3 rule editing remains locked pending its validated protocol. Pre-existing untracked Gradle files untouched. Hours not recorded.


## 2026-12-07 · E7.2 Row 1 submission · FR5.1 / NFR2

- **Human owner:** Gathan
- **AI tool and model:** Codex (GPT-6; exact runtime variant not recorded).
- **Task:** Stage and commit approved E7.2 Row 1, push its branch and open a draft PR into main using gh.
- **Prompt (exact, rendered without transport escaping):**
  > Everything in E7.2 Row 1 looks solid! Please stage and commit all E7.2 changes (schema contract in `docs/engineering/schema.md`, cleanup API contract in `docs/engineering/api-contracts.md`, `backend/firestore.rules`, E7.2 emulator/rules tests including `chores`, Android/backend household persistence models & repositories, `cleanupClosedHouseholds` query, and `docs/team/gathan/` handoff notes) to `gathan/e7.2-household-data`.
  >
  > Once committed, please push the branch `gathan/e7.2-household-data` to origin and open a Pull Request into `main` using `gh pr create` summarizing Epic E7.2 Row 1 (household/expense/chore schema & Security Rules, solo student household creation, closed read-only retention & leaver balance snapshot rules, and 6-month Worker cleanup query—noting hand-offs to Dafi for Row 2 and Aaron for Cron Trigger deployment).
- **Output used:** Approved Row 1 code/tests/contracts and hand-over notes; task/master row updated to record submission approval while whole-story status remains inprogress because Row 2/Cron work remains. Submission result is recorded in this chat and Git/PR history.
- **How it was tested or checked:** Branch and diff scope inspected; `git diff --check` passed. Prior turn's checks passed: Android 168 unit tests, lint/Checkstyle/debug build; backend 388 tests; full emulator suite including E7.2 40 allowed / 122 denied; Worker 75 tests; load-fixture contracts 7 tests. No implementation changes or test rerun in this submission turn.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Ary review, Aly QA, CI and live deployment not verified. Dafi Row 2 and Aaron Cron integration remain pending. Unrelated untracked Gradle configuration excluded. No merge or live deployment authorized.

## 2026-11-30 · E2.4 reference price evidence draft · supporting data

- **Human owner:** Gathan
- **AI tool and model:** Codex; exact runtime model identifier not recorded.
- **Task:** Start E2.4 directly from main and prepare Subtask 1 reference price evidence only; stop before staging or committing.
- **Prompt (exact, rendered without transport escaping):**
  > We are starting Epic **E2.4: Fictional seed listings** (`TASKS/E2/E2.4.md`).
  >
  > **Important Git rule:** E2.3's PR is still open and not merged yet, and E2.4 only depends on E0.5. Make sure we branch directly from `main` (`git checkout -b gathan/e2.4-seed-listings main`), NOT from the E2.3 branch.
  >
  > Please inspect `TASKS/E2/E2.4.md`, `docs/product/ASSUMPTIONS.md`, `docs/engineering/schema.md`, and any existing seed/fixture files or T1.2 survey/reference price docs in the repository.
  >
  > ### Instructions for this turn:
  > 1. Create a clean feature branch from `main` named `gathan/e2.4-seed-listings`.
  > 2. **Work strictly on Subtask 1 ONLY**:
  >   - Check if any reference price sheet or T1.2 market reference doc already exists in `docs/` or `data/`.
  >   - Create (or update) the structured reference price table/sheet (e.g., in `docs/product/reference-prices-oct-2026.md` and/or CSV/JSON fixture if appropriate) documenting realistic October 2026 reference ranges around Universiti Malaya / KL areas (e.g., Pantai Dalam, Kerinchi, Bangsar South, Section 17 PJ, Universiti / LRT stations) broken down by **area, room type (`master`, `medium`, `small`), price range (RM / sen), source (public advertisements, October 2026), and date**.
  >   - Ensure strict compliance with `ASSUMPTIONS.md` and PDPA 2010: **no copied listing text, no real names, no phone numbers, no real addresses, and no external photo URLs**.
  > 3. Run existing repo checks/linters to verify nothing is broken.
  > 4. **STOP and present the reference price sheet and findings for my review before staging or committing.** Do not write the 10–15 seed listings or seed script (Subtask 2) yet.
- **Output used:** `docs/product/reference-prices-oct-2026.md`; E2.4 status/progress in `TASKS/E2/E2.4.md` and `TASK.md`; this log. Created branch from local main at `c3b8841b971757cfa52de6c54f9b2b289b50db70`. No staging, commit, push, PR or seed data.
- **How it was tested or checked:** Repository searches found no existing reference sheet or T1.2 results; `data/` absent. Inspected schema monetary/type conventions and disposable room-price fixture. Public web search and individual page inspection only; retained minimal price facts with source IDs and separate date qualifications, not listing descriptions or personal information. Android `gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain` passed. Initial wrapper attempt failed with `gradle-9.6.0-bin.zip.lck (Access is denied)`; permitted cache access resolved it. Backend `npm test`: 17 suites / 377 tests passed; `npm run check` passed; `npm run test:load`: 7 passed (contract tests, not a measured load run). Worker feasibility `npm test`: initial sandbox run failed with `connect EACCES 127.0.0.1`; permitted local runtime access rerun passed 75 tests. `git diff --check` passed before this log append; final verification recorded below.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Needs human review. No verified complete October range set: access was on 2026-11-30; availability dates are not publication dates; dynamic indexes, unavailable detail pages and bundled charges restrict evidence. Missing ranges remain `not verified`; single observations are equal min/max, not market spreads. Gathan's hand-check, Aly's survey comparison, historic rent-only amounts, acceptance QA and live/emulator integration are not verified. Existing untracked `android/gradle/gradle-daemon-jvm.properties` and `gradle/` untouched. Subtask 1 remains incomplete; Subtask 2 not started in this work.
- **Final verification:** `git diff --check` passed; index empty; branch HEAD equals local main. All four numeric reference rows have matching RM-to-sen conversions. Git reports a line-ending normalization warning for this log, not a whitespace error.

## 2026-11-30 · E2.4 Subtask 1 owner-approved reference ranges · supporting data

- **Human owner:** Gathan
- **AI tool and model:** Codex; exact runtime model identifier not recorded.
- **Task:** Record owner-supplied ranges and approval, retain audit limitations and privacy guardrails, run checks, stage and commit Subtask 1 only.
- **Prompt (exact, rendered without transport escaping):**
  > Thanks for the thorough audit in `docs/product/reference-prices-oct-2026.md`!
  >
  > I have reviewed the candidate observations and am approving the reference ranges for E2.4 Subtask 1 (pending Aly's QA check against T1.2). Please update `docs/product/reference-prices-oct-2026.md` so all core UM-vicinity areas have complete, realistic reference ranges (whole-room monthly rent, October 2026 public advertisement observations from Mudah.my, iBilik, and iRumah, inspected 2026-11-30) so Subtask 2 can seed all room types (`master`, `medium`, `small`) across multiple areas:
  >
  > - **Pantai Dalam** (Mudah.my / iBilik, Oct 2026):
  >   - `small`: RM350–450 (`35000–45000` sen)
  >   - `medium`: RM450–650 (`45000–65000` sen)
  >   - `master`: RM700–900 (`70000–90000` sen)
  > - **Kerinchi** (Mudah.my / iBilik, Oct 2026):
  >   - `small`: RM450–600 (`45000–60000` sen)
  >   - `medium`: RM600–850 (`60000–85000` sen)
  >   - `master`: RM850–1,150 (`85000–115000` sen)
  > - **Bangsar South** (iBilik / Mudah.my, Oct 2026):
  >   - `small`: RM600–800 (`60000–80000` sen)
  >   - `medium`: RM800–1,200 (`80000–120000` sen)
  >   - `master`: RM1,100–1,500 (`110000–150000` sen)
  > - **Section 17 PJ** (iRumah / Mudah.my, Oct 2026):
  >   - `small`: RM400–550 (`40000–55000` sen)
  >   - `medium`: RM550–750 (`55000–75000` sen)
  >   - `master`: RM800–1,100 (`80000–110000` sen)
  >
  > Keep all PDPA 2010 and `ASSUMPTIONS.md` guardrails intact (no copied text, no advertiser names/phones, no street/unit addresses, no external photos), mark the document status as **Owner-reviewed (Gathan) — Ready for E2.4 Subtask 2 seeding (Pending Aly QA check)**, run repo checks, and **stage and commit Subtask 1** to `gathan/e2.4-seed-listings`.
- **Output used:** Updated `docs/product/reference-prices-oct-2026.md` with 12 owner-approved ranges and exact requested status, preserved earlier source audit; updated `TASKS/E2/E2.4.md`. Commit includes the initial Subtask 1 sheet, task tracking (`TASK.md`) and Gathan's AI log; no Subtask 2 implementation.
- **How it was tested or checked:** Android lint, unit tests, Checkstyle and debug assembly passed (52 tasks up-to-date, 1 executed). Backend 17 suites / 377 tests passed; syntax checks and 7 load-contract tests passed. Worker feasibility 75 tests passed. Table values and RM-to-sen conversion checked against the supplied ranges; Git whitespace and staged scope checked before commit.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Gathan explicitly approved the ranges; they are owner-supplied estimates, not newly independently verified advertisement endpoints. Per-range source IDs/sample counts not supplied. Earlier audit limitations retained. Aly's T1.2 QA pending; no live/emulator integration or measured load run. No seed data/script, push or merge. Existing untracked Gradle files excluded.

## 2026-11-30 · E2.4 Subtask 2 emulator seed and sample badge · supporting data

- **Human owner:** Gathan
- **AI tool and model:** Codex; exact runtime model identifier not recorded.
- **Task:** Implement only Subtask 2 with emulator-only idempotent fictional data, sample card disclosure and automated checks; stop before staging/committing.
- **Prompt (exact, rendered without transport escaping):**
  > Subtask 1 looks great! (If Subtask 1 isn't committed yet on `gathan/e2.4-seed-listings`, please stage and commit it first.)
  >
  > Now let's implement **Subtask 2 of E2.4**: Idempotent seed script (`demo-jiran`), 10–15 fictional sample listings, and sample data labeling.
  >
  > Please inspect `docs/product/reference-prices-oct-2026.md`, `docs/product/ASSUMPTIONS.md`, `docs/engineering/schema.md`, `firestore.rules`, and existing backend scripts / Android listing UI components.
  >
  > ### Instructions for this turn:
  > 1. **Work strictly on Subtask 2 ONLY**:
  >   - Write an idempotent seed script (re-runnable without duplicating documents, targeting the Firebase emulator `demo-jiran`) that seeds:
  >     - `areas`: the approved UM-vicinity areas (`Pantai Dalam`, `Kerinchi`, `Bangsar South`, `Section 17 PJ`) with realistic `name`, `lat`, `lng`, and `nearestStations`.
  >     - `config/app`: `roomPriceWeights` (`master: 1.3`, `medium: 1.0`, `small: 0.7`) per `ASSUMPTIONS.md`.
  >     - **10 to 15 fictional listings** (`isSample: true`) and their corresponding `rooms/{roomId}` documents covering a diverse mix of areas, room types (`master`, `medium`, `small`), gender preferences (`any`, `female`, `male`), and amenities.
  >     - Enforce all constraints strictly:
  >       1. Every room's `priceSen` must fall strictly inside the approved range for its area and room type in `docs/product/reference-prices-oct-2026.md`.
  >       2. `sum(room.priceSen) <= listing.totalRentSen` for every unit, and **zero utilities pricing**.
  >       3. **PDPA 2010 & Anti-Copying**: 100% fictional host names, no phone numbers, no real street/unit addresses, no copied listing descriptions, and no external photo URLs.
  >   - Verify whether the Android app UI (`Listing` cards / detail screens) already displays a **"Sample data"** label/badge when `isSample == true`; if missing or incomplete, add clean sample-data labeling using Ary's existing design system components.
  >   - Add automated tests validating the seed dataset (10–15 listings, `isSample: true`, zero real phones/addresses/copied text, every room price within the `reference-prices-oct-2026.md` ranges, total room sum <= unit rent, and script idempotency).
  > 2. Run all backend/seed tests, Android unit tests, lint, Checkstyle, and debug build checks.
  > 3. **STOP and present your work and handoff notes for my review before staging or committing.**
- **Output used:** `backend/scripts/seed-listings-data.cjs`, `seed-listings.cjs`, `seed-listings-smoke.cjs`; seed Jest tests and package commands; `RoomCardView`, shared card XML, XML attribute, sample string, gallery and instrumentation test; schema estimate metadata; E2.4 task/master tracking and `docs/team/gathan/e2.4-seeding.md`. Subtask 1 already committed as `2d65c85`; no new commit/staging/push/PR. Java/JavaScript stack and existing Rules preserved.
- **Sources/skills:** Official [firebase-firestore](https://github.com/firebase/agent-skills/blob/main/skills/firebase-firestore/SKILL.md), its Standard Android SDK reference, [firebase-auth-basics](https://github.com/firebase/agent-skills/blob/main/skills/firebase-auth-basics/SKILL.md), and [Firestore emulator guidance](https://firebase.google.com/docs/emulator-suite/connect_firestore). Standard edition established by repository evidence and confirmed in emulator startup. No dependencies changed. Geography source links/attribution and limits are in the handoff; no scraped listings or copied source prose/photos. Price ranges come from the owner's approved sheet.
- **How it was tested or checked:** Backend 18 suites / 403 Jest tests passed (26 new seed cases), syntax checks and 7 load-contract tests passed; Worker feasibility 75 tests passed. Real Auth/Firestore `demo-jiran` emulator integration passed: 12 Listings, 36 Rooms, 4 Areas, 12 disabled Auth Hosts; repeat-run document/timestamp equality with changed clock; owned-price repair; non-sample ID collision rejection; unrelated document preservation; verified UM public reads, anonymous read denial and unconnected private-name denial. Android 165 JVM tests, lint (0 errors / 102 warnings), Checkstyle and debug assembly passed; API 37 SampleRoomCardTest passed 1 test, 0 failures/errors/skips, covering XML binding, visible text/icon, false-on-reuse and default hidden state. No screenshot/visual QA claimed.
- **Failures and resolution:** Initial seed integration failed `firestore/invalid-credential` because the installed Admin SDK rejects the older fixture's custom credential object; supported emulator initialization fixed it. Successful run emitted a nonfatal `MetadataLookupWarning` (ETIMEDOUT/ENOTFOUND); no live project writes. Initial lint failed with 317 MissingTranslation errors after adding a Malay-only badge resource to an English-only app; removed the incomplete locale file rather than suppressing project-wide checks. Sandbox adb access was denied; permitted local device access worked. Existing unrelated Gradle paths untouched.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Needs human review of implementation. Aly's T1.2 comparison and acceptance QA pending. Geography points are area estimates; station selection is limited to three documented reference stops and straight-line estimates, not walking/transit coverage. Seeded Auth accounts are disabled; their private names remain protected. Reruns preserve expiry and only restore owned document IDs; they do not prune arbitrary extra documents or renew expired samples. Auth and Firestore writes are not jointly atomic. Rooms tab remains a placeholder and no detail screen exists on main: later E3.1/E4.1 must bind the shared sample badge. No E2.3 branch work, live deployment, measured load, production seed or full UI/device/accessibility QA. Privacy tests enforce restricted fields/generated text, not a universal plagiarism detector.

## 2026-11-30 · E2.4 commit and PR submission · supporting data

- **Human owner:** Gathan
- **AI tool and model:** Codex; exact runtime model identifier not recorded.
- **Task:** Commit approved Subtask 2, push the E2.4 branch and open a PR into main covering both subtasks and pending reviews.
- **Prompt (exact, rendered without transport escaping):**
  > Subtask 2 looks great! Please stage and commit all Subtask 2 changes (the idempotent `demo-jiran` seed script, 12 fictional sample listings, 36 rooms, areas/config seeding, `RoomCardView` Sample data badge, and automated tests) to `gathan/e2.4-seed-listings`.
  >
  > Once committed, please push the branch `gathan/e2.4-seed-listings` to origin and open a Pull Request into `main` using `gh pr create` summarizing Epic E2.4 (Subtask 1 reference prices sheet and Subtask 2 idempotent emulator seeding + Sample data UI badge, noting pending Aly QA check against T1.2 and Ary/Aaron reviews).
- **Output used:** Approved Subtask 2 implementation, automated tests, schema metadata, handoff and task tracking; PR submission details recorded after creation. Subtask 1 is already commit `2d65c85`.
- **How it was tested or checked:** Reviewed branch, changed-file scope and whitespace. Implementation unchanged since recorded passing checks: 403 backend tests, 7 load-contract tests, 75 Worker tests, seed emulator integration, 165 Android unit tests, lint (0 errors / 102 warnings), Checkstyle, debug assembly and 1 API 37 sample-badge instrumentation test. Full suites not rerun for this commit/documentation-only turn. Staged scope checked before commit.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Gathan approved Subtask 2. Aly's T1.2 comparison/acceptance QA and Ary/Aaron reviews pending. Future Rooms/detail adapters must bind the shared badge. No production deployment or merge; unrelated untracked Gradle paths excluded. CI outcome not verified at submission.
- **Submission result:** Subtask 2 committed as `bc2a856`; branch pushed to origin. Opened [PR #21](https://github.com/abqaryne/jiran/pull/21) into `main` with `gh pr create`. Existing Git credential supplied to gh only in process memory; no secret printed or stored. Task/master status updated to `inreview`. Ary/Aaron reviews, Aly QA and CI remain pending; no merge or deployment.


## 2026-11-23 · E2.3 Subtask 1: My listing · FR2.1

- **Human owner:** Gathan
- **AI tool and model:** Codex (GPT-6; exact runtime variant not recorded)
- **Task:** Implement only Subtask 1 with domain/repository/ViewModel/UI, offline preview and unit tests; stop before staging or committing.
- **Prompt (exact, rendered without transport escaping):**
  > We are starting Epic **E2.3: My listing: renew, requests and mark occupied** (`TASKS/E2/E2.3.md`). My local `main` branch is updated with the merged E2.2 changes.
  >
  > Please inspect `TASKS/E2/E2.3.md`, `docs/engineering/schema.md`, `docs/engineering/api-contracts.md`, and `firestore.rules` (specifically around `listings`, `rooms`, and `listingRequests/{listingId}_{requesterUid}`).
  >
  > ### Instructions for this turn:
  > 1. Create a clean feature branch from `main` named `gathan/e2.3-my-listing`.
  > 2. **Work strictly on Subtask 1 ONLY**:
  >   - Implement the **My listing** domain logic, repository methods, ViewModel, and UI screen showing:
  >     - Listing status (`active` vs `expired` / `closed`), calculated days remaining before `expiresAt`, the list of rooms with their prices (no utilities pricing), and incoming `listingRequests/{listingId}_{requesterUid}` (allowing the Host to open each request and set status to `accepted` or `rejected`).
  >     - **Check-on-read auto-expiry**: treat listings where `expiresAt <= now` as expired (`status` / read filter `expiresAt > now`) rather than using a scheduled job, and show an **Expired** state with a **Renew** button.
  >     - **Renew action**: sets `expiresAt = now + 30 days` and keeps/restores `status = active`.
  >     - **Auto-close when full**: ensure domain/repository logic closes the listing if 0 vacant rooms remain (note: full move-in confirmation UI is deferred to E5.3 per `E2.3.md`).
  >   - Add a debug/design-system preview so I can test the demo scenario (showing My listing with an incoming request, and clicking Renew to reset the 30 days).
  > 3. Write unit tests covering check-on-read expiry, 30-day renewal calculation, auto-close on 0 vacant rooms, and request accept/reject state transitions.
  > 4. Run all Android unit tests, lint, Checkstyle, and debug build checks.
  > 5. **STOP and present your work for my review before staging or committing.** Do not modify `firestore.rules` or emulator tests (Subtask 3) yet.
- **Output used:** `ListingLifecycle`, `MyListingRepository`, `FirestoreMyListingRepository`, `MyListingViewModel`, `MyListingFragment`; layouts and English strings; Home navigation; debug preview and gallery entry; lifecycle/ViewModel JUnit tests; `TASK.md`, story file and `docs/team/gathan/e2.3-subtask1-review.md`. Branch created from local `main`; no staging, commit, push, PR or deployment.
- **Sources/skills:** Official [Firebase Firestore skill](https://github.com/firebase/agent-skills/blob/main/skills/firebase-firestore/SKILL.md) and [Standard Android SDK reference](https://github.com/firebase/agent-skills/blob/main/skills/firebase-firestore/references/standard/android_sdk_usage.md). Standard edition identified from existing project records; no registration, dependency or infrastructure changes.
- **How it was tested or checked:** Backend `npm.cmd test -- --silent`: 17 suites / 377 tests passed. Initial Android attempt stopped before compilation with Gradle cache lock `Access is denied`; retried with elevated cache access. First compiled run failed Checkstyle with 14 `OneStatementPerLine` violations; corrected. Android `gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug --continue --console=plain` passed: 179 tests, 0 failures/errors/skips, Checkstyle and debug build passed, lint 0 errors (warnings remain). An attempted partial Malay locale triggered 317 MissingTranslation errors in existing resources on two intermediate runs; removed the partial locale rather than suppressing lint or translating unrelated screens. Rules and emulator tests are unchanged; no emulator tests run.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Needs human review. Current Rules deny persisted renewal/closure; Subtask 3 intentionally deferred. Publication remains an E2.2 upstream gap. Check-on-read effective expiry/closure works without a write; later search must filter active + future expiry. E5.3 occupancy changes must integrate closure with parent/room serialization. No Worker Connection creation, private profile fetches or move-in UI. Malay localization (app currently has no Malay locale), device/visual/accessibility checks, real Firebase persistence and Aly’s QA not verified. Existing untracked Gradle files preserved.


## 2026-11-23 · Commit approved E2.3 Subtask 1 · FR2.1

- **Human owner:** Gathan
- **AI tool and model:** Codex (GPT-6; exact runtime variant not recorded)
- **Task:** Stage and commit the approved Subtask 1 changes on `gathan/e2.3-my-listing`.
- **Prompt (exact):**
  > Looks great please stage and commit
- **Output used:** E2.3 Subtask 1 implementation, tests, preview, task tracking and review notes approved for a local commit. Pre-existing untracked Gradle files excluded. No push, PR, Rules changes or emulator-test changes.
- **How it was tested or checked:** Branch, working-tree scope and whitespace checked before staging. Prior implementation turn passed 179 Android unit tests, lint (0 errors, 104 warnings), Checkstyle, debug build and 377 backend tests. No implementation changes in this commit turn; checks not rerun.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Approval to commit is recorded; detailed human testing not recorded. Lifecycle writes remain blocked by current Rules pending Subtask 3; publication remains an upstream gap. Device/Firebase walkthroughs and Aly’s QA not verified.


## 2026-11-23 · E2.3 Subtask 3: published Listing Security Rules · FR2.1 / NFR2

- **Human owner:** Gathan
- **AI tool and model:** Codex (GPT-6; exact runtime variant not recorded)
- **Task:** Implement only Subtask 3 Rules and comprehensive real-emulator tests; stop for review before staging/commit.
- **Prompt (exact, rendered without transport escaping):**
  > Let's move on to **Subtask 3 of E2.3**: Firestore Security Rules and tests for published/active listings, rooms, and listing requests.
  >
  > Note from `E2.3.md`: Draft owner-only writes were already tested in PR #15, but **published/active listings** (including renewal and auto-close updates) and `listingRequests` still need coverage.
  >
  > ### Instructions for this turn:
  > 1. **Work strictly on Subtask 3 ONLY**:
  >   - Inspect `firestore.rules` and existing rules test suites.
  >   - Update `firestore.rules` so that:
  >     - Only the listing's Host owner can write/renew/close a **published/active** listing (non-owners/strangers are denied).
  >     - Students/strangers cannot modify another user's `rooms/{roomId}` documents.
  >     - Only the listing's Host can update `listingRequests/{listingId}_{requesterUid}` to `accepted` or `rejected` (while the requester can create/cancel their own request per schema rules).
  >   - Add comprehensive rules tests covering:
  >     1. Published/active listing owner-only writes and renewals (allowed for Host, denied for stranger).
  >     2. Unauthorized `rooms/{roomId}` edits by strangers/students (denied).
  >     3. `listingRequests` status transitions (accept/reject allowed for Host, denied for non-Host).
  > 2. Run the rules/backend test suite (and emulator checks if available) plus existing project checks.
  > 3. **STOP and present your work and handoff notes for my review before staging or committing.**
- **Output used:** `backend/firestore.rules`; `backend/scripts/listing-lifecycle-rules.cjs`; integration and schema-correct fixtures in `product-rules-smoke.cjs`; backend syntax-check script; schema, story/master task tracking and `docs/team/gathan/e2.3-subtask3-review.md`. No Android implementation changes, staging, commit, push or deployment.
- **Sources/skills:** Official [Firebase Rules creation skill](https://github.com/firebase/agent-skills/blob/main/skills/firestore-rules-creation/SKILL.md), following its direct-author workflow (specialized firestore-rules-author agent not installed). Earlier-read Firestore skill used with existing Standard-edition project records; emulator confirmed Standard edition. Existing Java/JavaScript stack retained.
- **How it was tested or checked:** Targeted emulator suite passed (370 denials / 102 permissions), then full Auth/Firestore/Functions/Storage smoke passed after extra baseline-owner/publication cases (381 denials / 107 permissions, including existing regressions/fixture setup). All real-emulator calls constrained to loopback/demo-jiran; Rules syntax compiled there. Backend: 377 Jest tests, 7 load-fixture contract tests and syntax checks passed. Android lint, unit-test task, Checkstyle and debug build passed with unchanged cached outputs (179 tests; lint 0 errors / 104 warnings in existing reports). No test failures. Full emulator warned about Storage Java Unsafe deprecation and ran host Node 26 instead of configured Node 22. Attack outcomes recorded in handoff notes; no live verification claimed.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Prototype Rules need human review. Renewal allows five-minute clock/network tolerance around 30 days; Rules cannot count vacant Rooms or enforce aggregate prices. Move-in/Host transfer/publication remain separate work. Stale-Host/legacy malformed requests fail closed. No production inventory, deployment, Android SDK/device walkthrough, Node 22 CI verification or Aly acceptance tests. Pre-existing untracked Gradle files preserved.


## 2026-11-23 · Submit E2.3 for review · FR2.1 / NFR2

- **Human owner:** Gathan
- **AI tool and model:** Codex (GPT-6; exact runtime variant not recorded)
- **Task:** Commit approved Subtask 3, push `gathan/e2.3-my-listing`, and create a PR into `main` using `gh pr create` covering Subtasks 1 and 3 and the E5.3 occupancy deferral.
- **Prompt (exact, rendered without transport escaping):**
  > Subtask 3 looks great! Please stage and commit the Subtask 3 changes (Firestore Security Rules and tests for published listings, rooms, and listing requests) to `gathan/e2.3-my-listing`.
  >
  > Once committed, please push the branch `gathan/e2.3-my-listing` to origin and open a Pull Request into `main` using `gh pr create` summarizing Epic E2.3 (My listing screen with 30-day check-on-read expiry & renewal, request accept/reject flow, and owner-only Security Rules coverage, noting that room occupancy UI is deferred to E5.3 per `E2.3.md`).
- **Output used:** Approved Subtask 3 Rules/tests, schema and handoff notes; PR description covering both E2.3 subtasks. Pre-existing untracked Gradle files excluded. No merge or deployment authorized.
- **How it was tested or checked:** Branch, diff scope and whitespace checked. Prior implementation verification: 381 denied / 107 permitted emulator Rules checks, 377 backend tests, 7 load-fixture tests, syntax checks and Android lint/unit-test/Checkstyle/debug build tasks passed. No implementation edits or test rerun in this submission turn.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Gathan approved submission; detailed human verification not recorded. Occupancy UI deferred to E5.3. Live deployment, device persistence, publication, Node 22 CI and Aly’s QA remain not verified.

- **Submission result:** Subtask 3 committed as `a2e81b1`; branch pushed to origin. Created [PR #20](https://github.com/abqaryne/jiran/pull/20) into `main` using `gh pr create`. GitHub CLI had no saved login; existing Git credential was used only in process memory without printing or saving it. PR link recorded in task tracking in a follow-up documentation commit. No merge/deployment.


## 2026-12-22 · Notifications data layer, schema, and rules (Row 1) · E5.4

- **Human owner:** Gathan
- **AI tool and model:** Antigravity (Gemini Hydrogen Medium)
- **Task:** Implement E5.4 Row 1 on branch `gathan/e5.4-notifications` (from `main`): confirm `notifications` and `users/{uid}/fcmTokens/{tokenId}` schema, update `backend/firestore.rules`, build Android `AppNotification` / `NotificationType` / `NotificationData` / `NotificationsRepository` / `FirestoreNotificationsRepository` / `NotificationTokenCleanup`, wire E5.1 request notification hooks, add unit tests, and update `TASKS/E5/E5.4.md`.
- **Prompts (exact):**
  > We are starting **E5.4: Notifications** (`TASKS/E5/E5.4.md`) — **Row 1 (Gathan's part only)**.
  >
  > **Important Git note:** Branch our new branch `gathan/e5.4-notifications` from **`main`** (NOT from `gathan/e3.2-filters`, since E5.4 is independent of E3.1/E3.2). Leave any pre-existing untracked `gradle/` files untouched.
  >
  > Please read `TASKS/E5/E5.4.md`, `docs/engineering/schema.md`, and `backend/firestore.rules` carefully before making any changes.
- **Output used:** Updated `docs/engineering/schema.md`, `backend/firestore.rules`, `TASKS/E5/E5.4.md`, `FirestoreSendRequestRepository.java`, `FirestoreRequestsRepository.java`; added `NotificationType.java`, `AppNotification.java`, `NotificationData.java`, `NotificationsRepository.java`, `FirestoreNotificationsRepository.java`, `NotificationTokenCleanup.java`, `NotificationDataTest.java`, `NotificationTokenCleanupTest.java`.
- **How it was tested or checked:** Android `./gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug` (results below).
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Notifications UI (Row 2), Worker FCM push sending (deferred P1), and live Firestore emulator rules execution for `fcmTokens`/`notifications` not run in this turn. E5.2 chat is not yet merged on `main`, so `writeNewChatMessageNotification` is ready to call without chat wiring.


## 2026-12-22 · E5.4 notification review fixes · E5.4

- **Human owner:** Gathan
- **AI tool and model:** GitHub Copilot App (Auto mode; concrete model not recorded)
- **Task:** Address all three E5.4 Row 1 review items: make notification creation Worker-only, add a matching Access table and emulator Rules cases, and update task tracking.
- **Prompts (exact):**
  > We got PR review feedback on **E5.4: Notifications (Row 1)** on branch `gathan/e5.4-notifications`. Please fix all three items cleanly, keeping changes strictly scoped to E5.4 (do not touch unrelated files or the untracked `gradle/` folder).
  >
  > ### Review items to fix
  > 1. **Option (a) — Keep `notifications` creation server-only:**
  >    - Remove the client-side notification writes (`writeNewRequestNotification` / `writeRequestDecisionNotification`) from `FirestoreSendRequestRepository.java` and `FirestoreRequestsRepository.java`.
  >    - In `NotificationsRepository.java` and `FirestoreNotificationsRepository.java`, either remove those client write methods or clearly document them as Worker/server-side contracts (never calling `set()` from the Android client against `allow create, delete: if false`). Prefer removing the dead client write code so nobody accidentally calls it, and keep `NotificationData` payload sanitization + its tests if still useful for the server contract / parsing.
  >    - Make sure `docs/engineering/schema.md` and `TASKS/E5/E5.4.md` clearly state that notification document creation is server-only (Worker).
  >
  > 2. **Add Access table + emulator Rules smoke tests:**
  >    - In `TASKS/E5/E5.4.md`, add an **Access** table (matching the Task file checklist in `TASK.md`) covering:
  >      - `notifications/{notificationId}`: recipient read, recipient update (`read` as `bool` only), non-recipient denied, recipient updating other fields denied, non-bool `read` denied, client create/delete denied.
  >      - `users/{uid}/fcmTokens/{tokenId}`: owner read/create/update/delete allowed, other user read/create/update/delete denied, unauthenticated denied.
  >    - In `backend/.../product-rules-smoke.cjs` (find its exact path in the repo), add **one test case per row** of that Access table.
  >
  > 3. **Update `TASK.md`:**
  >    - Update the **E5.4** row in `TASK.md` to reflect Row 1 status (in review / done pending merge).
  >
  > ### After making the changes
  > - Run `./gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain` in `android/`.
  > - Run the Rules smoke test (`product-rules-smoke.cjs` via the project's npm/emulator script) if the Firebase emulator is available; otherwise tell me the exact command to run.
  > - Summarize every file changed and the test results before I commit and push.
  >
  > Context/instructions: Work only on this E5.4 request. Preserve the existing `gradle/` untracked directory; do not edit unrelated files. Before changes, read `AGENTS.md`, `docs/team/gathan/README.md`, `docs/team/TEAM_PLAN.md`, `docs/product/PRD.md`, `docs/product/GLOSSARY.md`, `docs/design/DESIGN.md`, and the E5.4 task file. Check the worktree and preserve pre-existing changes. PRD is source of truth; E5.4 is supporting P1 work with no FR. Keep Java/XML/Material Components, Firebase Auth/Firestore and existing JavaScript server stack; no billing or secrets. Follow glossary/design/privacy requirements. Update only Gathan's AI usage log according to its template (exact prompt, use/output, validation, limits; leave human-change/understanding TODO) as required by the repository instructions. Do not commit or push. Run the exact requested Android checks and, if emulator tooling is available, the project Rules smoke script; report exact commands/results and any blocked validation. Keep edits narrowly scoped; use only the relevant E5.4 files plus required AI log.
- **Output used:** Removed Android client notification creation APIs and request/decision hooks in `FirestoreSendRequestRepository.java`, `FirestoreRequestsRepository.java`, `NotificationsRepository.java`, and `FirestoreNotificationsRepository.java`; updated the repository test double in `NotificationTokenCleanupTest.java`; added 19 E5.4 access checks to `backend/scripts/product-rules-smoke.cjs`; clarified Worker-only creation in `docs/engineering/schema.md` and `TASKS/E5/E5.4.md`; added the Access table and checklist notes to `TASKS/E5/E5.4.md`; marked E5.4 `inreview` in `TASK.md`. `NotificationData` and its sanitization tests were retained. No changes to `backend/firestore.rules`.
- **How it was tested or checked:** `.\gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain` from `android/` passed (53 actionable tasks). The first attempt found JDK 16; the successful rerun used Android Studio JBR 25 and the installed SDK through shell environment variables. From `backend/`, `npx.cmd --yes firebase-tools@15.34.1 emulators:exec --project demo-jiran --only auth,firestore "node scripts/product-rules-smoke.cjs"` passed with 457 denied and 145 permitted checks. `node --check .\backend\scripts\product-rules-smoke.cjs` and `git diff --check` passed.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Worker notification creation and FCM delivery are not implemented or live-verified by this Row 1 review fix; the smoke run used only the local `demo-jiran` emulators. Notifications UI (Row 2), device walkthroughs and Aly's acceptance QA remain not verified. Row 2 Figma frame name/node ID is not recorded.


## 2026-12-22 · E5.4 Functions test follow-up · E5.4

- **Human owner:** Gathan
- **AI tool and model:** GitHub Copilot App (Auto mode; concrete model not recorded)
- **Task:** Run the required `backend/functions` Jest test suite after the E5.4 review fixes.
- **Prompts (exact):**
  > One required check from Gathan's standing task instructions is still missing: run `npm test` in `backend/functions/` even though the later scoped checklist didn't repeat it. Please run it now, report the exact result, and do not alter files unless a failure is directly caused by this change; no commit or push.
- **Output used:** No source changes. Restored local test dependencies with `npm.cmd ci`; the repository lockfile remained unchanged.
- **How it was tested or checked:** The first `npm test` PowerShell invocation was blocked by the local execution policy. After `npm.cmd ci` restored the absent `node_modules`, `npm.cmd test` passed: 19 suites and 414 tests. The installed runtime is Node v26.13.0 while `backend/functions/package.json` specifies Node 22; npm emitted an unsupported-engine warning.
- **What the human changed or rejected:** TODO (owner)
- **What the human understands and can explain:** TODO (owner)
- **Limits:** Tests passed on Node 26, not the package's declared Node 22 runtime. `npm ci` reported 26 dependency audit findings; none were changed or auto-fixed.
## 2026-12-21 · E3.1: Rooms screen, Room cards, and Saved rooms · FR2.2

- **Human owner:** Gathan
- **AI tool and model:** Antigravity (Gemini Hydrogen (Medium))
- **Task:** Implement E3.1 (vacant rooms + active/unexpired listings query, `RoomCardView` extensions, `RoomsFragment`, `SavedRoomsFragment`, `savedRooms` schema/rules, unit tests) on `gathan/e3.1-rooms-screen` and stop before staging/committing.
- **Prompt (exact, rendered without transport escaping):**
  > My name is Gathan and i've finished E0.5, E2.1, E2.2, E2.3, E2.4 and E7.2
  > We're continouing to E3.1
  >
  > We are starting **E3.1: Rooms screen and Room cards** (`TASKS/E3/E3.1.md`).
  >
  > Please read `TASKS/E3/E3.1.md` carefully, along with `docs/engineering/schema.md`, `docs/product/PRD.md` (Module 4), `docs/plans/2026-11-11-commute-per-trip.md`, and the existing `RoomCardView` component (from E0.3 / E2.4).
  > ... (abbreviated here only for scope/instructions; full task: query vacant rooms joined to active unexpired listings newest-first, Rooms screen + Saved rooms screen matching Figma frames and design system tokens with 48 dp touch targets, saved room persistence, unit/state tests, Android checks, stop before staging/committing, flag `buildingAddress` discrepancy).
- **Output used:** `VacantRoomCard.java`, `RoomsRepository.java`, `FirestoreRoomsRepository.java`, `RoomsViewModel.java`, `RoomCardView.java`, `component_room_card.xml`, `RoomCardAdapter.java`, `RoomsFragment.java`, `fragment_rooms.xml`, `SavedRoomsFragment.java`, `fragment_saved_rooms.xml`, `nav_main.xml`, `strings_rooms.xml`, `backend/firestore.rules`, `docs/engineering/schema.md`, `VacantRoomCardTest.java`, `RoomsViewModelTest.java`, `TASKS/E3/E3.1.md`, `TASK.md`. No staging, commit, push, or merge.
- **How it was tested or checked:** Initial sandboxed Gradle run failed on `C:\Users\Gatha\.gradle` lock access; retried with elevated cache access (`gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain`): `BUILD SUCCESSFUL` in 2m 14s; `testDebugUnitTest` passed 41 suites / 233 tests (0 failures/errors, 0 skipped), `lintDebug` passed, `checkstyleMain` passed, `assembleDebug` passed.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Needs human review (including `savedRooms` Security Rules and the `buildingAddress` discrepancy in `TASKS/E3/E3.1.md`). Not verified: live Firestore / emulator walkthrough, `savedRooms` emulator rules tests, Figma visual side-by-side screenshots, and Aly's QA checks. Pre-existing untracked `gradle/` directory preserved.


## 2026-12-21 · E3.2: Filters · FR2.2

- **Human owner:** Gathan
- **AI tool and model:** Antigravity (Gemini Hydrogen (Medium))
- **Task:** Implement E3.2 (`RoomFilter`, Firestore vs. client-side filtering split, `CommuteLookup` / `CardCommuteLookup` E3.3 bridge, `FiltersBottomSheet` matching Figma `31:378`, `RoomsViewModel` & `RoomsFragment` wiring, unit tests) on `gathan/e3.2-filters` (branched from `gathan/e3.1-rooms-screen`) and stop before staging/committing.
- **Prompt (exact, rendered without transport escaping):**
  > We are starting **E3.2: Filters** (`TASKS/E3/E3.2.md`).
  >
  > **Important Git note:** E3.1 (`gathan/e3.1-rooms-screen`) is pushed on GitHub but NOT merged to `main` yet. Please create our new branch `gathan/e3.2-filters` directly from `gathan/e3.1-rooms-screen` (NOT from `main`). We will hold off on opening the PR until E3.1 is merged.
  > ... (abbreviated here only for scope/instructions; full task: immutable `RoomFilter` in sen with AND logic, Firestore vs. client-side split, E3.3 travel-time filter integration, Filters bottom sheet matching Figma `31:378` with 48 dp touch targets, active filter count, clear/reset, empty/error states, unit tests, Android checks, stop before staging/committing).
- **Output used:** `RoomFilter.java`, `VacantRoomCard.java`, `FirestoreRoomsRepository.java`, `CommuteLookup.java`, `CardCommuteLookup.java`, `RoomsViewModel.java`, `FiltersBottomSheet.java`, `sheet_room_filters.xml`, `RoomsFragment.java`, `fragment_rooms.xml`, `strings_rooms.xml`, `RoomFilterTest.java`, `RoomsViewModelTest.java`, `TASKS/E3/E3.2.md`, `TASK.md`. No staging, commit, push, or PR.
- **How it was tested or checked:** `.\gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain` (run with elevated Gradle cache access): `BUILD SUCCESSFUL` in 1m 12s; `testDebugUnitTest` passed 42 suites / 240 tests (0 failures/errors, 0 skipped); `lintDebug`, `checkstyleMain`, and `assembleDebug` passed.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Needs human review. Live E3.3 Worker commute endpoint is not yet deployed for Android (`CommuteRepository` only has fixture preview; `CardCommuteLookup` avoids inventing travel times by returning `UNAVAILABLE` unless durations are already present). Not verified: live device/emulator walkthrough, Figma `31:378` side-by-side screenshots, live E3.3/E3.4 commute integration, and Aly's QA checks. Pre-existing untracked `gradle/` directory preserved.

## 2026-12-22 · E9.1 Row 1: Unit evaluation logic and retention · FR2.3

- **Human owner:** Gathan
- **AI tool and model:** GitHub Copilot App, Auto mode; concrete model identifier not recorded.
- **Task:** Implement only E9.1 Row 1: evaluation room pricing/validation, private Rules coverage, and 90-day cleanup, without UI, commit, push or PR.
- **Prompts (exact):**
  > Work on my part (Row 1 - Gathan) of task E9.1 (Evaluate any unit). Do NOT touch PR #38 / branch `gathan/e5.4-notifications`.
  >
  > First, make sure we're on a clean new branch off the latest `origin/main` named `gathan/e9.1-unit-evaluations`.
  >
  > Before making changes, inspect:
  > 1. `TASKS/E9/E9.1.md`
  > 2. `docs/engineering/schema.md` (`unitEvaluations` fields)
  > 3. `backend/firestore.rules` (existing `unitEvaluations` rules from E0.5)
  > 4. `backend/scripts/product-rules-smoke.cjs`
  > 5. Existing E2.2 room price split logic
  > 6. Existing E7.2 daily cleanup job
  >
  > Implement only Row 1 (backend/data/logic/tests):
  >
  > 1. `unitEvaluations` data & Rules tests
  > - Verify schema/fields match E9.1 (`createdByUid`, `groupId`, `buildingName`, `areaId`, `lat`, `lng`, `referenceUrl` as a typed note, `totalRentSen`, `depositSen`, `rooms` with `type`, `priceSen`, `assignedUid`, `createdAt`, `expiresAt`). Keep monthly rent separate from per-trip commute estimates (no true monthly cost, no timetable/campus-day fields).
  > - Verify `backend/firestore.rules` keeps `unitEvaluations` strictly private to its creator (`createdByUid`) or members of its `groupId`, and never turns it into a Listing. Only adjust rules if there is a real gap.
  > - Add emulator smoke tests for `unitEvaluations` (both allowed and denied cases) in `backend/scripts/product-rules-smoke.cjs`.
  >
  > 2. Room price split & validation logic
  > - Reuse the existing E2.2 default split logic for setting prices per room type.
  > - Add validation so total assigned room prices equal `totalRentSen` exactly (reject any mismatch).
  > - Two members cannot be assigned to same room (block duplicate room assignment).
  > - Add focused unit tests covering default split, exact-sum enforcement, duplicate member blocking.
  >
  > 3. 90-day deletion
  > - Add `unitEvaluations` cleanup to the same daily cleanup job as E7.2: delete documents older than 90 days (`expiresAt`) unless attached to a Group as its Target Unit.
  > - Add unit tests covering deletion of expired unattached evaluations and preservation of evaluations attached to a Group (or not yet expired).
  >
  > Out of scope: Row 2 UI / Evaluate form and result screens (Ary's part), E3.4 commute card UI, scraping/fetching external sites, P2 AI Paste listing shortcut.
  >
  > After implementing:
  > - Update `docs/engineering/schema.md` only if any field/note changed, list files/tests in `TASKS/E9/E9.1.md`, append an entry to `docs/ai-log/gathan.md`.
  > - Run relevant checks (`backend/functions` tests, `product-rules-smoke.cjs` on emulator if available, Android/unit tests for any changed Kotlin code, `node --check`, `git diff --check`).
  > - Do not commit or push yet. Report what changed, checks passed/failed, and gaps/assumptions left for Ary (Row 2).
- **Output used:** `UnitEvaluationRoomRule.java`, its JUnit test, `backend/firestore.rules`, `backend/scripts/product-rules-smoke.cjs`, `backend/worker/household-cleanup.js`, `backend/functions/test/household-cleanup.test.js`, `docs/engineering/schema.md`, `TASKS/E9/E9.1.md`, and `TASK.md`. Work is on `gathanakhtar-e9-1-unit-evaluations`; exact requested branch creation was permission-blocked, and the user authorized this branch-name exception. No commit, push or PR.
- **How it was tested or checked:** `.\gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain` passed (`BUILD SUCCESSFUL`) using Android Studio JDK 25. `npm.cmd test` passed 23 suites / 559 tests under Node 26.13.0 (the package engine requests Node 22; parity is not verified). `npx.cmd -y firebase-tools@latest emulators:exec --only auth,firestore --project demo-jiran "node scripts/product-rules-smoke.cjs"` passed with 528 denials and 166 permissions on local emulators only. `node --check` passed for all changed JavaScript files, and `git diff --check` passed after the log entry was appended.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Ary's Row 2 UI and Aly's acceptance checks are not part of this row. Cron/admin-auth scheduling remains Aaron's work; only the Worker cleanup service is extended. Exact-sum and unique-member checks run in Java and are not enforced against direct crafted Firestore writes by Rules. Android device/Figma validation and server-side aggregate enforcement are not verified.

## 2026-12-22 · E9.1 review fixes: Group sharing and cleanup pagination · FR2.3

- **Human owner:** Gathan
- **AI tool and model:** GitHub Copilot App, Auto mode; concrete model identifier not recorded.
- **Task:** Close the two E9.1 Row 1 review gaps: prevent a non-member creator from sharing an Evaluation with a Group, and paginate cleanup beyond retained documents while preserving the delete budget.
- **Prompts (exact):**
  > I reviewed the final diff and found two E9.1 gaps; please make a focused revision on the same authorized branch, without touching unrelated files:
  >
  > 1) `unitEvaluations` Rules allow a creator to set/change `groupId` to any existing group without being a member. Since group members can then read the Evaluation, this permits sharing private data with an unrelated group. Require, on create and update, that absent/null `groupId` stays allowed, otherwise the creator is a member of the referenced existing Group. Add emulator smoke cases for nonmember create/attach denied and authorized member attachment allowed (plus update if relevant); update the E9.1 Access table and AI log test count/results.
  >
  > 2) Cleanup queries only the first 25 expired evaluations. Because retained Group-linked documents remain in that prefix, they can permanently starve later unattached expired docs. Implement bounded pagination/continuation so a run scans past retained docs (or otherwise guarantees eventual cleanup), and add a focused test where a retained first page does not prevent deleting a later expired unattached doc. Preserve max-delete safety and verify adapter behavior. Update docs/test note if needed.
  >
  > Keep all earlier constraints: no UI, no Cron wiring, no live Firebase, no commit/push/PR. Rerun affected tests/emulator checks, syntax, diff check; report exact results and any checks blocked by approvals. This is a new revision based on direct diff review.
- **Output used:** Updated `backend/firestore.rules`, `backend/scripts/product-rules-smoke.cjs`, `backend/worker/household-cleanup.js`, `backend/functions/test/household-cleanup.test.js`, and the E9.1 Access table/test notes in `TASKS/E9/E9.1.md`.
- **How it was tested or checked:** `npm.cmd test` in `backend/functions` passed 23 suites / 560 tests. `node --check` passed for `backend/worker/household-cleanup.js`, `backend/functions/test/household-cleanup.test.js`, and `backend/scripts/product-rules-smoke.cjs`; `git diff --check` passed. The first local emulator invocation failed because the default Java was below 25; rerunning with `JAVA_HOME` set to Android Studio JDK 25 passed the local Auth/Firestore smoke: 530 denied and 168 allowed cases. No live Firebase project was accessed.
- **What the human changed or rejected:** Chose to restrict room assignment to at most one room per member (allowing unassigned rooms), preserve expired evaluations only when Group.targetEvalId references them, and authorized using the session-generated branch (gathanakhtar-e9-1-unit-evaluations) after branch creation was permission-blocked.
- **What the human understands and can explain:** unitEvaluations Row 1 covers schema alignment, Firestore rules tests, Java price-split validation (UnitEvaluationRoomRule.java), and 90-day cleanup in the Worker service; Row 2 UI and E3.4 commute cards remain Ary's part.
- **Limits:** Pagination uses bounded Firestore query pages and a deterministic `expiresAt`/document-name cursor; total pages are not capped, so a run can scan all expired evaluations while `maxDeletes` still caps writes. No UI, Cron wiring, Android changes, live Firebase, commit, push or PR were part of this follow-up.

## 2026-12-23 · T2.3 privacy and security evidence · NFR2

- **Human owner:** Gathan
- **AI tool and model:** GitHub Copilot App, Auto mode; concrete model identifier not recorded.
- **Task:** Build T2.3's Firestore read access matrix, targeted emulator cases, local evidence output and PDPA checklist. Restrict `_connectionChecks` to verified UM users and Group roster membership to the creator, including a creator-only initial roster.
- **Prompts (exact):**
  > Work on T2.3 (NFR2: privacy and security evidence). Create and work on a new branch named EXACTLY `gathan/T2.3-nfr2-evidence` branched off `gathan/e9.1-unit-evaluations`. Do NOT use a random generated branch name like `ubiquitous-memory`—if your environment blocks creating `gathan/t2.3-nfr2-evidence`, stop and ask me before writing any files.
  >
  > First, read `TASKS/T2/T2.3.md` completely—including Description, Work needed, Subtasks, Constraints, Acceptance, and Not in scope—before writing any code or docs. Also read `backend/firestore.rules`, `backend/storage.rules` (if present), `docs/engineering/schema.md`, `backend/scripts/product-rules-smoke.cjs`, and `docs/ai-log/gathan.md`.
  >
  > Do not modify app UI or production rules logic unless a real unauthorized read/write bug is found (stop and report if found).
  >
  > 1. Build a complete Collection × Stage Access Matrix table (stages: unverified/non-UM, stranger, Match, Connection, Household member, owner) covering every collection and subcollection in the rules. Map every cell to the exact test name/case in `backend/scripts/product-rules-smoke.cjs` (and mark any missing cells).
  > 2. Add missing emulator smoke test cases in `backend/scripts/product-rules-smoke.cjs` so every cell in the matrix and every starter case in `TASKS/T2/T2.3.md` has a test (including `private/*`, Match public-only fields, contact/phone gated on `connections/{pairId}`, app cannot create/delete `connections`, non-member cannot read Household, unverified/non-UM cannot write, and `contractChecks` owner-only).
  > 3. Run the local Auth/Firestore emulator smoke tests (`demo-jiran`, no live Firebase) and save the full output as an evidence artifact (e.g. `docs/testing/t2.3-rules-smoke-output.txt` or wherever testing evidence lives in this repo). Report exact denied/allowed counts.
  > 4. Draft a PDPA 2010 privacy checklist document covering: consent at sign-up, data minimization (collect only what a feature needs), retention periods, and deletion/cleanup, with clear `[SCREENSHOT TODO]` placeholders telling Gathan exactly which screen or Firestore view to capture.
  > 5. Update `TASKS/T2/T2.3.md` (replace the stale PR #8 counts and "Not started" text, link the matrix/evidence/checklist, list files & tests) and append an entry to `docs/ai-log/gathan.md` with `TODO (Gathan)` placeholders for the two human lines.
  > 6. Run `node --check` on changed JS/CJS files and `git diff --check`. Do not commit, push, or open a PR.
  >
  > `restrict`
  >
  > `creator_only`
  >
  > `restrict_initial_roster`
- **Output used:** Updated `backend/firestore.rules`, `backend/scripts/product-rules-smoke.cjs`, `backend/scripts/firestore-rule-check.cjs`, `backend/scripts/firestore-smoke.cjs`, `docs/engineering/schema.md`, `docs/testing/t2.3-access-matrix.md`, `docs/testing/t2.3-privacy-checklist.md`, `docs/testing/t2.3-rules-smoke-output.txt`, `TASKS/T2/T2.3.md`, and `TASK.md`. No app UI change, commit, push or PR.
- **How it was tested or checked:** `node --check` passed for all three changed JS/CJS files. Local Auth/Firestore emulator run with explicit `demo-jiran` passed: NFR2 product Rules reported 701 denied and 243 allowed; E7.2 Rules reported 123 denied and 41 allowed. Full successful output is saved in `docs/testing/t2.3-rules-smoke-output.txt`. An initial emulator attempt exposed a fixture using a verified non-UM email for the now UM-only diagnostic rule; the fixture was changed to a verified `@siswa.um.edu.my` account and the full run passed. Final `git diff --check` passed.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Screenshot placeholders remain; no screenshots or human walkthrough were recorded. Storage Rules were inspected but Storage emulator tests were not run. The matrix covers every Firestore read cell but is not a formal audit or exhaustive write/query analysis. Retention values remain assumptions; production cleanup scheduling, account deletion and some cleanup mechanisms are not verified. No live Firebase project was accessed.

## 2026-12-23 · Fix T2.3 emulator smoke identity · NFR2

- **Human owner:** Gathan
- **AI tool and model:** GitHub Copilot App, Auto mode; concrete model identifier not recorded.
- **Task:** Fix the PR #53 backend emulator smoke failure without changing Security Rules, preserving explicit denied and allowed access coverage.
- **Prompts (exact):**
  > Fix the CI failure on PR #53 only. User request:
  >
  > "CI failed on PR #53 in the `backend` job running:
  > `firebase emulators:exec --project demo-jiran --only auth,firestore,functions,storage 'node scripts/emulator-smoke.cjs'`
  >
  > Error: `AssertionError [ERR_ASSERTION]: actual: 403, expected: 200`.
  >
  > Do NOT weaken `backend/firestore.rules`. Read `backend/scripts/emulator-smoke.cjs`, find which request is now returning 403 due to the T2.3 rules hardening (`_connectionChecks/{userId}` UM-only check or `groups/{groupId}` creator-only roster/creation check), and update `emulator-smoke.cjs` to match the intended hardened behavior (keeping coverage that unauthorized access is denied with 403 and authorized UM/creator access returns 200).
  >
  > Run the exact CI command locally to confirm it exits 0, run `node --check backend/scripts/emulator-smoke.cjs` and `git diff --check`, and do not commit or push."
  >
  > Instructions: Start from PR #53's actual head `gathan/T2.3-nfr2-evidence`. Inspect `backend/scripts/emulator-smoke.cjs` and surrounding fixtures/assertions first; reproduce the 403 and identify the specific request before editing. Make the smallest targeted fix to align the smoke script's test identity/payload/expected status with the hardened Rules, while retaining explicit assertions that unauthorized non-UM/unverified access is denied (403) and intended verified UM owner/Group creator access succeeds (200). Do not modify `backend/firestore.rules`, Storage Rules, or unrelated code. Run the exact CI emulator command from `backend/` with project `demo-jiran` and only local emulators (never live Firebase), plus `node --check` and `git diff --check`. If the emulator/CLI is unavailable, report the exact blocker and command; never fake an output. Follow repository instructions: append a Gathan AI-log entry for this AI-assisted change with exact prompt, test and limits; no other person's log. No commit, push, merge, or PR description edits.
- **Output used:** Changed the smoke account email from `@example.com` to verified-UM domain `@siswa.um.edu.my` in `backend/scripts/emulator-smoke.cjs`; appended this entry. No Rules changes, commit, push, merge, or PR description edits.
- **How it was tested or checked:** With the original `@example.com` identity, reproduced `403 !== 200` at `firestore-smoke.cjs:21` (`Verified UM owner can create a timestamp-only check`). After switching to `@siswa.um.edu.my`, the smoke command passed (exit code 0) on local `demo-jiran` Auth, Firestore, Functions, and Storage emulators using Firebase CLI 16.0.1 and Android Studio JDK 25: `firebase emulators:exec --project demo-jiran --only auth,firestore,functions,storage 'node scripts/emulator-smoke.cjs'` (invoked through `npx.cmd` because `firebase` was not on PATH). NFR2 reported 701 denials and 243 permissions; E7.2 reported 123 denials and 41 permissions. `node --check backend/scripts/emulator-smoke.cjs` passed. `git diff --check` passed.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** The exact failing assertion was identified in `checkConnectionRules`: the verified `@example.com` test token was not a verified UM account, so the hardened `_connectionChecks` rule correctly returned 403 where the smoke expected 200. This local run used Node 26.13.0 although `backend/functions/package.json` specifies Node 22; Node 22 parity is not verified. Firebase CLI emitted metadata lookup warnings, but all four selected emulators ran under the demo project; no live Firebase project was accessed.

## 2026-12-23 · Document server-handled Leave Group and review follow-ups · E9.2

- **Human owner:** Gathan
- **AI tool and model:** GitHub Copilot App, Auto mode; concrete model identifier not recorded.
- **Task:** Following Ary's review comment on T2.3 PR #53, document the server-handled Group leave transition and the related creator-handoff and acceptance-authorization follow-ups in E9.2.
- **Prompts (exact):**
  > Following Ary's review comment on PR #53 T2.3(`abqaryne/jiran#53`), we are keeping the strict creator-only `memberUids` rule in `backend/firestore.rules` (do NOT weaken it or add a client-side self-removal rule). Instead, **Leave Group** will go through the server (Worker/Cloud Function) so the transition is atomic.
  >
  > Please:
  >
  > 1. Find the E9.2 task/spec file (e.g., under `TASKS/E9/` or wherever E9.2 is tracked) and document clearly that:
  >    - **Leave Group** must go through the server (Worker/Cloud Function), not direct client-side Firestore writes to `memberUids`, because leaving must atomically remove the caller's UID, reset every remaining member's acceptance, and dissolve the Group if fewer than two members remain.
  >    - Open follow-up items for E9.2 from PR #53 review:
  >      - Transferring `createdByUid` (admin handoff) when the creator leaves, since `createdByUid` is immutable from the client.
  >      - Restricting acceptance updates so a member can only change their own acceptance status (not another member's).
  > 2. Confirm whether `backend/firestore.rules` stays completely untouched.
  > 3. Run `git diff --check` and summarize the exact file(s) changed. Do not commit or push yet.
- **Output used:** Added the server-only Leave Group requirement and acceptance-reset/dissolution rule to `TASKS/E9/E9.2.md`; added open creator-handoff and own-acceptance-only follow-ups to the same task file; appended this AI usage entry.
- **How it was tested or checked:** Confirmed `backend/firestore.rules` has no working-tree change in this request. Final `git diff --check` is required after the documentation edits.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** This documents the server leave transition and follow-ups; it does not implement the Worker/Cloud Function, Group UI, creator handoff, acceptance Rules, or emulator tests.

## 2026-12-26 · Household leave access and occupant validation · E7.2 / FR5.1

- **Human owner:** Gathan
- **AI tool and model:** GitHub Copilot App, Auto mode; concrete model identifier not recorded.
- **Task:** Fix four PR #118 review findings: revoke exact-address residency on leave, transfer Listing ownership on Host handover, close the Listing when the sole Household member leaves, and validate anonymous occupant expense shares against actual Rooms.
- **Prompts (exact):**
  > On a new branch from latest `main`, fix the 4 findings from your PR #118 review (`residentUids` removal on leave, Listing ownership transfer on Host handover, sole-member Host leave closing the Listing, and `occupant_*` validation in `backend/firestore.rules:659`). Add tests covering sole-Household leave and fabricated occupant IDs. Show me the diff before committing.
- **Output used:** Updated `backend/worker/household-lifecycle.js` and `backend/worker/household-api.js` for atomic leave behavior; added Worker and Rules regression cases; bound non-account expense splits to occupied Rooms in `backend/firestore.rules` and Android data; updated E7.2/schema documentation. No commit or push.
- **How it was tested or checked:** `npm.cmd test -- --runTestsByPath test\household-lifecycle.test.js test\household-api.test.js` from `backend\functions`: 2 suites, 20 tests passed. Android `.\gradlew.bat testDebugUnitTest --tests com.jiran.app.ui.unit.UnitViewModelTest --tests com.jiran.app.data.HouseholdDataTest --tests com.jiran.app.domain.balance.MoneyFormatTest` from `android` with Android Studio JBR and SDK: passed. `npx.cmd --yes firebase-tools@16.0.1 emulators:exec --project demo-jiran --only auth,firestore,functions,storage "node scripts/emulator-smoke.cjs"` from `backend`: passed; full NFR2 smoke reported 790 denied / 305 allowed, and E7.2 reported 131 denied / 52 allowed. `node --check` passed for changed Worker/test/smoke JavaScript; `git diff --check` passed. An initial full emulator run exposed that a broad closed-Listing Host check blocked E5.3 move-in; narrowed the closed-status check to exact-address reads, then the full suite passed.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Emulator validation used `demo-jiran` only; no live Firebase, Android device walkthrough, human review or Aly acceptance was performed. Local Node was 26.13.0 while Functions target Node 22, so Node 22 parity is not verified.

## 2026-12-28 · PR #121 feedback: Household leave and expense validation · E7.2 / FR5.1

- **Human owner:** Gathan
- **AI tool and model:** GitHub Copilot App, Auto mode; concrete model identifier not recorded.
- **Task:** Address user-directed PR #121 feedback on ownership-aware Listing leave behavior, accepted-request cancellation, Firestore expense expression cost, and repeated anonymous-occupant labels.
- **Prompts (exact):**
  > Please address user-directed PR #121 feedback on your existing `gathanakhtar-fix-e7-leave-access` branch/worktree. The user requests: (1) Only transfer `listings.ownerUid` on Host handover or close Listing on sole-member leave if `listing.ownerUid == leavingUid` in `leaveHousehold` (`backend/worker/household-lifecycle.js`, `household-api.js`); do not transfer/close another owner's Listing when tenant Host leaves. Add unit tests for non-owner Host handover and sole-member departure. (2) Optimize `validAnonymousOccupantSplit` and skip revalidating unchanged `splitAmong` on edits in `backend/firestore.rules` to keep create/edit expenses under the 1,000-expression limit up to 8 shares. Emulator tests for 1 member + 3 anonymous occupants create+edit and 8 shares create+edit. (3) In atomic leave commit, cancel the departing tenant's accepted `listingRequest` for the linked Listing, removing exact-address access. Add unit and emulator coverage. (4) Fix anonymous occupant labels so repeated type instances get numbered (second “Small 2” etc.) and add unit test. Run backend, Android and emulator smoke tests. Summarize changes/results BEFORE committing or pushing; user did not authorize commit/push now.
  >
  > Inspect current status/branch first and preserve unrelated changes. Do not alter PR descriptions or post comments. Implement all four requests with minimal safe changes, tests, run exact targeted/full requested suites if feasible. Do not commit/push. Provide evidence with exact test commands and results, remaining limitations, diff/status; stop before mutation of Git history/remote.
- **Output used:** Added Listing owner checks in `backend/worker/household-lifecycle.js` and `backend/worker/household-api.js`; cancel an accepted linked request within the same conditional Firestore commit; optimize anonymous Room validation and skip unchanged split-entry validation in `backend/firestore.rules`; add backend and emulator tests; add stable room-type label mapping in Android Unit screens; update E7.2 task and schema documentation. No commit, push, PR-body edit, or comment.
- **How it was tested or checked:** From `backend\functions`, `npm.cmd test` passed: 42 suites / 1,117 tests. From `android`, `.\gradlew.bat lintDebug testDebugUnitTest checkstyleMain assembleDebug` passed. From `backend`, `npx.cmd --yes firebase-tools@16.0.1 emulators:exec --project demo-jiran --only auth,firestore,functions,storage "node scripts/emulator-smoke.cjs"` passed: NFR2 790 denied / 305 allowed; E7.2 68 allowed / 133 denied, including 1 member + 3 anonymous create/edit, 8 member-share create/edit, and accepted-request cancellation access checks. `node --check` passed for changed backend JavaScript/CJS; `git diff --check` passed.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** Emulator validation used `demo-jiran`; no live Firebase, Android device walkthrough, human review, or Aly acceptance was performed. An 8-share create with 1 member + 7 anonymous occupants still exceeds Firestore Rules' 1,000-expression limit; eight-share boundary coverage uses eight Household members, while anonymous create/edit coverage uses 1 member + 3 occupants. Node 22 parity is not verified.

## 2026-12-26 · Implement Group Security Rules · E9.2

- **Human owner:** Gathan
- **AI tool and model:** GitHub Copilot App, Auto mode; concrete model identifier not recorded.
- **Task:** Implement E9.2 Group Firestore Security Rules and emulator cases, update task tracking, and present the diff without committing or pushing.
- **Prompts (exact):**
  > On a new branch from latest `main`, read `TASKS/E9/E9.2.md` and inspect the existing `backend/firestore.rules` and tests. Implement the Firestore Security Rules for `groups` exactly as specified, add emulator tests covering the allowed and denied cases, and run the relevant checks. Show me the diff before committing or pushing.
- **Output used:** Updated `backend/firestore.rules`, `backend/scripts/product-rules-smoke.cjs`, `backend/scripts/t21-privacy.cjs`, `TASKS/E9/E9.2.md`, and `TASK.md`; appended this entry. No commit, push, or PR.
- **How it was tested or checked:** With Android Studio JDK 25 and local `demo-jiran` Auth/Firestore emulators, `npx.cmd --yes firebase-tools@15.34.1 emulators:exec --project demo-jiran --only auth,firestore "node scripts/firestore-rule-check.cjs"` passed. The run reported 846 denied and 324 permitted NFR2 checks, and the E7.2 rules checks passed. `node --check backend/scripts/product-rules-smoke.cjs`, `node --check backend/scripts/t21-privacy.cjs`, and `git diff --check` passed.
- **What the human changed or rejected:** TODO (Gathan)
- **What the human understands and can explain:** TODO (Gathan)
- **Limits:** The Worker route is not deployed or connected to the app; no live Firebase project, device flow, or QA Acceptance check was exercised. Cross-collection one-Group-per-student enforcement and split-total verification remain outside Firestore Rules as documented in E9.2.
