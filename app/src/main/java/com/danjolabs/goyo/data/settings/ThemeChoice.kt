package com.danjolabs.goyo.data.settings

/** Which colours the app uses: the device's own choice, or always one of the two. */
enum class ThemeChoice(val label: String) {
    System("System"),
    Light("Light"),
    Dark("Dark"),
}
