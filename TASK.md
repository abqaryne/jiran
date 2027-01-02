# Tasks

Master task list for Jiran. Full detail for each task lives in `TASKS/<milestone>/<ID>.md`. Keep this table and each task file's header in sync (status especially).

**Status comes from the repository, not from ClickUp** (decided by Ary on 31 Oct 2026). Set it from what is merged or open on GitHub:

| Status | When |
|---|---|
| `backlog` | nothing for this task is in the repository yet |
| `inprogress` | part of the work is in `main` or on a branch, but not all of *Work needed* |
| `inreview` | all the work is in an open PR, waiting for review |
| `qa` | the work is merged in `main` and the code side is finished: every item of *Work needed* is built and the author's automated checks pass; the *Acceptance* checks are not all ticked yet |
| `done` | merged in `main` and every *Acceptance* check in the task file is ticked |
| `dropped` | the team decided not to do it; the task file says why |

**Who tests:** a task moves to `qa` when the code is right; running the *Acceptance* checks (device or emulator walk-throughs, two-account checks, live provider checks) is QA's job (Aly), not a reason to keep the task `inprogress`. The author only runs the automated checks (unit tests, lint, build) and writes in the task file what was not tried. `inprogress` means a code gap remains. Decided by Ary on 11 Nov 2026.

Waiting for another task is shown in *Depends on*, not as a status. ClickUp is used for planning (This week, Blocked) and for logged hours, so its status may differ; when it does, this file follows the repository. Definition of Done: merged by Ary after review, CI green, Aly's QA passed (the *Acceptance* checks ticked), hours logged in ClickUp.

## Task file checklist

Added by Ary on 8 Dec 2026. Reviews of PR #19, #20 and #22 kept finding the same gaps: screens that did not follow their Figma frame, Rules that allowed an action in a state the PRD does not allow (accepting a request on an expired Listing, any member closing a Household), and totals that Rules cannot check. Every task file and every PR now covers these points before review:

| Part | What the task file holds | What the PR shows |
|---|---|---|
| **Figma** | A `- **Figma:**` line in the header with every frame of the task (name and node ID) | A screenshot of each screen next to its frame, and a list of every difference with the reason |
| **States** | The states each screen has: loading, empty, error, and the data states (for example draft, active, expired, closed, full) | A screenshot or a test of each state |
| **Access table** (tasks that touch Rules or persistence) | Before the Rules are written: one row per actor × action × state of the parent document, with allow or deny (see the example below) | Every row has an emulator test, and the PR lists the results |
| **Private data** | Which action unlocks private data (exact Unit address, phone, contact) and in which states only | A deny test for each blocked state |
| **What Rules cannot check** | Checks across documents (sums, counts, one per student) and where they run instead (app transaction, Worker) | A test of that check where it runs |
| **Not verified** | What the author could not run (device, live provider, QA) | The same list in the PR body |

Example *Access table* (E2.3 request decisions, as merged on 8 Dec 2026):

| Actor | Action | Listing state | Result |
|---|---|---|---|
| Host | Accept a pending request | active, unexpired | allow |
| Host | Accept a pending request | expired, closed, or past `expiresAt` | deny |
| Host | Reject a pending request | any | allow |
| Requester | Cancel own pending request | any | allow |
| Requester | Accept or reject own request | any | deny |
| Another verified student, unverified or non-UM account | Read or change the request | any | deny |

IDs are assigned once and never reused: `E<epic>.<n>` for the flows built in order, `T<n>.<n>` for the tracks that run in parallel. Commit messages use them (`[E1.2] Add Log in`). Work with no task uses `[Docs]`, `[Infra]` or `[Design]`.

