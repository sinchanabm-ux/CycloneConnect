package com.example.cycloneconnect.data.contacts

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {

    // Add a new contact or update an existing contact
    @Upsert
    suspend fun upsert(contact: ContactEntity)

    // Observe active contacts belonging to a specific user
    @Query("""
        SELECT * FROM contacts
        WHERE ownerUid = :ownerUid
        AND isDeleted = 0
        ORDER BY name COLLATE NOCASE ASC
    """)
    fun observeContacts(ownerUid: String): Flow<List<ContactEntity>>

    // Retrieve all contacts, including deleted ones, for synchronisation
    @Query("""
        SELECT * FROM contacts
        WHERE ownerUid = :ownerUid
        ORDER BY updatedAtMillis ASC
    """)
    suspend fun getContactsForSync(
        ownerUid: String
    ): List<ContactEntity>

    // Retrieve contacts waiting to be synchronized
    @Query("""
        SELECT * FROM contacts
        WHERE ownerUid = :ownerUid
        AND syncStatus = 'PENDING'
        ORDER BY updatedAtMillis ASC
    """)
    suspend fun getPendingContacts(
        ownerUid: String
    ): List<ContactEntity>

    // Mark a contact as successfully synchronized
    @Query("""
        UPDATE contacts
        SET syncStatus = 'SYNCED'
        WHERE contactId = :contactId
        AND ownerUid = :ownerUid
    """)
    suspend fun markAsSynced(
        contactId: String,
        ownerUid: String
    )

    @Query("""
    UPDATE contacts SET syncStatus = 'SYNCED'
    WHERE contactId = :contactId AND ownerUid = :ownerUid
    AND updatedAtMillis = :uploadedUpdatedAtMillis
""")
    suspend fun markAsSyncedIfUnchanged(
        contactId: String, ownerUid: String, uploadedUpdatedAtMillis: Long
    ): Int

    @Query("""
    DELETE FROM contacts
    WHERE ownerUid = :ownerUid AND isDeleted = 1 AND syncStatus = 'SYNCED'
""")
    suspend fun purgeSyncedDeletedContacts(ownerUid: String): Int

    // Soft-delete a contact instead of permanently removing it
    @Query("""
        UPDATE contacts
        SET isDeleted = 1,
            syncStatus = 'PENDING',
            updatedAtMillis = :updatedAtMillis
        WHERE contactId = :contactId
        AND ownerUid = :ownerUid
    """)
    suspend fun softDeleteContact(
        contactId: String,
        ownerUid: String,
        updatedAtMillis: Long = System.currentTimeMillis()
    )

    // Permanently remove a contact after its deletion is synced
    @Query("""
        DELETE FROM contacts
        WHERE contactId = :contactId
        AND ownerUid = :ownerUid
        AND isDeleted = 1
    """)
    suspend fun permanentlyDeleteSyncedContact(
        contactId: String,
        ownerUid: String
    )

    // Count active contacts belonging to a user
    @Query("""
        SELECT COUNT(*) FROM contacts
        WHERE ownerUid = :ownerUid
        AND isDeleted = 0
    """)
    fun observeContactCount(ownerUid: String): Flow<Int>
}
