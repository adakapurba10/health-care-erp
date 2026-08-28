package com.example.service.sync

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Scheduler and policy orchestrator for AndroidX WorkManager background synchronization
 * of Room Database records into Firebase Firestore.
 */
object DatabaseSyncScheduler {

    private const val TAG = "DatabaseSyncScheduler"
    private const val PREFS_NAME = "firestore_sync_prefs"

    const val WORK_NAME_PERIODIC = "firestore_periodic_room_sync"
    const val WORK_NAME_IDLE = "firestore_idle_room_sync"
    const val WORK_NAME_ONETIME = "firestore_onetime_room_sync"

    // Preference keys
    private const val KEY_PERIODIC_ENABLED = "periodic_sync_enabled"
    private const val KEY_INTERVAL_MINUTES = "sync_interval_minutes"
    private const val KEY_IDLE_ENABLED = "idle_sync_enabled"
    private const val KEY_WIFI_ONLY = "wifi_only_sync"
    private const val KEY_BATTERY_NOT_LOW = "battery_not_low_constraint"
    private const val KEY_LAST_SYNC_TIME = "last_sync_timestamp"
    private const val KEY_LAST_SYNC_COUNT = "last_sync_count"
    private const val KEY_LAST_SYNC_STATUS = "last_sync_status"
    private const val KEY_LAST_SYNC_SUMMARY = "last_sync_summary"
    private const val KEY_LAST_SYNC_ERROR = "last_sync_error"

    // Sync status constants
    const val SYNC_STATUS_IDLE = "IDLE"
    const val SYNC_STATUS_SCHEDULED = "SCHEDULED"
    const val SYNC_STATUS_RUNNING = "RUNNING"
    const val SYNC_STATUS_SUCCESS = "SUCCESS"
    const val SYNC_STATUS_FAILED = "FAILED"

