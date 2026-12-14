package com.example.cycloneconnect.data.volunteer

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [VolunteerRegistrationEntity::class],
    version = 2,
    exportSchema = false
)
abstract class VolunteerRegistrationDatabase : RoomDatabase() {
    abstract fun volunteerRegistrationDao(): VolunteerRegistrationDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE volunteer_registrations ADD COLUMN preferredDate TEXT NOT NULL DEFAULT ''"
                )
                database.execSQL(
                    "ALTER TABLE volunteer_registrations ADD COLUMN preferredTime TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        @Volatile
        private var INSTANCE: VolunteerRegistrationDatabase? = null

        fun getInstance(context: Context): VolunteerRegistrationDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VolunteerRegistrationDatabase::class.java,
                    "cycloneconnect_volunteers.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
    }
}
