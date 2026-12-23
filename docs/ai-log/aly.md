# AI usage log: Aly

Add one entry per task, right after you finish it, in the same PR as the work. Copy the template from
[README.md](README.md). Do not guess or invent: write `not recorded` when something was not kept.

## 2026-12-24 · House rules · FR5.3

- **Human owner:** Aly Zakki Yaza
- **AI tool and model:** Codex (GPT-6)
- **Task:** Publish the separate Chores draft and implement House rules locally.
- **Prompts (exact):**
  > Okay, go ahead and push E7.5 to my feature branch and create the Draft PR targeting main. Send me the PR link, then let's continue with E7.6 House Rules on a separate branch.

  > Yes, implement the full feature locally

  > Okay, let's commit E7.6 following the team's format and prepare the draft PR. Don't push anything yet, show me the PR description first.
- **Output used:** [Chores draft #94](https://github.com/abqaryne/jiran/pull/94). Separate local E7.6 Android screen, model, Worker, fixtures and tests listed in [the task](../../TASKS/E7/E7.6.md).
- **How it was tested or checked:** [Commands and screenshots](../team/aly/e7-6/README.md). Build, lint, Checkstyle, 368 unit tests, 3 device tests, Worker smoke, Firestore checks and 566 Functions tests passed locally.
- **What the human changed or rejected:** Aly approved full local implementation. Other changes not recorded.
- **What the human understands and can explain:** TODO(Aly) confirm after reviewing the acceptance reset, membership check and atomic inbox update.
- **Limits:** Local emulators only. No E7.6 push or deployment. Release configuration and human review pending.
