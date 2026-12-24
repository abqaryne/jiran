# Architecture Decision Records

Append-only log of decisions for Jiran that are hard to reverse or would surprise a future reader. Each entry records the
context, the decision and the consequences, not only the outcome, so the team can tell whether the reasoning still holds.

Add a new entry at the bottom with the next number. Never edit or delete the decision of a past entry. If it is replaced,
add a new entry and mark the old one `Superseded` with a link forward. Task files in `TASKS/` cite these numbers.

Status values: `Proposed`, `Accepted`, `Superseded`, `Deprecated`.

Template:

```
## ADR-000X: <short title>

- **Status:** Accepted
- **Date:** YYYY-MM-DD
- **Decided by:** name

### Context
What prompted this decision and what constraints applied.

### Decision
What was decided.

### Consequences
What this makes easier or harder, and which alternatives lost and why.
```

---

## ADR-0001: Native Android in Java; server code in JavaScript

- **Status:** Accepted
- **Date:** 2026-10-25
- **Decided by:** Ary, with the team

### Context
The first plan used another mobile stack. The course asks for a mobile application and the team's Android work is graded on
the code the members can explain.

### Decision
The app is native Android in Java with XML layouts and Material Components (MVVM). Server code is JavaScript (Node.js). No
Kotlin app code, Flutter or new backend.

### Consequences
Firebase does not support Java for server functions, so Aaron and Ilham write server code in JavaScript with Jest tests. The
rest of the app stays Java with JUnit tests. Stories E1 to E10 follow this stack.

## ADR-0002: The free plan only

- **Status:** Accepted
- **Date:** 2026-10-27
- **Decided by:** Ary (user confirmation of the budget)

### Context
The team has no budget. The first design used paid Google services (Routes API, Cloud Functions, Firebase Storage).

### Decision
Free plans only, with no billing account, upgrade or billable provider. Firebase Auth and Firestore stay on Spark. The
server is a Cloudflare Worker on the free plan. Routing uses openrouteservice and the Prasarana GTFS timetables; the map is
MapLibre; photos are URLs from a free host.

### Consequences
No live traffic data, so peak times are an assumption (E4.4). Firestore triggers are not available, so deletion and expiry
jobs need the Worker or a check on read (E2.3, E7.2). Evidence is in `docs/research/no-billing-production.md`,
`docs/research/maps-readiness.md` and `docs/research/free-transit-evidence.md`.

## ADR-0003: Money is stored as integer sen

- **Status:** Accepted
- **Date:** 2026-10-27
- **Decided by:** team (Aaron, Gathan)

### Context
Room price splits, expense balances and budget comparisons must never create or lose money through floating-point rounding.

### Decision
Every amount is a safe integer in sen (45000 = RM450.00). Field names end in `Sen` (`totalRentSen`, `roomPriceSen`,
`utilitiesShareSen`). Percentages and weights that need fractions are integer basis points (10000 = 100%).

### Consequences
Screens format sen as ringgit. Rounding rules are written once per calculation (half-up for fares and scores, remainder to the
master room for price splits) and tested with fixed inputs.

## ADR-0004: The match score is computed by code, never by the AI

- **Status:** Accepted
- **Date:** 2026-10-27
- **Decided by:** Ary, Aaron

### Context
The course allows AI only where rules cannot do the job, and a score has to be transparent and testable. A score the AI can
change cannot be defended.

### Decision
`rankMatches` in `backend/functions/src/match.js` computes the score from seven factors with explicit versioned weights. The AI
only writes the reasons, with a rule-based fallback. The same holds for CO₂ and every commute figure.

### Consequences
Results are deterministic for identical inputs and unit-tested. Every AI output carries an AI-generated label and a fallback.
AI features each need a justification and an evaluation on sample data (E8.5).

## ADR-0005: The contract check is private

- **Status:** Accepted
- **Date:** 2026-10-27
- **Decided by:** Ary

### Context
A tenancy agreement is confidential. Showing a check on a Listing would reveal who is renting what to the public.

