package com.example.cycloneconnect.data.contacts

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class ContactRepository(
    private val contactDao: ContactDao,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    // Current authenticated user
    fun currentUserId(): String? {
        return auth.currentUser?.uid
    }

    private fun requireUserId(): String {
        return currentUserId()
            ?: throw IllegalStateException("No authenticated user found.")
    }

    private fun verifyAuthenticatedUser(expectedUid: String) {
        require(auth.currentUser?.uid == expectedUid) {
            "Your account changed during synchronisation. Please try again."
        }
    }

    fun observeContacts(ownerUid: String): Flow<List<ContactEntity>> =
        contactDao.observeContacts(ownerUid)

    // Add a contact
    suspend fun addContact(
        name: String,
        phoneNumber: String,
        relationship: String = "",
        expectedUid: String
    ) {
        verifyAuthenticatedUser(expectedUid)

        val contact = ContactEntity(
            ownerUid = expectedUid,
            name = name.trim(),
            phoneNumber = phoneNumber.trim(),
            relationship = relationship.trim()
        )

        contactDao.upsert(contact)
    }

    // Update an existing contact
    suspend fun updateContact(contact: ContactEntity) {
        val uid = requireUserId()
        verifyAuthenticatedUser(contact.ownerUid)
        require(contact.ownerUid == uid) {
            "Cannot modify another user's contact."
        }

        val updatedRows = contactDao.updateContactIfOwned(
            contactId = contact.contactId,
            ownerUid = uid,
            name = contact.name.trim(),
            phoneNumber = contact.phoneNumber.trim(),
            relationship = contact.relationship.trim(),
            updatedAtMillis = System.currentTimeMillis()
        )

        require(updatedRows == 1) {
            "Contact not found or you do not have permission to modify it."
        }
    }

    // Soft-delete a contact
    suspend fun deleteContact(
        contactId: String,
        expectedUid: String
    ) {
        verifyAuthenticatedUser(expectedUid)

        contactDao.softDeleteContact(
            contactId = contactId,
            ownerUid = expectedUid
        )
    }

    // Synchronize local and cloud contacts

    suspend fun syncContacts() {
        // Capture the authenticated user's UID once.
        val uid = requireUserId()

        // All Firestore operations in this sync use the same UID.
        val userContactsCollection = firestore.collection("users")
            .document(uid)
            .collection("contacts")

        // 1. Download cloud contacts for this user.
        val snapshot = userContactsCollection.get().await()

        verifyAuthenticatedUser(uid)

        // 2. Retrieve local records, including pending deletions.
        val localContacts = contactDao.getContactsForSync(uid)
        val localMap = localContacts.associateBy { it.contactId }

        // 3. Merge cloud records safely.
        for (document in snapshot.documents) {
            verifyAuthenticatedUser(uid)

            val remoteContact = document.toContactEntity(uid)
                ?: continue

            val localContact = localMap[remoteContact.contactId]

            if (localContact == null) {

                // Ignore remote tombstones when no local record exists.
                if (remoteContact.isDeleted) continue

                // Check for a globally conflicting contact ID.
                val existingAnyOwner = contactDao.getContactByIdAnyOwner(
                    remoteContact.contactId
                )

                if (existingAnyOwner != null) {
                    require(existingAnyOwner.ownerUid == uid) {
                        "Contact ID collision detected. Cloud sync stopped to protect another account's data."
                    }

                    continue
                }

                // Insert without replacing any existing record.
                val insertedId = contactDao.insertIfNotExists(remoteContact)

                if (insertedId == -1L) {
                    val collision = contactDao.getContactByIdAnyOwner(
                        remoteContact.contactId
                    )

                    require(collision?.ownerUid == uid) {
                        "Contact ID collision detected. Cloud sync stopped to protect another account's data."
                    }
                }

            } else if (
                localContact.ownerUid == uid &&
                localContact.syncStatus == "SYNCED" &&
                remoteContact.updatedAtMillis > localContact.updatedAtMillis
            ) {

                // Update only a synchronized record belonging to this account.
                contactDao.updateSyncedContactIfOwned(
                    contactId = remoteContact.contactId,
                    ownerUid = uid,
                    name = remoteContact.name,
                    phoneNumber = remoteContact.phoneNumber,
                    relationship = remoteContact.relationship,
                    updatedAtMillis = remoteContact.updatedAtMillis,
                    isDeleted = remoteContact.isDeleted
                )
            }
        }

        // 4. Upload pending local changes.
        val pendingContacts = contactDao.getPendingContacts(uid)

        for (contact in pendingContacts) {
            verifyAuthenticatedUser(uid)
            userContactsCollection
                .document(contact.contactId)
                .set(contact.toFirestoreMap())
                .await()
            verifyAuthenticatedUser(uid)

            // Mark as synced only after successful upload.
            contactDao.markAsSyncedIfUnchanged(
                contactId = contact.contactId,
                ownerUid = uid,
                uploadedUpdatedAtMillis = contact.updatedAtMillis
            )
        }

        contactDao.purgeSyncedDeletedContacts(uid)
    }

    suspend fun createEncryptedBackup(password: CharArray): ByteArray {
        val uid = requireUserId()

        try {
            val contacts = contactDao.getContactsForSync(uid)

            return ContactBackupCrypto.encrypt(
                ownerUid = uid,
                contacts = contacts,
                password = password
            )
        } finally {
            password.fill('\u0000')
        }
    }

    suspend fun restoreBackupContacts(
        payload: ContactBackupPayload
    ): Int {

        require(payload.ownerUid.isNotBlank()) {
            "Backup does not contain a valid owner ID."
        }

        // Validate every contact before starting the transaction.
        require(payload.contacts.all {
            it.ownerUid == payload.ownerUid
        }) {
            "Backup contains a contact belonging to another account."
        }

        // Firebase authentication, when active, must match the backup owner.
        val currentUid = auth.currentUser?.uid

        require(currentUid == null || currentUid == payload.ownerUid) {
            "You are logged into a different account. Restore stopped."
        }

        // Import everything atomically.
        return contactDao.restoreContactsSafely(
            contacts = payload.contacts.map {
                it.copy(syncStatus = "SYNCED")
            },
            ownerUid = payload.ownerUid
        )
    }

    // Convert local contact into Firestore-compatible data
    private fun ContactEntity.toFirestoreMap(): Map<String, Any> {
        return mapOf(
            "contactId" to contactId,
            "ownerUid" to ownerUid,
            "name" to name,
            "phoneNumber" to phoneNumber,
            "relationship" to relationship,
            "createdAtMillis" to createdAtMillis,
            "updatedAtMillis" to updatedAtMillis,
            "isDeleted" to isDeleted
        )
    }

    // Convert Firestore document into a local contact
    private fun com.google.firebase.firestore.DocumentSnapshot
            .toContactEntity(uid: String): ContactEntity? {

        val documentOwner = getString("ownerUid")

        if (documentOwner != uid) return null

        val id = getString("contactId") ?: id
        val name = getString("name") ?: return null
        val phone = getString("phoneNumber") ?: return null

        return ContactEntity(
            contactId = id,
            ownerUid = uid,
            name = name,
            phoneNumber = phone,
            relationship = getString("relationship") ?: "",
            createdAtMillis = getLong("createdAtMillis") ?: 0L,
            updatedAtMillis = getLong("updatedAtMillis") ?: 0L,
            syncStatus = "SYNCED",
            isDeleted = getBoolean("isDeleted") ?: false
        )
    }
}
