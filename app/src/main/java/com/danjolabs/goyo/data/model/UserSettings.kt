package com.danjolabs.goyo.data.model

import kotlinx.serialization.Serializable

/**
 * The user's own settings: they belong to the user's data and will sync with it, unlike [DevicePrefs]. For now
 * the default area; time zone, locale and week start join it later.
 *
 * [defaultAreaId] replaces a flag on the area, so two devices can't each mark a different one as default.
 */
@Serializable
data class UserSettings(
    /** The area new tasks and Move to use when nothing else is chosen. */
    val defaultAreaId: Id = Ids.DEFAULT_AREA,
)