### Decision
The contract check never appears on a Listing, Room card or room details page. It opens only from a chat attachment (the Host
shares the agreement privately) or from the student's own Profile, and its result is visible only to the uploader.

### Consequences
E8.3 depends on the chat (E5.2). A conflict is open: the schema says the file is processed in memory and not retained, while
the PRD says uploads are deleted after 30 days.

## ADR-0006: Only UM student email addresses may register

- **Status:** Accepted
- **Date:** 2026-10-30
- **Decided by:** Ary

### Context
On 29 Oct 2026 the team tried the opposite rule: any email could register and a UM email earned a "UM verified" badge needed
to post a Listing, so first-year students without a UM email could join. Ary reversed it the next day: every account should be
a verified UM student, because housing scams are the main trust risk.

### Decision
Sign-up accepts only `siswa.um.edu.my`, confirmed through an email verification link. Staff mail (`um.edu.my`) is not
accepted because Jiran is for students. Security Rules apply the same baseline: a verified email on that exact domain.

### Consequences
First-year students without Siswa Mail cannot join until they have it (PRD open question 9). Postgraduate students may have
another domain, which is unconfirmed. Replaces the 29 Oct open sign-up (`a719dec`, reverted in `3b4c331`). Code: `UmEmailPolicy`.

## ADR-0007: A `connections` document is the proof of a Connection

