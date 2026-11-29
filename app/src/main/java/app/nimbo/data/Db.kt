package app.nimbo.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "backups", indices = [Index("localId"), Index("trashedAt")])
data class BackupItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localId: Long,
    val name: String,
    val mime: String,
    val size: Long,
    val dateTaken: Long,
    val isVideo: Boolean,
    val fileId: String,
    val thumbFileId: String?,
    val messageId: Long,
    val chatId: String,
    val uploadedAt: Long,
    val trashedAt: Long? = null,
    val partFileIds: String? = null,
    val partMessageIds: String? = null
)

@Dao
interface BackupDao {
    @Query("SELECT * FROM backups WHERE trashedAt IS NULL ORDER BY dateTaken DESC")
    fun observeCloud(): Flow<List<BackupItem>>

    @Query("SELECT * FROM backups WHERE trashedAt IS NOT NULL ORDER BY trashedAt DESC")
    fun observeTrash(): Flow<List<BackupItem>>

    @Query("SELECT localId FROM backups")
    fun observeLocalIds(): Flow<List<Long>>

    @Query("SELECT localId FROM backups")
    suspend fun allLocalIds(): List<Long>

    @Query("SELECT COUNT(*) FROM backups WHERE localId = :localId")
    suspend fun countLocal(localId: Long): Int

    @Insert
    suspend fun insert(item: BackupItem): Long

    @Query("UPDATE backups SET trashedAt = :ts WHERE id IN (:ids)")
    suspend fun setTrashed(ids: List<Long>, ts: Long?)

    @Query("SELECT * FROM backups WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<BackupItem>

    @Query("DELETE FROM backups WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT * FROM backups WHERE trashedAt IS NOT NULL AND trashedAt < :before")
    suspend fun expiredTrash(before: Long): List<BackupItem>
}

@Database(entities = [BackupItem::class], version = 2, exportSchema = false)
abstract class NimboDb : RoomDatabase() {
    abstract fun dao(): BackupDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE backups ADD COLUMN partFileIds TEXT")
        db.execSQL("ALTER TABLE backups ADD COLUMN partMessageIds TEXT")
    }
}
