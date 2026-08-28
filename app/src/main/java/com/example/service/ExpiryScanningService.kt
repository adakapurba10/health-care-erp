package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.room.Room
import com.example.data.db.AppDatabase
import com.example.data.db.Medicine
import com.example.data.firestore.FirestoreManager
import com.example.util.NotificationHelper
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

enum class ExpiryUrgency(val label: String, val level: Int) {
    EXPIRED("Expired", 4),
    CRITICAL_30("≤ 30 Days (Critical)", 3),
    EXPIRING_60("31-60 Days", 2),
    EXPIRING_90("61-90 Days", 1),
    SAFE("Safe (> 90 Days)", 0)
}

data class ExpiryAlertItem(
    val medicine: Medicine,
    val parsedExpiryDate: Date?,
    val daysRemaining: Long,
    val urgency: ExpiryUrgency,
    val purchaseValueAtRisk: Double,
    val mrpValueAtRisk: Double
)

data class ExpiryScanReport(
    val scanTimestamp: Long = System.currentTimeMillis(),
    val totalScannedCount: Int = 0,
    val expiredCount: Int = 0,
    val critical30Count: Int = 0,
    val expiring60Count: Int = 0,
    val expiring90Count: Int = 0,
    val totalAtRiskCount: Int = 0,
    val totalPurchaseValueAtRisk: Double = 0.0,
    val totalMrpValueAtRisk: Double = 0.0,
    val alertItems: List<ExpiryAlertItem> = emptyList(),
    val scanSource: String = "Local & Cloud Database"
)

object ProductExpiryScanner {
    private const val TAG = "ProductExpiryScanner"

    private val supportedDateFormats = listOf(
        SimpleDateFormat("MM/yyyy", Locale.US),
        SimpleDateFormat("MM/yy", Locale.US),
        SimpleDateFormat("dd/MM/yyyy", Locale.US),
        SimpleDateFormat("dd-MM-yyyy", Locale.US),
        SimpleDateFormat("yyyy-MM-dd", Locale.US),
        SimpleDateFormat("MM-yyyy", Locale.US)
    )

    fun parseExpiryDate(expiryStr: String): Date? {
        val clean = expiryStr.trim()
        if (clean.isBlank()) return null

        for (format in supportedDateFormats) {
            try {
                format.isLenient = false
                val date = format.parse(clean)
                if (date != null) {
                    // If format was MM/yyyy, normalize date to the last day of that month
                    if (clean.length <= 7 && clean.contains("/")) {
                        val cal = Calendar.getInstance()
                        cal.time = date
                        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                        cal.set(Calendar.HOUR_OF_DAY, 23)
                        cal.set(Calendar.MINUTE, 59)
                        cal.set(Calendar.SECOND, 59)
                        return cal.time
                    }
                    return date
                }
            } catch (e: Exception) {
                // Try next
            }
        }
        return null
    }

    fun calculateDaysRemaining(expiryDate: Date, now: Date = Date()): Long {
        val diffMillis = expiryDate.time - now.time
        return TimeUnit.MILLISECONDS.toDays(diffMillis)
    }

    fun classifyUrgency(daysRemaining: Long): ExpiryUrgency {
        return when {
            daysRemaining < 0 -> ExpiryUrgency.EXPIRED
            daysRemaining <= 30 -> ExpiryUrgency.CRITICAL_30
            daysRemaining <= 60 -> ExpiryUrgency.EXPIRING_60
            daysRemaining <= 90 -> ExpiryUrgency.EXPIRING_90
            else -> ExpiryUrgency.SAFE
        }
    }

    fun analyzeMedicine(medicine: Medicine, now: Date = Date()): ExpiryAlertItem? {
        val date = parseExpiryDate(medicine.expiry) ?: return null
        val days = calculateDaysRemaining(date, now)
        val urgency = classifyUrgency(days)
        val purchaseVal = medicine.stockQty * medicine.purchaseRate
        val mrpVal = medicine.stockQty * medicine.mrp

        return ExpiryAlertItem(
            medicine = medicine,
            parsedExpiryDate = date,
            daysRemaining = days,
            urgency = urgency,
            purchaseValueAtRisk = purchaseVal,
            mrpValueAtRisk = mrpVal
        )
    }

    /**
     * Comprehensive scan of any list of medicines (Room / Firestore / Combined)
     */
    fun scanProducts(
        medicines: List<Medicine>,
        daysThreshold: Int = 90,
        sourceLabel: String = "Pharmacy Database"
    ): ExpiryScanReport {
        val now = Date()
        val analyzedList = medicines.mapNotNull { analyzeMedicine(it, now) }

        // Filter items that are at risk (either expired or <= daysThreshold)
        val atRiskItems = analyzedList.filter {
            it.urgency == ExpiryUrgency.EXPIRED || it.daysRemaining <= daysThreshold
        }.sortedWith(
            compareBy<ExpiryAlertItem> { it.daysRemaining }
                .thenByDescending { it.purchaseValueAtRisk }
        )

        val expired = atRiskItems.filter { it.urgency == ExpiryUrgency.EXPIRED }
        val crit30 = atRiskItems.filter { it.urgency == ExpiryUrgency.CRITICAL_30 }
        val exp60 = atRiskItems.filter { it.urgency == ExpiryUrgency.EXPIRING_60 }
        val exp90 = atRiskItems.filter { it.urgency == ExpiryUrgency.EXPIRING_90 }

        val totalRiskPurchase = atRiskItems.sumOf { it.purchaseValueAtRisk }
        val totalRiskMrp = atRiskItems.sumOf { it.mrpValueAtRisk }

        return ExpiryScanReport(
            scanTimestamp = System.currentTimeMillis(),
            totalScannedCount = medicines.size,
            expiredCount = expired.size,
            critical30Count = crit30.size,
            expiring60Count = exp60.size,
            expiring90Count = exp90.size,
            totalAtRiskCount = atRiskItems.size,
            totalPurchaseValueAtRisk = totalRiskPurchase,
            totalMrpValueAtRisk = totalRiskMrp,
            alertItems = atRiskItems,
            scanSource = sourceLabel
        )
    }
}

