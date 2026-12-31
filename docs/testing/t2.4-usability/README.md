# T2.4 Usability test: session guide

Target: 8 to 10 UM students who are not on the team, SUS at least 68, task success at least 80% ([PRD](../../product/PRD.md)).
One session takes about 20 minutes: pre-test form, five tasks, post-test form. Nobody has run it yet.

## Make the forms

1. Open [script.google.com](https://script.google.com), start a new project, paste [usability-forms.gs](usability-forms.gs) and save.
2. Run `createForms` once and allow access. The log shows the tester link and the edit link of both forms.
3. Open both tester links in a private window. If one asks for a login, change who can respond in the form's publish settings. Send one trial answer in each, then delete it.

| Form | When | What it asks |
|---|---|---|
| Pre-test, 3 minutes | Before the tester sees the app | Consent, background, how they look for a room today, four abilities (1 to 5) |
| Post-test, 5 minutes | After the five tasks | Ease of each task, SUS, the same four abilities, opinion, then the team member's page |

## Run a session

Use **Jiran sample** on a phone or the emulator. Its data is fictional and starts the same every time, so close and reopen it for each tester. Do every task once yourself first.

Say: "We are testing the app, not you. Please think aloud. You can stop at any time." Give the tester a code (T1, T2, ...) and the pre-test form first, because it asks for consent. Stop if they answer "No" or are not a UM student. Do not record a face, voice or screen without permission.

Read one task at a time. Do not explain the app. Help only when the tester asks or has been stuck for 2 minutes, and then mark it "with help".

| # | Read this to the tester | FR | Completed when |
|---|---|---|---|
| 1 | You need a small room for RM500 a month or less. Find one and open it. | FR2.2 | A small Room of RM500 or less is open |
| 2 | How long does public transport take from this room to your faculty, and how much is it? | FR4.1, FR4.3 | They say the time and the fare on the screen |
| 3 | You like this room. Ask the Host about it. | FR3.3 | The request is sent |
| 4 | Find a housemate who lives like you. Tell me one reason why you match. | FR3.1, FR3.2 | The questions are answered, one match is open and they read a reason |
| 5 | You received a tenancy agreement. Use the app to check it, and find a clause you should worry about. | FR6.2 | They point to a clause marked Red flag |

Then give the post-test form, with the same code. The team member fills in the last page.

## Results

Run `calculateResults` in the same script. Only full answers count.

- **SUS:** the mean score out of 100. It is not a percentage.
- **Task success:** tasks completed **without help**, out of all tasks. "With help" is reported separately.
- **Before and after:** the mean of the same four abilities out of 5, for testers whose code is in both forms. With 8 to 10 testers this is a first signal, not proof, and "With Jiran" is their opinion after one try.
- **Match reasons:** the mean out of 5, for the PRD's metric on match reasons.

Keep the raw answers. Say "sample data" in the report: travel times, match results and the contract check in Jiran sample are fixed examples, so this test measures ease of use, not whether the answers are right.
