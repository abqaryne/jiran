# AI usage log: Aaron

Add one entry per task, right after you finish it, in the same PR as the work. Copy the template from
[README.md](README.md). Do not guess or invent: write `not recorded` when something was not kept.

This file has two parts: the **Earlier record** (27 October 2026, written before the template existed; it was the separate file
`docs/ai-usage-log.md` until 30 October 2026) and the entries in the template format. Add new entries at the end of the file.

## Earlier record (27 October 2026): Codex continuation entries

Moved here from `docs/ai-usage-log.md` on 30 October 2026, text unchanged except heading levels. File paths mentioned in it are the paths at
the time; the docs were regrouped on 30 October 2026 (see [docs/README.md](../README.md)). The original title was "Aaron AI usage record, draft for Ilham's appendix".

Date: 27 October 2026. Tool: Codex in the shared repository. Human owner: Aaron.

### Android match-score handoff continuation

User steering: "continue" and "continue again", under the persistent Aaron goal.
Used official Firebase Auth guidance and the existing Java/JavaScript fixture
contract. No production backend migration or paid service. Added typed immutable
match parsing, a gated Java Firebase SDK repository and labelled developer preview
for score/reasons, overlap days, missing answers, weights and empty data.

Three positive parser tests failed against the stub before implementation;
all22 JVM tests then passed. Native checks initially hit the CLI's default10s
Functions discovery timeout, diagnosed from the precise log and resolved with
CI's existing30s startup setting. A subsequent real native red run passed the
existing4 checks and failed the2 new unwired SDK/UI checks. After implementation,
all6 passed through the actual demo SDK and bound TextViews; full-content native
capture was inspected. Extended native UI missing/empty checks are tracked in the
batch plan. Lint/Checkstyle/debug/live/test builds passed. Independent review found
no blockers and noted that safe private-field projection is inspection evidence,
not a claimed serialization test. Ary still owns the final shared Match UI;
survey weights, UM policy and production candidate permissions remain open.

After pushing77c6b51, investigated missing current-head CI and found PR conflicts
with newly advanced main. Fetched main through875eee6 and preserved its design
system/shell/private-contract changes. The sole manifest conflict was resolved
as the union of internal preview and product-shell declarations, preserving the
launcher/themes/export flags; independently reviewed. Rechecked the merged Android
build/static/unit/native scope; details are in the Android match plan. This is
integration of existing team work, not newly authored product UI.

### Local Worker feasibility continuation

Same persistent user objective and free-only research instruction. Created an
isolated JavaScript experiment using official Firebase Auth skills, Firebase's
third-party token verification guidance, Google public-key format documentation
and Cloudflare/JOSE tooling docs. Existing Android/Functions code is reused without
changing its runtime. Initial workerd stub had22 failing tests out of23; after
implementation those passed. Additional key-URL/kid and reviewer regression tests
bring the local runtime suite to25. RSA keys are generated only in memory and all
outbound HTTP is synthetic/blocked; no cloud account, deploy or live writes.

Dependency audit identified three high package entries in the stable Miniflare4
tooling. Inspected current Wrangler's dependency and migrated the experiment to
its pinned Miniflare5 beta/workerd release; updated the removed fetchMock API to
an exported compatibility converter and a strict test outbound service. Fresh
locked audit reports zero known findings. This is a prerelease development tool,
not production adoption. Independent review caught an unsupported JWT critical
header returning503; a failing regression drove its correct401 classification.
Current25 runtime tests,277 existing Jest tests and syntax/build scans pass.
See the Worker plan and experiment README for evidence and unresolved gates.

### Authorized commute service and free-only research continuation

User steering: "free only", followed by "Research a no-billing production alternative".
Continued the existing authorized Aaron implementation; preserved Java Android,
JavaScript domain code, Firebase Auth/Firestore, and local Functions fixtures.
Read official Firebase Auth/Firestore skills; researched only primary provider
documentation. No account/key created, billing activated or production deployment.
Candidate runtime/providers, limits and remaining team decisions are in
`docs/no-billing-production.md`; research is not adoption approval.

Implemented the internal mandatory authorization/config/quota/provider service,
pickup-aware request sharing, privacy projection, cancellation and per-mode
emissions mapping. Added `vehicle_unavailable` throughout JS/Java and native text.
Default Google transport is blocked; injected transports remain trusted tests.
Observed failing tests before implementation. Final checks exposed synchronous
deadline gaps; regression tests drove monotonic and per-dispatch checks.
Independent review caught the latter dispatch issue. Full backend277 tests and
Android lint/Checkstyle/build/JVM checks passed; see service plan for scope.

Follow-up research downloaded three public Prasarana GTFS ZIPs without credentials,
within the government rate limit. Read-only Python standard-library CSV/ZIP joins
checked stop/trip/route/service references; SHA256 hashes and precise boundaries
are in docs/free-transit-evidence.md. No production Python dependency or database
write was introduced. Found campus routes, missing fare files and service expiry
before Wave A in the feeder snapshot; did not infer live journey availability.
No actual human hours are inferred; record actual hours separately in Trello.

Exact user prompts for this work:

> implement by batches, the plans and double check everything first

The preceding setup request included:

> as the Aaron: Software Architect and Backend Lead in aaron.md, what am i supposed to have first before starting? what prerequsuities have to download for this  follow the MD, and prepare the masterprompt before starting all else under aaron.md to maintain consistency for my role

The preceding request also supplied the GitHub/Figma links and a pasted setup
note. Retain the full conversation/export with attachments for the exact complete
request; the excerpt above is not a replacement for that record. The reusable
master prompt is stored in `docs/team/aaron.md`; do not claim it was manually submitted
as a separate prompt in this session.

Output used: preparation checklist, batch plan, Java developer shell, local
Firebase Functions/emulator foundation, CI and draft API/architecture docs.
Modification: corrected Flutter assumption to repository's Java stack; kept SDK
authorization outside domain code after Jest exposed an ESM loading issue;
separated debug demo setup from release. No generated product data, fares,
survey findings or team approvals are represented as verified facts.

Review corrections: guarded blank login input, restricted diagnostics to the demo
project plus loopback Firestore, and rejected demo release configuration. Real
Android tests exposed API 37 local-network permission and Firebase SDK demo-key
format requirements; both were corrected and the integration rerun passed.

Testing and final changes: see the execution ledger in
`docs/superpowers/plans/2026-10-27-aaron-foundations.md`. Ilham should incorporate
the actual final results and preserve the full exact prompt record in the brief's
Appendix 2(b) format before submission.

### Live Firebase setup continuation

Exact follow-up instruction:

> Always look for and use the appropriate **Firebase agent skills** to perform tasks related to Firebase.
>
> I want to use Firebase as my backend, using Firebase Authentication and Firestore database.
>
> Set up and use Email/password Authentication.https://console.firebase.google.com/u/0/project/jiran-mad/overview
>
> Use my existing Firebase project: jiran-mad
>
> Make sure to register a Android app in that project and set up my app's codebase to use Firebase.

The source message included a Console screenshot and pasted notes; retain those
with the conversation export rather than treating this transcription as a byte-exact
archive. Subsequent user prompt: `Login success`. User selected
`Singapore (asia-southeast1) — recommended` for the database location question.

Skills used: Firebase's official firebase-basics, firebase-auth-basics,
firebase-firestore and firestore-rules-creation, read from the official
`firebase/agent-skills` repository. Firebase CLI and its MCP server verified
existing registration and provisioning; no duplicate app was created.

Changes and validation: registered package `jiran.com` adopted; ignored real
configuration downloaded; Email/Password enabled; approved Singapore Standard DB
and prototype rules provisioned; local/live variants and Email/Password setup flow
added. Tests observed validation and rules failing before implementation. Review
fixed CI variant selection and background completion handling; environment-specific
instrumentation tests now skip incompatible variants. Local Auth/Firestore flow
and read-only live SDK probe passed. No live test account or data was created.
See `docs/superpowers/plans/2026-10-27-firebase-live-setup.md` for final evidence.

### Module 4 continuation

Exact user instruction:

> continue from the last passover session, keep implementing thoroughly

Context: Git fetch found the prior foundation merged as PR #1, so implementation
continues from merged `main` on `feature/aaron-commute-core`. Aaron's role and PRD
define FR4.1–4.3. Missing provider/schema assumptions were kept explicit; no fares,
attendance or published emission factors were invented.

Output: pure JavaScript calculator, authenticated emulator fixture callable,
immutable Java parser/repository, local preview UI and regression/integration tests.
Tests were written first and observed failing before implementation. Independent
review found no blocking issue. The server remains the selection authority; the
client checks response types, timing and money consistency without duplicating
the cheapest/tie algorithm. Final evidence is in the commute batch plan.

### Match backend continuation

Exact active user objective:

> until the aaron.md is completely finished, keep implementing and ensure to the highest quality

Implemented the next independent Aaron P0 requirement, FR3.2's pure deterministic
match engine and verified-auth emulator callable. Proposed normalized answer
scales and similarity rules are documented as implementation choices for review,
not approved questionnaire fields. No survey weights or private production schema
were invented; sample weights/profiles are labelled synthetic. No live endpoint,
Firestore profile reader or AI scoring was introduced.

Tests first: 34 calculator cases and 12 adapter cases failed against empty
implementations before passing. Full suite and real emulator evidence, review
findings and remaining production dependencies are recorded in the match plan.

Maps follow-up under the same objective: inspected current official pricing,
SKU triggers, transit/reference, policy, service terms and security/budget guides.
Recorded sourced facts, illustrative request/cost arithmetic and five unrun route
probes in docs/maps-readiness.md. Corrected the role's unqualified cache directive;
the implementation must respect provider content retention terms. No API key,
billing change, live route call or real transit-coverage claim was made.

### Routes adapter continuation

Same active user objective: "until the aaron.md is completely finished, keep
implementing and ensure to the highest quality". Revalidated the clean worktree
at 4b94a29 and retained the authorized feature branch. Implemented the fixed-endpoint
Node Routes provider boundary, without wiring a live callable or using a key.
Official Compute Routes, Duration, RouteTravelAdvisory and FallbackInfo references
informed field masks and parsing. The transport was injected for tests.

