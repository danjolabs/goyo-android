---
name: bump-version
description: Bump Goyo for Android's semantic version (major, minor or patch), update releaseVersion, squash the current `develop/<version>` branch into one release commit on `main`, tag it `v<version>` with the changes since the previous tag, add the branch to `history`, start the next `develop/<version>` branch, and publish it as a GitHub release with its APK and notes. Use this whenever the owner asks to bump, version up, release, publish or tag a version of the app, or asks for its release notes or change log, for example "bump the patch", "minor release", "cut 0.0.3" or "tag a new version". Use it only when asked; never bump the version as a side effect of other work.
---

# Bumping Goyo's version

Goyo for Android uses semantic versioning and is before 0.1.0, so its versions are `0.0.x` until the owner says otherwise.
The owner decides which part to bump and says so; this skill carries it out.
The reasons behind these rules are in `references/strategy.md`; read it before changing a rule.
The branches are explained in the `branching` skill.

## Where the version lives

- The annotated git tag `v<version>` on the release commit on `main` is the record of a release.
  Update tools such as Obtainium read the version from this tag.
- `val releaseVersion = "<version>"` in `app/build.gradle.kts` is the number to edit.
  Gradle computes `versionCode`, the integer Android compares to decide whether an APK is an update, from it.
- `versionName`, which Android and Settings (with a `v` in front) show, is built from `git describe` against the latest `v*` tag and needs no edit.
  A clean release build of the tag is just `0.0.1`, and a debug build of it `0.0.1+<hash>`.
  N commits after the tag it is `0.0.2-dev.<N>+<hash>`, with `-dirty` after the hash for uncommitted changes.
  Gradle warns if the latest tag and `releaseVersion` disagree.

Releases start at `v0.0.1`, on the second commit, the new project from Android Studio.
The current version is the highest `v*` tag: `git tag -l "v*" --sort=-v:refname`, first line.
If there is no `v*` tag, the tags probably haven't been fetched: stop and ask rather than guessing a version.

## The next version

| Asked for | Rule | Example |
| --- | --- | --- |
| patch | `x.y.(z+1)` | 0.0.3 → 0.0.4 |
| minor | `x.(y+1).0` | 0.0.3 → 0.1.0 |
| major | `(x+1).0.0` | 0.4.2 → 1.0.0 |

- If the request names no part ("bump the version"), ask which one.
  Before 1.0, the part says how big the owner thinks the change is, and only they know that.
- If they name an exact version, use it when it is greater than the current one; otherwise ask.
- No pre-release suffix (`-beta`) or build metadata (`+abc`) in the tag or in `releaseVersion`; Gradle adds those to `versionName` itself.

Gradle sets `versionCode` to `major * 10000 + minor * 100 + patch`, so 0.0.4 is `4` and 1.2.3 is `10203`, and fails the build if `releaseVersion` isn't `x.y.z` or a part is over 99.
Android refuses to install an APK whose `versionCode` is lower than the installed one, which would block updates.
So stop and ask if a part would exceed 99, or if the new version is lower than the `releaseVersion` in `build.gradle.kts`.

## Before changing anything

`<current>` is the version of the highest `v*` tag and `<next>` the new one.
`<work>` is the branch being released: `develop/<current>`, or `develop/<current>-hotfix` for a hotfix.
After a hotfix was merged into a shared branch, that branch keeps its older name.

Check each of these, and stop and tell the owner if one fails:

- `<work>` is checked out, and it is the branch the owner wants to release.
- No tracked file is modified (`git status --porcelain --untracked-files=no` prints nothing).
  Leave pending work alone rather than stashing, committing or discarding it.
- `main` is exactly the last release: `git rev-parse main "v<current>^{commit}"` prints the same hash twice.
- `history` has the same commit as `origin/history` after `git fetch`.
- `<work>` contains `main` (`git merge-base --is-ancestor main <work>`), so the squash can't conflict.
- The tag `v<next>` and the branch `develop/<next>` don't exist yet.
- There are changes since the previous tag: `git log v<current>..<work> --no-merges --format=%s`.
  If the list is empty, there is nothing to release; ask before going on.
- `goyo-spec` says what the app now does.
  List the changed actions with `git log v<current>..<work> --format="%(trailers:key=Action,valueonly)" | sort -u`, and tell the owner which ones the spec doesn't have yet.

For a minor or major release, also read the commit bodies of the version that ends, with the search in the `branching` skill.
They stop counting with this release, so propose the few reasons that must last, each as a comment or a line in the spec, and wait for the owner's choice.

## Making the release

1. On `<work>`, set `releaseVersion` in `app/build.gradle.kts`.
   `git diff` should show only that line.
   Check that it builds (`./gradlew :app:assembleRelease`), so a malformed version can't be tagged.
   This APK still has a `-dev` version, as the tag doesn't exist yet, so don't hand it out as the release.
