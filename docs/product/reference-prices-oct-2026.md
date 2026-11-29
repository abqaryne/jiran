# October 2026 room price references — E2.4 Subtask 1

**Owner-reviewed (Gathan) — Ready for E2.4 Subtask 2 seeding (Pending Aly QA check)**

Gathan reviewed the candidate audit and supplied/approved the complete ranges below
on **2026-11-30**. The owner identifies these as whole-room monthly rent references
from October 2026 public advertisements, inspected **2026-11-30**. They are approved
estimates for fictional seed data, pending Aly's [T1.2](../../TASKS/T1/T1.2.md) check.
The assistant has not independently verified each supplied endpoint. Per-range
advertisement IDs and sample counts were not supplied; the earlier source audit is
preserved below and does not establish all approved endpoints.

## Repository findings

- No existing market reference sheet or survey results found in `docs/`; `data/`
  does not exist. T1.2 is `backlog`; [SURVEY.md](SURVEY.md) contains questions,
  not responses. [ASSUMPTIONS.md](ASSUMPTIONS.md) #1 still uses provisional weights.
- `backend/scripts/room-prices-fixture.cjs` is a disposable persistence-test
  fixture, not market evidence. Other match, commute and load fixtures do not
  establish rental ranges. No fixture values were reused as reference prices.
- Scope follows [PRD Module 2](PRD.md) and [E2.4](../../TASKS/E2/E2.4.md).
  No listings, seed script, config or schema changes are included.

## Owner-approved reference ranges

Whole-room monthly rent, excluding deposits and separate utilities charges. These
are owner-supplied estimates for seeding, not measured market-wide minima/maxima.
Every row has reference period **October 2026** and inspection date **2026-11-30**
as supplied by Gathan. Aly's survey comparison is pending for every row.

| Area | Room type | Min–max RM/month | Min–max sen/month | Source channels (owner-supplied) | Reference period | Inspected |
|---|---|---:|---:|---|---|---|
| Pantai Dalam | small | 350–450 | 35000–45000 | Mudah.my / iBilik | October 2026 | 2026-11-30 |
| Pantai Dalam | medium | 450–650 | 45000–65000 | Mudah.my / iBilik | October 2026 | 2026-11-30 |
| Pantai Dalam | master | 700–900 | 70000–90000 | Mudah.my / iBilik | October 2026 | 2026-11-30 |
| Kerinchi | small | 450–600 | 45000–60000 | Mudah.my / iBilik | October 2026 | 2026-11-30 |
| Kerinchi | medium | 600–850 | 60000–85000 | Mudah.my / iBilik | October 2026 | 2026-11-30 |
| Kerinchi | master | 850–1150 | 85000–115000 | Mudah.my / iBilik | October 2026 | 2026-11-30 |
| Bangsar South | small | 600–800 | 60000–80000 | iBilik / Mudah.my | October 2026 | 2026-11-30 |
| Bangsar South | medium | 800–1200 | 80000–120000 | iBilik / Mudah.my | October 2026 | 2026-11-30 |
| Bangsar South | master | 1100–1500 | 110000–150000 | iBilik / Mudah.my | October 2026 | 2026-11-30 |
| Section 17 PJ | small | 400–550 | 40000–55000 | iRumah / Mudah.my | October 2026 | 2026-11-30 |
| Section 17 PJ | medium | 550–750 | 55000–75000 | iRumah / Mudah.my | October 2026 | 2026-11-30 |
| Section 17 PJ | master | 800–1100 | 80000–110000 | iRumah / Mudah.my | October 2026 | 2026-11-30 |

Universiti / LRT is a catchment, not an additional priced area. Future fictional
listings should use one of the approved areas; no walking-time claim is implied.

## Earlier source audit (public advertisements; inspected 2026-11-30)

Only minimal price facts and source identifiers are retained. No advertisement
descriptions, advertiser identities, contacts, street/unit addresses or photos
are reproduced. Source IDs allow manual lookup without retaining address-bearing
advertisement titles or URL slugs. No scraping, bulk import or advertiser contact
was performed.

| ID | Site / locator | Facts retained | Evidence quality and exclusions |
|---|---|---|---|
| S1 | [Mudah](https://www.mudah.my/), advertisement ID `115832428` | Pantai Dalam, medium, RM450 / 45000 sen monthly; October 2026 intake | Detail page opened. Bills included. Relative posting time cannot establish October publication. Portal area label differs from advertised area; do not count twice. |
| S2 | [Mudah](https://www.mudah.my/), advertisement ID `115795250` | Pantai Dalam vicinity, medium, RM420 / 42000 sen without air conditioning; RM665 / 66500 sen with air conditioning; available 2026-10-01 | Search result only; detail URL redirects to general listings. Displayed posting date 21 September has no explicit year. Two options from one advertisement, not two independent samples. Area and historic price need manual confirmation. |
| S3 | [iRumah Section 17 index](https://irumah.co/petaling-jaya/section-17), detail IDs `7107802` and `7468260` | Master RM900 / 90000 sen dated 2026-10-20; medium RM560 / 56000 sen dated 2026-10-09 | Index opened; both detail pages failed to load. Search snippet and opened index differ on the medium row date; reconfirm. Master detail locator suggests potentially broader area coverage. Single-room entries excluded from small category. |
| S4 | [iBilik Bangsar South index](https://www.ibilik.com/locations/malaysia/kuala-lumpur/pantai/bangsar-south/page/5) | Medium, RM1600 / 160000 sen monthly, availability 2026-10-01 | Index opened; Wi-Fi and water-service bundle, rent-only amount unknown. Pagination changes; October publication not established. |

## Rules for using this sheet and completing QA

1. Gathan checks a small number of dated public advertisements by hand and
   records area, explicit room type, monthly whole-room amount, source ID and
   advertisement date. Keep access date separate. Retain only these facts.
2. Aly checks against T1.2 responses and records source, sample count and outcome.
   Gathan has reviewed and approved the ranges; Aly's comparison is **not verified**.
3. Use only comparable whole-room prices for a range. Exclude per-person/shared-bed
   prices, whole studios, unclear room types and unknown dates. Do not subtract
   invented utilities allowances from bundled prices; find rent-only evidence.
4. Monetary conversion is `sen = RM × 100`, stored as safe integers per
   [schema.md](../engineering/schema.md). `master`, `medium`, `small` are the
   schema's room types. Advertisement labels “middle” map to `medium`; “single”
   describes occupancy and must not automatically map to `small`.
5. Keep room-price weights separate: assumption #1 requires survey evidence;
   these advertisements cannot verify or replace `1.3 / 1.0 / 0.7`.
6. Report these as owner-approved reference estimates from public advertisements,
   October 2026, inspected 2026-11-30, pending Aly QA. Keep the distinction between
   owner-supplied ranges and independently inspected source facts. Aly should
   record endpoint evidence and sample counts before claiming full verification.
7. Future seed data must remain fictional, labelled `isSample: true`, and use
   approved ranges without copying listing text, names, phones, street/unit
   addresses or external photos. No utilities estimate or survey weight is derived
   from the ranges.

**Review outcome:** Gathan approves Subtask 1 for Subtask 2 seeding, pending Aly's
QA check against T1.2. Subtask 2 is not implemented in this work.
