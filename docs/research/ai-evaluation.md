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

## Result in short

| Feature | Measured on 22 Dec 2026 | Target |
|---|---|---|
| Plain-language search | **44 of 50 correct (88%)** | at least 90%: **not met** |
| Contract check, all 10 agreements | **17 of 29 risky clauses found (58.6%)**, false alarms on 3 of 63 safe clauses (4.8%). Four agreements got no answer from Gemini | report both rates |
| Contract check, the 6 answered agreements | 17 of 17 found, false alarms on 3 of 40 safe clauses (7.5%) | |
| Match reasons | mean rating: **not recorded** (no student has rated them yet) | report the mean |

**The contract numbers are provisional:** the AI assistant drafted the agreements and the reference answers, and no human has checked them.

Model `gemini-3.5-flash-lite`, free tier, called from one laptop with Node (not from the Worker). All times are UTC; Malaysia is 8 hours ahead.

| Run | Time (UTC) | Calls | Gemini's replies |
|---|---|---|---|
| Search | 12:53:41 to 12:57:51 | 61 (11 were the built-in retry) | 48 answers, 11 HTTP 503 (overloaded), 2 timeouts at 6 s |
| Contracts | 12:57:57 to 12:58:50 | 10 | 6 answers, 4 HTTP 503 |
| Match reasons | 12:59:03 to 12:59:40 | 10 | 9 answers, 1 HTTP 503 |

## Independent AI review of the search key (24 Dec 2026)

GPT-6.3 Astra derived filters for all 50 [requests](../../backend/functions/fixtures/search-evaluation-requests.json) from the text and supported vocabulary before seeing the answer key or saved model outputs. All 50 draft entries were consistent with a closest-fit reading. The original score of 44/50 measures agreement with those filters. It does not measure whether every preference was satisfied. Human review remains pending.

| Request IDs | Interpretation for Ilham and Aly to check |
|---|---|
| 2, 11, 15, 22, 31, 35, 43, 44, 50 | “Under”, “below” and “bawah” are strict. The app includes rent at the ceiling and the model schema takes whole ringgit. |
| 3, 17, 23, 37, 41, 48 | A gender filter can include unrestricted listings. It cannot guarantee a single-gender household. In 48, “housemate semua perempuan” describes housemates. Consider leaving gender unrestricted and showing that preference as unmatched. |
| 14, 34 | No filter checks whether the room accommodates two people. |
| 42 | “Dekat” can mean in or near Bangsar South. The area filter selects the named area. |
| 7, 13, 33, 49 | The key treats an explicit minimum as a lower bound and a single budget as a ceiling. |
| 10, 18, 30, 38, 47 | No supported filter captures these requests. Empty filters can score correctly even if the search is unhelpful. |

Requests 13 and 33 gained an extra minimum, 27 reversed the minimum and 46 lost an amenity. Requests 35 and 50 timed out. The revised E3.5 instructions came after this run. No new accuracy measurement is available.

The [separate clause review](contract-reference-review.md) raises 11 differences. Neither review changes the frozen keys, replaces student requests or supplies ratings.

## Search (FR6.1)

| Language | Requests | Correct filters | Percentage | Wrong filters | Failed calls |
|---|---|---|---|---|---|
| English | 20 | 19 | 95% | 1 | 0 |
| Malay | 20 | 17 | 85% | 2 | 1 |
| Mixed Malay and English | 10 | 8 | 80% | 1 | 1 |
| **All** | **50** | **44** | **88%** | **4** | **2** |

Of the 48 requests that got an answer, 44 were correct (91.7%). The PRD target is compared with 88%, because a failed call also fails the student.

| # | Request | What went wrong |
|---|---|---|
| 13 | "my budget is RM700 a month, I want to cook and I drive so I need parking" | Also set RM700 as the minimum, so cheaper rooms would be hidden |
| 33 | "bajet saya RM680 sebulan, saya nak memasak dan perlu parkir kereta" | The same: RM680 as both minimum and maximum |
| 27 | "bilik utama ada penghawa dingin, sewa sekurang-kurangnya RM650" | Read "sekurang-kurangnya" (at least) as a maximum |
| 46 | "max 25 minit nak pergi faculty, mesti ada washing machine" | Left out the washing machine |
| 35 | "bilik berperabot dekat stesen LRT, bawah 530" | No answer in 6 s |
| 50 | "nak bilik dalam 30 minit dari faculty, ada aircond, below RM700" | No answer in 6 s |

