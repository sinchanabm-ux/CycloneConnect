package com.example.cycloneconnect.data.volunteer

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [VolunteerRegistrationEntity::class],
    version = 1,
    exportSchema = false
)
abstract class VolunteerRegistrationDatabase : RoomDatabase() {
    abstract fun volunteerRegistrationDao(): VolunteerRegistrationDao

    companion object {
        @Volatile
        private var INSTANCE: VolunteerRegistrationDatabase? = null

        fun getInstance(context: Context): VolunteerRegistrationDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VolunteerRegistrationDatabase::class.java,
                    "cycloneconnect_volunteers.db"
                ).build().also { INSTANCE = it }
            }
    }
}
