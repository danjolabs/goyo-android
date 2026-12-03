# Goyo for Android

Jetpack Compose prototype of Goyo's mobile screens: Inbox, Tasks and Memos. Today and Agenda are placeholders.

## Design source

The design lives in the `goyo` repo on the `prototype/main` branch, at commit `843f3fe`:
- `design/web-canvas.html` is the only design source. Use the **mobile** frames only. Frame ids look like `02-mobile-list-a`.
- `design/README.md`, "Decisions made for this pass", explains each decision.
- `design/tokens.css` holds the tokens. They are mirrored in `ui/theme`.

Today's date on the canvas is Thu 3 Dec 2026. `GoyoStore.CanvasClock` pins the app to it for screenshots.

## Layout

| Path | What |
| --- | --- |
| `ui/theme` | Tokens: `Goyo.colors`, `Goyo.type`, `GoyoDimens`. Pretendard is bundled in `res/font`. |
| `ui/icons/Lucide.kt` | Lucide icons generated from the canvas by `tools/gen_icons.py`. Don't edit it by hand. Put extra icons in your own file. |
| `ui/components` | Shared pieces: `PageHeader`, `BackHeader`, `BottomNav` (with `CountBadge`), `DestinationScaffold`, `PageScaffold`, `CompactRow`, `SwipeRow`, `GoyoMenu*`, `GoyoTabs`, `GoyoChip`, `PersonaDot`, `SectionLabel`, `AddRow` + `InlineAddState` + `KeyboardBar`, `TitleBodyEditor`, `Toast`/`Toaster`, `OneTimeHint`, `PagerDots`, `BottomBar`, `SplitButton`, `GoyoButton`, `GoyoIconButton`, `GoyoTextField`, `GoyoSwitch` |
| `ui/GoyoApp.kt` | The shell. It provides the store, the navigator and the toaster. Landing is Today. |
| `data` | The in-memory model and `GoyoStore`, which has one sub-store per destination. There is no persistence. |
| `feature/<name>` | One package per destination. |

## Build and screenshots

Use JDK 21 or later; Android Studio's bundled JBR works.

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest            # unit tests
./gradlew :app:recordRoborazziDebug         # screenshot tests -> app/build/screenshots/*.png
```

The screenshot tests run on Robolectric at 390 × 844 dp, the canvas phone size. See `app/src/test/.../screenshot/Screenshots.kt`.
