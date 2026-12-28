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

    // Observe contacts locally
    fun observeContacts(): Flow<List<ContactEntity>> {
        return contactDao.observeContacts(requireUserId())
    }

    // Add a contact
    suspend fun addContact(
        name: String,
        phoneNumber: String,
        relationship: String = ""
    ) {
        val uid = requireUserId()

        val contact = ContactEntity(
            ownerUid = uid,
            name = name.trim(),
            phoneNumber = phoneNumber.trim(),
            relationship = relationship.trim()
        )

        contactDao.upsert(contact)
    }

    // Update an existing contact
    suspend fun updateContact(contact: ContactEntity) {
        val uid = requireUserId()

        require(contact.ownerUid == uid) {
            "Cannot modify another user's contact."
        }

        contactDao.upsert(
            contact.copy(
                name = contact.name.trim(),
                phoneNumber = contact.phoneNumber.trim(),
                relationship = contact.relationship.trim(),
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = "PENDING"
            )
        )
    }

    // Soft-delete a contact
    suspend fun deleteContact(contactId: String) {
        val uid = requireUserId()

        contactDao.softDeleteContact(
            contactId = contactId,
            ownerUid = uid
        )
    }

    // Synchronize local and cloud contacts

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

        // 2. Retrieve local records, including pending deletions.
        val localContacts = contactDao.getContactsForSync(uid)
        val localMap = localContacts.associateBy { it.contactId }

        // 3. Merge cloud records without overwriting pending local changes.
        for (document in snapshot.documents) {
            val remoteContact = document.toContactEntity(uid)
                ?: continue

            val localContact = localMap[remoteContact.contactId]

            if (localContact == null) {
                if (!remoteContact.isDeleted) {
                    contactDao.upsert(remoteContact)
                }
            } else if (
                localContact.syncStatus == "SYNCED" &&
                remoteContact.updatedAtMillis > localContact.updatedAtMillis
            ) {
                // Cloud version is newer.
                contactDao.upsert(remoteContact)
            }
            // Pending local changes are preserved.
        }

        // 4. Upload pending local changes.
        val pendingContacts = contactDao.getPendingContacts(uid)

        for (contact in pendingContacts) {
            userContactsCollection
                .document(contact.contactId)
                .set(contact.toFirestoreMap())
                .await()

            // Mark as synced only after successful upload.
            contactDao.markAsSyncedIfUnchanged(
                contactId = contact.contactId,
                ownerUid = uid,
                uploadedUpdatedAtMillis = contact.updatedAtMillis
            )
        }

        contactDao.purgeSyncedDeletedContacts(uid)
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
