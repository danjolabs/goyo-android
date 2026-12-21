package com.danjolabs.goyo.data.model

import kotlinx.serialization.Serializable

/**
 * The user's own settings: they belong to the user's data and will sync with it, unlike [DevicePrefs]. For now
 * the default persona; time zone, locale and week start join it later.
 *
 * [defaultPersonaId] replaces a flag on the persona, so two devices can't each mark a different one as default.
 */
@Serializable
data class UserSettings(
    /** The persona new tasks and Move to use when nothing else is chosen. */
    val defaultPersonaId: Id = Ids.DEFAULT_PERSONA,
)