/**
 * Android Background Service to scan database items for nearing expiry
 * and fire warning alerts to the notification center and dashboard.
 */
class ExpiryScanningService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    companion object {
        private const val TAG = "ExpiryScanningService"
        const val ACTION_START_SCAN = "com.example.service.ACTION_START_EXPIRY_SCAN"
        const val EXTRA_DAYS_THRESHOLD = "EXTRA_DAYS_THRESHOLD"
        const val EXTRA_TRIGGER_PUSH = "EXTRA_TRIGGER_PUSH"

        fun startScan(context: Context, daysThreshold: Int = 90, triggerPush: Boolean = true) {
            val intent = Intent(context, ExpiryScanningService::class.java).apply {
                action = ACTION_START_SCAN
                putExtra(EXTRA_DAYS_THRESHOLD, daysThreshold)
                putExtra(EXTRA_TRIGGER_PUSH, triggerPush)
            }
            try {
                context.startService(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Error starting ExpiryScanningService: ${e.message}", e)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val daysThreshold = intent?.getIntExtra(EXTRA_DAYS_THRESHOLD, 90) ?: 90
        val triggerPush = intent?.getBooleanExtra(EXTRA_TRIGGER_PUSH, true) ?: true

        Log.d(TAG, "ExpiryScanningService started with threshold: $daysThreshold days, triggerPush: $triggerPush")

        serviceScope.launch {
            try {
                // 1. Scan Local Room Database
                val db = Room.databaseBuilder(applicationContext, AppDatabase::class.java, "healthcare-db")
                    .fallbackToDestructiveMigration()
                    .build()

                val localMeds = db.appDao().getAllMedicinesSync()

                // 2. Scan Cloud Firestore products (to ensure seamless omni-channel coverage)
                val cloudMeds = try {
                    FirestoreManager.fetchMedicinesFromCloud()
                } catch (e: Exception) {
                    emptyList()
                }

                // Combine deduplicating by ID/name+batch
                val allMedsMap = mutableMapOf<String, Medicine>()
                localMeds.forEach { med ->
                    val key = if (med.barcode.isNotBlank()) med.barcode else "${med.name.lowercase()}_${med.batch.lowercase()}"
                    allMedsMap[key] = med
                }
                cloudMeds.forEach { med ->
                    val key = if (med.barcode.isNotBlank()) med.barcode else "${med.name.lowercase()}_${med.batch.lowercase()}"
                    if (!allMedsMap.containsKey(key)) {
                        allMedsMap[key] = med
                    }
                }

                val report = ProductExpiryScanner.scanProducts(
                    medicines = allMedsMap.values.toList(),
                    daysThreshold = daysThreshold,
                    sourceLabel = "Local DB & Cloud Firestore"
                )

                Log.d(TAG, "Scan completed: ${report.totalScannedCount} items scanned, ${report.totalAtRiskCount} at risk (${report.expiredCount} expired, ${report.critical30Count} <=30d). Total value: ₹${report.totalPurchaseValueAtRisk}")

                // 3. Trigger High Priority System Warning Alert if critical items found
                if (triggerPush && (report.expiredCount > 0 || report.critical30Count > 0 || report.totalAtRiskCount > 0)) {
                    val summaryList = report.alertItems.take(6).map { alert ->
                        val statusStr = when (alert.urgency) {
                            ExpiryUrgency.EXPIRED -> "EXPIRED (${Math.abs(alert.daysRemaining)}d ago)"
                            ExpiryUrgency.CRITICAL_30 -> "Exp in ${alert.daysRemaining}d"
                            ExpiryUrgency.EXPIRING_60 -> "Exp in ${alert.daysRemaining}d"
                            ExpiryUrgency.EXPIRING_90 -> "Exp in ${alert.daysRemaining}d"
                            ExpiryUrgency.SAFE -> "Exp ${alert.medicine.expiry}"
                        }
                        "${alert.medicine.name} (Batch: ${alert.medicine.batch}) - $statusStr [Qty: ${alert.medicine.stockQty}]"
                    }

                    NotificationHelper.sendExpiryPushNotification(
                        context = applicationContext,
                        expiredCount = report.expiredCount,
                        nearExpiryCount = report.totalAtRiskCount - report.expiredCount,
                        daysThreshold = daysThreshold,
                        itemsSummary = summaryList,
                        totalAtRiskValue = report.totalPurchaseValueAtRisk
                    )
                }

            } catch (e: Exception) {
                Log.e(TAG, "Error executing expiry scan in background service: ${e.message}", e)
            } finally {
                stopSelf(startId)
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
