package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.db.Medicine

object NotificationHelper {
    private const val TAG = "NotificationHelper"
    const val CHANNEL_ID = "wholesale_low_stock_channel"
    const val CHANNEL_NAME = "Wholesale Low Stock Alerts"
    const val CHANNEL_DESC = "Push notifications when pharma inventory drops below the defined threshold in Firestore"
    const val NOTIFICATION_ID_AGGREGATED = 1001

    const val CHANNEL_EXPIRY_ID = "pharmacy_expiry_alerts_channel"
    const val CHANNEL_EXPIRY_NAME = "Pharmacy Expiry Warnings"
    const val CHANNEL_EXPIRY_DESC = "Urgent alerts for pharmaceutical stock nearing expiry date or expired"
    const val NOTIFICATION_ID_EXPIRY = 1002

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager: NotificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val lowStockChannel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
                description = CHANNEL_DESC
                enableLights(true)
                enableVibration(true)
                setShowBadge(true)
            }
            notificationManager.createNotificationChannel(lowStockChannel)

            val expiryChannel = NotificationChannel(CHANNEL_EXPIRY_ID, CHANNEL_EXPIRY_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
                description = CHANNEL_EXPIRY_DESC
                enableLights(true)
                enableVibration(true)
                setShowBadge(true)
            }
            notificationManager.createNotificationChannel(expiryChannel)

            Log.d(TAG, "Notification channels created: $CHANNEL_ID, $CHANNEL_EXPIRY_ID")
        }
    }

    fun sendLowStockPushNotification(
        context: Context,
        lowStockProducts: List<Medicine>,
        threshold: Int
    ): Boolean {
        createNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Log.w(TAG, "POST_NOTIFICATIONS permission not granted")
                return false
            }
        }

        if (lowStockProducts.isEmpty()) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("OPEN_SCREEN", "INVENTORY")
            putExtra("FILTER_LOW_STOCK", true)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val productNamesPreview = lowStockProducts.take(4).joinToString("\n") { med ->
            "• ${med.name} (Batch: ${med.batch.ifBlank { "N/A" }}) - Only ${med.stockQty} left (Min: $threshold)"
        }
        val remainingCount = lowStockProducts.size - 4
        val moreText = if (remainingCount > 0) "\n...and $remainingCount more items" else ""

        val bigText = "Firestore stock query detected critical low stock levels for ${lowStockProducts.size} wholesale pharmaceutical items:\n\n" +
                productNamesPreview + moreText +
                "\n\nTap to review stock replenishment & trigger supplier Purchase Orders."

        val title = "⚠️ Critical Low Stock: ${lowStockProducts.size} Medicines (Threshold: $threshold)"
        val shortContent = "Replenish immediately: ${lowStockProducts.take(2).joinToString { it.name }} and others."

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(title)
            .setContentText(shortContent)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_AGGREGATED, builder.build())
            Log.d(TAG, "Low stock push notification triggered for ${lowStockProducts.size} items")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send notification: ${e.message}", e)
            return false
        }
    }

    fun sendSingleItemLowStockPush(
        context: Context,
        medicine: Medicine,
        threshold: Int
    ): Boolean {
        createNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("OPEN_SCREEN", "INVENTORY")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            medicine.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "⚠️ Stock Depletion Alert: ${medicine.name}"
        val text = "Current Stock: ${medicine.stockQty} units (Below limit $threshold). Batch: ${medicine.batch}, Mfg: ${medicine.manufacturer}."

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text + "\nTap to open inventory and reorder from distributor."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify(medicine.id + 2000, builder.build())
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send single notification: ${e.message}", e)
            return false
        }
    }

    fun sendExpiryPushNotification(
        context: Context,
        expiredCount: Int,
        nearExpiryCount: Int,
        daysThreshold: Int,
        itemsSummary: List<String>,
        totalAtRiskValue: Double
    ): Boolean {
        createNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Log.w(TAG, "POST_NOTIFICATIONS permission not granted for expiry alert")
                return false
            }
        }

        val totalAlerts = expiredCount + nearExpiryCount
        if (totalAlerts == 0) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("OPEN_SCREEN", "DASHBOARD")
            putExtra("SHOW_EXPIRY_HUB", true)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_EXPIRY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (expiredCount > 0) {
            "🚨 Expiry Alert: $expiredCount EXPIRED, $nearExpiryCount Near Expiry"
        } else {
            "⏳ Expiry Warning: $nearExpiryCount Medicines Expiring (≤ $daysThreshold Days)"
        }

        val shortContent = "Risk Value: ₹${String.format(java.util.Locale.US, "%.2f", totalAtRiskValue)} at risk. Tap to inspect & initiate supplier returns."

        val bigText = buildString {
            append("Pharmacy product expiry scan detected critical items:\n\n")
            if (expiredCount > 0) {
                append("• $expiredCount item(s) are ALREADY EXPIRED (Immediate supplier return required)\n")
            }
            if (nearExpiryCount > 0) {
                append("• $nearExpiryCount item(s) expiring within $daysThreshold days\n")
            }
            append("• Estimated Inventory Value at Risk: ₹${String.format(java.util.Locale.US, "%.2f", totalAtRiskValue)}\n\n")
            append("Critical Batches:\n")
            itemsSummary.take(5).forEach { item ->
                append("• $item\n")
            }
            if (itemsSummary.size > 5) {
                append("...and ${itemsSummary.size - 5} more items\n")
            }
            append("\nTap to open the Expiry Hub & generate Supplier Return Credit Notes.")
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_EXPIRY_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(title)
            .setContentText(shortContent)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_EXPIRY, builder.build())
            Log.d(TAG, "Expiry warning push notification triggered successfully ($totalAlerts items)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send expiry notification: ${e.message}", e)
            false
        }
    }
}
