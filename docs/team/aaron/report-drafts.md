# Aaron report and demonstration drafts

**Old drafts, kept for reference (3 Jan 2027).** The report text is now in the team's Google Doc and the video clips are listed in [t3.1.md](t3.1.md). Do not copy numbers from here.

**AI-assisted draft, needs human review.** Aaron must revise these passages, complete the AI log and explain the code
before using them. Rewritten on 23 Dec 2026, and checked against the code and the live test on 28 Dec 2026. **Update again** when the
survey weights are in. Word counts exclude headings.

## Section 3: Architecture and design (limit 350 words)

<!-- architecture-start -->
Jiran has three parts: a native Android app in Java, Firebase, and a small JavaScript server called `jiran-api` that runs as a Cloudflare Worker. All three use free plans, because the project has no budget. Firebase supplies sign-in and the Firestore database. The Worker does the work that a phone must not do alone.

| Part | Responsibility |
|---|---|
| Android app | Screens, input checks, reading and writing the user's own data |
| Firestore and Security Rules | Storing data and deciding who may read or write each document |
| Worker | Routes and fares, publishing, Matches, Connections, shared Groups and Households, photo uploads, AI calls, reminders |
| Outside services | openrouteservice (routes), Cloudinary (photos), Gemini (AI) |

Three decisions shape this design. First, keys stay on the server. The app never holds a key for routing, photos or AI, so nobody can extract one from the installed file.

Second, the server trusts the sign-in token, never a user ID in a request. Where it can, the Worker passes the student's own token on to Firestore, so the same Security Rules protect data on both paths. A server key is used only for work no student may do alone, such as scoring Matches from private answers, or creating the Connection that opens contact details after both sides accept.

Third, tested functions calculate commute estimates, Match scores and room price splits. The same inputs give the same results. Rules explain Matches at launch. AI interprets searches and reads agreements. Jiran checks and labels the AI output.

The free plans also set limits. Commute results are shared between students in a cache that holds no user identity. Each student has a request limit, and scheduled jobs work in small steps. Estimates that lack a source are shown as unavailable instead of zero. Public transport comes from published timetables rather than live arrivals, and road times are typical times without traffic. During development, everything runs on local emulators with fictional data, separate from the live project.
<!-- architecture-end -->

## Section 4: Aaron's implementation (limit 400 words)

<!-- implementation-start -->
**Commute guide (FR4.1 to FR4.3).** For a Listing and the student's faculty, the server compares walking, public transport, e-hailing and driving for one trip, leaving now. Walking and road routes come from openrouteservice (CC-BY-SA 4.0). Public transport uses a planner written for this project: it searches published bus, rail and UM shuttle timetables, then returns the steps to walk, board and change. Money is stored in whole sen to avoid rounding errors. The app highlights the lowest known fare; ties go to the shorter trip. An unknown fare is shown as unavailable and never ranked as free. CO₂ is calculated per trip from published factors.

**Match score (FR3.2).** The score compares seven questionnaire answers: sleep time, cleanliness, noise, cooking, smoking, pets and budget. Each answer gives a similarity, and a weighted average gives the score. The order is stable, and missing answers are listed instead of guessed. Four weights come from our survey of 38 UM students; noise, cooking and pets were not asked and keep assumed weights.

**Server routes.** The Worker creates a Connection only when Firestore shows an accepted request or Match. It publishes a Listing only if it has a photo, a vacant room with a price, and room prices within the total rent. The app removes location data from photos before upload. For the contract check it accepts only the team's fictional sample agreements, because the free AI plan is not private. A photo of an agreement is read on the phone, and only the text is sent.

**Data retention.** A nightly job is built to delete expired contract results, chats and closed Households. It stays switched off until a second review. An earlier review found that a crafted document name could have pointed the deletion at another student's data. A test reproduced the fault, and it was fixed.

**Testing.** The server has 1,133 automated tests. Further checks run the real Security Rules on emulators and confirm that signed-out users, unverified emails and strangers are refused. Each pull request repeats the tests, Android checks and build. Two fictional students then used the live server: 42 of 46 checks passed. Four commute checks failed because the routing service had moved. After the fix, all 14 repeated checks passed.

**Remaining gaps.** Performance with 100 users has not been measured. The e-hailing fare uses published rates from 2023; driving, LRT and city bus fares still lack a confirmed source.
<!-- implementation-end -->

## Evidence

| Claim | Where |
|---|---|
| Commute, fares, CO₂ | `backend/functions/src/commute.js`, `commute-pricing.js`, `emissions.js`, `transit-planner.js`; PRs #57 to #60 |
| Match score | `backend/functions/src/match.js` |
| Server routes and cleanup | `backend/worker/`; PRs #70 to #76; cleanup paused in `wrangler.toml` |
| Live test, 42 of 46 | [evidence of 28 Dec 2026](../aly/evidence/2026-12-28/README.md); fixed in PR #124, then 14 of 14 |
| Refused requests and Rules | `backend/scripts/worker-smoke.cjs`, `product-rules-smoke.cjs`, `household-rules-smoke.cjs` |
| 1,133 tests | `npm test` in `backend/functions`, 28 Dec 2026, with the PRs of that day; update the number before submission |
| Aaron's own changes and understanding | **TODO (owner)** |

NFR1 in the [PRD](../../product/PRD.md) is p95 below 3 seconds at 100 concurrent users. It is not measured on the real search.

## Video: technical implementation, 90 seconds (T3.1)

Aaron speaks for 70 seconds and Ilham for 20. Put the FR numbers on screen. Record on an emulator with fictional data.
The live build can be used: commute works since 28 Dec 2026. If you use the sample app instead, say on screen that the data is sample data.

| Time | Speaker | Show | Say |
|---|---|---|---|
| 0:00–0:15 | Aaron | The architecture table | "Jiran is a Java Android app, Firebase, and a small server on Cloudflare. All keys stay on the server." |
| 0:15–0:40 | Aaron | "Getting to [faculty]" on Room details (FR4.1, FR4.3) | "For each Room we compare four ways to reach your faculty, leaving now. These are estimates. If we do not know a fare, we say so; we never show zero." |
| 0:40–0:55 | Aaron | Match list with its reasons (FR3.2) | "The match score is plain code. It compares seven answers, so the same answers always give the same score." |
| 0:55–1:15 | Ilham | AI search or contract check (FR6.1, FR6.2) | [Ilham’s search demonstration](../ilham/t3.1.md#segment-4--ai-data-flow) covers the typed request, AI-generated label, manual fallback and separate evaluation. |
| 1:15–1:30 | Aaron | A passing pull request on GitHub, then a refused request in the smoke test | "Every change runs the tests. Strangers and unverified accounts are refused, and we test that too." |

### Shots to record first

| # | Shot | FR on screen | Ready? |
|---|---|---|---|
| 1 | The architecture table of section 3, full screen | - | Yes |
| 2 | Room details, "Getting to [faculty]": the four ways, one with "unavailable" as its fare | FR4.1 | Yes, live or sample app |
| 3 | Tap "Public transport": map and steps | FR4.3 | Yes, live or sample app |
| 4 | Match list, open one Match and its reasons | FR3.2 | Yes |
| 5 | Ilham's search shot | FR6.1 | Ilham |
| 6 | A merged pull request with green checks | - | Yes |
| 7 | Terminal: the last lines of `worker-smoke.cjs`, where refusals pass. Hide the test account line | NFR2 | Yes |

Before recording: no real names or emails, no keys, notifications off, and the same Room in shots 2 and 3.

Before recording, rehearse with a timer and replace any sentence you cannot explain. This is a script, not proof that a video exists.