Decisions that are hard to reverse go in [ADR.md](ADR.md) (append-only). The shape of the product is in [docs/product/PRD.md](docs/product/PRD.md), the data in [docs/engineering/schema.md](docs/engineering/schema.md) (Gathan, merged with PR #8 on 10 Nov 2026), and the engineering notes in [docs/engineering/architecture.md](docs/engineering/architecture.md).

Statuses below were set from the repository on 31 Oct 2026 and rechecked on 10 Nov 2026. Each task file holds the final requirements; an item marked not recorded or not verified was not seen in the repository.

## Milestones

| Milestone | Window | Scope |
|---|---|---|
| E0 - Foundations and setup | now to 15 Nov (Gate 2) | Repo and CI, Firebase and the free server, the design system and app shell, the data schema and Security Rules, the function contracts, the ClickUp Space. |
| E1 - Starting and Profile Setup flows | 16 to 22 Nov | A student signs up with a UM student email, verifies it, logs in, sets up a profile and lands on Home with the four tabs. |
| E2 - Host Listing flow | 23 to 29 Nov | A Host posts a Unit with priced Rooms and manages the Listing. |
| E3 - Find a Room flow | 30 Nov to 4 Dec | A student searches Rooms, sees the true monthly cost and travel time on each card, and can type the request in plain words. |
| E4 - Room Details flow | 3 to 7 Dec | A student opens a Room, sees the Host, the Rooms in the Unit and how to get to class, and can send a Connection request or report the Listing. |
| E5 - Request and Chat flow | 5 to 9 Dec | A request is accepted and becomes a Connection, the two people chat and arrange a viewing, and the new tenant confirms the move-in. |
| E6 - Match flow | 7 to 11 Dec | A student answers the questions, sees ranked Matches with a score and reasons, and sends a request to connect. |
| E7 - Household flow (Unit tab) | 8 to 13 Dec (logic can start now) | People who live together track shared expenses, see who owes whom, and run chores and house rules. |
| E8 - Private Contract Check flow | 8 to 20 Dec (prompts can start now) | A student checks a tenancy agreement privately and sees each clause marked Red flag, Check or OK; the AI provider and the AI evaluation. |
| E9 - Evaluate Unit and Group flows (P1) | 14 to 20 Dec | Friends evaluate any Unit, compare Units, agree a Room price split and confirm a Group. Only after the P0 flows work. |
| E10 - Profile, privacy and polish (P1) | 14 to 20 Dec | The profile, privacy and settings screens are finished and every flow has empty and error states. |
| T1 - Research and validation | now to 15 Nov | Survey, interviews and the numbers the app needs. Runs in parallel with E0. |
| T2 - Testing and quality | plan from Nov, run 14 to 27 Dec | Evidence that the app works and meets NFR1 and NFR2. |
| T3 - Video | capture by 20 Dec, edit 28 Dec to 2 Jan | The video, due 12:00 on 3 Jan 2027, 10 to 15 minutes. |
| T4 - Report and AI Usage Log | draft during the build, assemble 4 to 9 Jan | The report (2,500 words, 15 pages) due 12:00 on 10 Jan 2027, and the AI Usage Log appendix. |

P2 stories (shared commute groups, impact dashboard, UM planning dashboard, the Paste listing AI shortcut) are created in Backlog with the `P2` label only if time is left; they have no ID yet.

## Tasks

| ID | Milestone | Status | Category | Owner | Due | Title |
|---|---|---|---|---|---|---|
| [E0.1](TASKS/E0/E0.1.md) | E0 - Foundations and setup | done | process / infra | Aaron | 2 Nov | Repo and CI are healthy |
| [E0.2](TASKS/E0/E0.2.md) | E0 - Foundations and setup | inprogress | infra | Aaron | 8 Nov | Firebase and the free server are ready; `jiran-api` and the Security Rules are live (last on 29 Dec 2026, from `main`, commit `09d01b3`); 42 of 46 live checks with two test students passed; commute then passed 14 of 14 at its new address; left: the review of the nightly cleanup, one reminder on a real phone |
| [E0.3](TASKS/E0/E0.3.md) | E0 - Foundations and setup | qa | ui | Ary | 15 Nov | Design system and app shell |
| [E0.4](TASKS/E0/E0.4.md) | E0 - Foundations and setup | done | process | Dafi | 30 Oct | Project management and docs |
| [E0.5](TASKS/E0/E0.5.md) | E0 - Foundations and setup | qa | persistence / rules | Gathan | draft 8 Nov, merged 15 Nov | Data schema and rules; campus-day write removed, persistence QA pending |
| [E0.6](TASKS/E0/E0.6.md) | E0 - Foundations and setup | qa | api / docs | Aaron | 15 Nov | Function contracts for the Worker and the AI functions; AI shapes decided by Ary |
| [E1.1](TASKS/E1/E1.1.md) | E1 - Starting and Profile Setup flows | qa | auth / ui | Ary | 19 Nov | Sign up with a UM email and verify it |
| [E1.2](TASKS/E1/E1.2.md) | E1 - Starting and Profile Setup flows | qa | auth / ui | Ary | 20 Nov | Log in, log out and reset password |
| [E1.3](TASKS/E1/E1.3.md) | E1 - Starting and Profile Setup flows | qa | ui / persistence | Ary | 22 Nov | Profile setup and privacy; merged with [PR #17](https://github.com/abqaryne/jiran/pull/17) on 12 Nov 2026, QA checks remain |
| [E1.4](TASKS/E1/E1.4.md) | E1 - Starting and Profile Setup flows | qa | ui | Ary | 22 Nov | Home and the four tabs after sign-in; merged with [PR #17](https://github.com/abqaryne/jiran/pull/17), QA checks remain |
| [E2.1](TASKS/E2/E2.1.md) | E2 - Host Listing flow | inprogress | ui / persistence | Gathan | 25 Nov | Pick the building and enter rent and deposit ([PR #15](https://github.com/abqaryne/jiran/pull/15); subtasks 1–5 and 8 local; Item 5 approved for PR; live/QA gaps remain) |
| [E2.2](TASKS/E2/E2.2.md) | E2 - Host Listing flow | inreview | logic / ui | Gathan | 27 Nov | Rooms and prices with the price rule (PR #19); publication built, needs Gathan's review and a deployed Worker |
| [E2.3](TASKS/E2/E2.3.md) | E2 - Host Listing flow | inprogress | ui / rules | Gathan | 29 Nov | My listing: renew, requests and mark occupied; Subtasks 1, 3 and 4 merged with [PR #20](https://github.com/abqaryne/jiran/pull/20) (8 Dec 2026); mark occupied is E5.3. First Listing photo with fallback |
| [E2.4](TASKS/E2/E2.4.md) | E2 - Host Listing flow | qa | data | Gathan | 29 Nov | Fictional seed listings; merged with [PR #21](https://github.com/abqaryne/jiran/pull/21) (8 Dec 2026), Aly QA pending |
| [E3.1](TASKS/E3/E3.1.md) | E3 - Find a Room flow | inreview | ui | Gathan | 2 Dec | Rooms screen; monthly rent and separate one-way commute estimates |
| [E3.2](TASKS/E3/E3.2.md) | E3 - Find a Room flow | inprogress | ui / logic | Gathan | 3 Dec | Filters; Room rent budget and one-way travel time |
| [E3.3](TASKS/E3/E3.3.md) | E3 - Find a Room flow | qa | api / logic | Aaron | start now, due 29 Nov | Per-trip commute modes and basic transit instructions; most fares wait for assumptions #3 to #5 |
| [E3.4](TASKS/E3/E3.4.md) | E3 - Find a Room flow | qa | logic / ui | Aaron | 4 Dec | One-way estimate: server, cache and app data built; deployed (23 Dec 2026); the travel line is gone from the card (Ary, 23 Dec 2026); works live with a signed-in student (28 Dec 2026) |
| [E3.5](TASKS/E3/E3.5.md) | E3 - Find a Room flow | inprogress | ai | Ilham | 4 Dec | Plain-language AI search (budget instructions revised, survey requests pending) |
| [E4.1](TASKS/E4/E4.1.md) | E4 - Room Details flow | qa | ui | Ary | 4 Dec | Room details; rent separate from per-trip commute |
| [E4.2](TASKS/E4/E4.2.md) | E4 - Room Details flow | inprogress | ui | Ary | 7 Dec | Card on Room details calls the live server, which answered correctly on 28 Dec 2026; showing the travel steps on the card is open |
| [E4.3](TASKS/E4/E4.3.md) | E4 - Room Details flow | qa | ui / rules | Ary | 7 Dec | Send a request to the Host; sheet opens from Room details (E4.1) with the first Listing photo |
| [E4.4](TASKS/E4/E4.4.md) | E4 - Room Details flow | qa | api / ui | Aaron | 14 Dec | Full transit map/timeline (P1): server route built; Ary's page calls it (PR #69, merged); both routes work live with a signed-in student (28 Dec 2026); a map on a phone is QA's check |
| [E5.1](TASKS/E5/E5.1.md) | E5 - Request and Chat flow | inprogress | ui / rules | Ary | 7 Dec | Requests inbox and Connection |
| [E5.2](TASKS/E5/E5.2.md) | E5 - Request and Chat flow | qa | ui / persistence | Ary | 9 Dec | Chat and viewing; agreement card open (Ary); inline photo preview with Open photo fallback, real photos not verified |
| [E5.3](TASKS/E5/E5.3.md) | E5 - Request and Chat flow | qa | ui / logic | Ary | 9 Dec | Move-in confirmation; both steps built (Ary); the Household is created on the server (Dafi), tried live on 28 Dec 2026 |
| [E5.4](TASKS/E5/E5.4.md) | E5 - Request and Chat flow | inreview | notification | Gathan | 13 Dec | Notifications (Row 3, the server part for requests and chat, by Ary in an open PR; not deployed) |
| [E6.1](TASKS/E6/E6.1.md) | E6 - Match flow | qa | ui / persistence | Ary | 8 Dec | Compatibility questions ([PR #24](https://github.com/abqaryne/jiran/pull/24)) |
| [E6.2](TASKS/E6/E6.2.md) | E6 - Match flow | inreview | logic | Aaron | 10 Dec | Match score function and the server route that writes the Matches: built, merged and live; two signed-in test students got their Match on 28 Dec 2026; four weights come from the survey of 38 UM students, noise, cooking and pets were not asked |
| [E6.3](TASKS/E6/E6.3.md) | E6 - Match flow | inprogress | ai | Ilham | 10 Dec | Match reasons (Android display built, rule sentences for launch, ratings dropped) |
| [E6.4](TASKS/E6/E6.4.md) | E6 - Match flow | qa | ui | Ary | 11 Dec | Match list, match profile and connect |
| [E7.1](TASKS/E7/E7.1.md) | E7 - Household flow (Unit tab) | inreview | logic | Dafi | start now, due 29 Nov | Balance and settle-up logic |
| [E7.2](TASKS/E7/E7.2.md) | E7 - Household flow (Unit tab) | inprogress | persistence / rules | Gathan | 8 Dec | Household data and rules; Row 1 merged with [PR #22](https://github.com/abqaryne/jiran/pull/22) (8 Dec 2026); Dafi's Row 2 is on `main` and live; a confirmed Group can start its Household (live since 29 Dec 2026); the nightly cleanup is deployed but paused until Gathan's review |
| [E7.3](TASKS/E7/E7.3.md) | E7 - Household flow (Unit tab) | inreview | ui | Dafi | 12 Dec | Expenses and balances screens |
| [E7.4](TASKS/E7/E7.4.md) | E7 - Household flow (Unit tab) | inreview | ui / logic | Dafi | 13 Dec | Move out |
| [E7.5](TASKS/E7/E7.5.md) | E7 - Household flow (Unit tab) | inprogress | logic / ui | Aly | 13 Dec | Recurring chores |
| [E7.6](TASKS/E7/E7.6.md) | E7 - Household flow (Unit tab) | inprogress | logic / ui | Aly | 13 Dec | House rules |
| [E8.1](TASKS/E8/E8.1.md) | E8 - Private Contract Check flow | inprogress | ai / process | Ilham | 8 Nov | Choose and set up the AI provider (18 references accepted by Ilham, two confirmed by Ary, Worker secret and review pending) |
| [E8.2](TASKS/E8/E8.2.md) | E8 - Private Contract Check flow | inprogress | ai | Ilham | 13 Dec | Sample agreements and the contract function (10 samples scored, 11 clause labels flagged for human review); Worker route for PDF and photo connected to the app and deployed (24 Dec 2026), in main via #98, no live check yet |
| [E8.3](TASKS/E8/E8.3.md) | E8 - Private Contract Check flow | inprogress | ui / rules | Ilham | 20 Dec | Upload and result screens (failure and privacy fixes on branch, rows 1 and 4 and live verification pending) |
| [E8.4](TASKS/E8/E8.4.md) | E8 - Private Contract Check flow | inprogress | ai / ui | Ilham | 20 Dec | AI labels, reporting and local note recovery (rule-only Match writer) |
| [E8.5](TASKS/E8/E8.5.md) | E8 - Private Contract Check flow | inprogress | ai / research | Ilham | 20 Dec | AI evaluation for the report ([tables](docs/team/ilham/e8.5-report.md) ready, AI review recorded, human reference checks pending) |
| [E9.1](TASKS/E9/E9.1.md) | E9 - Evaluate Unit and Group flows (P1) | inprogress | ui / logic | Gathan | 17 Dec | Evaluate any unit; saved in Firestore with the own commute, a Group can choose it as its Target Unit (E9.2) and every member then opens it with their own trip; the new Rules and Worker are live since 29 Dec 2026 |
| [E9.2](TASKS/E9/E9.2.md) | E9 - Evaluate Unit and Group flows (P1) | inreview | ui / persistence | Ary | 19 Dec | Group screens use the live server (Aaron, open PR); Rules and `POST /groups` are live; a signed-in student on the live server is `not verified` |
| [E9.3](TASKS/E9/E9.3.md) | E9 - Evaluate Unit and Group flows (P1) | inprogress | ui | Ary | 20 Dec | Compare Units; saved Evaluations with Room prices and per-trip commute, Listings wait for E9.2 |
| [E9.4](TASKS/E9/E9.4.md) | E9 - Evaluate Unit and Group flows (P1) | dropped | ui / persistence | Gathan | 20 Dec | Area page and building reviews: dropped on 11 Nov 2026 (no data before there are residents) |
| [E10.1](TASKS/E10/E10.1.md) | E10 - Profile, privacy and polish (P1) | qa | ui | Ary | 18 Dec | Profile and privacy settings; no campus-day field |
| [E10.2](TASKS/E10/E10.2.md) | E10 - Profile, privacy and polish (P1) | inprogress | ui | Ary | 20 Dec | Polish: empty states, errors, accessibility |
| [T1.1](TASKS/T1/T1.1.md) | T1 - Research and validation | inprogress | research | Aly | 8 Nov (launch 31 Oct) | Survey and interviews |
| [T1.2](TASKS/T1/T1.2.md) | T1 - Research and validation | backlog | research | Aly | 15 Nov | Survey analysis |
| [T1.3](TASKS/T1/T1.3.md) | T1 - Research and validation | inprogress | research | Dafi | 13 Nov | Verify the assumed numbers (#10 cost recorded, quota estimated) |
| [T1.4](TASKS/T1/T1.4.md) | T1 - Research and validation | inreview | research | Dafi | 8 Nov (timetable), 13 Nov (estimates) | UM shuttle timetable and per-trip commute evidence |
| [T1.5](TASKS/T1/T1.5.md) | T1 - Research and validation | inreview | process | Dafi | 15 Nov | Requirements freeze |
| [T2.1](TASKS/T2/T2.1.md) | T2 - Testing and quality | inprogress | qa | Aly | 15 Nov (plan), 27 Dec (run) | Test plan and integration tests |
| [T2.2](TASKS/T2/T2.2.md) | T2 - Testing and quality | inprogress | qa | Aly | 27 Dec | NFR1: speed under load; the local test of the real search missed 3 s (p95 6.2 and 6.7 s at 100 users, 28 Dec 2026); the live app is not measured |
| [T2.3](TASKS/T2/T2.3.md) | T2 - Testing and quality | inprogress | qa / rules | Gathan | 27 Dec | NFR2: 31×7 read matrix; local smoke passed (701 denied, 243 allowed); checklist screenshots pending |
| [T2.4](TASKS/T2/T2.4.md) | T2 - Testing and quality | inprogress | qa / research | Aly | 27 Dec | Usability test |
| [T2.5](TASKS/T2/T2.5.md) | T2 - Testing and quality | backlog | qa | Aly | 27 Dec | Release check |
| [T3.1](TASKS/T3/T3.1.md) | T3 - Video | inprogress | video | Ary | 20 Dec | Script and screen captures ([team script](docs/team/video-script.md) ready, [Ilham’s captions](docs/team/ilham/t3.1.md)); recordings are open |
| [T3.2](TASKS/T3/T3.2.md) | T3 - Video | backlog | video | Dafi | 2 Jan | Record, edit and final cut |
| [T4.1](TASKS/T4/T4.1.md) | T4 - Report and AI Usage Log | inprogress | docs | Dafi | 9 Jan | Report sections ([Ilham draft](docs/team/ilham/report-draft.md)) |
| [T4.2](TASKS/T4/T4.2.md) | T4 - Report and AI Usage Log | inprogress | docs / process | Ilham | 9 Jan | AI Usage Log appendix (Appendix 2(b)) · [source index](docs/team/ilham/t4.2-review.md) ready, owner fields pending |
