---
name: agent-ready-issue
description: Draft or create a GitHub/Jira issue an AI coding agent can finish without follow-up questions. Use when asked to write, create, refine or review an issue or ticket for an agent.
---

# Agent-Ready Issue

Turn a rough request into a short, scoped, self-contained issue an AI coding agent can implement in one PR. Works for any project or stack.

**Readiness test:** If an agent could start right away without asking a single question, the issue is ready. Otherwise it stays `Status: draft`.

## Do Not Hand to an Agent (Flag to User First)

Security, authentication, or personal-data changes; production incidents; large cross-repo refactors; open-ended requirements. Suggest a human owner or design discussion instead.

## Workflow

1. **Gather input.** Collect the user's request plus any linked ticket, log, screenshot, or code reference.
2. **Explore the repo (if available).** Read `AGENTS.md` / `CLAUDE.md` / `README` (and `docs/CODE_MAP.md` if present) for build, test, and lint commands. Locate relevant files and one similar existing implementation as a reference. Do not repeat repo-wide conventions in the issue—those belong in `AGENTS.md`.
3. **Check scope.** If the work spans multiple modules, touches more than ~10 files, or has independent goals, propose splitting into separate one-PR issues and confirm with the user.
4. **Fill gaps.** Ask only what cannot be inferred (expected behavior, edge cases, out-of-scope items, acceptance criteria) in a single batch—never one question at a time.
5. **Draft** using the template below. Keep it short: concrete bullets, no filler, no long link lists. Understandable without opening other docs.
6. **Gate.** Run the checklist. If acceptance criteria are missing or not verifiable, mark `Status: draft` and state what is missing.
7. **Restate in your own words (required).** Once the user agrees on the draft, do **not** create the issue yet. Restate in a few sentences without copying issue text:
   - **Goal:** what the user wants to achieve.
   - **Problem:** what is wrong/missing today and why it matters.
   - **Done looks like:** how anyone can tell it is finished.
   - **Not included:** what will deliberately be left alone.
   - **Assumptions:** anything inferred rather than stated.
   Ask the user to confirm or correct. If corrected, update the issue and restate again. Proceed only after confirmation.
8. **Create** where requested:
   - **GitHub:** pipe body via stdin (`gh issue create --title "..." --body-file - <<'EOF'`) so no temp file is left in the repo; add `--label` / `--assignee` if asked.
   - **Jira:** use the connected Jira tool's create-issue action with the body as description.
   - **Otherwise:** return the Markdown for the user to paste.

## Template

```markdown
## Title
[Area/Component] Verb + what to do

## Context (Why)
1–3 sentences: the problem and why it matters. Written for a newcomer.

## Task (What)
- Step 1: ...
- Step 2: ...

## Expected Behavior
- When <condition> → <result>
- Edge cases: <empty input / failure / invalid data / concurrency ...> → <handling>
(For bugs: Current vs. Expected, plus a short log or stack trace)

## Where to Look
- Relevant files/modules: `path/to/file`
- Reference implementation to follow: `path/to/similar/file`

## Out of Scope
- Do not change ...

## Acceptance Criteria (verifiable)
- [ ] <specific, measurable criterion>
- [ ] Tests cover <case A, case B, edge case C>
- [ ] Build, lint, and test commands pass

## Verification
Exact commands or steps the agent runs to confirm the work is done.

## Before You Start (for the implementing agent)
Before writing any code, restate in your own words the goal, the problem being solved,
what "done" means, and any assumptions you are making. Post it as the first comment
(or the top of the PR description). If anything is unclear, ask instead of guessing.
```

## Checklist Before Marking Ready

- [ ] Title names the area and action
- [ ] Scope fits one PR
- [ ] Self-contained (no need to read other docs to understand it)
- [ ] Expected behavior and edge cases are explicit
- [ ] Relevant files or a reference implementation are named
- [ ] Out-of-scope items are listed
- [ ] Every acceptance criterion is testable
- [ ] Verification commands or steps are given
- [ ] Understanding was restated and confirmed by the user