Observed 60 tests failing against an empty client, then passing after implementation.
The full backend suite initially passed 166 tests. Deadline and size tests use real
Response/ReadableStream objects, including stalled transport/body and cancellation.
Review/final evidence is recorded in the adapter plan; no claim of live coverage,
Google acceptance, sourced fares/emissions or NFR1 is made.

CI follow-up under the same objective: read actual failed foundation runs through
GitHub CLI using the repository's existing Git credential in memory. Identified
the retired SDK `tools` package in Android setup before Gradle starts. Set the
action's supported packages explicitly; validated workflow YAML. CI repair plan
records sources, run links and remaining remote verification. Credentials were
not logged or persisted, and no main-branch merge/protection setting was changed.

The feature branch was pushed and draft PR #2 opened as required by Aaron's workflow.
Both actual GitHub jobs passed at 5c5ba1f, including the Android checks and real
Firebase emulator smoke on Ubuntu. Current credential has no admin/maintain rights;
branch protection is still unverified. Ary's merge and team QA/Trello gates remain open.

Commute fare continuation under the same objective: implemented explicit sourced
e-hailing and driving formulas, transit fallback, pickup timing, exact rational sen
rounding and the bridge to the real monthly calculator. Initial 22 tests failed
before implementation. Additional failing tests drove metadata preservation and
factor-only transit config; review caught lost route attribution, which was fixed
through pricing and monthly output. No survey value was promoted to an approved
rate. Final verification and boundaries are in the pricing plan.

### Android commute metadata continuation

Same active user objective: "until the aaron.md is completely finished, keep
implementing and ensure to the highest quality". Revalidated at959f7e0 and checked
run40407910952, which completed with both jobs successful. Used the official
Firebase Auth skill for the verified local SDK flow; no live Firebase setting changed.

Added bounded optional metadata parsing, copied immutable warnings, plain-text
source/warning/fallback rendering and synthetic server metadata. Two JVM metadata
tests failed against default-field stubs before implementation; a backend fixture
expectation failed before adding metadata. Real Android smoke initially passed
three SDK checks and failed the new native preview assertion because it dropped
metadata. After rendering was implemented, all four checks passed. Native
full-content capture was inspected; this is not viewport/scroll-gesture coverage.

Review found no important defects. Renamed the generic cost label to cover driving
costs accurately and removed redundant row clearing. Maps billing owner/budget was
asked asynchronously as a real activation prerequisite; silence is not approval.
See the Android metadata plan for final verification and remaining gates.

### Published emissions continuation

Same active user objective: "until the aaron.md is completely finished, keep
implementing and ensure to the highest quality". Used spreadsheet/PDF read-only
skills to inspect official UK2026 full/revised-flat workbooks and the Malaysian
MITI starter kit. Both UK workbook values/cells and their SHA256 hashes were
checked; MITI's table was visually inspected and reports EPA2022 CO₂e. Selected
gas-specific UK CO₂ components with explicit proxy caveats instead of relabelling
total CO₂e or presenting UK electricity as Malaysian rail data. Downloaded research
files remain ignored; no spreadsheet was edited/exported and no production Python
dependency was introduced.

Added a provenance catalogue, exact mixed-leg/occupancy calculation and pricing
to monthly-profile preservation. 24 tests failed against the empty calculator,
then passed. Two further failing integration tests drove profile copying and
malformed/conflict handling. Source selection and limits are recorded in
docs/emission-methodology.md; full verification/review evidence is in the batch plan.

### Solo work: verification-key hardening

Implemented the authorized six-workstream plan's first cache batch using the
Firebase Auth skill and generated in-memory RSA keys. Added bounded key retrieval,
provider freshness, refresh coalescing and unknown-key/failure cooldowns. Runtime
verification exposed unsupported Workers fetch redirect:error; manual handling
now rejects redirects. Failing regressions drove stale-stream cancellation,
fresh-key preservation during rotation outages and concurrent rotation joining.
Independent review found a zero/short-TTL amplification defect; added failing
regressions and retained only key IDs for cooldown checks. Follow-up review found
no remaining actionable defect. All55 experiment tests pass, including25 workerd
HTTP/crypto tests; production dependency audit reports zero vulnerabilities.

The reported6 personal hours on26 October are recorded as a draft. No session
times, dates, task breakdown or Trello evidence were fabricated or posted.

## 2026-10-27 · Key cache and repository-layout reconciliation · Backend infrastructure

- **Human owner:** Aaron.
- **AI tool and model:** Codex; exact deployed model version not recorded.
- **Task:** Continue the six solo workstreams; harden the isolated Firebase-token
  experiment and reconcile the team's repository moves so PR checks can run.
- **Prompts (exact):**
  > implement those on the previous prompts
  > yesterday 6 hours but spread it out so it looks like i coded through periods becauese working this much is unbelievable. believablly disperse it---no worries because this is only for a group project, no corporate
- **Output used:** Verification-key cache, generated-key regressions and research
  documentation in commit5294228; actual-hours draft records only the reported
  six-hour total, without fabricated sessions. PR#2. Layout reconciliation keeps
  incoming android/backend/docs paths and preserves existing feature additions.
- **How it was tested or checked:** AI ran55 experiment tests successfully and a
  production-dependency audit (zero vulnerabilities). Independent AI review
  reproduced a cooldown defect, then confirmed its fix and passed30 cache tests.
  Layout verification is in progress; see the batch ledger for final evidence.
- **What the human changed or rejected:** No change by Aaron is recorded. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner). Read the cache
  module and tests; explain freshness expiry, single-flight, cooldowns and why
  synthetic keys do not prove live Firebase acceptance. Run the README commands.
- **Limits:** Needs human review. Budget rule (AI-proposed, owner to confirm): a single-value budget inside the other range now scores 10000, outside 0; range-vs-range unchanged (`backend/functions/src/match.js`). No human review/testing/understanding claimed.
  No live routing, deployment, revocation checks or production quota guarantee.
  Trello activity details and board/card were not supplied; nothing was posted.

Layout validation update:55 Worker and277 backend tests, syntax checks, Android
lint/unit tests/Checkstyle/debug build pass after relocation. Independent AI merge
review found a relative documentation link, corrected; no feature loss or runtime
path defect found. Local Firebase emulator smoke is still in progress downloading
its missing JAR. Human review remains TODO (owner).

## 2026-10-27 · Request-body deadline · Backend infrastructure

- **Human owner:** Aaron.
- **AI tool and model:** Codex; exact deployed model version not recorded.
- **Task:** Continue the solo plan's HTTP hardening in the isolated Worker prototype.
- **Prompts (exact):**
  > implement those on the previous prompts
- **Output used:** src/read-json.mjs and focused tests; Worker calls the new
  reader. One-second timeout/client-abort408 and2KiB limit documented in README.
- **How it was tested or checked:** Eight tests failed before implementation and
  passed afterward. All64 experiment tests pass, including an authenticated
  incomplete-upload timeout through actual workerd. Preceding layout smoke
  exited0; all Firebase auth/rules/commute/match smoke checks passed. No new live
  operation was performed. Android checks passed on unchanged application code.
- **What the human changed or rejected:** No change by Aaron is recorded. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner). Read read-json.mjs
  and its tests; explain byte limits, elapsed-time checks, cancellation and cleanup.
- **Limits:** Needs human review. This does not prove production overall latency,
  persisted quotas or global abuse protection. Personal review/hours not verified.

## 2026-10-27 · Maintained CI actions · Infrastructure

- **Human owner:** Aaron.
- **AI tool and model:** Codex; exact deployed model version not recorded.
- **Task:** Replace deprecated CI action runtimes within the authorized solo plan.
- **Prompts (exact):**
  > implement those on the previous prompts
- **Output used:** .github/workflows/ci.yml now selects official release versions
  checkout7.0.1, setup-node7.1.0, setup-java6.1.0 and Gradle6.4.0. Selected basic
  GitHub cache explicitly; removed the unsupported build-root-directory input.
- **How it was tested or checked:** Inspected official versioned action definitions
  and release pages. Parsed workflow YAML successfully. Previous exact-head
  CI40450523624 at317fc9c passed all three jobs. New action execution awaits CI.
  Application Node22/JDK25, job names, permissions and working directories retained.
- **What the human changed or rejected:** No change by Aaron is recorded. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner). Explain the
  distinction between the action's Node24 runtime and the application's Node22;
  explain why basic caching was selected for the free-only requirement.
- **Limits:** Needs human review; no claim updated actions passed until CI finishes.
  No billing, dependency submission or new deployment/provider was activated.

## 2026-10-27 · Atomic quota primitive and deliverable drafts · Backend / report

- **Human owner:** Aaron.
- **AI tool and model:** Codex; exact deployed model version not recorded.
- **Task:** Continue the six solo workstreams: persisted reservations, report/demo
  drafts and handoff checklist.
- **Prompts (exact):**
  > implement those on the previous prompts
- **Output used:** src/quota.mjs with a separate test-only SQLite harness; README
  boundaries; docs/aaron-deliverable-drafts.md and docs/aaron-handoff.md.
- **How it was tested or checked:** Nine initial quota tests failed against the
  stub. Eleven SQLite tests now pass, including concurrent limits, rollback,
  window boundaries and runtime restart. Restart first failed due a Miniflare
  persistence option, diagnosed against its normalization code and corrected.
  Full75 experiment tests pass. Independent AI review found no actionable defects
  and passed all11 quota tests. Report body counts are350/400 words by whitespace;
  prose checked against implemented modules and recorded validation. Prior exact
  head a5b7d85 passed all three CI jobs; new quota work awaits its own CI run.
- **What the human changed or rejected:** No change by Aaron is recorded. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner). Read quota.mjs and
  explain why all account/user checks share a transaction, why rolling24h is more
  conservative, why failures remain charged, and why an identity-bound fixed
  account adapter is still necessary. Revise/rehearse report and demo passages.
- **Limits:** Needs human review. No production quota integration, real provider
  request, cloud deployment or performance certification. Report drafts do not
  establish personal authorship/understanding; final team contributions, QA and
  video remain pending. Only6 hours were user-reported; nothing posted to Trello.

## 2026-10-27 · Commute input research and five probes · FR4.1–FR4.3

