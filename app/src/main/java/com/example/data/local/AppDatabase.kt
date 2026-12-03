package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.data.model.CommunicationRecord
import com.example.data.model.PdfBackupRecord
import com.example.data.model.RecordCategory
import com.example.data.model.RecordDirection
import kotlinx.coroutines.flow.Flow

class RecordConverters {
    @TypeConverter
    fun fromCategory(category: RecordCategory): String = category.name

    @TypeConverter
    fun toCategory(value: String): RecordCategory =
        runCatching { RecordCategory.valueOf(value) }.getOrDefault(RecordCategory.SMS)

    @TypeConverter
    fun fromDirection(direction: RecordDirection): String = direction.name

    @TypeConverter
    fun toDirection(value: String): RecordDirection =
        runCatching { RecordDirection.valueOf(value) }.getOrDefault(RecordDirection.INCOMING)
}

@Dao
interface CommunicationDao {
    @Query("SELECT * FROM communication_records ORDER BY timestampMillis DESC")
    fun observeAllRecords(): Flow<List<CommunicationRecord>>

    @Query("SELECT * FROM communication_records ORDER BY timestampMillis DESC")
    suspend fun getAllRecordsOnce(): List<CommunicationRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: CommunicationRecord): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecords(records: List<CommunicationRecord>)

    @Query("UPDATE communication_records SET contactName = :name WHERE normalizedNumber = :normalized")
    suspend fun updateContactNameForNumber(normalized: String, name: String)

    @Query("DELETE FROM communication_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM communication_records")
    suspend fun clearAll()
}

@Dao
interface PdfBackupDao {
    @Query("SELECT * FROM pdf_backups ORDER BY createdAtMillis DESC")
    fun observeAllBackups(): Flow<List<PdfBackupRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackup(backup: PdfBackupRecord): Long

    @Query("DELETE FROM pdf_backups WHERE id = :id")
    suspend fun deleteBackupById(id: Long)
}

@Database(
    entities = [CommunicationRecord::class, PdfBackupRecord::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(RecordConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun communicationDao(): CommunicationDao
    abstract fun pdfBackupDao(): PdfBackupDao
}
