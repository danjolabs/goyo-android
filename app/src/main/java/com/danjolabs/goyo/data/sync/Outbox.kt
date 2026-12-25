package com.danjolabs.goyo.data.sync

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.withTransaction
import com.danjolabs.goyo.data.storage.GoyoDatabase
import com.danjolabs.goyo.data.storage.Rows
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.Ids
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

/** The account the changes go to. Without a row there is none, and nothing is kept to be sent. */
@Entity(tableName = "sync_account")
internal data class SyncAccount(@PrimaryKey val userId: Id)

/** One transaction that the server hasn't confirmed. */
@Entity(tableName = "outbox")
internal data class OutboxRow(
    /** The order the changes were made in. */
    @PrimaryKey(autoGenerate = true) val place: Long = 0,
    /** The server applies an id once, so a transaction can be sent again when the answer was lost. */
    val id: Id,
    /** A JSON list of [Changes]' mutations. */
    val mutations: String,
    /** Why the server refused it. It stays here, as the user's change isn't on the server. */
    val refusal: String? = null,
)

/** The server's version number of a row, as of the last change this device sent. */
@Entity(tableName = "sent_rows")
internal data class SentRow(@PrimaryKey val id: Id, val seq: Long)

@Dao
internal interface OutboxDao {
    @Query("SELECT EXISTS (SELECT 1 FROM sync_account)")
    suspend fun isOpen(): Boolean

    @Insert
    suspend fun open(account: SyncAccount)

    @Insert
    suspend fun add(rows: List<OutboxRow>)

    @Query("SELECT * FROM outbox WHERE refusal IS NULL ORDER BY place LIMIT :limit")
    suspend fun next(limit: Int): List<OutboxRow>

    @Query("SELECT count(*) FROM outbox")
    fun count(): Flow<Int>

    @Query("DELETE FROM outbox WHERE id = :id")
    suspend fun remove(id: Id)

    @Query("UPDATE outbox SET refusal = :reason WHERE id = :id")
    suspend fun refuse(id: Id, reason: String)

    @Query("SELECT * FROM sent_rows WHERE id IN (:ids)")
    suspend fun sent(ids: List<Id>): List<SentRow>

    @Upsert
    suspend fun markSent(rows: List<SentRow>)
}

/** A transaction as the server takes it. */
data class Transaction(val id: Id, val mutations: List<JsonObject>)

/** What became of a [Transaction]. */
sealed interface Outcome {
    /** [clean] are the rows no other device had changed: now the server has exactly what this device has, as version [seq]. */
    data class Applied(val seq: Long, val clean: Set<Id>) : Outcome
    data class Refused(val reason: String) : Outcome
}

/**
 * The changes the server doesn't have yet, in the order they were made. They are written together with the data they
 * are about, so neither can be saved without the other.
 */
internal class Outbox(private val db: GoyoDatabase) {
    private val dao = db.outbox()

    /** How many transactions wait, the refused ones included. */
    val count: Flow<Int> = dao.count()

    suspend fun open(userId: Id) = dao.open(SyncAccount(userId))

    /** Adds the changes of one save. Does nothing without an account. */
    suspend fun add(before: Rows, after: Rows) {
        if (!dao.isOpen()) return
        dao.add(
            Changes.between(before, after).chunked(MAX_MUTATIONS).map {
                OutboxRow(id = Ids.new(), mutations = Json.encodeToString(it))
            },
        )
    }

    /**
     * Sends everything that waits, oldest first. [push] sends some transactions and returns their outcomes in the
     * same order; when it throws, they stay here for the next time.
     */
    suspend fun send(push: suspend (List<Transaction>) -> List<Outcome>) {
        while (true) {
            val batch = nextBatch().ifEmpty { return }
            val outcomes = push(batch)
            check(outcomes.size == batch.size) { "${outcomes.size} outcomes for ${batch.size} transactions" }
            db.withTransaction {
                batch.zip(outcomes).forEach { (transaction, outcome) ->
                    when (outcome) {
                        is Outcome.Refused -> dao.refuse(transaction.id, outcome.reason)

                        is Outcome.Applied -> {
                            dao.markSent(
                                transaction.rowIds().filter(outcome.clean::contains).map {
                                    SentRow(it, outcome.seq)
                                },
                            )
                            dao.remove(transaction.id)
                        }
                    }
                }
            }
        }
    }

    /** The next transactions, up to the first one about a row that is already in the batch: its version isn't known yet. */
    private suspend fun nextBatch(): List<Transaction> {
        val seen = mutableSetOf<Id>()
        val batch = dao.next(MAX_TRANSACTIONS)
            .map { Transaction(it.id, Json.decodeFromString<List<JsonObject>>(it.mutations)) }
            .takeWhile { t -> t.rowIds().let { ids -> ids.none(seen::contains).also { seen += ids } } }
        val seqs = seen.chunked(MAX_MUTATIONS).flatMap { dao.sent(it) }.associate { it.id to it.seq }
        return batch.map { t -> t.copy(mutations = t.mutations.map { it.withVersion(seqs) }) }
    }

    private fun JsonObject.withVersion(seqs: Map<Id, Long>): JsonObject {
        val seq: JsonElement = rowId?.let(seqs::get)?.let(::JsonPrimitive) ?: JsonNull
        return JsonObject(this + ("baseSeq" to seq))
    }

    private fun Transaction.rowIds(): List<Id> = mutations.mapNotNull { it.rowId }

    private val JsonObject.rowId: Id? get() = this["id"]?.jsonPrimitive?.content

    companion object {
        /** The most the server takes at once. */
        const val MAX_MUTATIONS = 200
        const val MAX_TRANSACTIONS = 50
    }
}
