# Goyo for Android

## Which part may use which

The packages are under `app/src/main/java/com/danjolabs/goyo`.

- `app` uses `feature`.
- `feature` uses `ui`, `navigation` and `data`.
- Everything may use `lib`.
- `ui` never uses `app` or a feature.
