package com.example.cycloneconnect.data.assistance

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** A locally saved request for help. It is not automatically sent to volunteers. */
@Entity(tableName = "assistance_requests")
data class AssistanceRequest(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val phoneNumber: String,
    val location: String,
    val assistanceType: String,
    val priority: String,
    val additionalDetails: String,
    val preferredDate: String,
    val preferredTime: String,
    val canBeContacted: Boolean,
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = "SAVED_LOCALLY",
    // Firebase UID for account-scoped local records; null means local guest data.
    val ownerUid: String? = null
)

@Dao
interface AssistanceRequestDao {
    @Insert
    suspend fun insert(request: AssistanceRequest): Long

    @Query("""
        SELECT * FROM assistance_requests
        WHERE ownerUid IS :ownerUid
        ORDER BY createdAt DESC
    """)
    fun observeForOwner(ownerUid: String?): Flow<List<AssistanceRequest>>

    @Query("""
        SELECT COUNT(*) FROM assistance_requests
        WHERE ownerUid IS :ownerUid
    """)
    fun observeCountForOwner(ownerUid: String?): Flow<Int>

    @Query("""
        UPDATE assistance_requests
        SET status = :status
        WHERE id = :requestId AND ownerUid IS :ownerUid
    """)
    suspend fun updateStatus(requestId: Long, ownerUid: String?, status: String): Int

    @Query("""
        DELETE FROM assistance_requests
        WHERE id = :requestId AND ownerUid IS :ownerUid
    """)
    suspend fun deleteOwned(requestId: Long, ownerUid: String?): Int

    @Query("DELETE FROM assistance_requests WHERE ownerUid = :ownerUid")
    suspend fun deleteAllForOwner(ownerUid: String): Int
}

@Database(entities = [AssistanceRequest::class], version = 2, exportSchema = false)
abstract class AssistanceRequestDatabase : RoomDatabase() {
    abstract fun assistanceRequestDao(): AssistanceRequestDao

    companion object {
        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE assistance_requests ADD COLUMN ownerUid TEXT")
            }
        }

        val MIGRATIONS = arrayOf(MIGRATION_1_2)

        @Volatile private var INSTANCE: AssistanceRequestDatabase? = null

        fun getInstance(context: Context): AssistanceRequestDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AssistanceRequestDatabase::class.java,
                    "cycloneconnect_assistance.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build().also { INSTANCE = it }
            }
    }
}
