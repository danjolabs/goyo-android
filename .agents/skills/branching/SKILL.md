---
name: branching
description: Goyo's branches, one `develop/<version>` branch per release, `feat/`, `fix/`, `docs/` and `build/` branches for a piece of work, a `main` that holds only releases, a `history` that holds every commit, and hotfixes. Use it whenever creating, switching, naming, merging, rebasing or deleting a branch, starting a piece of work or a worktree, fixing a bug in a released version ("hotfix"), opening a pull request, or looking in the history for why something is the way it is.
---

# Branches in Goyo

```
main             m001 ───────── m002 ───────── m003       one commit per release, tagged
                 v0.0.1         v0.0.2         v0.0.3
                  │      squash ▲ │     squash ▲ │
develop/0.0.1     └─ a1 ── a2 ──┘ │            │ │
develop/0.0.2                     └─ b1 ── b2 ─┘ │
develop/0.0.3                                    └─ …     the current one

history          ─────────────── ● ─────────── ●          every commit, one merge per release
                               0.0.2         0.0.3
```

| Branch | What it holds | Who changes it |
| --- | --- | --- |
| `main` | The releases; each `v<version>` tag is on one of its commits | Only a release, through the `bump-version` skill |
| `history` | Every commit of the released `develop/<version>` branches, with one merge commit per release, named after it | Only a release, through the `bump-version` skill |
| `develop/<version>` | The work since the release `<version>`, with every commit and its reason | Everyday work |
| `<kind>/<name>`, such as `feat/sign-in` | One larger piece of work, started from the current `develop/<version>` | Whoever does that work |
| `develop/<version>-hotfix` | A fix for the released `<version>` | A hotfix (below) |

- `<kind>` is `feat` for something new or changed, `fix` for a bug, `docs` for documents only, and `build` for builds, checks and deployment.
- The name of a `develop/<version>` branch says which release it started from, not which one comes next: patch, minor or major is decided at the release.
- The current branch is the `develop/<version>` with the highest version, leaving out `-hotfix`: `git branch --list "develop/*" --sort=-v:refname`.
- A plain `develop` can't exist next to `develop/<version>`, as Git keeps branch names like folders.
- `history` starts at `v0.0.1`.
- `git log --first-parent history` lists the releases, and `git log history` every commit.
  A release is in it twice: as the merge, and as the squashed commit that the next `develop/<version>` started from.

## Everyday work

- Commit small changes directly on the current `develop/<version>`.
- Start larger work on `<kind>/<name>`, rebase it onto the current branch when it is ready, and bring it in with `git merge --ff-only`.
  The commits aren't squashed there, because their bodies hold the reasons.
- With more people, changes reach `develop/<version>` through a pull request, never `main`.
- A behaviour can be tried here first; `goyo-spec` is updated before the release.
- If a release happens while such a branch is open, move it: `git rebase --onto develop/<new> develop/<old> <kind>/<name>`.

## How long context lasts

A commit body counts until the next minor release.
Look for a reason only in the current minor, for example while the versions are `0.0.x`:

```sh
git log history develop/<current> --grep "Action: inbox/capture"
```

From `0.1.0` on, leave out what came before the minor, here for `0.1.x`:

```sh
git log history develop/<current> --grep "Action: inbox/capture" --not "$(git log --first-parent --format=%H -1 --grep '^0\.1\.0$' history)"
```

Treat older bodies as out of date: the spec and the code say what is true now.
What has to last longer is moved into the spec or a comment at the minor release, by the `bump-version` skill.

A released `develop/*` branch isn't needed once `origin/history` has its commits: `git merge-base --is-ancestor <branch> origin/history` succeeds.
Delete one, locally or on GitHub, only when the owner says so.

## Hotfix

Use one only when the current `develop/<version>` has work that can't be released yet.
Otherwise fix the bug there and release a patch.

With `0.0.3` released and unfinished work on `develop/0.0.3`:

1. `git switch -c develop/0.0.3-hotfix v0.0.3`, and commit the fix there.
2. Release it as the next patch, `0.0.4`, with the `bump-version` skill.
   The fix gets a version of its own; `v0.0.3` never moves.
3. Bring the fix under the unfinished work.
   Never skip this: the next release would conflict with the fix or undo it.
   - Working alone: `git switch -c develop/0.0.4 develop/0.0.3`, then `git rebase main`.
     `develop/0.0.3` is then a duplicate; delete it, locally and on GitHub, after the owner confirms.
   - When others have the branch: `git switch develop/0.0.3`, then `git merge main`, and keep the branch and its name.
     Rebasing would change commits that others build on.

Only the latest release gets fixes.

## Rules

- Never commit on `main` directly, and never merge it into a branch, except in step 3 of a shared hotfix.
- Never commit on `history` directly, and never merge it into another branch.
- Never force push `main`, `history` or a `develop/*` branch, and never move a pushed tag.
- Creating, renaming, rebasing or deleting a branch that holds the owner's work, and every push, needs the owner's request.
