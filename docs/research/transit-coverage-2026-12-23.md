# Public transport coverage check, 23 Dec 2026

For assumption #5 and story E0.2. **Needs human review.** This is timetable evidence, not an observed journey.

**Result: Pantai Dalam and Kerinchi to UM are covered**, except the Academy of Islamic Studies from Pantai Dalam (no journey found with at most two rides). Buses, not only the LRT, do the work: T789 and T815 reach campus.

| What | Value |
|---|---|
| Feeds | Prasarana `rapid-bus-kl`, `rapid-bus-mrtfeeder`, `rapid-rail-kl` through data.gov.my (CC BY 4.0), downloaded 23 Dec 2026, 03:21 UTC |
| Archive SHA-256 | bus `8683ccf9…3a76dc7`, feeder `8304c2f8…57f8a`, rail `07dc2483…d015f1` |
| Calendars end | bus 31 Mar 2027, feeder T815 22 and 24 Jan 2027, **rail 31 Dec 2026** (after that the LRT is left out and the app says so) |
| UM shuttle | T1.4 timetable (JPPHB, recorded 22 Dec 2026) |
| Method | `createTransitPlanner`, leaving Thursday 24 Dec 2026 at 08:00, at most two rides, stops within 1 km in a straight line |
| Limit of this check | Walking time here is a straight line at 1.2 m/s, for this check only. The app uses openrouteservice walking times, so its totals will differ |

Minutes and lines from each Area centre at 08:00:

| Faculty | Pantai Dalam | Kerinchi | Bangsar South | Section 17 PJ |
|---|---|---|---|---|
| fsktm | 58 min, T789 then T789 | 37 min, T815 then T815 | 54 min, T789 then T789 | 37 min, T815 |
| engineering | 36 min, T789 | 16 min, T815 | 32 min, T789 | 26 min, T815 |
| business_economics | 49 min, T789 then T789 | 16 min, T815 | 45 min, T789 then T789 | 27 min, T815 |
| arts_social_sciences | 48 min, T789 then T789 | 29 min, T815 then T815 | 44 min, T789 then T789 | 29 min, T815 |
| science | 50 min, T789 then T789 | 30 min, T815 then T815 | 46 min, T789 then T789 | 30 min, T815 |
| law | 30 min, T789 | 16 min, T815 | 26 min, T789 | 43 min, T815 |
| medicine | 52 min, T789 then T789 | 19 min, T815 | 48 min, T789 then T789 | 28 min, T815 |
| education | 48 min, T789 then T789 | 18 min, T815 | 44 min, T789 then T789 | 28 min, T815 |
| built_environment | 35 min, T789 | 17 min, T815 | 31 min, T789 | 28 min, T815 |
| dentistry | 37 min, T789 | 25 min, T815 | 33 min, T789 | 33 min, T815 |
| pharmacy | 53 min, T789 then T789 | 20 min, T815 | 48 min, T789 then T789 | 27 min, T815 |
| nursing | 53 min, T789 then T789 | 20 min, T815 | 48 min, T789 then T789 | 29 min, T815 |
| languages_linguistics | 50 min, T789 then T789 | 30 min, T815 then T815 | 46 min, T789 then T789 | 30 min, T815 |
| creative_arts | 38 min, T789 | 17 min, T815 | 33 min, T789 | 30 min, T815 |
| sport_exercise | 61 min, T789 then T789 | 32 min, T815 then T815 | 57 min, T789 then T789 | 32 min, T815 |
| islamic_studies | not found | 38 min, T815 then T815 | not found | 38 min, T815 |
| malay_studies | 51 min, T789 then T789 | 33 min, T789 | 47 min, T789 then T789 | 38 min, T815 |

## Refresh the timetable

Run this when a calendar above is about to end (four downloads per minute at most):

1. Download the three archives from `https://api.data.gov.my/gtfs-static/prasarana?category=<feed>` and extract each one into its own folder named after the feed, under an ignored folder such as `.gradle/transit/`.
2. `node backend/scripts/build-transit-data.cjs .gradle/transit <download time, ISO 8601>`
3. `npm test --prefix backend/functions`, then deploy the Worker.

Checked again on 23 Dec 2026: the official rail archive still ends on 31 Dec 2026, so a rebuild gives the same file. Do not extend its dates by hand. The Area to faculty journeys in the table above use buses only. Checked again on 28 Dec 2026: still the same rail archive (same SHA-256). Check again from 31 Dec 2026, and before 22 Jan 2027 for T815.

A feed older than 120 days is not used; the app then says that the schedule is missing.
