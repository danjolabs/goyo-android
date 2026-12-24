# Goyo for Android

Jetpack Compose prototype of Goyo's mobile screens: Inbox, Tasks, Today, Appointments and Memos.

## Design source

The design lives in the `goyo-spec` repo on the `prototype/main` branch. This build follows `d215565` (review fixes) and `1989424` (mobile navigation and multi-select); both build on `843f3fe` and haven't been merged with each other yet:
- `design/web-canvas.html` is the only design source. Use the **mobile** frames only. Frame ids look like `02-mobile-list-a`.
- `design/README.md`, "Decisions made for this pass", explains each decision.
- `design/tokens.css` holds the tokens. They are mirrored in `ui/theme`.

Today's date on the canvas is Thu 3 Dec 2026. `GoyoStore.CanvasClock` pins the app to it for screenshots.

## Layout

Everything is under `app/src/main/java/com/danjolabs/goyo`.

| Folder | What is in it |
| --- | --- |
| `feature/<name>` | What the user sees, one folder per feature: `today`, `inbox`, `tasks`, `appointments`, `memos`, `areas`, `search`, `settings`, `trash`. |
| `data/<name>` | What the app keeps, one folder per kind of item: the item itself (`Task.kt`) and its store (`TaskStore.kt`), which holds the items and every change that can be made to them. |
| `data/storage` | Saves the stores to the Room database on the device. |
| `data/sync` | The outbox: changes that wait to be sent to the server. Nothing is kept there until an account is connected. |
| `data/backup` | The JSON file that Settings exports and imports, and the upgrades of older files. |
| `data/samples` | The sample data that Settings can load, also used by tests. |
| `app` | The frame around the screens: which screen shows, the drawer, the toasts. |
| `navigation` | The destinations, and how a screen or a widget opens another. |
| `ui` | Buttons, rows, bars, icons, colours and text styles shared by all features. |
| `widget` | The home-screen widgets. |
| `lib` | Small helpers that know nothing about Goyo's items: ids, positions, reordering, limits. |

Every feature folder has the same shape:

| Place | What is in it |
| --- | --- |
| `TasksScreen.kt`, `TaskScreen.kt` | One file per full page, named `…Screen`. Start here. |
| `components/` | The parts that the pages are made of. |
| `logic/` | Rules and wording without any UI: filters, sorting, date texts. |

Tests are in the same folders under `app/src/test`.

### Following a change through the code

Ticking a task shows how the parts work together:

1. `feature/tasks/TasksScreen.kt` draws the row, and calls the store when the circle is tapped.
2. `data/tasks/TaskStore.kt` replaces the task in its list.
3. Compose sees that the list changed, and draws again the parts of the screen that read it.
4. `data/storage/StoreAutoSaver.kt` waits for half a second of quiet, and `GoyoStorage.kt` writes the rows that changed to the database.

### Reading Kotlin and Compose

- A function marked `@Composable` is a piece of UI, like a function component in React.
- `remember { mutableStateOf(x) }` is `useState(x)`, and `LocalGoyoStore.current` is `useContext`.
- `Modifier.padding(…).clickable { … }` is the styling and behaviour of an element, applied in order.
- `data class` is a plain object, and `task.copy(title = "New")` is `{ ...task, title: "New" }`.
- `task?.title` and `title ?: "Untitled"` are `task?.title` and `title ?? "Untitled"`.
- `fun Task.toRow()` adds a function to `Task` from outside the class.

### Which part may use which

`app` uses `feature`; `feature` uses `ui`, `navigation` and `data`; and everything may use `lib`.
`ui` never uses `app` or a feature.

## Build and screenshots

Use JDK 21 or later; Android Studio's bundled JBR works.

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest            # unit tests
./gradlew :app:recordRoborazziDebug         # screenshot tests -> app/build/screenshots/*.png
./gradlew spotlessApply                     # formats the Kotlin code; spotlessCheck only checks it
```

The screenshot tests run on Robolectric at 390 × 844 dp, the canvas phone size. See `testing/Screenshots.kt` in the tests.
