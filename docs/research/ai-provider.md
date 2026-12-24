# AI provider: Gemini API free tier (E8.1, assumption #10)

Owner: Ilham. Written 6 Dec 2026. Decision: [ADR-0011](../../ADR.md#adr-0011-ai-runs-on-the-gemini-api-free-tier-from-the-worker).
Sources were read on 6 Dec 2026. The `ai.google.dev` links now redirect to `aistudio.google.com/docs/...`.

## Comparison

| | Gemini API, free tier | Claude API |
|---|---|---|
| Free plan | Yes. Flash and Flash-Lite are "Free of charge" ([pricing](https://ai.google.dev/gemini-api/docs/pricing)) | No (task constraint in [E8.1](../../TASKS/E8/E8.1.md)). Not run, because running it needs billing (ADR-0002) |
| Cost per request within the free quota | $0 | No free API plan. Paid cost per request was not measured |
| Free quota | `gemini-3.5-flash-lite`: **15 RPM, 250K input TPM, 500 RPD**. Read by Ilham on 9 Dec 2026 from the "Limit" lines on the AI Studio usage charts; the charts show no exact figure, so each value is read from where the line sits between the gridlines. Limits are per project, and RPD resets at midnight Pacific time ([rate limits](https://ai.google.dev/gemini-api/docs/rate-limits)). `gemini-3.8-flash`: not read | Not applicable |
| Paid price, for reference only (per 1M tokens, input / output) | `gemini-3.5-flash-lite` $0.30 / $2.50; `gemini-3.8-flash` $0.75 / $3.75 until 31 Dec 2026 | Not fetched |
| Content used to improve Google products | **Yes on the free tier** (No on paid) | Not applicable |
| Available in Malaysia | Yes ([regions](https://ai.google.dev/gemini-api/docs/available-regions)) | Not checked |
| Smoke test, 3 requests (9 Dec 2026, `backend/scripts/gemini-smoke.cjs`) | `gemini-3.5-flash-lite`: 3 of 3 correct; 1,568 ms, 13,721 ms and 560 ms. `gemini-3.8-flash`: 1 of 3 answered (correct, 3,790 ms); 2 failed with `provider-error` (a 5xx or network error; the code was not recorded). Second run with a new key, Flash-Lite only: 2 of 3 correct (934 ms, 1,117 ms), 1 `provider-error` | not run |
| Latency on the 20 sample requests (22 Dec 2026, Flash-Lite, two runs) | Median 1,326 ms and 1,277 ms; slowest 5,394 ms and 5,020 ms. All 40 requests were answered; 4 in the second run needed the one retry after a 503 | not run |
| Malay and English quality on the same inputs | Every filter right: 19 of 20, then 17 of 20. Over both runs: English 15 of 16, Malay 15 of 16, mixed 6 of 8. See [below](#the-20-sample-requests-22-dec-2026) | not run |
| Contract check, 22 Dec 2026 | 6 of 10 answered in 2,189–8,447 ms. Four HTTP 503 failures. [Provisional results](#e85-evidence-22-dec-2026) | not run |

**Model:** `gemini-3.5-flash-lite`, marked "Stable" on the [models page](https://ai.google.dev/gemini-api/docs/models). The models page names it for new projects, and it is the cheapest stable model if we ever leave the free tier. The model is a setting, not code, so it can change without a release.

**What 500 requests a day means.** The limit is shared by every user and all three AI features, because it is per project.
The [E8.5 run](ai-evaluation.md) used 81 calls including retries. The separate 20-request checks also consumed quota.
A 429 response returns `reason: 'quota'` so each feature can offer its fallback.

## The 20 sample requests (22 Dec 2026)

`node scripts/gemini-measure.cjs` (from `backend/`) sends 20 fictional requests (8 English, 8 Malay, 4 mixed) through the real
E3.5 search code and compares every filter with an answer written before the first run. The times were measured from one
laptop, not from the Worker, and include the retry. The four misses:

| Request | Run | What went wrong |
|---|---|---|
| "bilik medium in Pantai Dalam, 30 min to faculty max, boleh masak" | 1 and 2 | Read 30 minutes correctly, but also invented a maximum budget of RM300 |
| "at most 20 minutes to my faculty, aircon please" | 2 | Left out aircon |
| "perjalanan ke fakulti tidak lebih 15 minit, boleh memasak" | 2 | Left out cooking allowed |

All three requests contain a travel time. An invented budget would hide rooms, so the student must see and confirm the filters
before the search runs (`requiresConfirmation`). The prompt was not changed to fix these, so the result stays honest. The same
request can get a different answer on another run. This is a small check, not the E8.5 evaluation (50 requests, 90% target).

## E8.5 evidence (22 Dec 2026)

[The saved evaluation](ai-evaluation.md) used Flash-Lite from a laptop running Node. These results support the free-plan choice in ADR-0011. Claude was excluded because it requires billing, so relative speed and quality remain unknown.

- **Search** scored 44/50 (88%), below the 90% target. English scored 19/20, Malay 17/20 and mixed requests 8/10. Two timeouts count as misses. These fictional AI-drafted requests do not satisfy the PRD's survey source requirement. Keep this run separate from the two 20-request checks.
- **Contract check** found 17/29 risky clauses (58.6%) and flagged 3/63 safe clauses (4.8%). In the six answered agreements it found 17/17 and flagged 3/40 safe clauses, with three severity mismatches. The four unanswered agreements account for all 12 missed risks. Times above use the six successful [saved calls](ai-evaluation/contracts.jsonl). Human review of the agreements and reference answers remains pending.
- **Match reasons** returned nine AI-generated explanations and one rule-based fallback after HTTP 503. Student ratings were not recorded.

## Free-tier terms that affect Jiran

From the [Gemini API terms](https://ai.google.dev/gemini-api/terms), "Unpaid Services" section, effective 23 Mar 2026:

| Term | Effect on Jiran | Who decides |
|---|---|---|
| Google uses free-tier input and output to improve its products, and human reviewers may read it | Conflicts with the private contract check (ADR-0005) | Ary: send only sample agreements (8 Dec) |
| "Do not submit sensitive, confidential, or personal information" | A real tenancy agreement holds names, IC numbers and an address. **Only send sample agreements written by the team (fictional people).** Search requests and match reasons must not carry names, phone numbers or exact addresses | Ary: no-personal-data note on search; reasons send only the score breakdown (8 Dec) |
| Users must be 18 or older, and clients "likely to be accessed by individuals under 18" are not allowed | Some UM foundation students may be 17 (ADR-0006 lets any UM email register) | Ary: accepted as a risk, noted in the report (8 Dec) |
| The API is "for professional or business purposes, not for consumer use" | Jiran is a course project and demo, but its users are students | Ary: a limitation in report section 6 (8 Dec) |
| Access only "within an available region" | Malaysia is listed | settled |

The questions and Ary's answers (8 Dec 2026) are in [2026-12-06-gemini-free-tier-questions.md](../team/ilham/2026-12-06-gemini-free-tier-questions.md).

## How the key is kept

- Only the Worker calls Gemini. The code is [backend/functions/src/gemini-client.js](../../backend/functions/src/gemini-client.js). The Android app never calls Gemini.
- Aaron needs to configure and review the production Worker secret `GEMINI_API_KEY`. Production setup is not verified.
- The key travels in the `x-goog-api-key` header, never in the URL. The client logs nothing.
- Each call returns `{ok: true, data, aiGenerated: true}` or `{ok: false, reason}`, so every feature can fall back.

## Not verified

- The request format works: the 9 Dec 2026 smoke test used `systemInstruction`, `responseMimeType`, `responseJsonSchema` and the `x-goog-api-key` header, and got valid JSON back. `promptFeedback.blockReason` has not been seen live.
- Latency from the deployed Worker, and at busy times of day. One smoke-test call took 13.7 s, so E3.5 stops each try after 6 s. Why two 3.8 Flash calls failed is not known.
- Ilham reviewed all 20 provider examples on 24 Dec 2026. He accepted 18 and flagged #5 and #15 for Ary. Both ask for a cheap, quiet room near UM without a price or travel time. [Ary’s decision on #107](https://github.com/abqaryne/jiran/pull/107#issuecomment-8030461324) keeps the structured filters empty for both. Show “cheap”, “quiet” and “near UM” or their original Malay equivalents as unmatched. Do not infer rent or travel time. Unmatched phrases are outside this score. The recorded measurements retain the original key. The E8.5 expected filters also await human review.
- The 3.8 Flash free quota was not read.
