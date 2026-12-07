package br.vendas.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import br.vendas.app.data.PendingOperation
import br.vendas.app.data.PendingStore
import br.vendas.app.data.PendingWriteCodec
import br.vendas.app.data.Refusal
import java.time.Instant
import java.time.format.DateTimeParseException

// Sales and payments saved on the phone and not sent yet (docs/adr/0009-offline-writes.md).
// Unlike AppDatabase, which is only a copy of the server and is rebuilt on any schema change,
// this database holds data that exists nowhere else: it is never dropped, and a schema change
// needs a real Room migration.

@Entity(tableName = "pending_operations", indices = [Index(value = ["id"], unique = true)])
data class PendingOperationEntity(
    /** Send order. */
    @PrimaryKey(autoGenerate = true) val seq: Long = 0,
    /** The sale's or payment's id, made on the phone. */
    val id: String,
    /** [PendingWriteCodec.SALE] or [PendingWriteCodec.PAYMENT]. */
    val kind: String,
    /** The write as JSON ([PendingWriteCodec]). */
    val payload: String,
    @ColumnInfo(name = "created_at") val createdAt: String,
    /** A [Refusal] name once the server refused it; null while it can be sent. */
    val refusal: String? = null,
)

@Dao
interface OutboxDao {
    @Query("SELECT * FROM pending_operations ORDER BY seq")
    suspend fun all(): List<PendingOperationEntity>

    @Insert
    suspend fun insert(operation: PendingOperationEntity)

    @Query("UPDATE pending_operations SET refusal = :refusal WHERE id = :id")
    suspend fun setRefusal(id: String, refusal: String)

    @Query("DELETE FROM pending_operations WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM pending_operations")
    suspend fun deleteAll()
}

@Database(entities = [PendingOperationEntity::class], version = 1, exportSchema = true)
abstract class OutboxDatabase : RoomDatabase() {
    abstract fun outboxDao(): OutboxDao

    companion object {
        const val NAME = "outbox.db"
    }
}

/** [PendingStore] on the outbox database. A row that no longer decodes is left out instead of blocking the queue. */
class RoomPendingStore(private val dao: OutboxDao) : PendingStore {

    override suspend fun load(): List<PendingOperation> = dao.all().mapNotNull { row ->
        runCatching {
            PendingOperation(
                write = PendingWriteCodec.decode(row.id, row.kind, row.payload),
                createdAt = Instant.parse(row.createdAt),
                refusal = row.refusal?.let { name -> Refusal.entries.firstOrNull { it.name == name } ?: Refusal.OTHER },
            )
        }.getOrElse { error ->
            if (error is IllegalArgumentException || error is DateTimeParseException) null else throw error
        }
    }

    override suspend fun add(operation: PendingOperation) {
        val write = operation.write
        dao.insert(
            PendingOperationEntity(
                id = write.id,
                kind = PendingWriteCodec.kind(write),
                payload = PendingWriteCodec.encode(write),
                createdAt = operation.createdAt.toString(),
            ),
        )
    }

    override suspend fun markRefused(id: String, refusal: Refusal) = dao.setRefusal(id, refusal.name)

    override suspend fun remove(id: String) = dao.delete(id)

    override suspend fun clear() = dao.deleteAll()
}
