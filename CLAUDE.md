# CLAUDE.md

## Git commits

- Author every commit as the repo owner's own git identity: `Nedim Kujrakovic <kujrakovic.nedim@gmail.com>`. Never commit as Claude.
- No `Co-Authored-By: Claude` line and no other AI attribution trailers in commit messages.
- Commit messages are imperative one-liners, e.g. `Add skill profile endpoint`.
- Keep commits atomic: one logical change per commit.
- When a commit carries out a logged decision, the only allowed extra line is the `Decision: Dn` trailer required by `.worklog/README.md`.
- Never squash, rebase or force-push shared history.
