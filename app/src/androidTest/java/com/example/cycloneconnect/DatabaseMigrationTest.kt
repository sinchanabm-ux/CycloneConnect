package com.example.cycloneconnect.data

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cycloneconnect.data.assistance.AssistanceRequestDatabase
import com.example.cycloneconnect.data.volunteer.VolunteerRegistrationDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DatabaseMigrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val assistanceName = "assistance_v1_migration_test.db"
    private val volunteerName = "volunteer_v3_migration_test.db"

    @After
    fun cleanUp() {
        context.deleteDatabase(assistanceName)
        context.deleteDatabase(volunteerName)
    }

    private fun createLegacyDatabase(
        name: String,
        version: Int,
        createSql: String,
        insertSql: String
    ) {
        val callback = object : SupportSQLiteOpenHelper.Callback(version) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(createSql)
                db.execSQL(insertSql)
            }

            override fun onUpgrade(
                db: androidx.sqlite.db.SupportSQLiteDatabase,
                oldVersion: Int,
                newVersion: Int
            ) = Unit
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(callback)
                .build()
        )
        helper.writableDatabase
        helper.close()
    }

    @Test
    fun assistanceV1MigratesAndPreservesExistingRows() = runBlocking {
        createLegacyDatabase(
            name = assistanceName,
            version = 1,
            createSql = """
                CREATE TABLE IF NOT EXISTS assistance_requests (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    fullName TEXT NOT NULL,
                    phoneNumber TEXT NOT NULL,
                    location TEXT NOT NULL,
                    assistanceType TEXT NOT NULL,
                    priority TEXT NOT NULL,
                    additionalDetails TEXT NOT NULL,
                    preferredDate TEXT NOT NULL,
                    preferredTime TEXT NOT NULL,
                    canBeContacted INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL,
                    status TEXT NOT NULL
                )
            """.trimIndent(),
            insertSql = """
                INSERT INTO assistance_requests
                (fullName, phoneNumber, location, assistanceType, priority,
                 additionalDetails, preferredDate, preferredTime, canBeContacted,
                 createdAt, status)
                VALUES ('Legacy user', '9000000001', 'Coast', 'Food', 'High',
                        '', '01 Jan 2027', '10 AM', 1, 1000, 'SAVED_LOCALLY')
            """.trimIndent()
        )

        val db = Room.databaseBuilder(
            context, AssistanceRequestDatabase::class.java, assistanceName
        ).addMigrations(*AssistanceRequestDatabase.MIGRATIONS).build()

        try {
            val migrated = db.assistanceRequestDao().observeForOwner(null).first()
            assertEquals(1, migrated.size)
            assertEquals("Legacy user", migrated.single().fullName)
            assertNull(migrated.single().ownerUid)
        } finally {
            db.close()
        }
    }

    @Test
    fun volunteerV3MigratesAndPreservesExistingRows() = runBlocking {
        createLegacyDatabase(
            name = volunteerName,
            version = 3,
            createSql = """
                CREATE TABLE IF NOT EXISTS volunteer_registrations (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    fullName TEXT NOT NULL,
                    phoneNumber TEXT NOT NULL,
                    cityDistrict TEXT NOT NULL,
                    interests TEXT NOT NULL,
                    preferredDate TEXT NOT NULL DEFAULT '',
                    preferredTime TEXT NOT NULL DEFAULT '',
                    emailAddress TEXT NOT NULL DEFAULT '',
                    state TEXT NOT NULL DEFAULT '',
                    pinCode TEXT NOT NULL DEFAULT '',
                    availabilityDuration TEXT NOT NULL DEFAULT '',
                    previousExperience TEXT NOT NULL DEFAULT '',
                    additionalSkills TEXT NOT NULL DEFAULT '',
                    consentToContact INTEGER NOT NULL DEFAULT 0,
                    createdAtMillis INTEGER NOT NULL,
                    status TEXT NOT NULL
                )
            """.trimIndent(),
            insertSql = """
                INSERT INTO volunteer_registrations
                (fullName, phoneNumber, cityDistrict, interests, preferredDate,
                 preferredTime, emailAddress, state, pinCode, availabilityDuration,
                 previousExperience, additionalSkills, consentToContact,
                 createdAtMillis, status)
                VALUES ('Legacy volunteer', '9000000002', 'Udupi', 'Medical', '',
                        '', '', '', '', '', '', '', 0, 2000, 'SAVED_LOCALLY')
            """.trimIndent()
        )

        val db = Room.databaseBuilder(
            context, VolunteerRegistrationDatabase::class.java, volunteerName
        ).addMigrations(*VolunteerRegistrationDatabase.MIGRATIONS).build()

        try {
            val migrated = db.volunteerRegistrationDao().observeForOwner(null).first()
            assertEquals(1, migrated.size)
            assertEquals("Legacy volunteer", migrated.single().fullName)
            assertNull(migrated.single().ownerUid)
        } finally {
            db.close()
        }
    }
}
