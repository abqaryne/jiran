# Aaron report and demonstration drafts

**AI-assisted draft, needs human review.** Aaron must revise these passages, complete the AI log and explain the code
before using them. Rewritten on 23 Dec 2026 for the per-trip commute guide and the Cloudflare Worker. The text says
what is built; it must be updated once the Worker is deployed and measured. Word counts exclude headings.

## Section 3: Architecture and design (limit 350 words)

<!-- architecture-start -->
Jiran has three parts: a native Android app in Java, Firebase, and a small JavaScript server called `jiran-api` that runs as a Cloudflare Worker. All three use free plans, because the project has no budget. Firebase supplies sign-in and the Firestore database. The Worker does the work that a phone must not do alone.

| Part | Responsibility |
|---|---|
| Android app | Screens, input checks, reading and writing the user's own data |
| Firestore and Security Rules | Storing data and deciding who may read or write each document |
| Worker | Routes and fares, publishing a Listing, creating a Connection, photo uploads, AI calls, nightly cleanup |
| Outside services | openrouteservice (routes), Cloudinary (photos), Gemini (AI) |

Three decisions shape this design. First, keys stay on the server. The app never holds a key for routing, photos or AI, so nobody can extract one from the installed file.

Second, the server trusts the sign-in token, never a user ID in a request. For most requests the Worker passes the student's own token on to Firestore, so the same Security Rules protect data on both paths. Only three jobs use a server key: creating a Connection, which opens contact details after both sides accept, publishing a Listing, and deleting expired data at night.

Third, code computes and AI only explains. The commute estimate, the match score and the room price split are ordinary functions with tests, so the same input always gives the same result. AI turns a typed request into filters, reads agreements and words the match reasons, and its output is checked and labelled.

The free plans also set limits. Commute results are shared between students in a cache that holds no user identity. Each student has a request limit, and the nightly cleanup works in small steps. Estimates that lack a source are shown as unavailable instead of zero. Public transport comes from published timetables rather than live arrivals, and road times are typical times without traffic. During development, everything runs on local emulators with fictional data, separate from the live project.
<!-- architecture-end -->

## Section 4: Aaron's implementation (limit 400 words)

<!-- implementation-start -->
**Commute guide (FR4.1 to FR4.3).** For a Listing and the student's faculty, the server compares walking, public transport, e-hailing and driving for one trip, leaving now. Walking and road routes come from openrouteservice. Public transport uses a planner written for this project: it searches published bus and rail timetables and the UM shuttle schedule, then returns the steps to walk, board, change and alight. Money is stored in whole sen to avoid rounding errors. The app highlights the lowest known fare, and the shorter trip wins a tie. An unknown fare is shown as unavailable and never ranked as free. CO₂ is calculated per trip from published factors, and an unknown value is never shown as zero.

**Match score (FR3.2).** The score compares seven questionnaire answers: sleep time, cleanliness, noise, cooking, smoking, pets and budget. Each answer gives a similarity, and a weighted average gives the score. The order is stable, and missing answers are listed instead of guessed. The current weights are placeholders until the survey result is applied.

**Server routes.** The Worker creates a Connection only when Firestore shows an accepted request or Match. It publishes a Listing only if it has a photo, a vacant room with a price, and room prices within the total rent. The app removes location data from photos before upload. For the contract check it accepts only the team's fictional sample agreements, because the free AI plan is not private. A photo of an agreement is read on the phone, and only the text is sent.

**Nightly cleanup.** Contract results older than 30 days and Households past their retention date are deleted automatically. A review of this job found that a crafted document name could have pointed the deletion at another student's data. The fault was reproduced in a test and fixed.

**Testing.** The server routes were written test-first. The server has 759 automated tests. Further checks run the real Security Rules on emulators and confirm that signed-out users, unverified emails and strangers are refused. The same checks run in Cloudflare's own runtime, which revealed a setting that would have broken every AI call. Each pull request repeats the tests, Android checks and build automatically.

**Remaining gaps.** The server is not deployed yet. The routes have been tested only with simulated answers from routing, photo storage and AI, and performance with 100 users has not been measured. Most fares wait for the team to confirm their sources.
<!-- implementation-end -->

## Evidence

| Claim | Where |
|---|---|
| Commute, fares, CO₂ | `backend/functions/src/commute.js`, `commute-pricing.js`, `emissions.js`, `transit-planner.js`; PRs #57 to #60 |
| Match score | `backend/functions/src/match.js` |
| Server routes and cleanup | `backend/worker/`; PRs #70 to #76 |
| Refused requests and Rules | `backend/scripts/worker-smoke.cjs`, `product-rules-smoke.cjs`, `household-rules-smoke.cjs` |
| 759 tests | `npm test` in `backend/functions`, 23 Dec 2026; update the number before submission |
| Aaron's own changes and understanding | **TODO (owner)** |

NFR1 in the [PRD](../../product/PRD.md) is p95 below 3 seconds at 100 concurrent users. It is not measured on the real search.

## Video: technical implementation, 90 seconds (T3.1)

Aaron speaks for 70 seconds and Ilham for 20. Put the FR numbers on screen. Record on an emulator with fictional data.
The live version needs the deployed Worker; until then use the local previews and say so.

| Time | Speaker | Show | Say |
|---|---|---|---|
| 0:00–0:15 | Aaron | The architecture table | "Jiran is a Java Android app, Firebase, and a small server on Cloudflare. All keys stay on the server." |
| 0:15–0:40 | Aaron | "Getting to [faculty]" on Room details (FR4.1, FR4.3) | "For each Room we compare four ways to reach your faculty, leaving now. These are estimates. If we do not know a fare, we say so; we never show zero." |
| 0:40–0:55 | Aaron | Match list with its reasons (FR3.2) | "The match score is plain code. It compares seven answers, so the same answers always give the same score." |
| 0:55–1:15 | Ilham | AI search or contract check (FR6.1, FR6.2) | **TODO (Ilham)**: what is sent, the label "AI-generated", and what happens when AI fails |
| 1:15–1:30 | Aaron | A passing pull request on GitHub, then a refused request in the smoke test | "Every change runs the tests. Strangers and unverified accounts are refused, and we test that too." |

Before recording, rehearse with a timer and replace any sentence you cannot explain. This is a script, not proof that a video exists.
