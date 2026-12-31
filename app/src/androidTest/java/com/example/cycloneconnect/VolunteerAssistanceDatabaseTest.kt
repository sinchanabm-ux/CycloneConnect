package com.example.cycloneconnect

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cycloneconnect.data.assistance.AssistanceRequest
import com.example.cycloneconnect.data.assistance.AssistanceRequestDatabase
import com.example.cycloneconnect.data.volunteer.VolunteerRegistrationDatabase
import com.example.cycloneconnect.data.volunteer.VolunteerRegistrationEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class VolunteerAssistanceDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val assistanceName = "test_assistance_owner.db"
    private val volunteerName = "test_volunteer_owner.db"

    @After
    fun cleanup() {
        context.deleteDatabase(assistanceName)
        context.deleteDatabase(volunteerName)
    }

    @Test
    fun assistanceRequestsAreScopedToOwnerAndCanUpdateStatus() = runBlocking {
        val db = Room.databaseBuilder(
            context, AssistanceRequestDatabase::class.java, assistanceName
        ).addMigrations(*AssistanceRequestDatabase.MIGRATIONS).build()

        try {
            val dao = db.assistanceRequestDao()
            dao.insert(
                AssistanceRequest(
                    fullName = "User A", phoneNumber = "9000000001",
                    location = "Coast", assistanceType = "Food",
                    priority = "High", additionalDetails = "",
                    preferredDate = "01 Jan 2027", preferredTime = "10 AM",
                    canBeContacted = true, ownerUid = "uid-a"
                )
            )
            dao.insert(
                AssistanceRequest(
                    fullName = "User B", phoneNumber = "9000000002",
                    location = "Coast", assistanceType = "Shelter",
                    priority = "High", additionalDetails = "",
                    preferredDate = "01 Jan 2027", preferredTime = "11 AM",
                    canBeContacted = true, ownerUid = "uid-b"
                )
            )

            val aRows = dao.observeForOwner("uid-a").first()
            assertEquals(1, aRows.size)
            assertEquals("User A", aRows.single().fullName)
            assertEquals(1, dao.updateStatus(aRows.single().id, "uid-a", "REVIEWED"))
            assertEquals("REVIEWED", dao.observeForOwner("uid-a").first().single().status)
            assertEquals(0, dao.deleteOwned(aRows.single().id, "uid-b"))
        } finally {
            db.close()
        }
    }

    @Test
    fun volunteerRegistrationsAreScopedToOwnerAndCanBeDeleted() = runBlocking {
        val db = Room.databaseBuilder(
            context, VolunteerRegistrationDatabase::class.java, volunteerName
        ).addMigrations(*VolunteerRegistrationDatabase.MIGRATIONS).build()

        try {
            val dao = db.volunteerRegistrationDao()
            dao.insert(
                VolunteerRegistrationEntity(
                    fullName = "Volunteer A", phoneNumber = "9000000001",
                    cityDistrict = "Mangaluru", interests = "Rescue", ownerUid = "uid-a"
                )
            )
            dao.insert(
                VolunteerRegistrationEntity(
                    fullName = "Volunteer B", phoneNumber = "9000000002",
                    cityDistrict = "Udupi", interests = "Medical", ownerUid = "uid-b"
                )
            )

            val aRows = dao.observeForOwner("uid-a").first()
            assertEquals(1, aRows.size)
            assertEquals("Volunteer A", aRows.single().fullName)
            assertEquals(0, dao.deleteOwned(aRows.single().id, "uid-b"))
            assertEquals(1, dao.deleteAllForOwner("uid-a"))
            assertEquals(0, dao.observeForOwner("uid-a").first().size)
            assertEquals(1, dao.observeForOwner("uid-b").first().size)
        } finally {
            db.close()
        }
    }
}
