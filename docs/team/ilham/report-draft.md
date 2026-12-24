# T4.1 | Ilham’s report draft

## 4. AI usage statement

AI tools helped draft code, tests and report text. Appendix 2(b) documents prompts, outputs and checks. Gemini interprets housing requests and flags tenancy clauses. Code calculates compatibility and CO₂. Rules explain Matches at launch. Students can edit AI-generated filters or search manually. The private contract check includes a “Not legal advice” warning.

## 6. Impact, limitations and future work

Jiran supports SDG 11.1 by helping students compare rent and estimated commuting costs. Of 30 self-identified current UM students surveyed, 25 rated natural language search 4 or 5 out of 5 for importance [1].

In local tests, Gemini converted 44 of 50 requests correctly (88%, below the 90% target). Twice, it interpreted a budget as an exact rent, which could hide cheaper Rooms. Across ten sample agreements, it flagged 17 of 29 risky clauses and raised three false alarms on 63 safe clauses. Four agreements received no answer. These results are provisional because humans have yet to check the AI-drafted agreements and answer key.

Gemini’s free tier requires users aged 18 or older. The API is not intended for consumer use, and Google may use submitted content. Before launch, assess a suitable paid plan or another provider, verify the samples and retest search with student-written requests.

## Assembly notes for Dafi and Aaron (exclude from report)

| Passage | Evidence and limits |
|---|---|
| 4 | The [existing draft](../aaron/report-drafts.md) already uses 400 words. Trim at least 52 words before inserting this statement. Check [development logs](../../ai-log/) and [PRD §6](../../product/PRD.md) (FR6.1–6.3, FR3.2). [Search previews](https://github.com/abqaryne/jiran/blob/c9908b42d459a9615e73a1148ee6819c8c652e80/docs/team/ilham/e3.5-screens/README.md) use fictional answers. Live integration is not verified. |
| 6 [1] | Jiran UM Housing & Commute Survey, columns B and X, rows 2–32. Of 31 respondents, 30 identified as current UM students. Among them, 11 chose 4 and 14 chose 5. Preference only. Include this citation in the references. |
| 6 | [22 December evaluation](https://github.com/abqaryne/jiran/blob/ff156d5341a3fd47e760429f7ace199308362203/docs/research/ai-evaluation.md) used Node locally. Counts include failures. Match ratings were dropped under ADR-0011. Check for updated evidence before assembly. |
| 6 | [ADR-0011](../../../ADR.md) records the provider restrictions. Use fictional agreements only. A paid plan alone does not establish consumer eligibility. |
