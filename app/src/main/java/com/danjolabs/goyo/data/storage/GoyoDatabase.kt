@file:UseSerializers(LocalDateSerializer::class, LocalTimeSerializer::class, ZonedDateTimeSerializer::class)

package com.danjolabs.goyo.data.storage

import android.content.Context
import android.util.Log
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.danjolabs.goyo.data.appointments.Appointment
import com.danjolabs.goyo.data.appointments.AppointmentCategory
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.data.areas.Area
import com.danjolabs.goyo.data.inbox.InboxItem
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.data.memos.MemoField
import com.danjolabs.goyo.data.memos.MemoLine
import com.danjolabs.goyo.data.sync.OutboxDao
import com.danjolabs.goyo.data.sync.OutboxRow
import com.danjolabs.goyo.data.sync.SentRow
import com.danjolabs.goyo.data.sync.SyncAccount
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.LocalDateSerializer
import com.danjolabs.goyo.lib.LocalTimeSerializer
import com.danjolabs.goyo.lib.ZonedDateTimeSerializer
import com.danjolabs.goyo.ui.theme.AreaColor
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json

/**
 * The tables behind [GoyoStorage]. Those without a row class here hold the model's own classes. Nothing in the
 * database enforces that a reference exists: one bad reference in an imported file would otherwise stop every save.
 */
@Database(
    version = 3,
    entities = [
        SettingRow::class, Area::class, InboxItem::class, TaskRow::class, SubtaskRow::class, Memo::class,
        AppointmentCategory::class, AppointmentGroup::class, Appointment::class,
        SyncAccount::class, OutboxRow::class, SentRow::class,
    ],
    autoMigrations = [AutoMigration(from = 2, to = 3)],
)
@TypeConverters(Converters::class)
abstract class GoyoDatabase : RoomDatabase() {
    internal abstract fun settings(): SettingDao
    internal abstract fun areas(): AreaDao
    internal abstract fun inbox(): InboxDao
    internal abstract fun tasks(): TaskDao
    internal abstract fun subtasks(): SubtaskDao
    internal abstract fun memos(): MemoDao
    internal abstract fun categories(): CategoryDao
    internal abstract fun groups(): GroupDao
    internal abstract fun appointments(): AppointmentDao
    internal abstract fun outbox(): OutboxDao

    companion object {
        const val FILE_NAME = "goyo.db"

        fun open(context: Context): GoyoDatabase = Room.databaseBuilder(context, GoyoDatabase::class.java, FILE_NAME)
            .openHelperFactory(KeepingCorruptFiles(context))
            .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1)
            .build()
    }
}

@Entity(tableName = "settings")
internal data class SettingRow(@PrimaryKey val key: String, val value: String)

/** A task without its subtasks' content, which is in [SubtaskRow]. */
@Entity(tableName = "tasks")
@Serializable
internal data class TaskRow(
    @PrimaryKey val id: Id,
    val title: String,
    val note: String,
    val areaId: Id,
    val deadline: LocalDate?,
    val dueTime: LocalTime?,
    val deadlineZone: String?,
    val completedAt: ZonedDateTime?,
    val archivedAt: ZonedDateTime?,
    val createdAt: ZonedDateTime,
    val position: String,
    val layout: List<List<Id>>,
    val deletedAt: ZonedDateTime?,
    val conflictOf: Id?,
)

@Entity(tableName = "subtasks")
@Serializable
internal data class SubtaskRow(
    @PrimaryKey val id: Id,
    @ColumnInfo(index = true) val taskId: Id,
    val title: String,
    val createdAt: ZonedDateTime,
    val doneAt: ZonedDateTime?,
    val durationMinutes: Int?,
    val deletedAt: ZonedDateTime?,
    val conflictOf: Id?,
)

internal interface RowDao<T> {
    @Upsert
    suspend fun upsert(rows: List<T>)

    @Delete
    suspend fun delete(rows: List<T>)
}

@Dao
internal interface SettingDao : RowDao<SettingRow> {
    @Query("SELECT * FROM settings")
    suspend fun all(): List<SettingRow>
}

@Dao
internal interface AreaDao : RowDao<Area> {
    @Query("SELECT * FROM areas ORDER BY position")
    suspend fun all(): List<Area>
}

@Dao
internal interface InboxDao : RowDao<InboxItem> {
    @Query("SELECT * FROM inbox_items ORDER BY rowid")
    suspend fun all(): List<InboxItem>
}

