package com.example.cycloneconnect.data.volunteer

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [VolunteerRegistrationEntity::class],
    version = 4,
    exportSchema = false
)
abstract class VolunteerRegistrationDatabase : RoomDatabase() {
    abstract fun volunteerRegistrationDao(): VolunteerRegistrationDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE volunteer_registrations ADD COLUMN preferredDate TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE volunteer_registrations ADD COLUMN preferredTime TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE volunteer_registrations ADD COLUMN emailAddress TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE volunteer_registrations ADD COLUMN state TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE volunteer_registrations ADD COLUMN pinCode TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE volunteer_registrations ADD COLUMN availabilityDuration TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE volunteer_registrations ADD COLUMN previousExperience TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE volunteer_registrations ADD COLUMN additionalSkills TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE volunteer_registrations ADD COLUMN consentToContact INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE volunteer_registrations ADD COLUMN ownerUid TEXT"
                )
            }
        }

        val MIGRATIONS = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4
        )

        @Volatile
        private var INSTANCE: VolunteerRegistrationDatabase? = null

        fun getInstance(context: Context): VolunteerRegistrationDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VolunteerRegistrationDatabase::class.java,
                    "cycloneconnect_volunteers.db"
                ).addMigrations(*MIGRATIONS).build().also { INSTANCE = it }
            }
    }
}
