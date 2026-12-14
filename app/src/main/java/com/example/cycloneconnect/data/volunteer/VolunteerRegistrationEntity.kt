package com.example.cycloneconnect.data.volunteer

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "volunteer_registrations")
data class VolunteerRegistrationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val phoneNumber: String,
    val cityDistrict: String,
    val interests: String,
    val preferredDate: String = "",
    val preferredTime: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val status: String = "SAVED_LOCALLY"
)
