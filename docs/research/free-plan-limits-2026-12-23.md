# Free-plan limits, read 23 Dec 2026

For assumption #11 and story E0.2. **Needs human review.** Published limits, not a load test (that is T2.2).

| Service | Free limit | Source | Checked how |
|---|---|---|---|
| openrouteservice, Standard plan: directions (walking and road time) | 2,000 a day, 40 a minute | [restrictions](https://openrouteservice.org/restrictions/), [plans](https://openrouteservice.org/plans/) | Search excerpt only: the pages came back empty. **Confirm in the account dashboard** |
| openrouteservice: matrix (Room cards, walks to stops) | 500 a day, 40 a minute, 3,500 cells a request | same; [hosted API restrictions](https://giscience.github.io/openrouteservice/hosted-api-restrictions) | Only the 3,500 cells were read on the page itself |
| Cloudflare Workers | 100,000 requests a day, 10 ms CPU a request or Cron run, **50 outgoing requests** each, 5 Cron Triggers an account | [limits](https://developers.cloudflare.com/workers/platform/limits/) | Documentation |
| Workers KV | 100,000 reads and 1,000 writes a day, 1 GB | [KV limits](https://developers.cloudflare.com/kv/platform/limits/) | Documentation |
| Gemini `gemini-3.5-flash-lite` | 15 a minute, 500 a day | [assumption #10](../product/ASSUMPTIONS.md) | Read by Ilham in AI Studio, 9 Dec 2026 |
| Firebase Auth and Firestore (Spark) | see [no-billing-production.md](no-billing-production.md) | there | not read again |
| Map tiles | not recorded: no tile provider is chosen yet | - | Decide with the map page (E4.4) |

## How many calls one screen costs

| Action | Directions | Matrix | KV writes |
|---|---|---|---|
| Rooms list, for each group of up to 30 Listings with a place not in the cache | 0 | 1 | 1 for each new place |
| Room details, new place | up to 2 | up to 2 | up to 4 |
| Transit route page after Room details | 0 | 0 | 0 |
| Anything already in the cache (7 days) | 0 | 0 | 0 |

A place is an origin rounded to about 11 m together with a faculty, so Listings that use the centre of their area share one entry. The matrix limit (500 a day) is reached first. Real use is `not measured`.

## What the app shows at a limit

- openrouteservice limit: cards keep "estimate unavailable" and Rooms stay usable; Room details mark the mode as unavailable.
- More than 20 commute requests a minute from one student: HTTP 429, shown the same way.
- KV limit: no error, only more openrouteservice calls.
