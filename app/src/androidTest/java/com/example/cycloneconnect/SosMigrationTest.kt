package com.example.cycloneconnect

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cycloneconnect.data.sos.SosDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class SosMigrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "migration_test.db"

    private val v3 = "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, message TEXT NOT NULL, " +
            "predictedPriority TEXT, latitude REAL, longitude REAL, " +
            "createdAt INTEGER NOT NULL, status TEXT NOT NULL"
    private val v4 = "$v3, requestUuid TEXT NOT NULL, serverReceiptId TEXT, serverReceivedAt INTEGER"

    @After fun cleanUp() {
        context.deleteDatabase(name)
    }

    private fun check(version: Int, columns: String, expectedUuid: String?) = runBlocking {
        context.deleteDatabase(name)
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use {
            it.execSQL("CREATE TABLE sos_requests ($columns)")
            val extra = if ("requestUuid" in columns) ", requestUuid" else ""
            val value = if (extra.isEmpty()) "" else ", 'abc'"
            val status = if ("status" in columns) ", status" else ""
            val queued = if (status.isEmpty()) "" else ", 'QUEUED_OFFLINE'"
            it.execSQL(
                "INSERT INTO sos_requests (id, message, createdAt$status$extra) " +
                        "VALUES (7, 'trapped', 123$queued$value)"
            )
            it.version = version
        }

        val db = Room.databaseBuilder(context, SosDatabase::class.java, name)
            .addMigrations(*SosDatabase.MIGRATIONS)
            .build()
        try {
            val row = db.sosRequestDao().getPendingRequests().single()
            assertEquals(7L, row.id)
            assertEquals("trapped", row.message)
            assertEquals(123L, row.createdAt)
            if (expectedUuid != null) assertEquals(expectedUuid, row.requestUuid)
        } finally {
            db.close()
        }
    }

    private val old = "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, message TEXT, createdAt INTEGER"

    // A new random ID is possible for versions 1 and 2, so it isn't checked.
    @Test fun from1() { check(1, old, null) }
    @Test fun from2() { check(2, old, null) }
    @Test fun from3() { check(3, v3, "legacy-7") }
    @Test fun from5() { check(5, v4, "abc") }
}