# Goyo's versioning and release strategy

The decisions the `release` and `branching` skills follow, with the reason for each.
When the owner changes a decision, change it here first, then in the skills, and ask whether the other projects should follow.

## Contents

1. Version scheme
2. Starting point
3. Where the version lives
4. The release commit and tag
5. The displayed version label
6. Platform constraints
7. Branches
8. Publishing and undoing
9. Signing
10. Not adopted yet

## 1. Version scheme

- Semantic versioning: `MAJOR.MINOR.PATCH`.
- The owner names the part to bump (major, minor or patch), or an exact version.
  The agent never picks the part: before 1.0 especially, the part records how big the owner thinks the change is.
  If a request names no part, ask.
- An exact version is accepted only when it is greater than the current one.
- Projects are before 0.1.0, so versions are `0.0.x` until the owner bumps the minor.

Semver over CalVer: releases happen when something is ready, not on a schedule, and the updaters compare versions, which semver's ordering rules handle, including pre-release labels.

## 2. Starting point

- In this repository, release `0.0.1` is the second commit, the new project from Android Studio, marked with the annotated tag `v0.0.1`.
- Commits after it are unreleased until the owner asks for a bump, so the first bump produces `0.0.2` or higher.
- The current version is the highest `v*` tag (`git tag -l "v*" --sort=-v:refname`).
  With no `v*` tag, the tags probably weren't fetched: stop and ask rather than guess.

`0.0.0` isn't used because Android's `versionCode` must be positive, and one starting rule for all projects is simpler.

## 3. Where the version lives

- The build files hold the last released version (`releaseVersion` in `app/build.gradle.kts` for Android, `version` in `package.json` once the API and web are released), and the build reads it from there.
- The annotated tag `v<version>` on the release commit is the record of a release.
- The release skill changes both together; the build warns when the latest tag and the build file disagree.

Keeping the version in the build files means builds without git still know their version, and tools such as Android Studio see it.
The cost is two places to keep in step, which is the release skill's job.

## 4. The release commit and tag

- A release is one commit on `main` with the subject `release: <version>` and no body.
  It is the squash of the `develop/<previous version>` branch, so it has exactly that branch's files.
- The version is changed by the last commit of that branch, `build: the version is <version>`, which changes nothing else (except a lockfile entry it drags along).
- The annotated tag `v<version>` goes on the commit on `main`, with the message:

  ```
  <App> <version>

  - <subject of each commit since the previous tag, newest first>
  ```

- The working tree must have no modified tracked files before the release, so pending work never slips into it.
  Leave pending work alone; don't stash, commit or discard it.
- If there are no commits since the previous tag, there is nothing to release: ask before going on.
- No pre-release suffix or build metadata in tags or build files.

The tag must point at a commit whose files already carry that version, or a build of the tag would call itself the previous version.
It is on `main` because the next `develop/<version>` starts there, so `git describe` finds it.

## 5. The displayed version label

Apps show a label computed at build time from `git describe --tags --long --match "v*" --abbrev=7`:

| Build | Label |
| --- | --- |
| exactly at a release tag | `0.0.1+<hash>` |
| N commits after tag `vX.Y.Z` | `X.Y.(Z+1)-dev.N+<hash>` |
| with uncommitted changes to tracked files | `...+<hash>-dirty` |
| no git, or no `v*` tag | `<build file version>+unknown` |

- On Android, a clean release build of the tag shows only `X.Y.Z`; its debug build shows `X.Y.Z+<hash>`.
  The release APK is built again after tagging, because one built before the tag still has a `-dev` label.
- The hash is the plain short hash, without the `g` that `git describe` adds; git may make it longer than 7 characters to keep it unique.
- `-dev` assumes the next patch, because nobody knows the next bump yet; the label still sorts above the last release and below any real next one.
- The label is display only: it never goes into a build file or a tag, and the release skill never edits it.
- The build must not fail when git is missing.
- Anything that caches build inputs must notice new commits and new tags.
- Screenshot or snapshot tests pin the label, so a new commit doesn't change them.

The label tells builds apart: without it, every build after `0.0.1` would also call itself `0.0.1`.

## 6. Platform constraints

- **Android:** Gradle computes `versionCode = major * 10000 + minor * 100 + patch` from `releaseVersion`, so a bump edits only `releaseVersion`.
  Each part must be at most 99, and `versionCode` must never go down: Android refuses an APK with a lower code, which blocks updates.
  Once a release is pushed, devices may have its code, so never reuse or lower it.

## 7. Branches

- `main` holds one commit per release, and nothing is committed there directly.
- Work happens on `develop/<version>`, named after the release it started from, or on `feat/`, `fix/`, `docs/` and `build/` branches from it.
- A release squashes that branch into `main`, adds it to `history`, and starts the next one from `main`.
- `history` holds every commit, with one merge commit per release, whose subject is the bare version and whose files are the release's.
- A hotfix starts from the release tag, as `develop/<version>-hotfix`, and is released as the next patch.
- The steps are in the `branching` skill.

A commit body holds the context of a change, and that context is out of date after the next minor release.
A branch per version makes this visible in its name, and nothing has to be rewritten to let old context go.
`history` keeps the commits, so the released branches can be deleted, and their number on GitHub doesn't grow with each release.
Its merges are made with `git commit-tree`, because `git merge` conflicts: the squashed commit a version starts from repeats changes `history` already has.

The cost is that `git blame` on `main` stops at the release, the working branch changes its name at every release, and an open feature branch has to be moved.

Rejected: fast-forwarding `main` to one long-lived `develop`, because `main` then shows every commit; restarting `develop` at each minor release, because it needs a force push; and Git flow, because of its merges back and forth.

## 8. Publishing and undoing

- Publishing is pushing `main`, `history`, the tag and both `develop/*` branches together, then creating a GitHub release with the signed APK, which Obtainium installs from.
- The agent publishes only when the owner says so, after showing the version, the signature check and the notes.
- The release notes are for the people who use the app; the tag message lists the commits.
  There is no `CHANGELOG.md`, because it would repeat the releases page and keep history in the files.
- Small releases are published often, so a bug is found among few changes.
- Before pushing, a release can be undone, after the owner confirms; the steps are in the skill.
- After pushing, never rewrite or move it: release the next patch instead.

## 9. Signing

- Follow each repository's commit signing setup; if signing fails, hand the owner the command and stop; never bypass it.
- Tags are signed only where `tag.gpgSign` is on; handle a failure like a commit's.

## 10. Not adopted yet

- **Pre-release releases** (`-rc.N`, a beta channel): tags and build files carry no pre-release suffix.
  If adopted, Android's `versionCode` formula has to reserve digits for it (e.g. `major*1000000 + minor*10000 + patch*100 + n`) before codes from the current formula are published.
- **CI release workflows** that check the tag against the build file and attach artifacts.
