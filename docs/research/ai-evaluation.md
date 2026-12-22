# AI evaluation (E8.5)

Owner: Ilham. Scoring rules written on 22 Dec 2026, before the first live run.

## Scoring rules, fixed before the run

| Evaluation | Rule |
|---|---|
| All | Each item is sent once through the real server function with the prompt as it is on this branch. The first saved answer is final. A failed call counts in the total and is also shown separately. Search keeps its built-in single retry after a 503. |
| Search (FR6.1) | A request is correct only when **every** filter equals the expected answer. List order does not matter. The `unmatched` words are not filters and are not scored. The PRD target is at least 90%. |
| Flag found (FR6.2) | A risky clause (listed in `references.json`) is found when the AI marks it Red flag **or** Check. |
| False alarm | A Red flag or Check on a clause that `references.json` does not list. |
| Level mismatch | A found clause where one side says Red flag and the other Check. It still counts as found and is reported separately. |
| Failed agreement | None of its risky clauses is found; it has no false alarms, because the app shows no result. Totals are given for all agreements and for answered ones only. |
| Match reasons (FR3.2) | Mean of the 1 to 5 ratings on the AI-written items, from at least 5 UM students outside the team who answered all 10. |
