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
    val status: String = "SAVED_LOCALLY"
)

@Dao
interface AssistanceRequestDao {
    @Insert
    suspend fun insert(request: AssistanceRequest): Long

    @Query("SELECT * FROM assistance_requests ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AssistanceRequest>>

    @Query("SELECT COUNT(*) FROM assistance_requests")
    fun observeCount(): Flow<Int>
}

@Database(entities = [AssistanceRequest::class], version = 1, exportSchema = false)
abstract class AssistanceRequestDatabase : RoomDatabase() {
    abstract fun assistanceRequestDao(): AssistanceRequestDao

    companion object {
        @Volatile private var INSTANCE: AssistanceRequestDatabase? = null

        fun getInstance(context: Context): AssistanceRequestDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AssistanceRequestDatabase::class.java,
                    "cycloneconnect_assistance.db"
                ).build().also { INSTANCE = it }
            }
    }
}