    data class SyncSettings(
        val isPeriodicEnabled: Boolean = true,
        val intervalMinutes: Long = 60, // Default 60 mins
        val isIdleSyncEnabled: Boolean = true,
        val isWifiOnly: Boolean = false,
        val isBatteryNotLowRequired: Boolean = true,
        val lastSyncTimestamp: Long = 0L,
        val lastSyncCount: Int = 0,
        val lastSyncStatus: String = SYNC_STATUS_IDLE,
        val lastSyncSummary: String = "No background sync recorded yet",
        val lastSyncError: String? = null
    )

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getSyncSettings(context: Context): SyncSettings {
        val prefs = getPrefs(context)
        return SyncSettings(
            isPeriodicEnabled = prefs.getBoolean(KEY_PERIODIC_ENABLED, true),
            intervalMinutes = prefs.getLong(KEY_INTERVAL_MINUTES, 60L),
            isIdleSyncEnabled = prefs.getBoolean(KEY_IDLE_ENABLED, true),
            isWifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, false),
            isBatteryNotLowRequired = prefs.getBoolean(KEY_BATTERY_NOT_LOW, true),
            lastSyncTimestamp = prefs.getLong(KEY_LAST_SYNC_TIME, 0L),
            lastSyncCount = prefs.getInt(KEY_LAST_SYNC_COUNT, 0),
            lastSyncStatus = prefs.getString(KEY_LAST_SYNC_STATUS, SYNC_STATUS_IDLE) ?: SYNC_STATUS_IDLE,
            lastSyncSummary = prefs.getString(KEY_LAST_SYNC_SUMMARY, "No background sync recorded yet") ?: "No background sync recorded yet",
            lastSyncError = prefs.getString(KEY_LAST_SYNC_ERROR, null)
        )
    }

    private fun getWorkManager(context: Context): WorkManager? {
        return try {
            WorkManager.getInstance(context)
        } catch (e: Exception) {
            try {
                val config = androidx.work.Configuration.Builder().build()
                WorkManager.initialize(context.applicationContext, config)
                WorkManager.getInstance(context)
            } catch (inner: Exception) {
                Log.e(TAG, "WorkManager is not initialized or accessible: ${inner.message}")
                null
            }
        }
    }

    /**
     * Schedules periodic background synchronization of Room DB to Firebase Firestore.
     */
    fun schedulePeriodicSync(
        context: Context,
        intervalMinutes: Long = 60,
        requireWifi: Boolean = false,
        requireBatteryNotLow: Boolean = true,
        requireIdle: Boolean = false
    ) {
        val effectiveInterval = intervalMinutes.coerceAtLeast(PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS / (60 * 1000))
        Log.d(TAG, "Scheduling Periodic Room to Firestore Sync: every $effectiveInterval mins (Wifi: $requireWifi, Idle: $requireIdle)")

        val constraintsBuilder = Constraints.Builder()
            .setRequiredNetworkType(if (requireWifi) NetworkType.UNMETERED else NetworkType.CONNECTED)

        if (requireBatteryNotLow) {
            constraintsBuilder.setRequiresBatteryNotLow(true)
        }

        if (requireIdle && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            constraintsBuilder.setRequiresDeviceIdle(true)
        }

        val inputData = Data.Builder()
            .putString(FirestoreDatabaseSyncWorker.KEY_TRIGGER_SOURCE, "Periodic WorkManager Interval (${effectiveInterval}m)")
            .build()

        val periodicWorkRequest = PeriodicWorkRequestBuilder<FirestoreDatabaseSyncWorker>(
            effectiveInterval, TimeUnit.MINUTES,
            PeriodicWorkRequest.MIN_PERIODIC_FLEX_MILLIS, TimeUnit.MILLISECONDS
        )
            .setConstraints(constraintsBuilder.build())
            .setInputData(inputData)
            .addTag("firestore_sync")
            .addTag("periodic_sync")
            .build()

        val wm = getWorkManager(context)
        if (wm != null) {
            try {
                wm.enqueueUniquePeriodicWork(
                    WORK_NAME_PERIODIC,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    periodicWorkRequest
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to enqueue periodic work: ${e.message}", e)
            }
        }

        val prefs = getPrefs(context).edit()
        prefs.putBoolean(KEY_PERIODIC_ENABLED, true)
        prefs.putLong(KEY_INTERVAL_MINUTES, effectiveInterval)
        prefs.putBoolean(KEY_WIFI_ONLY, requireWifi)
        prefs.putBoolean(KEY_BATTERY_NOT_LOW, requireBatteryNotLow)
        prefs.putString(KEY_LAST_SYNC_STATUS, SYNC_STATUS_SCHEDULED)
        prefs.apply()
    }

    /**
     * Schedules an Idle-triggered synchronization worker.
     * Fires when the device is idle and not in active heavy usage.
     */
    fun scheduleIdleAutoSync(
        context: Context,
        requireWifi: Boolean = false,
        requireBatteryNotLow: Boolean = true
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            // Idle constraint only available on API 23+
            return
        }

        Log.d(TAG, "Scheduling Device Idle Room to Firestore Sync")

        val constraintsBuilder = Constraints.Builder()
            .setRequiredNetworkType(if (requireWifi) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresDeviceIdle(true)

        if (requireBatteryNotLow) {
            constraintsBuilder.setRequiresBatteryNotLow(true)
        }

        val inputData = Data.Builder()
            .putString(FirestoreDatabaseSyncWorker.KEY_TRIGGER_SOURCE, "Device Idle WorkManager Sync")
            .build()

        // Schedule periodic check for idle state
        val idleWorkRequest = PeriodicWorkRequestBuilder<FirestoreDatabaseSyncWorker>(
            15, TimeUnit.MINUTES,
            5, TimeUnit.MINUTES
        )
            .setConstraints(constraintsBuilder.build())
            .setInputData(inputData)
            .addTag("firestore_sync")
            .addTag("idle_sync")
            .build()

        val wm = getWorkManager(context)
        if (wm != null) {
            try {
                wm.enqueueUniquePeriodicWork(
                    WORK_NAME_IDLE,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    idleWorkRequest
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to enqueue idle work: ${e.message}", e)
            }
        }

        getPrefs(context).edit().putBoolean(KEY_IDLE_ENABLED, true).apply()
    }

    /**
     * Triggers an immediate one-time background sync job via WorkManager.
     */
    fun triggerImmediateSync(
        context: Context,
        triggerSource: String = "User Manual WorkManager Trigger",
        requireWifi: Boolean = false
    ): UUID? {
        Log.d(TAG, "Triggering immediate one-time Room to Firestore sync")

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (requireWifi) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .build()

        val inputData = Data.Builder()
            .putString(FirestoreDatabaseSyncWorker.KEY_TRIGGER_SOURCE, triggerSource)
            .build()

        val oneTimeWorkRequest = OneTimeWorkRequestBuilder<FirestoreDatabaseSyncWorker>()
            .setConstraints(constraints)
            .setInputData(inputData)
            .addTag("firestore_sync")
            .addTag("onetime_sync")
            .build()

        val wm = getWorkManager(context)
        if (wm != null) {
            try {
                wm.enqueueUniqueWork(
                    WORK_NAME_ONETIME,
                    ExistingWorkPolicy.REPLACE,
                    oneTimeWorkRequest
                )
                return oneTimeWorkRequest.id
            } catch (e: Exception) {
                Log.e(TAG, "Failed to enqueue immediate sync: ${e.message}", e)
            }
        }

        return null
    }

    /**
     * Cancels the periodic background sync task.
     */
    fun cancelPeriodicSync(context: Context) {
        Log.d(TAG, "Cancelling periodic Firestore sync")
        getWorkManager(context)?.cancelUniqueWork(WORK_NAME_PERIODIC)
        getPrefs(context).edit().putBoolean(KEY_PERIODIC_ENABLED, false).apply()
    }

    /**
     * Cancels the device idle sync task.
     */
    fun cancelIdleAutoSync(context: Context) {
        Log.d(TAG, "Cancelling device idle Firestore sync")
        getWorkManager(context)?.cancelUniqueWork(WORK_NAME_IDLE)
        getPrefs(context).edit().putBoolean(KEY_IDLE_ENABLED, false).apply()
    }

    /**
     * Cancels all sync jobs.
     */
    fun cancelAllSync(context: Context) {
        Log.d(TAG, "Cancelling all Firestore sync workers")
        getWorkManager(context)?.cancelAllWorkByTag("firestore_sync")
        val prefs = getPrefs(context).edit()
        prefs.putBoolean(KEY_PERIODIC_ENABLED, false)
        prefs.putBoolean(KEY_IDLE_ENABLED, false)
        prefs.putString(KEY_LAST_SYNC_STATUS, SYNC_STATUS_IDLE)
        prefs.apply()
    }

    /**
     * Initializes default background sync on application startup if enabled in preferences.
     */
    fun initDefaultSyncIfEnabled(context: Context) {
        try {
            val settings = getSyncSettings(context)
            if (settings.isPeriodicEnabled) {
                schedulePeriodicSync(
                    context = context,
                    intervalMinutes = settings.intervalMinutes,
                    requireWifi = settings.isWifiOnly,
                    requireBatteryNotLow = settings.isBatteryNotLowRequired,
                    requireIdle = false
                )
            }
            if (settings.isIdleSyncEnabled) {
                scheduleIdleAutoSync(
                    context = context,
                    requireWifi = settings.isWifiOnly,
                    requireBatteryNotLow = settings.isBatteryNotLowRequired
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error during initDefaultSyncIfEnabled: ${e.message}", e)
        }
    }

    /**
     * Saves sync completion data into SharedPreferences.
     */
    fun saveSyncCompletion(
        context: Context,
        timestamp: Long,
        syncedCount: Int,
        status: String,
        summary: String,
        errorMessage: String?
    ) {
        val prefs = getPrefs(context).edit()
        prefs.putLong(KEY_LAST_SYNC_TIME, timestamp)
        prefs.putInt(KEY_LAST_SYNC_COUNT, syncedCount)
        prefs.putString(KEY_LAST_SYNC_STATUS, status)
        prefs.putString(KEY_LAST_SYNC_SUMMARY, summary)
        prefs.putString(KEY_LAST_SYNC_ERROR, errorMessage)
        prefs.apply()
    }

    /**
     * Updates only status and error.
     */
    fun saveSyncStatus(context: Context, status: String, errorMessage: String?) {
        val prefs = getPrefs(context).edit()
        prefs.putString(KEY_LAST_SYNC_STATUS, status)
        prefs.putString(KEY_LAST_SYNC_ERROR, errorMessage)
        prefs.apply()
    }

    fun getPeriodicWorkInfoLiveData(context: Context): LiveData<List<WorkInfo>>? {
        return getWorkManager(context)?.getWorkInfosForUniqueWorkLiveData(WORK_NAME_PERIODIC)
    }

    fun getOneTimeWorkInfoLiveData(context: Context): LiveData<List<WorkInfo>>? {
        return getWorkManager(context)?.getWorkInfosForUniqueWorkLiveData(WORK_NAME_ONETIME)
    }
}
