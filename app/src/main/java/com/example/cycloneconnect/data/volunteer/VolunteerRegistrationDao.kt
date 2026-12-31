package com.example.cycloneconnect.data.volunteer

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VolunteerRegistrationDao {
    @Insert
    suspend fun insert(registration: VolunteerRegistrationEntity): Long

    // Retained for existing internal callers; prefer owner-scoped queries in UI.
    @Query("SELECT * FROM volunteer_registrations ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<VolunteerRegistrationEntity>>

    @Query("""
        SELECT * FROM volunteer_registrations
        WHERE ownerUid IS :ownerUid
        ORDER BY createdAtMillis DESC
    """)
    fun observeForOwner(ownerUid: String?): Flow<List<VolunteerRegistrationEntity>>

    @Query("""
        SELECT COUNT(*) FROM volunteer_registrations
        WHERE ownerUid IS :ownerUid
    """)
    fun observeCountForOwner(ownerUid: String?): Flow<Int>

    @Query("""
        UPDATE volunteer_registrations
        SET status = :status
        WHERE id = :registrationId AND ownerUid IS :ownerUid
    """)
    suspend fun updateStatus(registrationId: Long, ownerUid: String?, status: String): Int

    @Query("""
        DELETE FROM volunteer_registrations
        WHERE id = :registrationId AND ownerUid IS :ownerUid
    """)
    suspend fun deleteOwned(registrationId: Long, ownerUid: String?): Int

    @Query("DELETE FROM volunteer_registrations WHERE ownerUid = :ownerUid")
    suspend fun deleteAllForOwner(ownerUid: String): Int
}
