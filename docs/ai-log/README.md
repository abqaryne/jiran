# AI Usage Log

This folder is the team's **AI Usage Log**, an appendix of the final report. The lecturer allows full AI use (ADR-0012), so the log records which work AI did. Each member puts their own log in Appendix 2(b) of the report, and Ilham checks that all six are there.

## Rules

1. **Everyone logs their own AI use**, in `docs/ai-log/<name>.md` (one file per person). Git ignores these files, so keep a second copy, for example in Google Drive.
2. **Log it right away**, at the end of each task. Not at the end of the semester.
3. **Never invent anything.** If a prompt, a result or a number was not recorded, write `not recorded`. Do not write
   "tested" or "reviewed" unless it happened.
4. Keep the **exact prompts** (copy them). A short excerpt is fine in the entry if the full conversation is exported and kept.
5. The **human owner** fills in what they personally verified, changed and understood. An AI assistant may draft the entry
   but must leave those fields for the human, marked `TODO (owner)`.
6. Hours are not guessed: real hours go on the ClickUp task.

## Get your file back

The logs were in Git until 31 Dec 2026. Pulling the change that removed them deletes your copy. Get it back with this command (use your own name), then keep adding to it:

```bash
git restore --source=9809a39 docs/ai-log/<name>.md
```

## Entry template (matches Appendix 2(b): tool, prompts, how the output was used, tested and modified)

```markdown
## <YYYY-MM-DD> · <short task name> · <FR or area>

- **Human owner:** <name>
- **AI tool and model:** <for example Claude Code (Claude Sonnet 5.5), ChatGPT, Gemini, Codex>
- **Task:** <what you asked the AI to help with, one or two lines>
- **Prompts (exact):**
  > <prompt 1>
  > <prompt 2>
- **Output used:** <what was produced and where it went: files, PR link>
- **How it was tested or checked:** <commands run and results, screens compared, review by whom>
- **What the human changed or rejected:** <corrections, decisions, parts rewritten by hand>
- **What the human understands and can explain:** <the parts you can defend in the video or report>
- **Limits:** <anything not verified, assumptions, numbers that are still estimates>
```

## Last committed version of each file (31 Dec 2026)

| File | Who |
|---|---|
| [ary.md](https://github.com/abqaryne/jiran/blob/9809a39fb1832d6936e324c9c95111a2892f955d/docs/ai-log/ary.md) | Ary |
| [aaron.md](https://github.com/abqaryne/jiran/blob/9809a39fb1832d6936e324c9c95111a2892f955d/docs/ai-log/aaron.md) | Aaron (also holds Aaron's earlier Codex record of 27 October 2026) |
| [aly.md](https://github.com/abqaryne/jiran/blob/9809a39fb1832d6936e324c9c95111a2892f955d/docs/ai-log/aly.md) | Aly |
| [dafi.md](https://github.com/abqaryne/jiran/blob/9809a39fb1832d6936e324c9c95111a2892f955d/docs/ai-log/dafi.md) | Dafi |
| [gathan.md](https://github.com/abqaryne/jiran/blob/9809a39fb1832d6936e324c9c95111a2892f955d/docs/ai-log/gathan.md) | Gathan |
| [ilham.md](https://github.com/abqaryne/jiran/blob/9809a39fb1832d6936e324c9c95111a2892f955d/docs/ai-log/ilham.md) | Ilham (also checks that all six logs are in Appendix 2(b) of the report) |
