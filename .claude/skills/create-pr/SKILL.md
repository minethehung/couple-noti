---
name: create-pr
description: "Create a GitHub Pull Request using the team's standard PR template. Use when the user asks to create/open a PR, /create-pr, or prepare a PR description from the current branch."
---

# Create PR

Create a GitHub Pull Request on `main` (or the specified base branch) using `gh pr create` and the team's standard PR template.

## Steps

1. **Inspect branch & diff (no guessing)**:
   ```bash
   git status -sb
   git log --oneline origin/main..HEAD
   git diff --stat origin/main...HEAD
   ```
   - If there are uncommitted changes, ask before committing/pushing (Commit Gate).
   - Ensure Spotless passes before pushing (`bash .agents/skills/verify/scripts/verify.sh format-check`).
   - Ensure the current branch is pushed (`git push -u origin <branch>`) before running `gh pr create`.

2. **Check reviewers / coworkers (if requested to tag someone)**:
   ```bash
   gh api repos/:owner/:repo/collaborators --jq '.[].login'
   ```

3. **Build the PR title & body from real diff + test evidence**:
   - **Title format**: `[VI_IMGTOOLS_APP_SDK-XXX] Short description` (replace `VI_IMGTOOLS_APP_SDK-XXX` with the actual ticket ID if one is given, or a concise tag like `[couple-noti]` / `[chore]` if no ticket exists).
   - **Body**: Fill out the exact template below. Check (`[x]`) only the boxes that genuinely apply, and state real verification results (e.g., `verify.sh test` / `verify.sh build` counts) plus any unverified gaps.

```markdown
<!-- Thanks for taking the time to write this Pull Request ❤️ -->
<!-- Please follow this template for the PR title -->
<!-- [VI_IMGTOOLS_APP_SDK-XXX] Short description -->

## 🚀 Description
<!-- Describe your changes in detail -->

## 📄 Motivation and Context
<!-- Why is this change required? What problem does it solve? -->
<!-- If it fixes an open issue, please link to the issue here. -->

## 📦 Changes
<!-- What changes does your code introduce? Put a list of detail changes here to facilitate code review process: -->
- [ ] Bug fix (non-breaking change which fixes an issue)
- [ ] New feature (non-breaking change which adds functionality)
- [ ] Breaking change (fix or feature that would cause existing functionality to not work as expected)

## ✅ Checklist
- [ ] A new or changed public component/token has a page in the catalog app (`catalog/`)

## 📷 Screenshots/Videos (if appropriate)
<!-- Please provide a screenshot of your change. A picture tells a thousand words. -->
```

4. **Create the PR**:
   ```bash
   gh pr create --base main --head <current-branch> \
     --title "<title>" \
     --body "<filled-template>" \
     [--reviewer <handle>]
   ```

5. **Report back**: Return the created PR URL (and bookmark it if applicable).
