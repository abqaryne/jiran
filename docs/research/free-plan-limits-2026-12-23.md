# Free-plan limits, read 23 Dec 2026

For assumption #11 and story E0.2. **Needs human review.** Published limits, not a load test (that is T2.2).

| Service | Free limit | Source | Checked how |
|---|---|---|---|
| openrouteservice, Standard plan: directions (walking and road time) | 2,000 a day, 40 a minute | [plans](https://account.heigit.org/info/plans) | Read on the page, 28 Dec 2026 |
| openrouteservice: matrix (Room cards, walks to stops) | 500 a day, 40 a minute, 3,500 cells a request | [plans](https://account.heigit.org/info/plans); [hosted API restrictions](https://giscience.github.io/openrouteservice/hosted-api-restrictions) | Read on the pages; the day and minute limits on 28 Dec 2026 |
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

## openrouteservice terms, read 28 Dec 2026

From the [terms](https://account.heigit.org/info/tos) and the [FAQ](https://account.heigit.org/info/faq-and-contact).

| Question | What the page says | Jiran |
|---|---|---|
| May we cache? | "HeiGIT encourages re-using results from previous requests." We judge ourselves when to calculate again | Kept for 7 days in Workers KV |
| Credit line | "© openrouteservice by HeiGIT \| Data from OpenStreetMap" | Used word for word since 28 Dec 2026, shown with the estimates |
| Licence of the results | CC-BY-SA 4.0 | Named here and in Aaron's report draft |
| Personal data | Must not be sent | Only coordinates of an area centre or stop and a faculty |
| Key | One account for each person; the key must stay on the server | Worker secret `ORS_API_KEY` |
| Over the limit | 403 for the day, 429 for the minute; repeated excess can block the account | The app shows "unavailable" |

An academic project may ask for the Collaborative plan with an organisation email: 10,000 directions and 2,500 matrix requests a day, also free. Not needed for the demo.
