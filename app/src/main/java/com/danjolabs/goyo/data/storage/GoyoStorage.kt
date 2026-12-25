package com.danjolabs.goyo.data.storage

import androidx.room.withTransaction
import com.danjolabs.goyo.data.GoyoData
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.sync.Outbox
import com.danjolabs.goyo.lib.Id
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Keeps [GoyoData] in [db]. The app works on the data in memory ([GoyoStore]), so this reads it all once, and each
 * save writes only the rows that changed since the last one, in one transaction. With an account, the same
 * transaction adds the changes to the [Outbox].
 */
class GoyoStorage(private val db: GoyoDatabase) {
    private val outbox = Outbox(db)
    private val mutex = Mutex()

    /** What the database holds; null until it has been read. */
    private var saved: Rows? = null

    /** The saved data; null when nothing has been saved yet. */
    suspend fun load(): GoyoData? = mutex.withLock { read().takeIf { it.settings.isNotEmpty() }?.toData() }

    /** Returns whether there was anything to write. When it throws, nothing was written. */
    suspend fun save(data: GoyoData): Boolean = withContext(Dispatchers.Default) { mutex.withLock { write(data) } }

    /** From now on changes wait to be sent to [userId]'s account, starting with everything that is saved already. */
    suspend fun connect(userId: Id) = mutex.withLock {
        val rows = saved ?: read()
        db.withTransaction {
            outbox.open(userId)
            outbox.add(Rows.Empty, rows)
        }
    }

    private suspend fun write(data: GoyoData): Boolean {
        val before = saved ?: read()
        val after = Rows.of(data)
        if (after == before) return false
        db.withTransaction {
            db.settings().write(before.settings, after.settings) { it.key }
            db.areas().write(before.areas, after.areas) { it.id }
            db.inbox().write(before.inbox, after.inbox) { it.id }
            db.tasks().write(before.tasks, after.tasks) { it.id }
            db.subtasks().write(before.subtasks, after.subtasks) { it.id }
            db.memos().write(before.memos, after.memos) { it.id }
            db.categories().write(before.categories, after.categories) { it.id }
            db.groups().write(before.groups, after.groups) { it.id }
            db.appointments().write(before.appointments, after.appointments) { it.id }
            outbox.add(before, after)
        }
        saved = after
        return true
    }

    private suspend fun read(): Rows = db.withTransaction {
        Rows(
            db.settings().all(), db.areas().all(), db.inbox().all(), db.tasks().all(), db.subtasks().all(),
            db.memos().all(), db.categories().all(), db.groups().all(), db.appointments().all(),
        )
    }.also { saved = it }

    private suspend fun <T> RowDao<T>.write(before: List<T>, after: List<T>, key: (T) -> String) {
        val old = before.associateBy(key)
        val kept = after.mapTo(HashSet(), key)
        delete(before.filter { key(it) !in kept })
        upsert(after.filter { old[key(it)] != it })
    }
}
