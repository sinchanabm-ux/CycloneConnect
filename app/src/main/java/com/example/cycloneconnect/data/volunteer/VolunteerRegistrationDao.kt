package com.example.cycloneconnect.data.volunteer

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VolunteerRegistrationDao {
    @Insert
    suspend fun insert(registration: VolunteerRegistrationEntity): Long

    @Query("SELECT * FROM volunteer_registrations ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<VolunteerRegistrationEntity>>

    @Query("SELECT COUNT(*) FROM volunteer_registrations")
    fun observeCount(): Flow<Int>
}
