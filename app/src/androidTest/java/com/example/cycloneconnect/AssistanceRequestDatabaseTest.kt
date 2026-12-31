package com.example.cycloneconnect.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

import com.example.cycloneconnect.data.assistance.AssistanceRequest
import com.example.cycloneconnect.data.assistance.AssistanceRequestDatabase

class AssistanceRequestDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val databaseName = "assistance_regression_test.db"

    @After
    fun cleanUp() {
        context.deleteDatabase(databaseName)
    }

    private fun openDatabase() = Room.databaseBuilder(
        context,
        AssistanceRequestDatabase::class.java,
        databaseName
    ).addMigrations(*AssistanceRequestDatabase.MIGRATIONS).build()

    private fun request(name: String, owner: String?, status: String = "SAVED_LOCALLY") =
        AssistanceRequest(
            fullName = name,
            phoneNumber = "9000000000",
            location = "Test location",
            assistanceType = "Food",
            priority = "Normal",
            additionalDetails = "",
            preferredDate = "01 Jan 2027",
            preferredTime = "10:00",
            canBeContacted = true,
            status = status,
            ownerUid = owner
        )

    @Test
    fun recordsPersistAfterDatabaseIsClosedAndReopened() = runBlocking {
        val firstOpen = openDatabase()
        firstOpen.assistanceRequestDao().insert(request("Persistent user", "uid-a"))
        firstOpen.close()

        val reopened = openDatabase()
        try {
            val rows = reopened.assistanceRequestDao().observeForOwner("uid-a").first()
            assertEquals(1, rows.size)
            assertEquals("Persistent user", rows.single().fullName)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun usersCannotReadOrChangeAnotherOwnersRequest() = runBlocking {
        val db = openDatabase()
        try {
            val dao = db.assistanceRequestDao()
            val idA = dao.insert(request("User A", "uid-a"))
            dao.insert(request("User B", "uid-b"))

            assertEquals(1, dao.observeForOwner("uid-a").first().size)
            assertEquals(1, dao.observeForOwner("uid-b").first().size)
            assertEquals(0, dao.updateStatus(idA, "uid-b", "ACCEPTED"))
            assertEquals("SAVED_LOCALLY",
                dao.observeForOwner("uid-a").first().single().status)
        } finally {
            db.close()
        }
    }

    @Test
    fun statusCanMoveThroughWorkflowAndOwnerCanDeleteOnlyTheirRecords() = runBlocking {
        val db = openDatabase()
        try {
            val dao = db.assistanceRequestDao()
            val idA = dao.insert(request("User A", "uid-a"))
            dao.insert(request("User B", "uid-b"))

            assertEquals(1, dao.updateStatus(idA, "uid-a", "REVIEWED"))
            assertEquals(1, dao.updateStatus(idA, "uid-a", "ASSIGNED"))
            assertEquals(1, dao.updateStatus(idA, "uid-a", "COMPLETED"))
            assertEquals("COMPLETED",
                dao.observeForOwner("uid-a").first().single().status)

            assertEquals(1, dao.deleteAllForOwner("uid-a"))
            assertTrue(dao.observeForOwner("uid-a").first().isEmpty())
            assertEquals(1, dao.observeForOwner("uid-b").first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun guestRecordsAreSeparateFromFirebaseAccountRecords() = runBlocking {
        val db = openDatabase()
        try {
            val dao = db.assistanceRequestDao()
            dao.insert(request("Guest", null))
            dao.insert(request("Signed in", "uid-a"))

            assertEquals("Guest", dao.observeForOwner(null).first().single().fullName)
            assertEquals("Signed in", dao.observeForOwner("uid-a").first().single().fullName)
        } finally {
            db.close()
        }
    }
}