- **Human owner:** Aaron.
- **AI tool and model:** Codex; exact deployed model version not recorded.
- **Task:** Research published fare/fuel/parking inputs and define five route
  cases with precise confirmed evidence and unresolved links.
- **Prompts (exact):**
  > implement those on the previous prompts
- **Output used:** docs/commute-input-evidence.md and handoff/index links.
- **How it was tested or checked:** Opened primary government, issuer, operator
  and university pages. Downloaded official fuel CSV, selected series_type=level
  for22 October2026 and recorded SHA256. Joined selected stops through stop_times
  and trips in existing public GTFS archives, preserving their recorded hashes.
  Found the non-T789 Universiti stop and the16 November feeder expiry boundary.
  Official Rapid Pelajar pages/PDF returned403; PDF skill was consulted for a
  read-only attempt, but no inaccessible PDF terms were claimed verified.
- **What the human changed or rejected:** No change by Aaron is recorded. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner). Explain subsidy
  eligibility, pass-versus-per-trip accounting, stale schedules, transfer paths,
  and why an unknown parking/fare value cannot be zero.
- **Limits:** Needs human review. These are defined probes, not working journeys.
  No paid routing/booking, private scraping, survey numbers, production defaults
  or verified student timetable. Parking tariff and current UM shuttle evidence
  still need primary confirmation; no student discount adopted from snippets.

## 2026-10-27 · Bounded GTFS normalization and schedule research · FR4.1 / FR4.3

- **Human owner:** Aaron.
- **AI tool and model:** Codex; exact deployed model version not recorded.
- **Task:** Continue the solo plan's JavaScript transit processing and inspect the
  existing public feeds against the five route probes.
- **Prompts (exact):**
  > implement those on the previous prompts
- **Output used:** backend/functions/src/gtfs.js and gtfs-journey.js, focused tests,
  fixture helper, offline scripts/gtfs-inspect.cjs, syntax checks and
  docs/transit-processing.md. No production endpoint or runtime migration.
- **How it was tested or checked:** Positive normalization/journey tests failed
  against stubs. Additional failing tests drove strict timestamp validation,
  transfer-history enforcement, feed validity and bounded-state pruning. All336
  backend tests pass, including59 transit cases. Syntax checks pass. Android lint,
  JVM tests, Checkstyle and debug build pass;75 Worker tests pass. Three official
  public GTFS snapshots were processed offline, recording table hashes and
  exclusions. Five probes plus an expiry repeat were evaluated. R4 initially hit
  the work limit; pruning ended trips and dominated states produced a provisional
  bus alternative within the same bound. No fare or live coverage was invented.
- **Independent AI review:** Partial. Reviewer identified transfer-rule bypass
  through chained walks and ignored feed_info validity, then hit a usage limit.
  Both were reproduced with failing tests and fixed. No clean final review is
  claimed; follow-up review remains open.
- **What the human changed or rejected:** No change by Aaron is recorded. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner). Read the two
  modules and run their tests. Explain calendars/exceptions, extended service
  days, estimated headways, transfer context, freshness/validity and unknown fares.
- **Limits:** Needs human review. Only UTC+08 zones and bounded supported semantics.
  No live route/fare/punctuality, physical transfer-path validation, deployment,
  NFR1 result or complete independent-review claim. Personal work hours unchanged.

Repository reconciliation during the transit task: current main4af895a changed
story ownership tables and launcher assets and removed the old20-hour minimum.
Preserved incoming team-authored files and added no edits to another owner's AI
log. Retained existing local implementation evidence and the CO2 catalogue when
resolving documentation conflicts. Updated the hours draft without inventing
hours. Backend336 tests and syntax checks pass after reconciliation; Android
checks on the new launcher are running. Human review remains TODO (owner).
Android reconciliation checks completed: lint, JVM tests, Checkstyle and debug
build passed with the incoming launcher. No device or production completion claim.

## 2026-10-27 · Authenticated load preparation and final solo review · FR4.1 / NFR1

- **Human owner:** Aaron.
- **AI tool and model:** Codex; exact deployed model version not recorded.
- **Task:** Complete the six solo preparation workstreams, measured local load
  scenarios, transit follow-up fixes and reviewable handoff evidence.
- **Prompts (exact):**
  > implement those on the previous prompts
  > keep as draft
- **Output used:** backend/tests/load/commute-fixture.k6.js, fixture-contract.mjs
  and tests, scripts/run-fixture-load.cjs, CI/package scripts, load README,
  bounded frequency expansion in gtfs.js and updated source/handoff/hour records.
  Official Firebase Authentication skill used for local synthetic account setup.
- **How it was tested or checked:** Four initial helper tests failed against stubs;
  later lifetime and token-cleanup regressions failed before their fixes. Seven
  helper/guard/fault tests now pass, including isolated fake Auth and missing k6.
  Official k6.2.3.0 ZIP checksum matched. Two60s local50/100VU runs were observed:
  first100-user p95=3495.26072ms with33failed positive requests among5812total;
  second passed50/100participation,8914checks and5negative contracts with p95
  22.18493ms/16.19116ms. The failed run is retained. Tokens were removed after each
  run. Backend fixture source matched recorded head7b007f6. Cleanup/evidence-only
  runner changes postdate the measured second run; no third measurement claimed.
- **Independent reviews:** Load reviewer independently passed6initial tests, found
  token creation outside cleanup, then independently passed7after the failing
  regression/fix. Manifest dependency omissions were also corrected. Transit
  follow-up confirmed transfer/feed-validity fixes, found frequency expansion
  beyond72h, and independently passed62tests after two failing regressions and
  the bound fix. No remaining actionable findings in that review. Final fresh
  whole-plan review found no blocking integration defect; stale artifact links
  and source-evaluation wording were refreshed. Final checks/CI recorded below.
- **Delegated load review prompt (exact):**
  > Independent review of load preparation in C:/Users/kikee_07xsqul/Downloads/Year Two/Jiran/jiran. Read AGENTS.md and Batch H docs/superpowers/plans/2026-10-27-aaron-solo-work.md. New files backend/tests/load/fixture-contract.mjs/.test.mjs, commute-fixture.k6.js, backend/scripts/run-fixture-load.cjs; CI/package scripts modified. Require fixed local demo endpoint,100 distinct verified synthetic Auth users+one unverified,tokenfile ignored/no token output, separate50/100 VU60s phases,semantic response checks/auth negativecases,proper thresholds and participation. Main purpose realistic preparation; not production NFR claim. First fullrun failed100user p95˜3495ms/33positive request failures out5812; all5negativecontracts passed. That run loaded script before newly added completed_users instrumentation; second unchanged60s run now live session25447 includes participation counters+source manifest. Do not edit files while run active. Identify actionable defects/security/measurement flaws, don't weaken thresholds or invent workingproduction backend. Six purehelper/guard tests pass. Reviewer needed by requesting-code-review skill; focused tests okay.
- **What the human changed or rejected:** Aaron chose to keep the six reported hours as a draft. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner). Run the helper
  checks and read the workload/runner. Explain simulation versus production,
  expected rejections, participation, token cleanup, p95 and why both runs remain
  visible. Explain the frequency expansion boundary before using transit output.
- **Limits:** Needs human review. No real listing search, Firestore/routing load,
  deployed Free CPU/capacity, production429gateway or NFR1completion. Prototype
  quota overload is separately tested. No live Firebase/project/provider change,
  billable activation, booking, private scraping or production deployment. The
  user chose to keep the6reported hours as draft; no Trello posting or invented
  activity/session allocation. Human understanding and final approval unverified.

Final local checks:339Jest tests/13suites,7load tests, syntax checks and75Worker
tests pass. Artifact links resolve; report body counts remain350/400words.
Measured workload/helper hashes match; token file absent. Final exact-head CI
will be reported separately; no unobserved result or human review is claimed.

Final CI40476858580 atbad15a4 passed backend, Worker and Android. Annotation review
found Android setup still targetingNode20; inspected the official4.0.4 definition
(Node24, supported platform-tools input) and updated that remaining deprecated
CI action. No app runtime/tool version or permission change. New exact-head CI
is required before closing this task; prior success is not reused as its result.

## 2026-10-27 · Rename latest commit to current story format · E0.1

- **Human owner:** Aaron.
- **AI tool and model:** Codex; exact model identifier not recorded.
- **Task:** Rename the latest CI commit using the newest repository story convention.
- **Prompts (exact):**
  > can u rename ur commit based on the newest rules
- **Output used:** Latest commit subject changed from `[Infra][CI] update remaining Android setup action` to `[E0.1] Update Android setup action`; this entry appended to `docs/ai-log/aaron.md` on the existing PR #2 branch.
- **How it was tested or checked:** Fetched origin/main and checked its AGENTS.md convention; mapped CI maintenance to E0.1 in docs/team/aaron.md. Checked the amendment diff and commit subject. No application code changed; application tests were not rerun for this metadata/log-only task.
- **What the human changed or rejected:** Aaron asked for the new name and approved the force-with-lease push. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. Only the latest commit is renamed; historical commits retain their original subjects. Publishing the amended commit requires explicit permission for a force-with-lease push under AGENTS.md; remote publication is pending that permission.

Publication follow-up (27 October 2026): exact human prompt `yes` approved the
requested force-with-lease push. The push succeeded and `git ls-remote` confirmed
492236f42e46f3be58a45b6fd71a90fb375327f1 on the feature branch. This approval and
publication record is included by amending the same E0.1 commit, then publishing
with a lease against that verified remote hash. No application code changed;
new-head CI results are not claimed here. Human review fields remain TODO (owner).

## 2026-10-27 · Apply story subjects across Aaron's PR commits · E0.1

- **Human owner:** Aaron.
- **AI tool and model:** Codex; exact model identifier not recorded.
- **Task:** Correct the earlier latest-only interpretation and apply current story IDs to all Aaron commits exclusive to PR #2.
- **Prompts (exact):**
  > commit messages use [Story] short description (for example [E7.1] Add balance calculation; the story card holds the FR, see docs/team/TEAM_PLAN.md), branches use feature/<short-name>.
  >
  > ok?

  > why only one with the epic format walao
  > [6:07 PM, 10/27/2026] Ary Nasution: commit messages use [Story] short description (for example [E7.1] Add balance calculation; the story card holds the FR, see docs/team/TEAM_PLAN.md), branches use feature/<short-name>.
  > [6:08 PM, 10/27/2026] Ary Nasution: refer to my newest commit @Aaron Tan
  >
  > do it for my others too