- **Status:** Accepted (31 Oct 2026)
- **Date:** 2026-10-30, updated 2026-10-31
- **Decided by:** Ary (review of Gathan's schema, PR #8; on 31 Oct 2026 Ary chose that the Worker creates the document). Aaron owns the Worker and has not confirmed: not recorded

### Context
Security Rules cannot run queries. They can only `get()` documents on paths built from the request or the document. Contact
details, the phone number and chat must open only when two people are connected.

### Decision
One document `connections/{pairId}` per pair, where `pairId` is the two Auth UIDs sorted and joined by `_`. A Host accepting a
listing request, or two students both accepting a match, produces it. Rules read it to open `contact`, `phone` and chat.

Only the Worker creates a `connections` document, with admin access, after it checks that the Host accepted the listing request, or
that both `statusA` and `statusB` of the match are accepted. Security Rules deny the app create and delete on `connections`.

### Consequences
Chat retention is counted from `connections.endedAt`. Firestore triggers are not on the free plan, so the accept action calls a
Worker endpoint instead of writing the document. Why not the app: a Rules check on the accepted request is easy to get wrong, and a
wrong rule would open a phone number or a chat to the wrong person (PDPA 2010, NFR2). Cost: the accept action needs that
endpoint (E5.1, Aaron) and the Worker must be reachable for a Connection to start. Who may end a Connection (set `ended`) and
which fields they may change stays as in the schema draft; Gathan writes those Rules and their emulator tests.

## ADR-0008: Task tracking lives in the repository as well as in ClickUp

- **Status:** Accepted
- **Date:** 2026-10-30
- **Decided by:** Ary

### Context
Task titles in ClickUp were one line, so owners and their AI assistants had no context, and the course asks for evidence of
who did what. A master `TASK.md` with a file per task, as used in other projects the team knows, works well for this.

### Decision
`TASK.md` at the root is the master list (milestones and tasks with status and category). `TASKS/<milestone>/<ID>.md` holds
the full detail of each task (description, work needed, constraints, acceptance, resolution, notes). ClickUp stays the board
and mirrors the statuses. IDs stay `E<epic>.<n>` and `T<n>.<n>` because they already appear in commits, AI logs and ClickUp.

### Consequences
Status is written in two places and must be changed in both on the same day. Open questions in each task file have an owner. Subtasks are in the task files (`work-breakdown.md` was removed on 31 Oct 2026).

**Update 2026-10-31 (Ary):** the status in `TASK.md` and the task files is set from the repository (what is merged in `main`,
on a branch or in an open PR, and which *Acceptance* checks are ticked), not copied from ClickUp. ClickUp keeps planning
states and logged hours and may show a different status. The statuses were re-derived on 31 Oct 2026 under these rules.

## ADR-0009: Step 1 saves a private Listing draft

- **Status:** Accepted by Gathan for E2.1; team review pending
- **Date:** 2026-11-09
- **Decided by:** Gathan, in this Codex chat

E2.1 originally said to create an active Listing, but the PRD forbids publication
without a priced vacant Room, supplied by E2.2. Gathan approved a Host-only
`draft` state. Step 1 atomically saves the draft and its private address; other
students cannot read it or send a Connection request. E2.2 owns publication and
starts the 30-day expiry then. Drafts have no `expiresAt`. Public queries must
filter published status; Host queries must filter ownership. Draft retention
and abandoned photo cleanup need later lifecycle review, not invented expiry.

**Update 2026-11-10 (Ary):** Ary accepted the Host-only draft and the PRD clarification on PR #15.

## ADR-0010: Commute guidance is per trip, without true monthly cost

- **Status:** Product decision accepted by Ary; implementation migration pending
- **Date:** 2026-11-11
- **Decided by:** Ary, in this Codex chat

### Context

Ary clarified that a student evaluating an apartment wants to know how to reach their faculty, the duration and an estimated Grab/e-hailing fare. First-years may not yet know their timetable. Ary explicitly removed true monthly cost because travel usage varies by person.

### Decision

[PRD Module 4](docs/product/PRD.md#module-4-apartment-to-faculty-commute-guide) defines one-way Listing-to-faculty time/fare and travel instructions. Room rent remains monthly and separate; no monthly commute simulation or combined rent/utilities/commute total. No class timetable, class-start eligibility or campus-day input. P0 includes basic transit instructions from supported data; the full map/timeline and Peak / Off-peak scenarios remain P1. Estimates require sources and missing-data states; this does not authorize invented fares, live Grab quotes or billable providers.

### Consequences

E1.3 removes campus-day collection; E0.5 coordinates schema compatibility. Aaron migrates legacy monthly/class-time code, fixtures and DTO in E3.3; E3.4/Gathan update Room summaries; Ary updates E4.1/E4.2. Existing private campus-day values remain unused until any reviewed migration. Existing code/tests and historical records are not retroactively relabelled as the new implementation. See the [file handoff](docs/plans/2026-11-11-commute-per-trip.md). Java Android / JavaScript backend and the free-only budget remain in place. No deployment, provider activation or source-file move is made by this documentation decision.

## ADR-0011: AI runs on the Gemini API free tier, from the Worker

- **Status:** Accepted (Ilham; confirmed by Ary on 2026-12-08)
- **Date:** 2026-12-06
- **Decided by:** Ilham (AI owner), in a Claude Code chat

### Context

Three features use AI: plain-language search (FR6.1), match reasons (FR3.2) and the contract check (FR6.2). ADR-0002 allows
free plans only. The Claude API has no free plan. The Gemini API has a free tier for its Flash and Flash-Lite models and is
available in Malaysia. Evidence is in [docs/research/ai-provider.md](docs/research/ai-provider.md).

### Decision

Jiran uses the Gemini API free tier with model `gemini-3.5-flash-lite` (a setting, not code). Only the Cloudflare Worker
calls it, through `backend/functions/src/gemini-client.js`. The key is the Worker secret `GEMINI_API_KEY`. Every call
returns `{ok, data, aiGenerated: true}` or `{ok: false, reason}` so each feature falls back.

### Consequences

On the free tier Google uses input and output to improve its products, and human reviewers may read it. Its terms also say
not to send sensitive, confidential or personal information, require users aged 18 or older, and describe the API as not for
consumer use. This conflicts with ADR-0005 (private contract check) and possibly with ADR-0006 (any UM student may register).
Until Ary decides, only team-written sample agreements with fictional people are sent, and no AI request carries names, phone
numbers or exact addresses. The Claude API lost because it needs billing. Leaving the free tier would need a new ADR.

**Update 2026-12-08 (Ary):** Ary answered the questions in
[docs/team/ilham/2026-12-06-gemini-free-tier-questions.md](docs/team/ilham/2026-12-06-gemini-free-tier-questions.md).
(1) The contract check sends only team-written sample agreements with fictional people, and the app tells users not to upload
a real agreement while Jiran runs on the free tier. (2) Search is sent as typed, with "Do not type names, phone numbers or
addresses" on the screen; match reasons send only the score breakdown from `match.js`. (3) No age question at sign-up; the
team accepts the 18+ rule as a risk for a course project and notes it in the report. (4) "Not for consumer use" is written as a
limitation in report section 6. (5) The PRD names the Gemini API free tier.

**Update 2026-12-24 (Ary):** two features use AI: plain-language search (FR6.1) and the contract check (FR6.2). The match
reasons (FR3.2) stay fixed sentences that code chooses from the score breakdown. One update can touch up to 100 Matches, and
the free tier allows 500 requests a day for the whole project, shared with search and the contract check. FR3.2 does not
change, because it asks for reasons, not for AI text. The student rating of AI reasons (E8.5) is no longer needed. The
server module `explainMatch` and the app's reader for AI reasons stay in the code but the Worker does not call the AI for them.

## ADR-0012: The lecturer allows the project to be built fully with AI

- **Status:** Accepted
- **Date:** 2026-12-13
- **Decided by:** Ary, reporting the lecturer's answer, in this Claude Code chat

### Context

The brief places WIA2007 under UM's Level 2 AI policy (limited usage, specific tasks only), so `AGENTS.md` asked AI assistants to write small pieces and leave whole features to the owner. Ary asked the lecturer, who said on or before 13 Dec 2026 that the team may build the project fully with AI. The answer is not recorded in writing in the repository (not verified).

### Decision

AI assistants may build whole stories. Each story still goes in its own pull request, reviewed and merged by Ary, and core logic still carries "needs human review" with an explanation of what the owner must be able to explain. The AI Usage Log stays mandatory and must show which work AI did.

### Consequences

`AGENTS.md` sections 1 and 2, `docs/ai-log/README.md` and T4.2 are updated. The report states the lecturer's permission; if the lecturer gives it in writing (email or announcement), keep a copy for the report. If the permission is withdrawn, this ADR is superseded and section 2 returns to the earlier rule.


## ADR-0013: Requirements freeze (P0, P1 and P2 scope)

- **Status:** Accepted (confirmed by Ary on 2026-12-23 in PR #51)
- **Date:** 2026-12-22 (updated 2026-12-23)
- **Decided by:** Dafi, Ary

### Context

T1.5 requires freezing the PRD scope so late changes need a written reason in the PR. Open decisions from `PRD.md` §14 and `TASKS/T1/T1.5.md` have mostly settled in code and docs: gender is required at registration (`E1.3`), first-year students wait for `siswa.um.edu.my` (`E1.1`, ADR-0006), commute is per-trip without true monthly cost or Peak/Off-peak (`ADR-0010`), and Area page / building reviews (`E9.4`) were dropped on 11 Nov 2026.

### Decision

Freeze `docs/product/PRD.md` v0.3 priorities as:
- **P0 (core graded demo slice):** Modules 1–4 core flows, Module 5 `FR5.1` (Household expenses, balances, move-out, Group/invite-code creation), and Module 6 (`FR6.1`–`FR6.3`).
- **P1 (all P1 work stays in scope):** `E4.4` full transit map/timeline, `FR2.3` / `FR3.3` Evaluate unit & Group decision aids (`E9.1`–`E9.3`), `FR5.2`–`FR5.3` Chores & House rules (`E7.5`–`E7.6`, which complete Module 5), and `E10.1`–`E10.2` profile, privacy & polish.
- **P2 (moved to future work):** Module 7 shared commute groups, impact/UM planning dashboards, AI "Paste listing" shortcut, and AI Group trade-off summary (`E9.4` remains dropped).
Any post-freeze PRD scope change requires a written reason in the PR.

### Consequences

Protects the P0 demo slice ahead of Gate 4 (27 Dec) and the video (3 Jan 2027) while keeping all P1 features—including `E7.5` Chores and `E7.6` House rules—in scope for Module 5 completeness. Only P2 features move to future work. Postgraduate email domain confirmation remains tracked in `E1.1` / `PRD.md` §14.
