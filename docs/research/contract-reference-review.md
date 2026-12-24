# E8.2 · Independent AI review of fictional agreements

GPT-6.3 Astra classified all clauses using the [project rubric](../../backend/functions/src/contract-check.js) before opening the [original key](../../backend/functions/fixtures/contracts/references.json). The reviewer knew the aggregate task results. This is an AI comparison only. It provides no legal advice or human approval.

**81 of 92 labels matched.** The reviewer retained all 29 original risks, raised seven severity levels and flagged four additional clauses. Original totals were 15 Red flag, 14 Check and 63 OK. Proposed totals are 22, 11 and 59. Ilham and Aly still need to check the references. The 22 Dec scores retain the original key.

| Agreement | Original Red flag | Original Check | Original OK | Proposed changes |
|---|---|---|---|---|
| 01 | 4, 7 | 6 | 1–3, 5, 8–9 | 6 → Red |
| 02 | 3, 5, 8 | 4 | 1–2, 6–7, 9 | None |
| 03 | 6 | 4, 9 | 1–3, 5, 7–8, 10 | 4 → Red |
| 04 | 7 | 2, 5 | 1, 3–4, 6, 8 | 5 → Red, 8 → Check |
| 05 | 9 | 5, 8 | 1–4, 6–7 | 5 → Red |
| 06 | — | 7 | 1–6, 8–9 | None |
| 07 | 3, 8 | 6 | 1–2, 4–5, 7, 9 | 6 → Red, 7 → Check |
| 08 | 4, 7 | 9 | 1–3, 5–6, 8, 10 | 6 → Check, 9 → Red |
| 09 | 10 | 5–6 | 1–4, 7–9 | 6 → Red |
| 10 | 2, 4 | 6 | 1, 3, 5, 7–9 | 8 → Check |

## Reasons for the differences

**OK → Check** for 04.8, 07.7, 08.6 and 10.8. All four refer to actual utility bills but omit the split formula. Ask how the share is calculated. The omission alone does not establish an unfair charge.

**Check → Red flag** for the seven clauses below.

- **01.6** The fixed utility fee can change without a stated notice period or limit.
- **03.4** The RM20 daily late fee has no stated cap.
- **04.5** The RM150 cleaning deduction applies even if the room is clean.
- **05.5** Another tenant’s default can leave one tenant liable for the full rent.
- **07.6** A tenant pays for common-area damage regardless of who caused it.
- **08.9** The landlord can withdraw included internet without notice.
- **09.6** The tenant funds repairs first and reimbursement is discretionary.
