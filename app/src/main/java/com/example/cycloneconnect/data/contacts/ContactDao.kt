package com.example.cycloneconnect.data.contacts

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.Insert
import androidx.room.Transaction
import androidx.room.OnConflictStrategy
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {

    @Query("DELETE FROM contacts WHERE ownerUid = :ownerUid")
    suspend fun deleteAllContactsForOwner(ownerUid: String): Int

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

    // Find a contact by its globally unique ID, regardless of owner.
// Used to detect cross-account ID collisions.
    @Query("""
    SELECT * FROM contacts
    WHERE contactId = :contactId
    LIMIT 1
""")
    suspend fun getContactByIdAnyOwner(
        contactId: String
    ): ContactEntity?

    // Insert only if this contact ID does not already exist.
// Never replace another account's record.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfNotExists(
        contact: ContactEntity
    ): Long

    // Restore contacts atomically.
// If any contact ID belongs to another account, the entire
// transaction is rolled back.
    @Transaction
    suspend fun restoreContactsSafely(
        contacts: List<ContactEntity>,
        ownerUid: String
    ): Int {

        require(ownerUid.isNotBlank()) {
            "Invalid backup account."
        }

        var importedCount = 0

        for (contact in contacts) {

            require(contact.ownerUid == ownerUid) {
                "Backup contains contacts belonging to another account."
            }

            val existing = getContactByIdAnyOwner(
                contact.contactId
            )

            if (existing != null) {

                require(existing.ownerUid == ownerUid) {
                    "Contact ID collision detected. Restore stopped to protect another account's data."
                }

                // Contact already exists under this account.
                continue
            }

            val insertedId = insertIfNotExists(contact)

            if (insertedId == -1L) {

                // Check whether another record appeared during insertion.
                val collision = getContactByIdAnyOwner(
                    contact.contactId
                )

                require(collision?.ownerUid == ownerUid) {
                    "Contact ID collision detected. Restore stopped to protect another account's data."
                }

            } else {
                importedCount++
            }
        }

        return importedCount
    }

    // Update contact details only when the record belongs to this owner.
    @Query("""
    UPDATE contacts
    SET name = :name,
        phoneNumber = :phoneNumber,
        relationship = :relationship,
        updatedAtMillis = :updatedAtMillis,
        syncStatus = 'PENDING'
    WHERE contactId = :contactId
    AND ownerUid = :ownerUid
    AND isDeleted = 0
""")
    suspend fun updateContactIfOwned(
        contactId: String,
        ownerUid: String,
        name: String,
        phoneNumber: String,
        relationship: String,
        updatedAtMillis: Long
    ): Int

    // Update a synchronized contact only if it still belongs to this owner
// and has no pending local changes.
    @Query("""
    UPDATE contacts
    SET name = :name,
        phoneNumber = :phoneNumber,
        relationship = :relationship,
        updatedAtMillis = :updatedAtMillis,
        isDeleted = :isDeleted,
        syncStatus = 'SYNCED'
    WHERE contactId = :contactId
    AND ownerUid = :ownerUid
    AND syncStatus = 'SYNCED'
""")
    suspend fun updateSyncedContactIfOwned(
        contactId: String,
        ownerUid: String,
        name: String,
        phoneNumber: String,
        relationship: String,
        updatedAtMillis: Long,
        isDeleted: Boolean
    ): Int

}
