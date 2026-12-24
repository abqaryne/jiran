# Sample tenancy agreements (E8.2, FR6.2)

Ten **fictional** tenancy agreements for testing and evaluating the contract check. The Jiran team wrote them
from common clauses (deposit, notice, repairs, utilities). Every name, place and amount is invented; none of
them is a real contract and they hold no real personal data (PDPA 2010). Amounts are not estimates of real rents.

- `agreement-01.txt` ... `agreement-10.txt`: one agreement each, clauses numbered `1.`, `2.`, ... at the start of a line.
- `references.json`: the risky clauses of each agreement (`red_flag` or `check`) with a one-line reason, written
  before any AI run. Every clause not listed is expected to be `ok`.

These are the **only** agreements that may be sent to Gemini, in tests, the evaluation (E8.5) and the demo
(ADR-0011, Ary 8 Dec 2026). `checkContract` refuses any other text.

Status: drafted by the AI assistant on 22 Dec 2026. Ilham and Aly have not checked the agreements or the
reference answers yet (Aly checks, per TASKS/E8/E8.2.md).