@Dao
internal interface TaskDao : RowDao<TaskRow> {
    @Query("SELECT * FROM tasks ORDER BY rowid")
    suspend fun all(): List<TaskRow>
}

@Dao
internal interface SubtaskDao : RowDao<SubtaskRow> {
    @Query("SELECT * FROM subtasks ORDER BY rowid")
    suspend fun all(): List<SubtaskRow>
}

@Dao
internal interface MemoDao : RowDao<Memo> {
    @Query("SELECT * FROM memos ORDER BY rowid")
    suspend fun all(): List<Memo>
}

@Dao
internal interface CategoryDao : RowDao<AppointmentCategory> {
    @Query("SELECT * FROM appointment_categories ORDER BY rowid")
    suspend fun all(): List<AppointmentCategory>
}

@Dao
internal interface GroupDao : RowDao<AppointmentGroup> {
    @Query("SELECT * FROM appointment_groups ORDER BY rowid")
    suspend fun all(): List<AppointmentGroup>
}

@Dao
internal interface AppointmentDao : RowDao<Appointment> {
    @Query("SELECT * FROM appointments ORDER BY rowid")
    suspend fun all(): List<Appointment>
}

/** Dates and times as ISO-8601 text, a moment with its zone; lists as JSON. */
internal class Converters {
    @TypeConverter fun date(value: LocalDate?): String? = value?.toString()

    @TypeConverter fun toDate(text: String?): LocalDate? = text?.let(LocalDate::parse)

    @TypeConverter fun time(value: LocalTime?): String? = value?.toString()

    @TypeConverter fun toTime(text: String?): LocalTime? = text?.let(LocalTime::parse)

    @TypeConverter fun dateTime(value: LocalDateTime?): String? = value?.toString()

    @TypeConverter fun toDateTime(text: String?): LocalDateTime? = text?.let(LocalDateTime::parse)

    @TypeConverter fun moment(value: ZonedDateTime?): String? = value?.toString()

    @TypeConverter fun toMoment(text: String?): ZonedDateTime? = text?.let(ZonedDateTime::parse)

    @TypeConverter fun color(value: AreaColor): String = value.toString()

    @TypeConverter fun toColor(text: String): AreaColor = checkNotNull(AreaColor.parse(text))

    @TypeConverter fun ids(value: List<Id>): String = Json.encodeToString(value)

    @TypeConverter fun toIds(text: String): List<Id> = Json.decodeFromString(text)

    @TypeConverter fun layout(value: List<List<Id>>): String = Json.encodeToString(value)

    @TypeConverter fun toLayout(text: String): List<List<Id>> = Json.decodeFromString(text)

    @TypeConverter fun fields(value: List<MemoField>): String = Json.encodeToString(value)

    @TypeConverter fun toFields(text: String): List<MemoField> = Json.decodeFromString(text)

    @TypeConverter fun lines(value: List<MemoLine>): String = Json.encodeToString(value)

    @TypeConverter fun toLines(text: String): List<MemoLine> = Json.decodeFromString(text)
}

/** Android deletes a database file it finds damaged and starts a new one. This keeps a copy first. */
private class KeepingCorruptFiles(private val context: Context) : SupportSQLiteOpenHelper.Factory {
    override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper {
        val room = configuration.callback
        val callback = object : SupportSQLiteOpenHelper.Callback(room.version) {
            override fun onConfigure(db: SupportSQLiteDatabase) = room.onConfigure(db)
            override fun onCreate(db: SupportSQLiteDatabase) = room.onCreate(db)
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
                room.onUpgrade(db, oldVersion, newVersion)
            override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
                room.onDowngrade(db, oldVersion, newVersion)
            override fun onOpen(db: SupportSQLiteDatabase) = room.onOpen(db)
            override fun onCorruption(db: SupportSQLiteDatabase) {
                val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                val file = context.getDatabasePath(configuration.name)
                // The newest changes may still be only in the -wal file, which belongs with its database.
                for (suffix in listOf("", "-wal")) {
                    val damaged = File(file.path + suffix)
                    if (damaged.exists()) {
                        runCatching {
                            damaged.copyTo(File(file.parentFile, "corrupt-$stamp-${damaged.name}"), overwrite = true)
                        }
                    }
                }
                Log.w("GoyoDatabase", "${file.name} is damaged; starting empty and keeping a copy")
                room.onCorruption(db)
            }
        }
        return FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(
                configuration.context,
            ).name(configuration.name).callback(callback).build(),
        )
    }
}