2. Stage `app/build.gradle.kts` explicitly, and commit with the subject `build: the version is <next>` and no body.
3. Write the tag message to a file in the scratchpad or temp directory, not in the repository, leaving out the commit of step 2:

   ```
   Goyo <next>

   - <subject of each commit since the previous tag, newest first>
   ```

4. Put the release on `main`:

   ```sh
   git switch main
   git merge --squash <work>
   git commit -m "release: <next>"
   git diff --exit-code main <work>
   git tag -a v<next> -F <message file>
   ```

   The diff must print nothing: the release has exactly the files of `<work>`.
   If signing a commit or tag fails, hand the owner the command and stop; never bypass signing.
5. Build again with `./gradlew :app:assembleRelease`, now that the tag exists.
   The APK must be named `goyo-<next>-release.apk`, with nothing after the version; anything else means the tree isn't clean or the tag isn't on this commit.
6. Add the released branch to `history`:

   ```sh
   merge=$(git commit-tree -S "v<next>^{tree}" -p history -p <work> -m "<next>")
   git branch -f history "$merge"
   git diff --exit-code history main
   ```

   The diff must print nothing.
   Don't use `git merge`: `history` already has the earlier changes, but not as the squashed commit `<work>` started from, so they can conflict.
   `-S` is needed because `git commit-tree` ignores `commit.gpgSign`; if signing fails, `merge` is empty: stop, as in step 4.
7. Start the next branch with `git switch -c develop/<next>`.
   For a hotfix, follow step 3 of the hotfix in the `branching` skill instead.
   Then move each open `feat/`, `fix/`, `docs/` or `build/` branch that is carried on, and run its checks:
   `git rebase --onto develop/<next> <work> <kind>/<name>`.
   Tell the owner which ones moved, and ask about any that may no longer be needed.

8. Check the APK with `apksigner` and `aapt2` from the newest folder in the Android SDK's `build-tools`:
   - `apksigner verify --print-certs <apk>` names `CN=Goyo, O=Danjo Lab`.
     Gradle falls back to the debug key without a warning when `keystore.properties` is missing, and phones with Goyo installed refuse an APK signed with another key.
   - `aapt2 dump badging <apk>` shows `<next>` and a higher `versionCode` than the last release.

## Release notes

The tag lists every commit, for the owner and agents.
The GitHub release is for the people who use the app, and Obtainium installs the APK attached to it.

Write its notes from the commits since the last release, in a file in the scratchpad or temp directory:

- Use the headings **New**, **Changed** and **Fixed**, leaving out empty ones.
- Write one plain line per change someone would notice, and leave out refactors, formatting, builds and tests.
- Add **Before you update** when someone has to do something first, or loses something, such as data that isn't carried over.
- If nothing is noticeable, one line saying so is enough.
- End with a link to all commits, which works once `history` is pushed:
  `**Full Changelog**: https://github.com/danjolabs/goyo-android/compare/v<current>...<hash of the last commit of <work>>`
  The tag would show only the squashed commit.

There is no `CHANGELOG.md`: the releases page is the change log.

## Publishing

Publishing is public and can't be taken back, so do it only when the owner says so.
When they ask for a release and to publish it, make the release, then show the version, the signature check and the notes, and ask once for everything below.

1. Push: `git push --atomic origin main history v<next> <work> develop/<next>`.
   After a hotfix that was merged into a shared branch, push that branch in place of `develop/<next>`.
2. Create the release with the APK that was checked, without building it again:

   ```sh
   gh release create v<next> app/build/outputs/apk/release/goyo-<next>-release.apk --verify-tag --title "Goyo <next>" --notes-file <notes file>
   ```

3. Check it with `gh release view v<next> --json isDraft,assets,url`: it isn't a draft, and the asset's `digest` is the APK's SHA-256.

If the push worked but the release failed, only repeat step 2.

## Afterwards

Report:

- the old and new version and `versionCode`, the release commit and the tag;
- the path of the APK, and the release's address if it is published;
- the release notes;
- the commands of the publishing steps, if it isn't published.

After a release has been pushed, offer to delete the released `develop/*` branch, locally and on GitHub.
Delete one only when the owner agrees and `origin/history` has its commits: `git fetch`, then `git merge-base --is-ancestor <branch> origin/history` succeeds.
Locally it needs `git branch -D`, as Git doesn't count a squashed branch as merged.

To undo a release that hasn't been pushed, after the owner confirms and while `develop/<next>` has no commits of its own:
switch to `<work>`, delete `develop/<next>` and the tag, move `main` back with `git branch -f main v<current>` and `history` with `git branch -f history origin/history`, and drop the version commit from `<work>`.
Once pushed, don't rewrite it: release the next patch instead, because devices may already have the pushed `versionCode`.
