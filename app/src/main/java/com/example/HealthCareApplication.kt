package com.example

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import androidx.work.WorkManager
import com.google.firebase.FirebaseApp

class HealthCareApplication : Application(), Configuration.Provider {

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) Log.DEBUG else Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
            Log.d("HealthCareApplication", "FirebaseApp initialized successfully")
        } catch (e: Exception) {
            Log.w("HealthCareApplication", "FirebaseApp initialization notice: ${e.message}")
        }

        try {
            WorkManager.initialize(this, workManagerConfiguration)
            Log.d("HealthCareApplication", "WorkManager initialized successfully with custom configuration")
        } catch (e: Exception) {
            Log.w("HealthCareApplication", "WorkManager initialization notice: ${e.message}")
        }
    }
}
