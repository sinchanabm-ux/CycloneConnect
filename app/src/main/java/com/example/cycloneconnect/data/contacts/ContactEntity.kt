package com.example.cycloneconnect.data.contacts

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "contacts")
data class ContactEntity(

    @PrimaryKey
    val contactId: String = UUID.randomUUID().toString(),

    // Firebase account that owns this contact
    val ownerUid: String,

    // Contact information
    val name: String,
    val phoneNumber: String,
    val relationship: String = "",

    // Timestamps
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),

    // Synchronisation tracking
    // PENDING = waiting to sync
    // SYNCED = successfully synced
    val syncStatus: String = "PENDING",

    // Supports offline deletion and later cloud synchronization
    val isDeleted: Boolean = false
)
