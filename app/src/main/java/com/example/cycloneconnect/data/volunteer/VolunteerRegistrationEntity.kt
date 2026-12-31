package com.example.cycloneconnect.data.volunteer

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo

@Entity(tableName = "volunteer_registrations")
data class VolunteerRegistrationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val phoneNumber: String,
    val cityDistrict: String,
    val interests: String,
    val preferredDate: String = "",
    val preferredTime: String = "",
    @ColumnInfo(defaultValue = "''") val emailAddress: String = "",
    @ColumnInfo(defaultValue = "''") val state: String = "",
    @ColumnInfo(defaultValue = "''") val pinCode: String = "",
    @ColumnInfo(defaultValue = "''") val availabilityDuration: String = "",
    @ColumnInfo(defaultValue = "''") val previousExperience: String = "",
    @ColumnInfo(defaultValue = "''") val additionalSkills: String = "",
    @ColumnInfo(defaultValue = "0") val consentToContact: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val status: String = "SAVED_LOCALLY",
    // Firebase UID for account-scoped local records; null means local guest data.
    val ownerUid: String? = null
)
