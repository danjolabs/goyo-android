# Goyo for Android

A personal app for tasks, appointments and notes, written in Kotlin with Jetpack Compose.
Everything is stored on the device; sync isn't there yet.

- **Inbox** takes anything quickly, to be sorted later into a task, an appointment or a memo.
- **Tasks** are trees of subtasks, with or without a deadline.
- **Today** shows the day's appointments and what is due.
- **Appointments** are one-off visits, grouped by category.
- **Memos** keep fields and text to look up and copy.
- **Home-screen widgets** show the Inbox, Tasks, Appointments and Memos.

## Install

Goyo needs Android 8.0 or later.
Download the APK from the [latest release](https://github.com/danjolabs/goyo-android/releases/latest), or add this repository to [Obtainium](https://github.com/ImranR98/Obtainium) to get updates.

## Build

Use JDK 21 or later; Android Studio's bundled JBR works.

```sh
./gradlew :app:assembleDebug                # has its own app id, so it installs next to a release
./gradlew :app:testDebugUnitTest            # unit tests
./gradlew :app:recordRoborazziDebug         # screenshot tests -> app/build/screenshots/*.png
./gradlew spotlessApply                     # formats the Kotlin code; spotlessCheck only checks it
```

The screenshot tests run on Robolectric at 390 × 844 dp, the phone size of the design.
`GoyoStore.CanvasClock` sets their date to Thu 3 Dec 2026, the design's "today".

A release build is signed with the key named in `keystore.properties`, which isn't in Git.
Without that file it is signed with the debug key, and can't update an installed release.

## Contribute

- [Branches](.agents/skills/branching/SKILL.md): where work happens, and what `main`, `history` and `develop/<version>` hold
- [Commits](.agents/skills/commit/SKILL.md): how a commit message is written
- [Releases](.agents/skills/bump-version/SKILL.md): how a version is made and published
