@file:UseSerializers(ZonedDateTimeSerializer::class)

package com.danjolabs.goyo.data.areas

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.danjolabs.goyo.data.settings.UserSettings
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.Positions
import com.danjolabs.goyo.lib.ZonedDateTimeSerializer
import com.danjolabs.goyo.ui.theme.AreaColor
import java.time.ZonedDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/** An area categorises a task tree. One is the default. */
@Entity(tableName = "areas")
@Serializable
data class Area(
    @PrimaryKey val id: Id,
    val name: String,
    val color: AreaColor,
    val createdAt: ZonedDateTime,
    /** Place in the custom order ([Positions]). */
    val position: String = Positions.FIRST,
    /** When it was deleted; null while it is live. The trash doesn't show areas, as what was in one has moved out. */
    val deletedAt: ZonedDateTime? = null,
)
