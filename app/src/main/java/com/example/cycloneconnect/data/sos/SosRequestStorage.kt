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
import kotlinx.coroutines.flow.Flow

/**
 * Local SOS storage foundation.
 *
 * These records are drafts until an actual on-device classifier has supplied
 * a model prediction and the user has confirmed the SOS. Saving locally does
 * not send or deliver an emergency request.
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
     * Updates only requests that are still waiting for delivery.
     * This changes the local status; it does not send or deliver an SOS.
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
    version = 1,
    exportSchema = false
)
abstract class SosDatabase : RoomDatabase() {
    abstract fun sosRequestDao(): SosRequestDao

    companion object {
        @Volatile private var INSTANCE: SosDatabase? = null

        fun getInstance(context: Context): SosDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SosDatabase::class.java,
                    "cycloneconnect_sos.db"
                ).build().also { INSTANCE = it }
            }
    }
}
