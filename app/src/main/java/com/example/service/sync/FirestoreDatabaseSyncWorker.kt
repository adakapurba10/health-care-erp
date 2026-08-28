package com.example.service.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import com.example.data.db.AppDatabase
import com.example.data.repository.AppRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Background WorkManager Worker responsible for automatically synchronizing
 * local Room Database changes to Firebase Firestore on periodic intervals,
 * when the app/device is idle, or on-demand.
 */
class FirestoreDatabaseSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "FirestoreSyncWorker"
        const val KEY_TRIGGER_SOURCE = "key_trigger_source"
        const val KEY_SYNCED_COUNT = "key_synced_count"
        const val KEY_SYNC_TIMESTAMP = "key_sync_timestamp"
        const val KEY_SYNC_STATUS = "key_sync_status"
        const val KEY_ERROR_MESSAGE = "key_error_message"
        const val KEY_SYNC_SUMMARY = "key_sync_summary"
    }

    override suspend fun doWork(): Result {
        val triggerSource = inputData.getString(KEY_TRIGGER_SOURCE) ?: "WorkManager Background Task"
        Log.d(TAG, "Starting Firestore Database Sync Worker (Trigger: $triggerSource, RunAttempt: $runAttemptCount)")

        DatabaseSyncScheduler.saveSyncStatus(
            context = applicationContext,
            status = DatabaseSyncScheduler.SYNC_STATUS_RUNNING,
            errorMessage = null
        )

        return try {
            val database = AppDatabase.getInstance(applicationContext)
            val repository = AppRepository(database.appDao())

            val syncResult = repository.syncAllDataToCloud(triggerSource = triggerSource)

            val timeFormatted = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(syncResult.syncTimestamp))
            val summary = "Synced ${syncResult.syncedMedicines} meds, ${syncResult.syncedInvoices} bills, " +
                    "${syncResult.syncedRetailers} retailers, ${syncResult.syncedSuppliers} suppliers, " +
                    "${syncResult.syncedPurchaseInvoices} purchase bills, ${syncResult.syncedPurchaseReturns} returns"

            if (syncResult.isSuccess) {
                Log.d(TAG, "Background sync succeeded: $summary (Total ${syncResult.totalItemsSynced} items)")

                DatabaseSyncScheduler.saveSyncCompletion(
                    context = applicationContext,
                    timestamp = syncResult.syncTimestamp,
                    syncedCount = syncResult.totalItemsSynced,
                    status = DatabaseSyncScheduler.SYNC_STATUS_SUCCESS,
                    summary = "$summary at $timeFormatted",
                    errorMessage = null
                )

                val outputData = Data.Builder()
                    .putInt(KEY_SYNCED_COUNT, syncResult.totalItemsSynced)
                    .putLong(KEY_SYNC_TIMESTAMP, syncResult.syncTimestamp)
                    .putString(KEY_SYNC_STATUS, "SUCCESS")
                    .putString(KEY_SYNC_SUMMARY, summary)
                    .build()

                Result.success(outputData)
            } else {
                val error = syncResult.errorMessage ?: "Unknown sync error"
                Log.e(TAG, "Background sync completed with errors: $error")

                DatabaseSyncScheduler.saveSyncStatus(
                    context = applicationContext,
                    status = DatabaseSyncScheduler.SYNC_STATUS_FAILED,
                    errorMessage = error
                )

                if (runAttemptCount < 3) {
                    Result.retry()
                } else {
                    val outputData = Data.Builder()
                        .putInt(KEY_SYNCED_COUNT, syncResult.totalItemsSynced)
                        .putString(KEY_SYNC_STATUS, "FAILED")
                        .putString(KEY_ERROR_MESSAGE, error)
                        .build()
                    Result.failure(outputData)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during background Firestore sync: ${e.message}", e)

            DatabaseSyncScheduler.saveSyncStatus(
                context = applicationContext,
                status = DatabaseSyncScheduler.SYNC_STATUS_FAILED,
                errorMessage = e.message
            )

            if (runAttemptCount < 3) {
                Result.retry()
            } else {
                val outputData = Data.Builder()
                    .putString(KEY_SYNC_STATUS, "FAILED")
                    .putString(KEY_ERROR_MESSAGE, e.message ?: "Sync failed with exception")
                    .build()
                Result.failure(outputData)
            }
        }
    }
}