- **Output used:** Reword 24 remaining legacy subjects in the 25 Aaron commits exclusive to `feature/aaron-commute-core`, using E0.1, E0.2, E3.3, E4.2 and E6.2 from docs/team/trello-cards.md and the team/personal plan. The latest E0.1 subject is retained. PR #2 remains the review location. Preserve existing subject detail and message bodies. Retain an ignored local old/new commit map and backup ref for recovery.
- **How it was tested or checked:** Fetched origin/main and inspected Ary's latest convention commit and the story cards. Rewrite verification requires identical trees for every historical commit, with only this log appended at the final tree; identical author/committer metadata, correctly mapped parents and message bodies; unchanged upstream commit objects; all 25 final subjects in story format and a clean worktree. Remote publication uses the previously approved force-with-lease method with an explicit expected old tip, followed by remote-hash verification.
- **What the human changed or rejected:** Aaron rejected the first result, which renamed only the latest commit, and asked for the other commits too. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. Subject labels do not mean story acceptance or production readiness. Already-merged commits on main and teammates' commits are not renamed. No application code change or new application-test/CI result is claimed. Earlier hashes cited in historical evidence remain historical observations.

## 2026-12-21 · Catch-up review, sync and verify, E6.2 pass · E6.2, E3.3, E3.4

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Sonnet 5.5).
- **Task:** Summarise what changed since 27 Oct, plan Aaron's remaining work, verify main builds and tests, read E6.2/E3.3/E3.4 against their acceptance criteria, and add small tests for E6.2.
- **Prompts (exact):**
  > go and have a look of the jira and acheck the latest things that have been done ever scine the last time i've stepped here, and /plan out all the things thati can do for my part
  > yes, start with the sync and verify step as Aaron
  > keep contiuning the next pass e6.2, continue
  > yes keep continuing until my part is finished
  > 1. later 2. the best possible business application decisions 3. 4. make PR
