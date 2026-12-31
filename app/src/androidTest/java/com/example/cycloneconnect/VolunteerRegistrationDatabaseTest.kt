package com.example.cycloneconnect.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

import com.example.cycloneconnect.data.volunteer.VolunteerRegistrationDatabase
import com.example.cycloneconnect.data.volunteer.VolunteerRegistrationEntity

class VolunteerRegistrationDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val databaseName = "volunteer_regression_test.db"

    @After
    fun cleanUp() {
        context.deleteDatabase(databaseName)
    }

    private fun openDatabase() = Room.databaseBuilder(
        context,
        VolunteerRegistrationDatabase::class.java,
        databaseName
    ).addMigrations(*VolunteerRegistrationDatabase.MIGRATIONS).build()

    private fun registration(name: String, owner: String?, status: String = "SAVED_LOCALLY") =
        VolunteerRegistrationEntity(
            fullName = name,
            phoneNumber = "9000000000",
            cityDistrict = "Mangaluru",
            interests = "Rescue",
            status = status,
            ownerUid = owner
        )

    @Test
    fun registrationsPersistAfterDatabaseIsClosedAndReopened() = runBlocking {
        val firstOpen = openDatabase()
        firstOpen.volunteerRegistrationDao().insert(registration("Volunteer A", "uid-a"))
        firstOpen.close()

        val reopened = openDatabase()
        try {
            val rows = reopened.volunteerRegistrationDao().observeForOwner("uid-a").first()
            assertEquals(1, rows.size)
            assertEquals("Volunteer A", rows.single().fullName)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun accountIsolationPreventsCrossAccountStatusChangesAndDeletion() = runBlocking {
        val db = openDatabase()
        try {
            val dao = db.volunteerRegistrationDao()
            val idA = dao.insert(registration("Volunteer A", "uid-a"))
            dao.insert(registration("Volunteer B", "uid-b"))

            assertEquals(1, dao.observeForOwner("uid-a").first().size)
            assertEquals(0, dao.updateStatus(idA, "uid-b", "APPROVED"))
            assertEquals(0, dao.deleteOwned(idA, "uid-b"))
            assertEquals("SAVED_LOCALLY",
                dao.observeForOwner("uid-a").first().single().status)
        } finally {
            db.close()
        }
    }

    @Test
    fun ownerCanUpdateStatusAndDeleteOnlyTheirRegistrations() = runBlocking {
        val db = openDatabase()
        try {
            val dao = db.volunteerRegistrationDao()
            val idA = dao.insert(registration("Volunteer A", "uid-a"))
            dao.insert(registration("Volunteer B", "uid-b"))

            assertEquals(1, dao.updateStatus(idA, "uid-a", "REVIEWED"))
            assertEquals(1, dao.updateStatus(idA, "uid-a", "APPROVED"))
            assertEquals("APPROVED",
                dao.observeForOwner("uid-a").first().single().status)

            assertEquals(1, dao.deleteAllForOwner("uid-a"))
            assertTrue(dao.observeForOwner("uid-a").first().isEmpty())
            assertEquals(1, dao.observeForOwner("uid-b").first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun guestAndSignedInRegistrationsRemainSeparate() = runBlocking {
        val db = openDatabase()
        try {
            val dao = db.volunteerRegistrationDao()
            dao.insert(registration("Guest volunteer", null))
            dao.insert(registration("Account volunteer", "uid-a"))

            assertEquals("Guest volunteer",
                dao.observeForOwner(null).first().single().fullName)
            assertEquals("Account volunteer",
                dao.observeForOwner("uid-a").first().single().fullName)
        } finally {
            db.close()
        }
    }
}