Three of the four wrong answers are about the budget. The student sees and confirms the filters before the search runs, and a failed call shows the manual filters.

## Contract check (FR6.2), provisional

| Agreement | Clauses | Risky clauses | Flags found | False alarms | Level mismatches | Gemini answered |
|---|---|---|---|---|---|---|
| 01 | 9 | 3 | 0 | 0 | 0 | No (503) |
| 02 | 9 | 4 | 4 | 0 | 0 | Yes |
| 03 | 10 | 3 | 3 | 0 | 0 | Yes |
| 04 | 8 | 3 | 0 | 0 | 0 | No (503) |
| 05 | 9 | 3 | 3 | 1 | 2 | Yes |
| 06 | 9 | 1 | 1 | 0 | 0 | Yes |
| 07 | 9 | 3 | 0 | 0 | 0 | No (503) |
| 08 | 10 | 3 | 3 | 2 | 1 | Yes |
| 09 | 10 | 3 | 3 | 0 | 0 | Yes |
| 10 | 9 | 3 | 0 | 0 | 0 | No (503) |
| **All 10** | **92** | **29** | **17 (58.6%)** | **3 (4.8% of 63 safe clauses)** | **3** | **6 of 10** |

- All 12 risky clauses not found are in the four agreements Gemini did not answer. How the AI reads those four is **not measured**, so "17 of 17" describes six agreements only.
- The false alarms are "Check" on ordinary clauses: Rent (05 and 08) and Utilities (08).
- In the three level mismatches the AI said Red flag where the reference says Check: Liability for rent and Guests (05), Internet (08).
- `checkContract` does not retry after a 503, while search does. The app shows "Try again" in this case.

## Match reasons (FR3.2): ready for raters

- Ten fictional pairs (`match-rating-pairs.json`) were scored by the real `match.js` and explained by the real `explainMatch`. Gemini got only factor and code words, no answers, score or names.
- Nine items are AI-written. Item 9 fell back to rule reasons after a 503, so it is marked "not AI" on the sheet and its ratings are left out of the AI mean.
- Items 6 to 10 are in Malay. **No Malay speaker has checked them.**

For Aly:

1. Recruit at least 5 UM students outside the team who read English and Malay, and get their consent (it is on the sheet).
2. Give each one [the rating sheet](ai-evaluation/match-reason-rating-sheet.md) and a code (R1, R2, ...). Collect no names.
3. Type one line per student into [match-reason-ratings.csv](ai-evaluation/match-reason-ratings.csv), for example a code followed by ten numbers from 1 to 5.
4. Run `node scripts/ai-evaluate.cjs ratings` in `backend/`. It prints the mean once 5 students have answered all ten.

## Limits

- The 50 requests are **fictional and AI-drafted, not survey answers**. The PRD (section 6) asks for survey-written requests, but the survey has no question that collects them and the repository holds no answers.
- No human has checked the expected filters or the contract reference answers yet (Ilham and Aly). A correction later is reported next to these scores, not instead of them.
- This is one run at one time of day. The same request can get a different answer on another run, and 503 errors vary with Google's load.
- The prompts were not tuned after the run.

## Files

| File | What it holds |
|---|---|
| `backend/functions/fixtures/search-evaluation-requests.json` | the 50 requests, expected filters and how they were decided |
| `backend/functions/fixtures/contracts/` | the 10 agreements and `references.json` |
| `docs/research/ai-evaluation/*.jsonl` | every saved answer, with time, model, HTTP status and Gemini's raw text |
| `backend/scripts/ai-evaluation-score.cjs` | the scoring rules in code |

`node scripts/ai-evaluate.cjs report` (in `backend/`) recomputes the search and contract tables from the saved answers without calling Gemini.