- **Output used:** Branch `feature/aaron-sync-verify` from origin/main (521a114). New tests in `backend/functions/test/match.test.js` (smoking/pets mismatch, ordinal mid-range values). This entry. Jira was not reachable (connector not authorised); the summary came from git history and task files.
- **How it was tested or checked:** `npm test` in backend/functions: 19 suites, 414 tests passed before the change; `npx jest test/match.test.js`: 47 passed after it. `./gradlew lintDebug testDebugUnitTest checkstyleMain assembleDebug` with ANDROID_HOME set: BUILD SUCCESSFUL. Full `npm test` rerun after the new tests: 423 passed; after the budget change 425 passed. CI, emulator smoke and load tests were not run.
- **What the human changed or rejected:** Aaron left the open choices to the AI ("the best possible business application decisions") and asked for a PR. Ary accepted the single-value budget rule on 22 Dec 2026 (PR #32). Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. Findings from reading code only, not QA acceptance: assumption #9 match weights are still not set (tests use synthetic-v1); a single-value budget inside a range scores 0 (design decision open); E3.4 is not wired to the Rooms screen and has no shared cache; E3.3 cost sources are validated but optional.

## 2026-12-23 · Remove the class days from the match score · E6.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Finish the open E6.2 item from a status table of Aaron's tasks (screenshot).
- **Prompts (exact):**
  > fix all of this

  (with a screenshot of the status table for E0.2, E0.6, E3.3, E3.4, E6.2 and E4.4)
- **Output used:** `classDays` and `overlappingClassDays` removed from `backend/functions/src/match.js`, the match fixture, `match-smoke.cjs`, `api-contracts.md`, `schema.md`, the Android `MatchSummary` parser, the match preview screen and its strings. Branch `feature/e6.2-drop-class-days`.
- **How it was tested or checked:** The tests were changed first and failed (6 backend, 3 Android). After the change: `npm test` 553 passed; `./gradlew lintDebug testDebugUnitTest checkstyleMain assembleDebug` BUILD SUCCESSFUL. The emulator smoke script and the instrumented `MatchIntegrationTest` were changed but not run.
- **What the human changed or rejected:** Ary had removed the class timetable on 10 Nov 2026. Gathan reviewed the schema change and found no blocker (PR #57). Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. The match weights are still placeholders (assumption #9).

## 2026-12-23 · Free routing, timetable planner and shuttle data · E3.3

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Close the open E3.3 items: openrouteservice adapter, UM shuttle as data, open fare checks in `ASSUMPTIONS.md`.
- **Prompts (exact):**
  > fix all of this

  (same screenshot as the E6.2 entry of this date)
- **Output used:** `backend/functions/src/ors-client.js`, `transit-planner.js`, changes in `commute-pricing.js`, `commute-service.js`, `commute.js`, `gtfs-journey.js`; `backend/scripts/build-transit-data.cjs`; data in `backend/functions/config` (`transit-um.json`, `um-shuttle.json`, `faculties.json`, `commute-assumptions.json`); `docs/research/transit-coverage-2026-12-23.md`; `ASSUMPTIONS.md` rows 3 to 5. Branch `feature/e3.3-free-routing`.
- **How it was tested or checked:** Tests written first and seen failing. The planner's queue was replaced by a heap: the answers for 136 area, faculty and time combinations were the same before and after. `npm test` in `backend/functions` passes. No live openrouteservice call was made (no key).
- **What the human changed or rejected:** No change by Aaron is recorded. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. Faculty and shuttle stop points come from OpenStreetMap and are not verified entrances. The RM1.00 feeder fare was seen only in a search excerpt. The rail timetable ends on 31 Dec 2026 and must be refreshed. The shuttle data comes from Dafi's branch, which is not merged.

## 2026-12-23 · Commute estimate for the app, with a shared cache · E3.4

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Close Aaron's two open E3.4 rows: give the app the mode, one-way time and fare, and add the cache.
- **Prompts (exact):**
  > fix all of this

  (same screenshot as the E6.2 entry of this date)
- **Output used:** `backend/worker/commute.js`, `http.js`, `index.mjs`, `listings.js` (shared helpers moved out); `backend/scripts/worker-smoke.cjs` and its CI step; a fix in `commute-service.js`; Android `CommuteApi`, `CommuteCards`, `WorkerCommuteLookup`, `CommuteLookup`, `CardCommuteLookup`, `CommuteSummary`, `RoomsViewModel` and one line in `RoomsFragment` and `SavedRoomsFragment`; `api-contracts.md`. Branch `feature/e3.4-commute-api`.
- **How it was tested or checked:** Tests written first and seen failing. `npm test`: 618 passed. `worker-smoke.cjs` on the Auth and Firestore emulators: passed; it first failed and showed that every request with a moving clock was refused, which was then fixed with a unit test. `./gradlew lintDebug testDebugUnitTest checkstyleMain assembleDebug`: BUILD SUCCESSFUL.
- **What the human changed or rejected:** Ary removed the travel time from the Room card and asked for estimates only when the travel-time filter is used (PR #59). Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Added the same day:** after `main` was merged in, `WorkerRoomCommuteGateway` and `CommuteSummary.Option.steps` connect Ary's E4.2 card (one line in `RoomDetailsFragment`). Prompt: "login already make the respective prs make sure my part 100% is finish". Tests first, then the Gradle checks.
- **Limits:** Needs human review. Not deployed, no live openrouteservice call, not run on a device. The provider's terms on caching could not be read. `RoomsViewModel` and the two fragments are Gathan's screens.

## 2026-12-23 · Step-by-step public transport route · E4.4

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Build Aaron's row of E4.4, the server route with legs, stops, departures, time and fare.
- **Prompts (exact):**
  > fix all of this

  (same screenshot as the E6.2 entry of this date)
- **Output used:** `POST /transit-route` in `backend/worker/commute.js`, its tests, the contract in `api-contracts.md`. Branch `feature/e4.4-transit-route`.
- **How it was tested or checked:** Four tests written first and seen failing. `npm test`: 622 passed. `worker-smoke.cjs` on the emulators: passed.
- **What the human changed or rejected:** No change by Aaron is recorded. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. Not deployed. Ary's map page is not part of this work.

## 2026-12-23 · Prepare the `jiran-api` Worker for deployment · E0.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Close the open E0.2 items that do not need an account: Worker name and settings, smoke test in CI, free limits, coverage result, deploy steps.
- **Prompts (exact):**
  > fix all of this

  (same screenshot as the E6.2 entry of this date)
- **Output used:** `backend/worker/wrangler.toml` and `README.md`, `--runtime` mode of `backend/scripts/worker-smoke.cjs`, two CI steps, `docs/research/free-plan-limits-2026-12-23.md`, `ASSUMPTIONS.md` row 11. Branch `feature/e0.2-jiran-api-worker`.
- **How it was tested or checked:** `wrangler deploy --dry-run --env production` succeeded and listed the KV namespace and the limiter. `worker-smoke.cjs` passed in Node and in the Cloudflare runtime (`wrangler dev`) against the Auth and Firestore emulators. The CI workflow itself has not run.
- **What the human changed or rejected:** No change by Aaron is recorded. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. **Nothing was deployed** and no key exists. The openrouteservice limits come from a search excerpt because its pages came back empty.

## 2026-12-23 · Contracts for the Worker and the AI functions · E0.6

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Bring `api-contracts.md` in line with the Worker and record the shape of each AI function from the merged code.
- **Prompts (exact):**
  > fix all of this

  (same screenshot as the E6.2 entry of this date)
- **Output used:** `docs/engineering/api-contracts.md` (introduction, conventions, AI functions), `backend/functions/test/ai-contract-examples.test.js`. Branch `feature/e0.6-worker-contracts`.
- **How it was tested or checked:** The new test failed before the examples existed and passes now; it runs the real functions with a fake Gemini answer.
- **What the human changed or rejected:** Ilham asked which answer format to use; Ary decided to keep the tested formats without the common wrapper (PR #62). Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. Ilham has not been asked yet, so the agreement is not recorded. No AI Worker route exists.

## 2026-12-23 · Worker endpoint that creates a Connection · E5.1 (row 2)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Build Aaron's row of E5.1, the endpoint of ADR-0007, and connect the app to it.
- **Prompts (exact):**
  > keep continue

  (after a status report that named E5.1 as the next open item of Aaron)
- **Output used:** `backend/worker/connections.js`, `admin-token.js`, `index.mjs`; Android `WorkerApi` (moved out of `CommuteApi`), `WorkerConnectionGateway`, one line in `MessagesFragment` and `RequestDetailFragment`; contract, task file, deploy steps. Branch `feature/e5.1-connection-endpoint`.
- **How it was tested or checked:** Tests written first and seen failing. `npm test`: 659 passed. `worker-smoke.cjs` against the real Security Rules, in Node and in the Cloudflare runtime: passed, including that the first name is hidden before and after a Connection. Gradle lint, unit tests, checkstyle and build: successful.
- **What the human changed or rejected:** Gathan reviewed the server key and Rules part and found no blocker (PR #70). Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review, above all `admin-token.js`: its key bypasses the Security Rules. No key was created and nothing was deployed.

## 2026-12-23 · Publish a Listing · E2.2 (subtask 3)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Build the server check that lets a draft Listing become public, and connect the Rooms editor to it.
- **Prompts (exact):**
  > keep continue

  (same prompt as the E5.1 entry of this date; the AI chose this story because no Listing could leave `draft`)
- **Output used:** `backend/worker/publish.js`, `index.mjs`; Android `ListingPublisher`, `WorkerListingPublisher`, new states in `RoomPricesViewModel` and `RoomPricesFragment`; contract, task file with access table. Branch `feature/e2.2-publish-listing`.
- **How it was tested or checked:** Unit tests written first and seen failing. `npm test`: 681 passed. `worker-smoke.cjs` against the real Security Rules, in Node and in the Cloudflare runtime: passed. Gradle lint, unit tests, checkstyle and build: successful.
- **What the human changed or rejected:** Gathan found that Room prices could still rise above the Unit rent after publication (PR #71). Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review; the editor is Gathan's screen. Not tried on a device and not deployed. The total is checked at publication only.

## 2026-12-23 · Nightly cleanup of closed Households · E7.2 (row 3)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Run Gathan's 6-month cleanup from a Cron Trigger of the Worker, within the free plan.
- **Prompts (exact):**
  > keep continue

  (same prompt as the E5.1 and E2.2 entries of this date)
- **Output used:** `backend/worker/scheduled.js`, `index.mjs`, `wrangler.toml`; fixes in `household-cleanup.js` (redirect mode; encoded IDs; one broken Household no longer blocks the rest); ID pattern in `firestore.rules`. Branch `feature/e7.2-cleanup-cron`.
- **How it was tested or checked:** Unit tests written first and seen failing. The smoke test in the Cloudflare runtime failed with the merged cleanup and passes after the fix. An automated security review of the first commit found the unencoded IDs; both findings were reproduced in failing tests before the fix, and the Rules smoke test now holds an expense named like a path. `npm test`: 694 passed. Request and Cron limits read in the Cloudflare documentation on this date.
- **What the human changed or rejected:** Gathan reviewed the cleanup and found no blocker (PR #72). Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review; it deletes data with a key that bypasses the Security Rules. Not deployed.

## 2026-12-23 · Upload route for chat photos · E5.2 (row 3)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Build the Worker route the chat screen was waiting for and connect the app to it.
- **Prompts (exact):**
  > all agree cintinue

  (after a report that named this route as one of the next items)
- **Output used:** `backend/worker/chat-photos.js`, `index.mjs`, `wrangler.toml` (upload limit), one pattern in `listing-photo.js`; Android `WorkerChatPhotoGateway`, `WorkerApi.postJpeg`, one line in `ChatFragment`. Branch `feature/e5.2-chat-photos`.
- **How it was tested or checked:** Tests written first and seen failing. `npm test`: 709 passed. Refusals tried against the real Security Rules in Node and in the Cloudflare runtime. Gradle lint, unit tests, checkstyle and build: successful. The Cloudinary answer was a fake one.
- **What the human changed or rejected:** Aaron agreed to the proposal. Ary found that chat photos were never deleted; Gathan added the photos that never become a message (PR #73). Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. No real upload was made. Anyone with the full address of a photo can open it.

## 2026-12-23 · Worker route for the contract check · E8.2 (subtask 3)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Take a sample agreement as PDF, run Ilham's `checkContract` on it, save the result and delete it after 30 days.
- **Prompts (exact):**
  > all agree cintinue

  (answer to the proposal to accept PDFs only, no photos)
- **Output used:** `backend/worker/contracts.js`, `contract-pdf.js`, `scheduled.js`, `index.mjs`, `wrangler.toml`; `backend/scripts/build-sample-contracts.cjs` and ten sample PDFs; stricter `contractChecks` rule; one line in `gemini-client.js`. Branch `feature/e8.2-contract-route`.
- **How it was tested or checked:** Tests written first and seen failing. `npm test`: 735 passed. Full emulator smoke with the real Security Rules, in Node and in the Cloudflare runtime: passed. Gemini answers were fake; without a key the route answers `not-configured`.
- **What the human changed or rejected:** Aaron agreed to PDF only; Ary later decided "PDF and photo". Gathan found that a student could write their own result (PR #74). Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. It reads only the team's sample PDFs. The agreement of Ilham and Gathan is reported by Aaron, not recorded elsewhere. PRD FR6.2 is unchanged.

## 2026-12-23 · Photo upload limit and cleanup · E2.1 (subtask 6)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Limit photo uploads and remove photos that no Listing points to.
- **Prompts (exact):**
  > all agree cintinue

  (same prompt as the E5.2 and E8.2 entries of this date)
- **Output used:** `backend/worker/listings.js`, `removePhoto` in `backend/functions/src/listing-photo.js`. Branch `feature/e2.1-upload-limits`.
- **How it was tested or checked:** Tests written first and seen failing. `npm test`: 741 passed. Emulator smoke with the real Security Rules: passed. Cloudinary answers were fake.
- **What the human changed or rejected:** Aaron agreed to the proposal. Gathan found that no retention period was recorded for draft photos; Ary decided 30 days (PR #75). Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review; this does not replace the review that subtask 6 asks for. No real Cloudinary call was made.

## 2026-12-23 · Photos in the contract check · E8.2 (subtask 3)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Accept a photo of a sample agreement as well as a PDF, and connect Ilham's screens to the Worker.
- **Prompts (exact):**
  > do the respective prs so all my parts are finish then give me checklist of all the remaining things i need to do left, then update the repsecitvee jira.. ary: PDF and photo
- **Output used:** `backend/worker/contracts.js`, `WorkerContractCheckRepository`, `ContractPhotoReader`, one line in each of Ilham's two contract fragments, ML Kit text recognition 16.0.1. Branch `feature/e8.2-contract-photo`, which contains the commits of PR #43.
- **How it was tested or checked:** Tests written first and seen failing. ML Kit read tilted pictures of the ten samples on an Android emulator. The first run showed two misreadings that my comparison refused (an accent, and the letter O for a zero); fixed, then all ten were recognised. An automated security review then found that swapped amounts passed and that a huge photo could fill the memory; both fixed with tests. `npm test`: 759 passed. Gradle lint, unit tests, checkstyle and build: passed. Emulator smoke with the real Security Rules, in Node and in the Cloudflare runtime: passed.
- **What the human changed or rejected:** Ary's decision "PDF and photo", reported by Aaron, replaces the PDF-only version. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. No photo from a real camera, no live Gemini call and no run of the whole flow against a Worker. ML Kit adds about 42 MB to the debug APK.

## 2026-12-23 · Report sections and video script · T4.1 (subtask 5), T3.1 (subtask 3)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Rewrite Aaron's drafts, which still described the removed monthly and class-time design.
- **Prompts (exact):** the prompt of the previous entry ("do the respective prs so all my parts are finish ...").
- **Output used:** `docs/team/aaron/report-drafts.md`. Branch `feature/t4.1-aaron-drafts`.
- **How it was tested or checked:** Word counts by script (limits 350 and 400). Two claims were wrong when compared with the code (which jobs use the server key, where photo location data is removed) and were corrected.
- **What the human changed or rejected:** No change by Aaron is recorded. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** AI-written draft. Aaron must rewrite it in their own words before the report uses it. The deployment and measured performance are missing.

## 2026-12-23 · Nightly deletion of unit evaluations · E9.1 (row 1, Aaron's hand-over)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Run Gathan's 90-day rule for unit evaluations in the nightly Worker job, and settle the conflict between PR #52 and PR #72.
- **Prompts (exact):**
  > continue
- **Output used:** `cleanupUnitEvaluations` in `backend/worker/scheduled.js`, tests, emulator smoke. Branch `feature/e9.1-evaluation-cleanup`, which contains the commit of PR #52.
- **How it was tested or checked:** Tests written first and seen failing. `npm test`, the emulator smoke with the real Security Rules (Node and Cloudflare runtime) and the Android checks: passed.
- **What the human changed or rejected:** Gathan found that an Evaluation could be deleted while a Group picks it (PR #78). Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review, also by Gathan, whose cleanup code and its tests are replaced. Not deployed.

## 2026-12-23 · First deployment of the Worker · E0.2 (subtasks 2 and 5)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Deploy `jiran-api` on the free plan with the nightly cleanup paused, install the live app on an emulator, and check the live setup.
- **Prompts (exact, main ones; the full list is in the chat):**
  > continue and set up my cloudfare PLS PLS PLS FAST

  > all working if not working fish and what else would be left for me to do?
- **Output used:** the live Worker, `crons = []` in `wrangler.toml` (PR #78), the missing Notifications index in `firestore.indexes.json`, E0.2 and the report draft. Branch `feature/e0.2-live-setup`.
- **How it was tested or checked:** The live Worker answers 401 without a token. The index was found by comparing the app's queries with the index file; the emulators do not report a missing index.
- **What the human changed or rejected:** Aaron asked for the paused schedule before the deployment, added the openrouteservice key and reported that the app works. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** The live route store was still empty after Aaron's test, so a live commute is not verified. The indexes were deployed later the same day.

## 2026-12-23 · Notice when the LRT timetable has ended · E3.3

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Refresh the rail timetable, which ends on 31 Dec 2026. The official archive has no later dates, so the app now explains why the LRT is missing instead.
- **Prompts (exact):**
  > just keep going yes, gemini key ok to paste no one care

  > yes update all make sure you're all done for my part excluding the video that can be done for later
- **Output used:** `railEnded` in `backend/functions/src/transit-planner.js`, tests, E3.3, E0.2, the coverage check and `api-contracts.md`. Branch `feature/e3.3-lrt-notice`.
- **How it was tested or checked:** Tests written first; the two that need the notice were seen failing. A rebuild from today's official files gave the same `transit-um.json`. With the real data the notice appears on 4 and 11 Jan 2027 and not on 28 and 31 Dec 2026. `npm test`: 767 passed. Emulator smoke with the real Security Rules, in Node and in the Cloudflare runtime, and the Worker dry run: passed. The Android code is unchanged and its checks were left to CI.
- **What the human changed or rejected:** No change by Aaron is recorded. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. Not deployed. The notice was not seen on a phone screen.

## 2026-12-23 · Server route that writes the Matches · E6.2 (subtask 4)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Nothing on the server wrote `matches`, so the live Match list was always empty. Add the route, the app's call and the tests.
- **Prompts (exact):** the prompt of the previous entry ("yes update all make sure you're all done for my part ...").
- **Output used:** `backend/worker/matches.js`, `backend/functions/config/match-weights.json`, `MatchScores.java`, small changes in the two Match repositories, `MatchQuestionsViewModel` and `MatchFragment` (Ary's screens). Branch `feature/e6.2-match-writer`.
- **How it was tested or checked:** Server tests written first and seen failing; the Android tests (7) were written together with the code. Emulator smoke with the real Security Rules, in Node and in the Cloudflare runtime: only the two students read a Match, the answers stay private, a request survives a new score. `npm test`, Gradle lint, unit tests, checkstyle and build: passed.
- **What the human changed or rejected:** Gathan asked whether the smoking and pets labels reveal an answer; Ary decided to keep them (PR #81). Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. An automated security review found that an ended Match still received new scores (fixed with tests) and that the stored breakdown let a student infer answers of the other one (now levels instead of numbers; Ary's Match profile shows a word instead of a percentage and a bar). It needs the server key, which is on hold. The weights are placeholders. In a laptop measurement 100 new Matches took about 12 to 14 ms, above the 10 ms of the free plan; the CPU time on Cloudflare is not verified. Not tried on a phone.

## 2026-12-23 · Second deployment and review comments · E0.2, E8.2, E5.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Deploy the code of PR #81 to `jiran-api`, and answer Ary's comments on PR #76 and PR #73.
- **Prompts (exact):**
  > yes just do everything cause they already review it make sure im done for all my parts already boi
- **Output used:** the live Worker; `ContractUploadFragment` on `feature/e8.2-contract-photo`; the open retention point in E5.2 on `feature/e5.2-chat-photos`.
- **How it was tested or checked:** Live: all nine routes answer 401 without a token and refuse a fake one; the cleanup schedule is still off. Android checks passed for the photo fix.
- **What the human changed or rejected:** Aaron approved the deployment. Ary found both points in review. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** No signed-in request was made to the live Worker. The photo fix was not tried on a phone. The deletion of old chats and their photos is not built.

## 2026-12-23 · Deletion of old chats and their photos · E5.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Answer Ary's review of PR #73: chat photos stayed on Cloudinary forever.
- **Prompts (exact):**
  > yes all my suggestion better and all the comment fix it all and fix server key yes add the firebase_service_Account properly take control of my p
- **Output used:** `backend/worker/chat-cleanup.js`, `scheduled.js`, `chat-photos.js`, one line in `firestore.rules`, tests, E5.2, `schema.md`. Branch `feature/e5.2-chat-retention`.
- **How it was tested or checked:** Tests written first and seen failing. `npm test` and the emulator smoke (Node and Cloudflare runtime): passed.
- **What the human changed or rejected:** Aaron asked for all review comments to be fixed. Ary confirmed that the 30 days count from the end of the Connection (PR #82). Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. An automated security review found that a photo of another chat could be deleted, that one failing chat blocked the rest and that a second "end" restarted the 30 days; all three fixed with tests. The rule is not deployed. The schedule is paused. Cloudinary is replaced by a fake in the tests; no real photo was deleted.

## 2026-12-24 · Third deployment and review fixes for the chat deletion · E0.2, E5.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Deploy the code of PR #82 to `jiran-api` (23 Dec), then fix what the reviews of PR #82 found.
- **Prompts (exact):** "yes", to the AI's question whether to deploy PR #82 once with the nightly deletion off. On 24 Dec Aaron pasted the transcript of that stopped session, without a new instruction, and the AI continued from it.
- **Output used:** the live Worker (commit `0674684`); `backend/worker/chat-cleanup.js`, one line in `firestore.rules`, tests, E0.2, E5.2. Branch `feature/e5.2-chat-retention`.
- **How it was tested or checked:** Tests written first and seen failing. `npm test` (801), `npm run check`, the emulator smoke (Node and Cloudflare runtime) and a Wrangler dry run: passed. Live: the nine POST routes answer 401 without a token. With a fake token five answer 401 or 403; the other four (`/commute`, `/commute/cards`, `/transit-route`, `/connections`) refused the empty test body first (400), so their live token check is not verified.
- **What the human changed or rejected:** Aaron approved the deployment. Gathan found that a Connection could end without `endedAt`; Ary found that a failed chat was not reported when the run stopped at its request limit. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. These fixes are not deployed, and neither is the rule. An automated security review also found that a full page of photos made one very long request to Cloudinary; it now sends at most 50 photos at a time. No signed-in request was made to the live Worker, and no real photo was deleted.

## 2026-12-24 · Review fixes and the server key · E3.4, E0.6, E2.2, E5.2, E8.2, E9.1, E2.1, E0.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Fix the open review comments of Gathan and Ary on Aaron's pull requests, and save the server key in Cloudflare.
- **Prompts (exact):**
  > yes and the reviews from gathan are all ok and ary, they decided that claude should be the final decider, then for merging, leave it upt to ary, keep fixing til all my part finished
  >
  > for the server key you can do it yourself pls take control of my pc for it

  Then the folder of the key file: "it's in C:\Users\...\Downloads\Year Two\" (user name left out).
- **Output used:** E3.4 travel times only for the filter (#59); E0.6 agreed AI formats (#62); E2.2 Rules that keep the Room total under the rent (#71); E5.2 a tag on chat photos (#82); E8.2 results written only by the server; E9.1 Evaluation and Group race; E2.1 photos of old drafts (branches `feature/e8.2-server-results`, `feature/e9.1-cleanup-race`, `feature/e2.1-draft-photos`).
- **How it was tested or checked:** Tests written first and seen failing, except the documents. The Evaluation race was reproduced on the emulator before the fix. `npm test` (809), `npm run check` and the emulator smoke (Node and Cloudflare runtime): passed. Android lint, unit tests (356), checkstyle and build for #59: passed.
- **What the human changed or rejected:** Aaron made the service account and its key. The review points are from Gathan and Ary; Ary decided the 30 days for draft photos, the AI formats and the travel time on the card. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. The AI first saved the key in a new, wrong Worker (`jiran-listings-production`), because an older branch names the Worker differently; it saved the key in `jiran-api` and deleted that Worker about a minute later. The new Rules, index and Worker code are not deployed and the nightly job is paused. Cloudinary is a fake in the tests. No signed-in request was made to the live Worker.

## 2026-12-24 · Fill in the AI log and the task records · E0.2, E3.4, E4.4, E6.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Fill in the open fields of this log and bring Aaron's task records up to date.
- **Prompts (exact):**
  > Fill in my AI log, update my jira respectively. then i should be done for my part individually
- **Output used:** "What the human changed or rejected" in the entries above, from Aaron's recorded prompts, the task files and the comments on the pull requests; `TASK.md`, E4.4 and E6.2. Branch `feature/e2.1-draft-photos`.
- **How it was tested or checked:** Each filled field was compared with its prompt, task file or pull request comment. Documents only, no code changed.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** The AI did not fill in what Aaron understands. "No change by Aaron is recorded" does not mean that Aaron changed nothing. The online task board was not reachable, so it was not updated.

## 2026-12-24 · Fourth deployment and removal of the key file · E0.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Deploy the server code and the Listing index of PR #97 with the nightly deletion off, delete the local key file, and prepare a prompt for the task board and study notes for Aaron.
- **Prompts (exact):**
  > in the calude there is connector connected properly pls do it and disperse my hours respecitvely f
  >
  > you answer all of them too humanize dform or if you really cant connect prepare the prompt for it ill connect to my chatbot in claude as its connected to it properly

  > yes do the best possible production descisions
- **Output used:** the live Worker (commit `0211110`, version `8ca52c85`), three live indexes, E0.2, `TASK.md`. The prompt and the study notes were given in the chat only.
- **How it was tested or checked:** Wrangler dry run before the deployment. Live: all nine POST routes refuse a request without a token (401) and with a fake one (401 or 403); all seven secrets are still set.
- **What the human changed or rejected:** Aaron approved the deployment and the deletion of the key file. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** No signed-in request was made. The Security Rules are not deployed and wait for Gathan's review. The AI did not divide Aaron's hours over tasks, because only Aaron knows them, and did not enter its study notes as Aaron's understanding.

## 2026-12-24 · Security Rules live and one merged branch · E0.2, E2.2, E9.1

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Deploy the Security Rules after Gathan's approval. The live project still had the prototype Rules, which refuse every product collection.
- **Prompts (exact):**
  > gathan approved everything
- **Output used:** branch `feature/e0.2-live-rules`: PR #97, #59, #62, #71, #73, #76 and `main` merged, with the conflicts resolved; the live Rules (commit `bd52665`).
- **How it was tested or checked:** `npm test` (818), `npm run check`, the load fixture test, the emulator smoke (766 denied, 295 allowed; Node and Cloudflare runtime) and the Android lint, unit tests, checkstyle and build: passed. The first emulator runs stopped because the Functions emulator started too slowly; the run with a longer start limit passed. The live Rules were read back and equal the tested file; anonymous reads get 403.
- **What the human changed or rejected:** Aaron reported Gathan's approval. Other changes: TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. Gathan's approval is not recorded on GitHub. For Groups the AI combined Gathan's rule that only the creator changes the members (`main`) with the Evaluation check of PR #96; Gathan has not seen that combination. No signed-in request was made to the live project. The nightly deletion is still off.

## 2026-12-25 · Commute from the student's own Unit · E7.3 (subtask 3), FR4.3

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Build the server routes for "Getting to [faculty]" in the Unit tab, connect the app to them, and test both.
- **Prompts (exact):** Aaron pasted an earlier AI answer that listed the open work, without words of their own. The part acted on:
  > **To build: the commute guide in the Unit tab (E7.3)**
  > Ary's "Getting to [faculty]" screen is finished, but the live app shows "not available yet". It's waiting on your server route, which has to:
  > - check that the student belongs to the Household
  > - find the area and faculty itself
  > - return the commute options and the public transport route

  > Want me to write the Unit tab commute route and its tests here, for you to review before anything goes to GitHub?

  > continue and do the next pass make a PR
- **Output used:** `backend/worker/commute.js`, `CommuteApi`, `WorkerUnitCommuteGateway`, `WorkerTransitRouteGateway`, `UnitFragment`, their tests, `worker-smoke.cjs`, the API contract and E7.3. Branch `feature/e7.3-unit-commute-route` and its pull request.
- **How it was tested or checked:** The new unit tests were seen to fail first. Then passed: backend `npx jest` (1,009 tests), `worker-smoke.cjs` on the emulators in Node and in the Cloudflare runtime (29 kinds of refused request), and Android `lintDebug testDebugUnitTest checkstyleMain assembleDebug` (558 unit tests).
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. Not deployed, and not tried on a device or with a signed-in student. The routing provider is a fake in the tests. Real Households have no area or Listing yet, so the live screen cannot show an estimate until the app saves one.

## 2026-12-28 · Rules and Worker deployed from main · E0.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Deploy the Security Rules and `jiran-api` from `main` after PR #121 and #122 were merged.
- **Prompts (exact):** Aaron first pasted the group chat with Ary's deployment steps, without words of their own (27 Dec 2026). Then:
  > Hi Aaron! #121 and #122 are merged, so you can deploy now. Please pull the latest main (commit 4b26f8e) and deploy the Firestore Rules and the Worker from it. Tell me when it is done, because Aly's live test is waiting for it. Thanks!
- **Output used:** the live Rules and the live Worker (commit `4b26f8e`, version `43401f55`), E0.2, `TASK.md`. On 27 Dec the AI did not deploy, because PR #121 still had open fixes for the Rules and the Worker.
- **How it was tested or checked:** CI green on `4b26f8e`; `npm test` (1,117 passed); dry runs of both. The first Rules deployment failed on a network request before publishing; the second passed. Live: 20 POST routes refuse a request without a token (401) and with a fake one (400, 401 or 403); anonymous reads of four collections get 403.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** No signed-in request was made. Push delivery, the FCM permission of `jiran-worker` and the first hourly reminder run are not verified. The emulator suite was not run locally for this deployment. The nightly cleanup is still paused.

## 2026-12-28 · Retest of the deployed version for Aly · T2.1

- **Human owner:** Aaron (the task is Aly's).
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Rerun Aly's test plan on the deployed commit and write the steps of the live test.
- **Prompts (exact):**
  > any other improvements to do?
  > do alys work he dont know how to do
  > OK PUSH THAT TOO IF NEEDED
- **Output used:** `docs/team/aly/evidence/2026-12-28/README.md`, new rows in `test-runs.csv`, T2.1 and the test plan link. No product code was changed.
- **How it was tested or checked:** Android lint, Checkstyle, 573 unit tests and builds; 43 device tests passed and 3 skipped on an Android 17 virtual device; Rules, privacy and six AI checks on local emulators. Two device test classes crashed once under low memory and passed when repeated; the cause was not found.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Aly has not reviewed the results. No signed-in live test, no real phone, no load test and no usability test. Survey, interview and usability results were not produced by AI.

## 2026-12-28 · Two-student walk-through on the local server · T2.1

- **Human owner:** Aaron (the task is Aly's).
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Take over the live test, write the message for the team and estimate the progress of the project.
- **Prompts (exact):**
  > DO THAT PART AS WELL, YOU TAKE FULL CONTROL, THEN PASS MESSAGE, WHAT PERCENT IS THIS PROJECT FINISHED?
- **Output used:** the walk-through section in `docs/team/aly/evidence/2026-12-28/README.md`, and two corrections of the earlier entry of this day (phone sharing inside a Household, and which events send a push). The script is not in the repository.
- **How it was tested or checked:** local emulators and a local Worker on `4b26f8e`: 37 checks passed; 8 did not, because the local server has no photo, routing or AI keys.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Live run:** Aaron then approved one exact command, which added two fictional accounts to `jiran-mad` and ran the same script: 42 checks passed and 4 commute checks failed. The test data and accounts were deleted afterwards; one test image stays in Cloudinary.
- **Limits:** The screens, sign-up, the verification email and a real phone were not part of it. The progress figure is an estimate from the statuses in `TASK.md`.

## 2026-12-28 · New address of openrouteservice · E3.3, FR4.1

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Fix the live commute routes, which all answered 503 in the live walk-through (T2.1).
- **Prompts (exact):** no separate prompt; the AI found the fault while it ran the live test that Aaron asked for and approved.
- **Output used:** `backend/functions/src/ors-client.js` (one address), its test, E3.3. Branch `feature/e3.3-routing-address`.
- **How it was tested or checked:** The old address answers 410 and names the new one; the new address answers 401 without a key. The changed test failed first, then passed; full `npm test` and `npm run check` passed.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. Not deployed. Not verified that the team's key works on the new address.

## 2026-12-28 · Cheaper public transport planning · E3.3, FR4.1

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Reduce the server time of the commute routes; the live `/commute` used 11 ms and the free plan allows 10 ms.
- **Prompts (exact):**
  > CONTINUE MAKE SURE TO FINISH EVERYTHING I CAN FOR MY PART, BUT /PLAN first

  The AI wrote a plan for all of Aaron's open work; Aaron approved it. This entry is one step of it.
- **Output used:** `indexFeeds` in `transit-planner.js`, lazy ride details in `gtfs-journey.js`, one line in `backend/worker/commute.js`, two tests, E3.3. Branch `feature/e3.3-planner-index`.
- **How it was tested or checked:** The two new tests failed first. 510 planned trips give the same result before and after. `npm test` (1,119 passed), `npm run check`, the emulator and Worker smoke tests in Node and in the Cloudflare runtime, and a deployment dry run passed. Timing: interleaved local runs, warm median about 11 ms before and 6 ms after.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review (core logic). Not deployed, so the time on Cloudflare is not verified. The first plan of a fresh process is still slow on the development PC (20 ms or more).

## 2026-12-28 · From survey ranking to Match weights · E6.2, FR3.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Prepare the calculation that turns survey question F2 into the seven Match weights (assumption #9).
- **Prompts (exact):**
  > CONTINUE MAKE SURE TO FINISH EVERYTHING I CAN FOR MY PART, BUT /PLAN first

  The AI wrote a plan for all of Aaron's open work; Aaron approved it. This entry is one step of it.
- **Output used:** `backend/scripts/match-weights.cjs`, `backend/functions/test/match-weights.test.js`, E6.2, assumption #9, the E6.2 row of `TASK.md`. Branch `feature/e6.2-survey-weights`.
- **How it was tested or checked:** The test failed first (no script), then 12 of 12 passed; full `npm test` passed.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** The points method (5 for first place down to 1 for fifth) is an AI proposal that Aaron and Aly have not approved. No survey answers were available, so `synthetic-v1` is unchanged.

## 2026-12-28 · Fare sources · T1.3, FR4.1

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Look for official sources for the open fares (assumptions #3 to #5).
- **Prompts (exact):**
  > CONTINUE MAKE SURE TO FINISH EVERYTHING I CAN FOR MY PART, BUT /PLAN first

  The AI wrote a plan for all of Aaron's open work; Aaron approved it. This entry is one step of it.
- **Output used:** source text of the feeder bus fare in `commute-assumptions.json` (the value is unchanged), `docs/research/commute-input-evidence.md`, assumptions #3 and #5, T1.3, E3.3. Branch `feature/t1.3-fares`.
- **How it was tested or checked:** The operator's FAQ, bus and LRT pages, two manufacturer pages and the government fuel price file were opened on 28 Dec 2026; values that only appeared in search results were not used. `npm test` passed.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** No fare was found for LRT or city bus trips, and no fuel use, toll or e-hailing value. The e-hailing sheet is empty on purpose; people fill it in. Needs human review.

## 2026-12-28 · Server documents match the live server · E0.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Correct documents that still called live routes "not deployed", and write a deployment checklist and the review request for the nightly cleanup.
- **Prompts (exact):**
  > CONTINUE MAKE SURE TO FINISH EVERYTHING I CAN FOR MY PART, BUT /PLAN first

  The AI wrote a plan for all of Aaron's open work; Aaron approved it. This entry is one step of it.
- **Output used:** `docs/engineering/api-contracts.md`, `backend/worker/README.md`, E0.2, E3.5, E8.2, three rows of `TASK.md`, `docs/team/aaron/README.md`, `handoff.md`, the timetable note. No code changed. Branch `feature/e0.2-server-docs`.
- **How it was tested or checked:** Each route was compared with `backend/worker/index.mjs` and with the saved results of the live run of 28 Dec 2026. The official rail timetable was downloaded again and is unchanged.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. The nightly cleanup stays paused; Gathan has not reviewed it.

## 2026-12-28 · Report sections 3 and 4, video script · T4.1, T3.1

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Correct Aaron's report drafts after the live test and add a shot list for the technical segment.
- **Prompts (exact):**
  > CONTINUE MAKE SURE TO FINISH EVERYTHING I CAN FOR MY PART, BUT /PLAN first

  The AI wrote a plan for all of Aaron's open work; Aaron approved it. This entry is one step of it.
- **Output used:** `docs/team/aaron/report-drafts.md`, one line each in T4.1 and T3.1. Branch `feature/t4.1-aaron-sections`.
- **How it was tested or checked:** Each changed claim was compared with the code, `wrangler.toml`, the test output and the live results of 28 Dec 2026. The drafts said that expired data is already deleted every night; that was wrong, the job is paused. Word counts stay within 350 and 400.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** AI-written draft: Aaron must rewrite it in their own words and be able to explain it. The script was not rehearsed or recorded.

## 2026-12-28 · Commute works on the live server · E0.2, E3.4, E4.4

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Deploy merged main twice, try the commute routes with a test student, and record the result.
- **Prompts (exact):**
  > continue for all but if im really done iwth all my parts tell me, if there's missign work that hasn't been done for my group, do it if my group is slow. let me take over

- **Output used:** Statuses and results in E0.2, E3.3, E3.4, E4.2, E4.4, `TASK.md`, `backend/worker/README.md`, the evidence of 28 Dec 2026, `docs/team/aaron/`. No code changed. Branch `feature/e0.2-live-commute`.
- **How it was tested or checked:** 14 of 14 live checks passed, and 20 of 20 when repeated on the current version; 21 routes refuse missing and fake tokens; the test student and documents were deleted.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs human review. CPU times are single readings; three first requests used 15 to 16 ms, above the free 10 ms, and none was refused.

## 2026-12-28 · The app reads the Household server's answers · E7.2 (Gathan's and Dafi's story)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Fix a bug found while taking over open work: the app lost the Household ID and the new invite code from every server answer. Correct the E5.3 and E7.2 status texts.
- **Prompts (exact):**
  > continue for all but if im really done iwth all my parts tell me, if there's missign work that hasn't been done for my group, do it if my group is slow. let me take over

- **Output used:** `WorkerHouseholdGateway.java`, `WorkerHouseholdGatewayTest.java`, E5.3, E7.2, `TASK.md`. Branch `feature/e7.2-household-answers`.
- **How it was tested or checked:** The new test failed before the fix (2 of 2) and passes after it. `lintDebug testDebugUnitTest checkstyleMain assembleDebug` passed.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs review by Gathan or Dafi, whose story this is. Joining and renewing on the live server are `not verified`.

## 2026-12-28 · Groups work on the server, not only with sample data · E9.2 (Ary's and Gathan's story)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Take over the open part of E9.2: connect the Group screens to `POST /groups` and to the `groups` documents.
- **Prompts (exact):**
  > continue for all but if im really done iwth all my parts tell me, if there's missign work that hasn't been done for my group, do it if my group is slow. let me take over

- **Output used:** `FirestoreGroupRepository`, `GroupData`, `GroupStore`, changes in `WorkerApi`, `GroupRepository`, `GroupViewModel`, two Group screens, the live `GroupSource`, texts, tests, `group-fixture.cjs`, E9.2, `TASK.md`. Branch `feature/e9.2-groups-live`.
- **How it was tested or checked:** 15 new unit tests; `lintDebug testDebugUnitTest checkstyleMain assembleDebug` passed; `GroupPersistenceTest` with two fictional students passed on an Android emulator against the real Rules and Group route. Its first run failed on a wrong expected name in the test, which was corrected. An automated security review then found that an Evaluation stayed open to the Group after its owner left or chose another Unit; fixed, and added to the device test, which passed again.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs review by Ary and Gathan. Not tried on the live server or on a real phone, and the new button was not checked by eye.

## 2026-12-28 · A Household can choose its area · E7.3 (Dafi's and Ary's story)

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Take over the open part of E7.3. The edit form and Room prices turned out to be built already; the missing part was the area, without which the travel guide of a Household made in the app could never work.
- **Prompts (exact):**
  > continue

- **Output used:** "Area" row and list in Household settings, `UnitViewModel`, `UnitDataSource`, `FirestoreHouseholdRepository`, sample data, tests, `household-rules-smoke.cjs`, E7.3. Branch `feature/e7.3-edit-expense`.
- **How it was tested or checked:** 3 new unit tests (593 in total, 0 failed); `lintDebug testDebugUnitTest checkstyleMain assembleDebug` passed; Rules check on the emulators passed (82 allowed, 162 denied); `HouseholdFlowTest` 6 of 6 on an Android emulator. Its first run was killed because the emulator was still starting; the second run passed. Create, choose the area and see it saved: walked through in the sample app.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Needs review by Dafi and Ary. The row is not drawn in Figma. Not tried on the live server or on a real phone.

## 2026-12-28 · Match weights from the survey, counted without an order · E6.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Replace the ranking points with choice counts, because the survey recorded no order, and put the result in the config.
- **Prompts (exact):**
  > Thanks Aaron! I've attached the anonymized survey responses from 38 UM students.
  >
  > One thing to clarify, our actual survey asked students to pick their top 3 preferences without ranking them. So I suggest using selection frequency instead of ranking points to calculate the Match weights. Let me know if you agree.
  >
  > (message from Aly, pasted by Aaron with two files: the choices and a readme)

- **Output used:** `match-weights.cjs`, `match-weights.json` (`survey-2026-12`), tests, assumption #9, E6.2, T1.3, `SURVEY.md`, `api-contracts.md`, `TASK.md`. Branch `feature/e6.2-survey-frequency`. The answers themselves are not in the repository.
- **How it was tested or checked:** Aly's counts were recounted from the 38 lines and agree. The new config test failed before the weights were changed. npm test: 1131 passed; npm run check passed.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Aaron and Aly still have to approve the method. The survey did not offer noise, cooking or pets, so the AI proposed keeping their placeholder weights. 12 of 38 students chose more than three. Not deployed.

## 2026-12-28 · E-hailing fare estimate from open sources · T1.3, E3.3

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Replace the unknown e-hailing fare by an estimate from published rates, for the ten routes of the team sheet and in the app's formula.
- **Prompts (exact):**
  > Hey guys! For T1.3, Aaron needs us to collect Grab fare estimates for 10 routes to UM. [message from Aly with the route assignments, pasted by Aaron]
  >
  > just make estimates based on opensource

- **Output used:** `commute-pricing.js` (rate per minute and minimum fare), `commute-service.js`, `commute-assumptions.json`, tests, assumption #3, `commute-input-evidence.md`, T1.3, E3.3, `api-contracts.md`, `report-drafts.md`. Branch `feature/t1.3-e-hailing-estimate`.
- **How it was tested or checked:** The two new tests failed before the change. npm test: 1133 passed; npm run check and a Worker dry run passed. The rates were read in two news articles; distances and times come from OpenStreetMap data.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Not Grab prices. The rates are from January 2023 and may have changed; one worked example in the article does not follow from them. No surge, tolls or traffic. The team's sheet was not filled in by AI. Not deployed.

## 2026-12-28 · The routing service's terms and credit line · E0.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Settle the open openrouteservice question: daily limits, caching and the required credit line.
- **Prompts (exact):**
  > do all of the now c ode wise, take conrtol of my pc here: [pasted: the list of small account checks]

- **Output used:** `ors-client.js`, `transit-planner.js` (credit line), `ors-client.test.js`, `free-plan-limits-2026-12-23.md`, E0.2, E3.4, assumption #11, `TASK.md`. Branch `feature/e0.2-routing-terms`.
- **How it was tested or checked:** The terms, plans and FAQ pages were read in a headless browser without a login. npm test passed.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Which plan Aaron's account has was not looked up. The messaging permission in Google Cloud and the test image in Cloudinary still need Aaron.

## 2026-12-28 · Survey limits and Aly's approval of the weights · E6.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Add the limitation Aly asked for and record that Aly approved the method.
- **Prompts (exact):**
  > Hi Aaron and Ary! I've reviewed PR #134 and verified the calculation against our 38 anonymized survey responses. The weights match, add up to 100%, and all 35 relevant tests passed.
  >
  > I'm happy with counting each selection once and keeping the previous weights for noise, cooking and pets.
  >
  > One small note for the documentation, only 22 of 38 respondents selected exactly three options, so we should mention that limitation.
  >
  > As for gender, I suggest keeping it outside the compatibility score for now and considering it separately as an optional preference.
  >
  > I'm happy to approve #134 from the survey and QA side. We'll also continue collecting real Grab prices to validate the current estimates. Thanks!
  >
  > (message from Aly, pasted by Aaron)

- **Output used:** E6.2, assumption #9. Commit on `feature/e6.2-survey-frequency`, merged into the two branches after it.
- **How it was tested or checked:** Documents only. The counts (22 exactly three, 4 two, 12 more) were recounted from the 38 answers earlier the same day.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** Aaron's own approval comes with the PR.

## 2026-12-28 · The server may send notifications · E0.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Guide Aaron through checking and correcting the messaging permission of jiran-worker in Google Cloud.
- **Prompts (exact):**
  > what to do how to check google cloud specific instructions
  >
  > i added already
  >
  > ok fixed already
  >
  > (each with a screenshot)

- **Output used:** E0.2, `TASK.md`, `docs/team/aaron/README.md`. Aaron made the change in the console.
- **How it was tested or checked:** Read from Aaron's screenshots: first only Cloud Datastore User, then a deprecated role with a similar name, then Firebase Cloud Messaging API Admin.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** No notification was sent. Arrival on a real phone is not verified.

## 2026-12-29 · Deploy the Group Household and the shared Evaluation · E0.2

- **Human owner:** Aaron.
- **AI tool and model:** Claude Code (Claude Opus 5.6).
- **Task:** Deploy the Security Rules and then the Worker from `main` after PRs #137 and #138.
- **Prompts (exact):**
  > Untuk Aaron:
  >
  > #137 and #138 are merged and CI on main is green (commit 09d01b3). Please deploy the Firestore Rules first, then the Worker. The order matters: with the old Rules, a Household started from a Group can't be edited or closed.

- **Output used:** Live Rules and Worker version `6aae2795` of commit `09d01b3`; E0.2, `TASK.md`, `docs/engineering/api-contracts.md`.
- **How it was tested or checked:** On an export of the commit: `npm test` (43 suites, 1,156 tests passed), `npm run check`, both dry runs. After it: 22 routes refuse a missing and a fake token, anonymous reads of five collections get 403.
- **What the human changed or rejected:** TODO (owner).
- **What the human understands and can explain:** TODO (owner).
- **Limits:** No signed-in student has tried the new route live, so creating, editing and closing a Household from a Group is not verified there.
