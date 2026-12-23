# Gemini free tier: questions for Ary (E8.1)

From: Ilham · 6 Dec 2026 · Story E8.1 · Related: [ADR-0005](../../../ADR.md), [ADR-0006](../../../ADR.md), [ADR-0011](../../../ADR.md)
Evidence: [docs/research/ai-provider.md](../../research/ai-provider.md)

## Background

We use the Gemini API **free tier** for all three AI features (FR6.1 search, FR3.2 match reasons, FR6.2 contract check),
because ADR-0002 allows free plans only and the Claude API has no free plan. The Gemini API terms
([ai.google.dev/gemini-api/terms](https://ai.google.dev/gemini-api/terms), "Unpaid Services", effective 23 Mar 2026, read
6 Dec 2026) contain four rules that clash with what the PRD promises.

| # | Free-tier rule | What it clashes with |
|---|---|---|
| 1 | Google uses input and output to improve its products, and human reviewers may read it | ADR-0005: the contract check is private |
| 2 | "Do not submit sensitive, confidential, or personal information" | FR6.2: a real tenancy agreement holds names, IC numbers and an address |
| 3 | Users must be 18 or older; no apps likely to be used by people under 18 | ADR-0006: any UM student email may register, and some foundation students may be 17 |
| 4 | The API is "for professional or business purposes, not for consumer use" | Jiran's users are students (consumers) |

## Questions

### Q1. What may the contract check send to Gemini? (rules 1 and 2)

| Option | Effect |
|---|---|
| **A. Sample agreements only (recommended)** | For the demo and the evaluation (10 agreements, E8.5) we only use agreements the team writes with fictional people. The app tells users not to upload a real agreement while it runs on the free tier. FR6.2 works as specified, but only on sample data. |
| B. Remove personal data first | The Worker removes names, IC numbers, phone numbers and addresses before sending. This is harder to build, will miss some, and still sends the confidential clauses. |
| C. Drop the AI from the contract check | Use a rule-based keyword checklist instead. FR6.2 loses its AI summary, and the PRD and evaluation change. |

### Q2. What may search and match reasons send? (rule 2)

Recommended: the search request goes as typed, and the screen shows "Do not type names, phone numbers or addresses". Match
reasons send only the score breakdown from `match.js`, never names or profile text. Agree or change?

### Q3. Age (rule 3)

| Option | Effect |
|---|---|
| **A. Ask "I am 18 or older" at sign-up and hide the AI features otherwise (recommended)** | Small change to E1.x. Under-18 users get manual filters, rule-based reasons and no contract check. |
| B. Accept the risk for a course project | Nothing to build. We note the limit in the report. |

### Q4. "Not for consumer use" (rule 4)

Recommended: we treat Jiran as a course project and demo, and write this as a limitation in report section 6 ("a real launch
needs a paid plan or another provider"). Agree?

### Q5. PRD wording

The PRD still says "Gemini API or Claude API (decision pending)" (section 6, the stack table in section 9, and open question 3).
May Ilham change it to "Gemini API free tier (ADR-0011)" in the E8.1 PR, or will you change it?

## What happens until you answer

Ilham sends only team-written sample data to Gemini, and no AI request carries names, phone numbers or exact addresses.
Nothing is deployed and no real user data is sent. Please reply with the option for each question; Ilham writes the answers
into ADR-0011 (as an update) and the task files E3.5, E6.3, E8.2 and E8.3.

## Answers (Ary, 8 Dec 2026)

| # | Answer |
|---|---|
| Q1 | **A.** Contract check sends only team-written sample agreements with fictional people; the app tells users not to upload a real agreement while Jiran runs on the free tier. |
| Q2 | **Agreed.** Search goes as typed, with the "Do not type names, phone numbers or addresses" note on the screen; match reasons send only the score breakdown from `match.js`. |
| Q3 | **B.** Accept the risk for a course project; no age question at sign-up. Note the limit in the report. |
| Q4 | **Agreed.** Course project and demo; write it as a limitation in report section 6. |
| Q5 | **Ilham changes the PRD** to "Gemini API free tier (ADR-0011)" in the E8.1 PR. |

Ilham: write these into ADR-0011 (as an update) and the task files E3.5, E6.3, E8.2 and E8.3, as planned above.
