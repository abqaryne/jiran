# Video script for the whole team (T3.1)

Draft of 31 Dec 2026, checked against `main` at `09d01b3`. **Due 12:00 on Sunday 3 Jan 2027.** Length 10 to 15 minutes; this plan is 13:00. Everyone speaks their own part. Change the words so they sound like you, but keep the facts.

`[FILL: ...]` marks a result we do not have yet. Fill it with the real number or use the fallback sentence. Never guess.

## Schedule

| When | What | Who |
|---|---|---|
| Thu 31 Dec | Read your part aloud with a timer, fix the words, prepare your data | everyone |
| Fri 1 Jan, evening | Send your clip to Dafi | everyone |
| Sat 2 Jan | Edit, check against the rubric, export, play it on another device, upload | Dafi, Ary |
| Sun 3 Jan, morning | Spare time for a second upload only | Ary |

## How to record

- Record the phone screen in portrait and your voice in a quiet room. Leave 2 seconds of silence at the start and the end.
- **Which app:** use the live app (`liveDebug`) or the normal app on the emulators for a flow that works there. Otherwise use **Jiran sample**, which has fictional data and starts the same every time. The video has no "Sample data" caption (Ary, 31 Dec 2026).
- In Jiran sample the AI and commute answers are fixed examples. Record 2c in the live app, and 2d and the AI part of 4 with [Ilham's set-up](ilham/t3.1.md#set-up-the-recording): the normal app, a server on his computer, real Gemini answers and a fictional account.
- Chores, House rules and the split by Room price also work in Jiran sample, with one phone and no account. Confirm the move-in first, or open Unit, choose to join with a code and type K7M2QX, so the Unit tab has a Household.
- Show the FR number as a caption while you show the feature.
- Fictional names, addresses and agreements only. No real email, phone number, key or notification on screen. Turn on Do Not Disturb.
- Name each file with its number in the video, 01 to 28, for example `11-ilham-ai-demo.mp4`. The full list is in the team's Google Doc guide, tab "Start here". Dafi puts the files in number order.

## Rubric and time

| # | Segment | Marks | Speaker | Time |
|---|---|---:|---|---:|
| 1 | Project overview | 10 | Ary | 1:25 |
| 2 | System demo | 30 | all six | 6:05 |
| 3 | Design and usability | 10 | Ary | 0:50 |
| 4 | Technical implementation | 10 | Aaron, Ilham | 1:20 |
| 5 | NFR verification | 10 | Aly, Gathan | 1:15 |
| 6 | Stakeholder validation | 10 | Aly | 0:55 |
| 7 | Team contributions | 10 | Dafi | 0:30 |
| 8 | Closing | 10 | Dafi | 0:40 |
| | **Total** | **100** | | **13:00** |

## 1. Project overview · Ary · 1:25

| Time | On screen | Caption | Say |
|---|---|---|---|
| 0:00 | Logo, then Home | Jiran · SDG 11 | Hi, I am Ary, and this is Jiran. Jiran means neighbour. It is an Android app that helps UM students find a room, find housemates and run a home together. |
| 0:15 | Title card with the source | Source: UMSU, 2022 | UM has about twelve thousand campus places, and in 2022 more than ten thousand senior students had to live off campus. Many search in Telegram channels, with no filters and no way to check who is behind a post. |
| 0:34 | Rooms list, open one Room | FR2.2, FR4.2 | A cheaper room is often farther away, so the rent does not tell the whole story. In Jiran you see the Room price first, and then how you would travel to your own faculty. |
| 0:50 | "Getting to FSKTM" | FR4.1, FR4.3 | For each way to travel we show the time, the fare and the CO₂ of one trip. These are estimates, and we label them as estimates. |
| 1:03 | SDG card | SDG 11.1, 11.2 | That is why we chose SDG 11. Target 11.1 is safe and affordable housing. Target 11.2 is affordable public transport. |
| 1:14 | Home | - | Now let us follow Mei Ling, a second-year student at FSKTM who needs a room. |

## 2. System demo · all six · 6:05

One story: Mei Ling finds a room, checks it, moves in and shares a home. Hand over with the last sentence of each part. Each part starts on its slide with one line that says the demo starts now, so viewers know what they see.

### 2a. Sign-up, profile and housemates · Ary · 1:00

| Time | On screen | Caption | Say |
|---|---|---|---|
| 0:00 | Slide 5: Profile and matching | - | Now I will demo the app, starting with sign-up and matching. |
| 0:05 | Sign up, "Check your email" (live or normal app) | FR1.1 | Mei Ling signs up. Only a UM student email works, and she confirms it with a link. |
| 0:15 | Set up profile, then the privacy page | FR1.3 | She adds her faculty, budget and lifestyle, and chooses what stays private. |
| 0:23 | Housemates, the seven questions | FR3.1 | She answers seven short questions, such as when she sleeps and how tidy she is. |
| 0:33 | "Housemates for you", open one profile | FR3.2 | She gets a ranked list. The score is a formula, not AI, and she can read the reasons. |
| 0:43 | Messages, Accept, chat | FR3.3 | Before a Connection, others see only her initials. When both students accept, the chat opens. |
| 0:52 | Home | - | She still needs a room. Gathan shows where rooms come from. |

### 2b. Posting and searching · Gathan · 1:00

| Time | On screen | Caption | Say |
|---|---|---|---|
| 0:00 | Slide 6: Listings and search | - | I am Gathan. Now I will demo how to post and search for a room. |
| 0:05 | Post, "New Listing" | FR2.1 | Farah already rents a Unit and has empty rooms. She adds photos, the Building and the rent. The exact unit number stays private. |
| 0:17 | "Rooms and prices", change one price | FR2.1 | She sets a price for each Room. The prices can never add up to more than the rent, and the app warns her at once. |
| 0:29 | "Publish Listing" | FR2.1 | She publishes, and verified UM students can see the vacant Rooms for thirty days. |
| 0:36 | Rooms, Filters: budget and room type, then the results | FR2.2 | Mei Ling filters by budget and room type. She can also filter by area, amenities and travel time to her faculty. |
| 0:47 | Room details | FR2.2 | She opens a Room and sees the price, the deposit and the other Rooms in the Unit. But how far is it from her faculty? Aaron will show us. |

### 2c. Commute · Aaron · 0:55

| Time | On screen | Caption | Say |
|---|---|---|---|
| 0:00 | Slide 7: Commute guide | - | I am Aaron. Now I will demo the commute guide. |
| 0:05 | Room details, "Getting to FSKTM" | FR4.1, FR4.3 | Here Mei Ling compares walking, public transport, e-hailing and driving. Every row is one trip, leaving now. |
| 0:15 | Point to the fares, one of them unknown | FR4.1 | She sees the time and the fare. If we do not know a fare, the app says so. It never shows zero. |
| 0:25 | Point to the CO₂ | FR4.3 | She also sees the CO₂ of a trip, so the cleaner choice is easy to notice. |
| 0:33 | Tap "Public transport": map and steps | FR4.3 | One tap opens the route: where to walk, which bus to take and where to get off. The start is the centre of the area, because the exact address is private. |
| 0:48 | Back to Rooms | - | She does not have to use filters. Ilham shows a faster way to search. |

### 2d. AI search and contract check · Ilham · 1:10

Set-up, taps and evidence: [Ilham's script](ilham/t3.1.md) (updated 31 Dec 2026). The AI can answer differently each time, so read the words from the screen and change the line if it differs.

| Time | On screen | Caption | Say |
|---|---|---|---|
| 0:00 | Slide 8: AI assistant | - | I am Ilham. Now I will demo the AI assistant. |
| 0:05 | Rooms, type "quiet room under RM550", tap "Turn into filters" | FR6.1, FR6.3 | Mei Ling wants a quiet room under five hundred and fifty ringgit. Jiran's AI turns her words into filters. |
| 0:17 | "Up to RM550" and "Not used as a filter: quiet"; tap the budget chip, choose Small, tap Apply | FR6.1 | The budget is right. Quiet isn't a filter, and Jiran tells her. She adds small rooms herself. |
| 0:26 | Tap Show rooms, point to Filters (2) | FR6.1 | Only when she taps Show rooms does Jiran search. |
| 0:33 | Check contract from Profile, choose `agreement-02.pdf` | FR6.2 | Next, she privately checks a tenancy agreement. For now, Jiran accepts only our team's samples, never a real contract. |
| 0:44 | Tap Check contract, point to the counts and "Only you" | FR6.2, FR6.3 | The AI marks every clause. Only she can see the result. |
| 0:51 | Clause 8, Early termination | FR6.2 | Clause eight is a red flag: leaving early costs her deposit and remaining rent. |
| 0:59 | Tap the AI-generated label, then "Report a wrong result"; stop before sending | FR6.3 | The label warns this isn't legal advice. She can report mistakes. Now she moves in, and Dafi takes over. |

Captions in the final video: the FR lines, and "Local server · Real Gemini answer". Leave out the "Fictional sample" lines of Ilham's caption files (Ary, 31 Dec 2026).

### 2e. Shared expenses · Dafi · 1:00

| Time | On screen | Caption | Say |
|---|---|---|---|
| 0:00 | Slide 9: Shared expenses | - | I am Dafi. Now I will demo shared expenses. |
| 0:05 | Unit tab with a Household | FR5.1 | Mei Ling now lives with her housemates, and the Unit tab becomes their shared home. |
| 0:15 | "Add expense", RM60, choose who paid, split equally | FR5.1 | She buys groceries for sixty ringgit. She adds who paid and who shares it. |
| 0:23 | "By amount", then "By room price" | FR5.1 | She can split equally, by her own amounts, or by Room price, so a bigger room pays more of the rent. |
| 0:34 | "Balances & settle up" | FR5.1 | The app adds everything up and shows who owes whom. No more counting in a group chat. |
| 0:43 | "Mark settled" | FR5.1 | When somebody has paid, she marks it as settled. Jiran only keeps the record. The money moves outside the app. |
| 0:54 | Unit tab | - | A home also needs some order. Here is Aly. |

### 2f. Chores and house rules · Aly · 1:00

Record in Jiran sample. The rubbish chore is due today and is your turn, so "Mark done" passes it to A.R. The rule "Quiet hours" has 2 of 3 acceptances, so "Accept rule" makes it 3 of 3. A new rule starts at 0 of 3.

| Time | On screen | Caption | Say |
|---|---|---|---|
| 0:00 | Slide 10: Chores and house rules | - | I am Aly. Now I will demo chores and house rules. |
| 0:05 | Unit, Chores, "Add a chore" | FR5.2 | Housemates often argue about cleaning, so they add chores here and say how often each one comes back. |
| 0:16 | The chore with the name of the person | FR5.2 | Jiran rotates the turn, so everyone can see whose turn it is. |
| 0:24 | "Mark done" | FR5.2 | When it is done, she taps Mark done, and the next turn goes to the next housemate. |
| 0:33 | House rules, "Add a rule" | FR5.3 | They also write house rules, for example quiet hours or guests. |
| 0:41 | "Accept rule", then the count | FR5.3 | Each housemate accepts the rule, and everyone sees who has accepted. If a rule changes, they must accept it again. |
| 0:52 | Home | - | So Mei Ling went from a search to a shared home in one app. |

## 3. Design and usability · Ary · 0:50

| Time | On screen | Caption | Say |
|---|---|---|---|
| 0:00 | A Figma screen next to the app | Design system | We designed the main screens in Figma, then built them with the same colours, text styles and components. |
| 0:09 | Home, Rooms | One blue action | The screens are white and calm. Blue is for the main action, so you know what to press next. |
| 0:18 | Match list, Requests | Contrast 4.5:1 · Touch target 48 dp | We design for contrast of at least 4.5 to 1 and touch targets of 48 dp. A status has a word and an icon, not only a colour. |
| 0:32 | Rooms at 200% font size | Font size 200% | We also checked main screens at double font size and fixed the text that was cut off. |
| 0:40 | Privacy: tap Match, then Connection | FR1.3 | Privacy is the default. This page shows what others can see at each stage, from a Match to a Household. |

## 4. Technical implementation · Aaron 0:57, Ilham 0:23 · 1:20

Shot list: [Aaron's draft](aaron/report-drafts.md#video-technical-implementation-90-seconds-t31).

| Time | Speaker | On screen | Say |
|---|---|---|---|
| 0:00 | Aaron | Architecture table | Jiran has three parts: an Android app in Java, Firebase, and a small server on Cloudflare. All secret keys stay on the server, and everything runs on free plans. |
| 0:15 | Aaron | Room details, then the commute code | The app sends a Room to our server. The server gets the routes, reads the bus timetable data and calculates the estimates. Results are shared in a cache that holds no user identity. |
| 0:31 | Aaron | Match list with reasons (FR3.2) | The match score is plain code. It compares seven answers, so the same answers always give the same score. |
| 0:42 | Ilham | AI search result, then manual filters with the server stopped (FR6.1, FR6.3) | Android sends the request to our Cloudflare Worker. It checks the login, asks Gemini, then checks the answer. If AI fails, students filter manually. In our December test, forty-four of fifty requests were right, below our ninety percent target. |
| 1:05 | Aaron | A merged pull request with green checks | We worked with one story per pull request. Every pull request runs the Android and server tests before we merge it. Next, we show how we tested speed and privacy. |

## 5. NFR verification · Aly 0:35, Gathan 0:40 · 1:15

### NFR1 Performance · Aly · 0:35

Target: 95% of searches within 3 seconds with 100 users at once.

| Time | On screen | Say |
|---|---|---|
| 0:00 | The NFR1 target | Our first requirement is speed. Ninety-five percent of searches should load within three seconds, even with one hundred users at once. |
| 0:12 | k6 output of the real search | We tested it with k6. With fifty users, ninety-five percent finished within `[FILL: p95 at 50 users]`. With one hundred users, it was `[FILL: p95 at 100 users]`. |
| 0:26 | The same output, pass or fail line | `[FILL: one sentence, passed or failed, and what we would improve]` |

**Fallback if the real search is not tested by Friday:** "So far we have only tested sample commute data on our own computer. The first run failed at one hundred users, with three point five seconds. The second run passed. This does not prove the speed of the live app, so the real search test is still open."

### NFR2 Privacy and security · Gathan · 0:40

| Time | On screen | Say |
|---|---|---|
| 0:00 | [Access matrix](../testing/t2.3-access-matrix.md) | Our second requirement is privacy. We listed thirty-one places where data is stored and seven kinds of user, from a stranger to the owner. |
| 0:12 | Emulator output with the counts | Then we tested who can read what. In our local test, all seven hundred and one requests that should be refused were refused, and two hundred and forty-three allowed requests worked. |
| 0:27 | One refused request, then Room details with the hidden address | For example, a stranger cannot read a phone number or the exact unit. The database refuses it, so nobody can get around it by changing the app. |

## 6. Stakeholder validation · Aly · 0:55

| Time | On screen | Say |
|---|---|---|
| 0:00 | Survey title and the number of answers | We asked UM students about housing and commuting. `[FILL: final number of answers]` students answered. Our goal was one hundred, so we treat the results as a first signal. |
| 0:17 | Bar chart: what matters most in a housemate | We asked thirty-eight students what matters most in a housemate. Thirty-four chose cleanliness, twenty-one chose smoking and twenty chose budget. |
| 0:29 | The match score | This changed our app. Cleanliness now has the biggest weight in the match score. |
| 0:40 | Usability results or a short quote (with consent) | `[FILL: number of testers, tasks completed, SUS score, one thing we changed]` |

**Fallback if there is no usability test by Friday:** "We have not finished the usability test, so we do not claim a score. It is our next step before launch."

Aly: check the final number. The repository names 38 answers for the housemate question and 31 in an earlier export.

## 7. Team contributions · Dafi · 0:30

| Time | On screen | Say |
|---|---|---|
| 0:00 | Table: name, module, commits, ClickUp hours | Six people built Jiran, and everyone wrote code. Ary led the design, profile and matching. Aaron built the server and commute. Gathan built listings and the database rules. Ilham built the AI features. I built the expenses, and Aly built chores and house rules. |
| 0:22 | GitHub and ClickUp | Our commits and hours are in GitHub and ClickUp. |

Dafi: take the numbers on the day of recording. Commits on `main` on 31 Dec 2026, without merges: Ary 153, Aaron 99, Ilham 94, Gathan 40, Dafi 15, Aly 4. Commits do not show research, testing or meetings, so show the ClickUp hours next to them: `[FILL: hours per person]`.

## 8. Closing · Dafi · 0:40

| Time | On screen | Say |
|---|---|---|
| 0:00 | Six modules with their FRs | To close, Jiran covers the whole journey: a verified profile, rooms, housemates, the commute, a shared home, and AI that students can check. |
| 0:11 | Limits card | We also learned our limits. Some fares are unknown, the AI search is just below its target, and the contract check needs a paid service before real agreements. |
| 0:23 | Home | Next, we want to test with more students and launch with UMSU and faculty groups. Our goal is simple: every UM student should know the rent, the trip and the people before they sign. Thank you for watching. |

## Before you record

| Who | Do this first |
|---|---|
| Ary | Fix the email verification link: it opened "The selected page mode is invalid" on 30 Dec 2026. Without it, record sign-up on the emulators |
| Gathan | A fictional Listing with a photo and three Rooms; the emulator output open in a large font |
| Aaron | One Room with a known bus route and one unknown fare; use the same Room in 2c and 4 |
| Ilham | Follow his [set-up](ilham/t3.1.md#set-up-the-recording) and do both parts once in the app: nobody has tried those steps yet, and two of four searches timed out on 31 Dec 2026 |
| Dafi | Jiran sample after the move-in: its Household has three members and their Room prices, so "By room price" is there; the commit and hours table |
| Aly | Jiran sample after the move-in; the k6 run, the survey chart and the usability results |

## Final check · Ary and Dafi

- [ ] Between 10 and 15 minutes, and everyone speaks.
- [ ] Every feature in the demo shows its FR number.
- [ ] No `[FILL]` is left, and no number without a source.
- [ ] No fixed example answer is presented as a real AI or commute result.
- [ ] No real email, name, phone number, address or key.
- [ ] The sound is clear, and the file plays on another device.
