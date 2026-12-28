---
name: commit
description: Goyo's commit convention, the `<group>: (<area>) <description>` subject (`feat`, `shared`, `spec`, `canvas`, `build`, `docs`, `repo`, `deps`, `release`), the body, the `Action:` trailer, staging and signing. Use it for every commit in a Goyo repository, including amends, release and dependency-bump commits, and whenever writing, suggesting or reviewing a commit message, even when the request only says "commit this" or "go ahead".
---

# Committing in Goyo

The subject says where the change is and what is true after it, so `git log --oneline` reads as a list of what each area gained.
The same words are used in goyo-spec, goyo-api, goyo-web and goyo-android, so one change can be followed across them.

## Subject: `<group>: (<area>) <description>`

- `feat: (inbox) a long item says why it can't become a task`
- `shared: (app) every screen works at phone width through the sync API`
- `build: every push is checked, and logs are on`

### Group and area

| Group | What changed | Area |
| --- | --- | --- |
| `feat` | One of the product's features, whether it is new, fixed or reworked | `inbox`, `tasks`, `today`, `appointments`, `memos`, `areas`, `settings`, `search`, `trash`, `widgets` |
| `shared` | What several features stand on | `app`, `ui`, `data`, `sync`, `auth` |
| `spec` | The written spec | A feature or shared area, when it is about one |
| `canvas` | The design canvas | A feature or shared area, when it is about one |
| `build` | Build, bundling, checks and deployment configuration | None |
| `docs` | READMEs and other prose | None |
| `repo` | `.gitignore` and other repository files | None |
| `deps` | A dependency bump (below) | None |
| `release` | A release on `main`, with the bare version: `release: 0.0.3` | None |

`feat` names where the change is, not that it is new: a fix to the inbox is `feat: (inbox)` too.

The merges on `history` are the only commits without this form: their subject is the bare version, `0.0.3`, and the `bump-version` skill makes them.

Name at most two areas, the more important first: `shared: (auth, sync) …`.
A change across more features than that is `shared: (app)`, or `shared: (ui)` when it is only how they look.
When a feature changes and a shared part moves along with it, use the feature.

### Description

The description states the result, what is true after the commit, not an instruction: "a page manages areas", not "add a page to manage areas".

- Start in lower case, except for names (`Android`, `API`), and leave out the period at the end.
- Aim for 72 characters in the whole subject; put the rest in the body.
- Say what changes for the user or the code, not which files were touched.

### Dependency bumps

`deps: <package> <previous> -> <new>`, e.g. `deps: vite 8.4.5 -> 8.5.0`.

- Packages that move together share one commit, named after the main one; the body lists the others with their versions.
- Unrelated bumps get a commit each, so one can be reverted without the others.
- Adding or replacing a tool is not a bump: use the group it serves.

## Body

The body is where the context of a change lives: why it was made, what it was before, and what was tried and rejected.
Add one when the subject leaves the reason open, and leave it out when there is nothing to add.
Don't describe the new behaviour again; the spec and the code already say what is true now.
Leave a blank line after the subject, and write one sentence per line, breaking where a sentence ends rather than at a width.

A body counts until the next minor release, so it doesn't have to last.
Put context in a comment only when the code would be misread without it, such as where a single number comes from, or when it documents the code for its callers (KDoc).
A comment never explains a change.

### `Action:` trailer

When a commit changes what an action of the product does, name the action after the body, on a line of its own after a blank one:

```
feat: (appointments) a note holds 1,000 characters

<why, and what it was before>

Action: appointments/edit-visit
```

- The name is `<area>/<action>` in lower case with hyphens, the same in every Goyo repository, so one search finds a change everywhere.
- Use the name in `goyo-spec` if the action has one, then the name used in earlier commits: `git log --all --format="%(trailers:key=Action,valueonly)" | sort -u`.
- Write one line per action, and none for refactors, builds, formatting or looks.

## What goes in one commit

One logical change per commit, so each can be reviewed and reverted on its own.
Moves and formatting go in commits of their own, apart from behaviour changes.

## Making the commit

- Stage files by path, and leave out changes you didn't make.
- Never commit secrets, such as `keystore.properties` or `.dev.vars`.
- Commits are signed through 1Password, which can fail until it is unlocked.
  If signing fails, hand the owner the commit command; never bypass signing.
- Commit only when asked, and don't push unless asked.
- Don't reword a commit that has been pushed.
