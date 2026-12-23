package com.example.cycloneconnect.data.ble

import android.content.Context

object BleSosManagerProvider {

    @Volatile
    private var instance: BleSosManager? = null

    fun getInstance(context: Context): BleSosManager {
        return instance ?: synchronized(this) {
            instance ?: BleSosManager(context.applicationContext).also {
                instance = it
            }
        }
    }
}