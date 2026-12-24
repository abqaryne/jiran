# T2.1 evidence · 23 December 2026

Tested main bd2d79f in isolation on macOS arm64 with Node 22.24.0 and demo-jiran. The QA branch was unchanged by the fetch.

## NFR1 · Partial

The k6 2.4.0 commute fixture ran locally with a 5-user warm-up, one-second think time and two 60-second measurement periods. Both completed all expected participants.

| Users | HTTP p95 | Maximum |
|---|---:|---:|
| 50 | 8.53 ms | 823.23 ms |
| 100 | 8.57 ms | 930.32 ms |

All 9,022 checks passed across the run, including five intentional rejection probes. Zero unexpected HTTP failures. The harness removed the token file. The raw console log, manifest and summary are local in the ignored backend/.firebase/t21-20261223/ directory.

This measures the synthetic getCommuteOptions callable. The Android Rooms screen queries Firestore directly and search.k6.js is a starter. Measure complete search with real commute estimates at both loads before claiming the three-second goal.

## NFR2 · Partial

- [Existing suite](rules.txt) passed connection checks, 41 allowed and 123 denied Household operations, and 207 allowed and 567 denied product operations. Counts are separate.
- [Supplemental suite](privacy.txt) passed 12 allowed and 23 denied operations including saved Rooms, Group access, Evaluation sharing and revocation.
- These are local Firestore results. A full access matrix, Storage coverage and device evidence remain outstanding.

### Phone visibility needs a decision

1. In the local emulator create verified A and B with no Connection and no phone-sharing opt-in. Have A save a fictional phone number.
2. Give both users membership in the same active Household. B reads users/{A}/private/phone.
3. Close the Household and repeat the read. Also test an unrelated student.

B received HTTP 200 while the Household was active and 403 after closure. The unrelated student received 403. The PRD section 8 phone row permits Household access. The NFR2 access paragraph requires a Connection. Confirm the intended policy with Gathan and Ary before treating this case as passed or failed. The test records this observation separately. No production rules were changed.
