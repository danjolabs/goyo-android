# Goyo for Android

Jetpack Compose prototype of Goyo's mobile screens: Inbox, Tasks, Today (`feature/overview`), Appointments and Memos.

## Design source

The design lives in the `goyo-spec` repo on the `prototype/main` branch. This build follows `d215565` (review fixes) and `1989424` (mobile navigation and multi-select); both build on `843f3fe` and haven't been merged with each other yet:
- `design/web-canvas.html` is the only design source. Use the **mobile** frames only. Frame ids look like `02-mobile-list-a`.
- `design/README.md`, "Decisions made for this pass", explains each decision.
- `design/tokens.css` holds the tokens. They are mirrored in `ui/theme`.

Today's date on the canvas is Thu 3 Dec 2026. `GoyoStore.CanvasClock` pins the app to it for screenshots.

## Layout

| Path | What |
| --- | --- |
| `ui/theme` | Tokens: `Goyo.colors`, `Goyo.type`, `GoyoDimens`. Pretendard is bundled in `res/font`. |
| `ui/icons/GoyoIcons.kt` | Every icon the app draws, by meaning (`GoyoIcons.Delete`): Material Symbols Rounded (weight 400) kept as `res/drawable/ic_*.xml`. Choose icons there, not at call sites; its comment says how to add one. |
| `ui/components` | Shared pieces: `PageHeader` (☰ · title · search), `SelectionHeader` + `SelectionBar` + `Selection` (multi-select), `BackHeader`, `BottomNav` (with `CountBadge`), `DestinationScaffold`, `PageScaffold`, `CompactRow`, `SwipeRow`, `GoyoMenu*`, `GoyoTabs`, `GoyoChip`, `AreaDot`, `SectionLabel`, `AddRow` + `InlineAddState` + `KeyboardBar`, `TitleBodyEditor`, `Toast`/`Toaster`, `PagerDots`, `BottomBar`, `SplitButton`, `GoyoButton`, `GoyoIconButton`, `GoyoTextField`, `GoyoSwitch` |
| `app` | The shell: `GoyoApp` provides the store, the navigator and the toaster, and shows Settings, search, Trash and the ☰ drawer (`Drawer.kt`) over the destinations. Landing is Today (`Destination.Overview`). |
| `navigation` | The contract between the shell and the screens: `Destination`, `OpenRequest`, `AppNavigator`. |
| `data` | `GoyoStore` with one sub-store per destination, `GoyoStorage` (a Room database, `GoyoDatabase`; each save writes the rows that changed), `GoyoBackup` (the JSON file Settings exports and imports), `DevicePrefs` (device-only settings in DataStore) and the trash helpers. `data/model` holds the entities and value types: UUIDv7 ids (`Ids`), moments that keep their zone, fractional-index `position`s (`Positions`), `TrashEntry`, `UserSettings`. `remote/`, `session/` and `sync/` come with goyo-api. |
| `feature/<name>` | One package per destination, plus `search`, `settings` and `trash`. |

Imports go one way: `app` → `feature/*` → `ui`, `navigation` and `data`. `ui` never imports `app` or a feature.

## Build and screenshots

Use JDK 21 or later; Android Studio's bundled JBR works.

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest            # unit tests
./gradlew :app:recordRoborazziDebug         # screenshot tests -> app/build/screenshots/*.png
```

The screenshot tests run on Robolectric at 390 × 844 dp, the canvas phone size. See `app/src/test/.../screenshot/Screenshots.kt`.
