package com.example.cycloneconnect.data.sos

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Locally stored SOS request.
 *
 * A saved/queued record is not proof that an SOS was delivered.
 */
@Entity(tableName = "sos_requests")
data class SosRequest(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val message: String,
    val predictedPriority: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = "DRAFT_AWAITING_MODEL"
)

@Dao
interface SosRequestDao {
    @Insert
    suspend fun insert(request: SosRequest): Long

    @Query("SELECT * FROM sos_requests ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SosRequest>>

    /**
     * Updates local queue state only. It does not send or deliver an SOS.
     */
    @Query("""
        UPDATE sos_requests
        SET status = :newStatus
        WHERE status IN ('QUEUED_OFFLINE', 'AWAITING_BACKEND')
    """)
    suspend fun updatePendingStatus(newStatus: String): Int
}

@Database(
    entities = [SosRequest::class],
    version = 2,
    exportSchema = false
)
abstract class SosDatabase : RoomDatabase() {
    abstract fun sosRequestDao(): SosRequestDao

    companion object {
        @Volatile
        private var INSTANCE: SosDatabase? = null

        /**
         * The earlier development builds used version 1 while the SOS table
         * was being revised. This migration keeps existing rows and adds any
         * columns required by the current entity before Room validates it.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sos_requests (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        message TEXT NOT NULL,
                        predictedPriority TEXT,
                        latitude REAL,
                        longitude REAL,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        status TEXT NOT NULL DEFAULT 'DRAFT_AWAITING_MODEL'
                    )
                    """.trimIndent()
                )

                val existingColumns = mutableSetOf<String>()
                database.query("PRAGMA table_info(sos_requests)").use { cursor ->
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0) existingColumns += cursor.getString(nameIndex)
                    }
                }

                if ("predictedPriority" !in existingColumns) {
                    database.execSQL(
                        "ALTER TABLE sos_requests ADD COLUMN predictedPriority TEXT"
                    )
                }
                if ("latitude" !in existingColumns) {
                    database.execSQL(
                        "ALTER TABLE sos_requests ADD COLUMN latitude REAL"
                    )
                }
                if ("longitude" !in existingColumns) {
                    database.execSQL(
                        "ALTER TABLE sos_requests ADD COLUMN longitude REAL"
                    )
                }
                if ("createdAt" !in existingColumns) {
                    database.execSQL(
                        "ALTER TABLE sos_requests ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0"
                    )
                }
                if ("status" !in existingColumns) {
                    database.execSQL(
                        "ALTER TABLE sos_requests ADD COLUMN status TEXT NOT NULL DEFAULT 'DRAFT_AWAITING_MODEL'"
                    )
                }
            }
        }

        fun getInstance(context: Context): SosDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SosDatabase::class.java,
                    "cycloneconnect_sos.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
