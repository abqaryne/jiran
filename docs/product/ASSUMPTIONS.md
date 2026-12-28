# Numbers and assumptions to verify

Every figure below is a guess in the [PRD](PRD.md) today. Each has an owner who finds the real value and writes it down here, with the source, before the **requirements freeze on 15 Nov**. Until then the app uses the "Current value" as a config value that can be changed without a release.

Rules for finding data:
- Prefer **our own survey** ([SURVEY.md](SURVEY.md)) and **published sources we can cite in the report**.
- Do not scrape sites or apps, and do not reverse-engineer an app's private API. It breaks terms of service and the data would break the demo.
- Write estimates as estimates in the app and name the source.
- **Listings and seed data.** Do not copy listings from PropertyGuru, iProperty or any other site, and do not copy anyone's photos, descriptions, names or phone numbers (site terms, copyright and PDPA 2010). What is allowed:
  1. Note **price facts by hand, in small numbers**: area, room type (master, medium, small) and price range. Keep a sheet with the source (site or channel) and the date, and cite it in the report as "reference prices from public advertisements, October 2026".
  2. Demo and seed listings are **fictional but realistic**: invented units in real areas (for example Pantai Dalam, Kerinchi) with prices modelled on those facts. About 10 to 15 are enough. The app labels them as sample data.
  3. A consenting Telegram poster may be asked for facts about their unit. Never show their name or contact in the app.
  4. The room price weights (#1) come from our own survey, not from advertisements.

| # | What | Current value | Where it is used | Owner | How to find it | Due |
|---|---|---|---|---|---|---|
| 1 | **Room price weights** (master, medium, small) | 1.3 / 1.0 / 0.7 | Default room price split (FR2.1, FR2.3) | **Aly**, then Gathan puts it in config | Survey C5 to C7: for each Unit with all three room types, take the price of each room and work out the ratio to the medium room; use the median across at least 15 Units. If there are fewer, keep the current weights and say so. | 10 Nov |
| 2 | ~~**Peak hour windows**~~ | dropped | ~~Peak / Off-peak scenarios~~ | - | Dropped on 11 Nov 2026 (Ary): the commute is estimated for leaving now, so no peak windows are needed. Survey questions E5 and E6 are no longer used. |
| 3 | **E-hailing fare**: base fare and rate per km | **Open** (23 Dec 2026): no values yet. The app shows the road time and "fare unavailable" | Estimated e-hailing fare per one-way trip on the commute card | **Aaron** (formula), **Aly** (data) | Grab has no public fare API for us, and Google Maps does not return Grab prices. So: (a) survey E7 answers; (b) each team member opens the Grab fare estimate screen (no booking) for about 10 real routes from Pantai Dalam, Kerinchi, Bangsar South and PJ to UM, once around 8:00 and once around 14:00, and logs distance, time and price in a shared sheet; (c) fit a base fare plus a per-km rate, and take the peak/off-peak ratio as the surge. Show it as an estimate. The [sheet for (b)](../research/commute-input-evidence.md#sheet-for-the-e-hailing-check) is ready to fill in. | 13 Nov |
| 4 | **Car cost**: fuel price, fuel use per km, tolls, parking | **Open** (23 Dec 2026): the fuel price has an official source ([evidence](../research/commute-input-evidence.md)); fuel use and tolls have no value. UM parking (24 Dec 2026): no per-visit fee for students (Ary, UM student); a student vehicle sticker is RM3.00 a year ([UM Registrar](https://registrar.um.edu.my/news/security-info), page has no date). The app shows the road time and "fare unavailable" | Drive-alone and shared car cost | **Aaron**, **Dafi** (parking) | Fuel: the official pump price published by the government (it changes, so keep it in config). Fuel use: state a typical figure and its source. Tolls: check whether openrouteservice returns toll estimates (if not, use a flat toll figure from the operator's published rates). Parking: Dafi asks UM in the same email as the shuttle question. | 13 Nov |
| 5 | **Public transport fares and coverage** (bus, LRT, MRT, UM shuttle) | **Partly open** (23 Dec 2026). Coverage: timetables found, see [coverage check](../research/transit-coverage-2026-12-23.md). Fares: feeder buses (T routes) RM1.00 per ride, read on the [MyRapid FAQ](https://myrapid.com.my/resources/faqs/) on 28 Dec 2026; LRT and other buses have no fare for a given trip, so they show "fare unavailable" ([what was checked](../research/commute-input-evidence.md#fares-checked-on-28-dec-2026)). **UM shuttle: free** (24 Dec 2026): the [UM student booklet, p. 19](https://ebook.um.edu.my/MRC/Brochures/YURAN_UG_INTERNATIONAL/files/basic-html/page19.html) says the campus shuttle is free in the study semester; Ary (UM student) confirms it for the off-campus routes, which the booklet does not name. Its times are in the [JPPHB timetable](../research/um-shuttle-timetable.md) (T1.4, Dafi, 22 Dec 2026) | Public transport option, route steps | **Aaron**, **Dafi** (finds the UM shuttle timetable) | Aaron checks the Prasarana GTFS timetables on 5 real routes and notes whether fares and the UM shuttle appear. If a fare is missing, use the operator's published fare chart and seed it. Dafi finds the UM shuttle timetable (stops, times, free or not); an email to UM transport only if it cannot be found. The shuttle is shown as scheduled, not live. | 8 Nov (coverage), 13 Nov (data) |
| 6 | **CO₂ emission factors** per mode (petrol car, e-hailing car, bus, LRT/MRT, motorbike) | UK DESNZ2026 CO₂-only proxy catalogue selected; [values and limits](../research/emission-methodology.md). Source extraction verified27Oct2026; Malaysian fleet/grid fit and production route-leg mapping pending. | CO₂ on the commute card | **Aaron** | Keep CO₂ separate from total CO₂e and vehicle-km separate from passenger-km. Use per-leg distances, explicit vehicle occupancy and named UK proxy sources; replace only with compatible documented local data. | 13 Nov |
| 7 | ~~**Utilities estimate**~~ **Dropped 12 Nov 2026 (Ary):** no utilities estimate in the app, because the bill depends on use | none | Utilities are not priced; real bills are added in the Household | - | Survey C9 stays in the survey for the report only. | - |
| 8 | **Data retention periods**: contract upload 30 days, closed Household 6 months, unattached Evaluation 90 days, Listing 30 days | PDPA 2010 Retention Principle (s.10) reasoning aligned with [schema.md §3](../engineering/schema.md#3-data-retention--deletion-schedule-draft) (22 Dec 2026): contract checks 30d (temporary private review); closed Households 6 calendar months (settle lingering balances, implemented in `household-cleanup.js`); unattached Evaluations 90d (search intent/price expiry); Listings 30d (prevent stale rooms); ended Chats 30d. Lecturer/legal sign-off still pending (`[DRAFT]`). | Privacy rules, scheduled deletion | **Gathan**, **Dafi** | Read the Retention Principle of the Personal Data Protection Act 2010 (data is kept no longer than needed for its purpose) and write one line of reasoning per period. If still unsure, Dafi asks the lecturer in the next email. | 13 Nov |
| 9 | **Match score weights** (sleep time, cleanliness, noise, cooking, smoking, pets, budget) | not set | Match score formula | **Aaron** (formula), **Aly** (input) | Survey F2 ranks what matters most when choosing a housemate. Turn the ranking into weights. **Proposed method (28 Dec 2026, Aaron and Aly still to approve):** 5 points for first place down to 1 for fifth; choices that the score does not use keep their place but count for nothing; each factor's share of the points is its weight. `node backend/scripts/match-weights.cjs <file>` calculates it. | 13 Nov |
| 10 | **AI provider, cost and quota** | Gemini API `gemini-3.5-flash-lite`, no charge per free-tier request ([pricing checked 6 Dec 2026](../research/ai-provider.md)). **Estimated shared project limits** from AI Studio chart lines (Ilham, 9 Dec 2026) are 15 requests/min, 250,000 input tokens/min and 500 requests/day. [ADR-0011](../../ADR.md) limits contract checks to team-written samples because Google may review free-tier content. | All AI features | **Ilham** | See [22 Dec trials and gaps](../../TASKS/T1/T1.3.md#10-provider-evidence). Verify exact limits in AI Studio. Claude requires billing and was excluded. | 8 Nov |
| 11 | **Free-plan limits** (openrouteservice, Cloudflare Worker, map tiles, AI free tier) | Partly open: limits, calls per screen and what the app shows are in [free-plan-limits](../research/free-plan-limits-2026-12-23.md) (23 Dec 2026). Open: confirm the openrouteservice numbers and its caching terms in the account, choose the map tiles | Commute, map, AI features | **Aaron** | The team uses free plans only, with no billing on any service. Write down each daily limit, estimate calls per day with caching, and decide what the app shows when a limit is reached. | 8 Nov |

## Status

User budget decision on 27 October 2026: **free only**. Assumption #11 now requires
a no-billing production alternative, not Google billing activation. See
[researched options and limits](../research/no-billing-production.md). Spark Auth/Firestore
remain; Worker/alternative-routing feasibility, transit and NFR1 remain open.

Official Prasarana GTFS ZIPs were inspected for assumption#5: [snapshot evidence](../research/free-transit-evidence.md)
identifies campus stops/route references, absent fare files and calendar expiry.
No timed origin-to-faculty route or actual fare is verified by these joins.

27 October 2026: Aaron checked official Maps pricing, SKU triggers, transit limits
and caching/display requirements. See [Maps readiness evidence](../research/maps-readiness.md).
Assumption #11's documentation research is recorded; actual billing/quota/budget
setup and measured workload remain pending. Assumption #5's five real route probes
remain not run, so coverage/fares are still unknown. No current value is marked
fully verified from documentation alone.

Assumption #6 now has source-verified CO₂-only UK proxy values and tested mixed-leg
calculation. This verifies extraction and arithmetic, not Malaysian calibration,
real route distances/coverage or production activation. See the methodology link
in the row and the versioned catalogue for exact IDs/cells/file hashes.

Keep this updated as you go: put the value found and the source in the "Current value" column, and add "Verified" with the date at the end of the row.


## Commute units after clarification (Ary, 11 Nov 2026)

[PRD Module 4](PRD.md#module-4-apartment-to-faculty-commute-guide) removes true monthly cost, monthly trip multipliers and attendance-day inputs. Fare evidence (#3–#5) is for a one-way Listing-to-faculty trip; CO₂ (#6) is per trip. Rent, deposit and any utilities estimate (#7) remain separate. The supplied UI's monthly totals, fares and durations are mock examples, not verified values.

Estimates are for leaving now (Ary, 11 Nov 2026), so there is no reference departure, peak adjustment or surge range to verify. Pickup/wait inclusion and usable transit legs remain **not verified** until Aaron/Dafi/Aly record evidence. Free routing must not be described as live traffic; sampling the same static route at different hours alone cannot establish a peak factor. Unknown rates or schedules show an unavailable estimate, never an invented default. First-years need no class schedule to use the guide.
