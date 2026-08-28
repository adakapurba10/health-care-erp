package com.example.util

import android.graphics.Bitmap
import android.util.Log
import com.example.data.models.BatchScannedMedicineItem
import com.example.data.models.BatchUpdateStatus
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object PharmaQrParser {
    private const val TAG = "PharmaQrParser"

    /**
     * Decodes a QR code, DataMatrix, or Barcode from an Android [Bitmap] using ZXing.
     */
    fun decodeFromBitmap(bitmap: Bitmap): String? {
        return try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val reader = MultiFormatReader()
            val hints = mapOf(
                DecodeHintType.TRY_HARDER to true,
                DecodeHintType.CHARACTER_SET to "UTF-8"
            )
            val result = reader.decode(binaryBitmap, hints)
            result.text?.trim()
        } catch (e: Exception) {
            // ZXing NotFoundException or FormatException when no code in frame
            null
        }
    }

    /**
     * Parses any medicine QR code payload, GS1 DataMatrix string, Key-Value string, or JSON.
     */
    fun parseMedicineQrPayload(rawPayload: String): BatchScannedMedicineItem {
        val trimmed = rawPayload.trim()

        // 1. Try GS1 Application Identifier format: (01)...(17)...(10)... or unparenthesized 01...17...10...
        if (isGs1Format(trimmed)) {
            val parsedGs1 = parseGs1DataMatrix(trimmed)
            if (parsedGs1 != null) return parsedGs1
        }

        // 2. Try JSON Format
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            val parsedJson = parseJsonPayload(trimmed)
            if (parsedJson != null) return parsedJson
        }

        // 3. Try Key-Value / Delimited Pharma Format (e.g. BATCH=...; EXP=...; MED=... or MED:... | BATCH:...)
        if (trimmed.contains("=") || trimmed.contains(":") || trimmed.contains(";") || trimmed.contains("|")) {
            val parsedKv = parseKeyValuePharmaPayload(trimmed)
            if (parsedKv != null) return parsedKv
        }

        // 4. Default plain barcode / GTIN / Product name string fallback
        val cleanCode = trimmed.replace(Regex("[^A-Za-z0-9_-]"), "")
        val isNumericBarcode = cleanCode.all { it.isDigit() } && cleanCode.length in 8..14
        
        return BatchScannedMedicineItem(
            rawQrPayload = trimmed,
            barcode = if (isNumericBarcode) cleanCode else "",
            medicineName = if (!isNumericBarcode) trimmed.take(40) else "",
            scannedBatchNumber = if (!isNumericBarcode) "B-" + (System.currentTimeMillis() % 100000) else "BT-" + (System.currentTimeMillis() % 10000),
            scannedExpiryDate = generateFutureExpiryDate(24),
            parsedFormat = if (isNumericBarcode) "Standard 1D Barcode" else "Plain Text Code",
            status = BatchUpdateStatus.PENDING_REVIEW,
            statusMessage = "Scanned successfully. Match with inventory to update."
        )
    }

    private fun isGs1Format(payload: String): Boolean {
        return payload.contains("(01)") || payload.contains("(10)") || payload.contains("(17)") ||
                payload.startsWith("01") && payload.length >= 26
    }

    /**
     * Parses GS1 2D DataMatrix containing Application Identifiers:
     * (01) GTIN - 14 digits
     * (17) Expiry - 6 digits (YYMMDD)
     * (10) Batch - Alphanumeric
     * (21) Serial Number - Alphanumeric
     * (11) Production Date - 6 digits (YYMMDD)
     */
    private fun parseGs1DataMatrix(payload: String): BatchScannedMedicineItem? {
        try {
            var gtin = ""
            var batch = ""
            var expiry = ""
            var serial = ""
            var mfgDate = ""

            if (payload.contains("(")) {
                // Parenthesized format: (01)08901234567890(17)281231(10)BATCH99
                val regex = Regex("""\((\d{2,4})\)([^()]+)""")
                val matches = regex.findAll(payload)
                for (match in matches) {
                    val ai = match.groupValues[1]
                    val value = match.groupValues[2].trim()
                    when (ai) {
                        "01" -> gtin = value
                        "10" -> batch = value
                        "17" -> expiry = formatGs1Date(value)
                        "11" -> mfgDate = formatGs1Date(value)
                        "21" -> serial = value
                    }
                }
            } else {
                // Unparenthesized standard GS1 string: 01 + 14 digits GTIN + 17 + 6 digits YYMMDD + 10 + Batch
                var remaining = payload.replace(Regex("[\u001D\u001E]"), " ") // FNC1 separator
                if (remaining.startsWith("01") && remaining.length >= 16) {
                    gtin = remaining.substring(2, 16)
                    remaining = remaining.substring(16)

                    if (remaining.startsWith("17") && remaining.length >= 8) {
                        expiry = formatGs1Date(remaining.substring(2, 8))
                        remaining = remaining.substring(8)
                    }

                    if (remaining.startsWith("10")) {
                        batch = remaining.substring(2).split(" ", "\u001D", "21").firstOrNull()?.trim() ?: ""
                    }
                }
            }

            if (gtin.isNotBlank() || batch.isNotBlank() || expiry.isNotBlank()) {
                val (isRisk, alertLabel) = evaluateExpiryRisk(expiry)
                return BatchScannedMedicineItem(
                    rawQrPayload = payload,
                    barcode = gtin,
                    scannedBatchNumber = batch.ifBlank { "GS1-" + (System.currentTimeMillis() % 100000) },
                    scannedExpiryDate = expiry.ifBlank { generateFutureExpiryDate(24) },
                    genericComposition = if (gtin.isNotBlank()) "GTIN: $gtin" else "",
                    isNearExpiryOrExpired = isRisk,
                    expiryAlertLabel = alertLabel,
                    parsedFormat = "GS1 2D DataMatrix",
                    status = BatchUpdateStatus.PENDING_REVIEW,
                    statusMessage = "Decoded GS1 Pharma Tag • Batch: ${batch.ifBlank { "N/A" }}, Exp: ${expiry.ifBlank { "N/A" }}"
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse GS1 DataMatrix: ${e.message}")
        }
        return null
    }

    private fun parseJsonPayload(payload: String): BatchScannedMedicineItem? {
        return try {
            val json = JSONObject(payload)
            val name = json.optString("name", json.optString("medicine", json.optString("product", "")))
            val batch = json.optString("batch", json.optString("batchNumber", json.optString("lot", "")))
            val expiry = json.optString("expiry", json.optString("expiryDate", json.optString("exp", "")))
            val mrp = json.optDouble("mrp", 0.0)
            val rate = json.optDouble("purchaseRate", json.optDouble("rate", 0.0))
            val qty = json.optInt("quantity", json.optInt("qty", 10))
            val barcode = json.optString("barcode", json.optString("gtin", ""))
            val mfg = json.optString("manufacturer", json.optString("mfg", ""))

            val formattedExp = normalizeExpiryDate(expiry)
            val (isRisk, alertLabel) = evaluateExpiryRisk(formattedExp)

            BatchScannedMedicineItem(
                rawQrPayload = payload,
                medicineName = name,
                manufacturer = mfg,
                barcode = barcode,
                scannedBatchNumber = batch.ifBlank { "JSON-" + (System.currentTimeMillis() % 10000) },
                scannedExpiryDate = formattedExp.ifBlank { generateFutureExpiryDate(24) },
                mrp = mrp,
                purchaseRate = rate,
                quantityToUpdate = if (qty > 0) qty else 10,
                isNearExpiryOrExpired = isRisk,
                expiryAlertLabel = alertLabel,
                parsedFormat = "Pharma JSON QR",
                status = BatchUpdateStatus.PENDING_REVIEW,
                statusMessage = "Decoded JSON QR Payload"
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun parseKeyValuePharmaPayload(payload: String): BatchScannedMedicineItem? {
        try {
            // Split by semicolon, pipe, comma, or newline
            val delimiters = Regex("[;|\n,]")
            val tokens = payload.split(delimiters)
            
            var name = ""
            var batch = ""
            var expiry = ""
            var mrp = 0.0
            var rate = 0.0
            var qty = 10
            var barcode = ""
            var manufacturer = ""

            for (token in tokens) {
                val pair = token.split(Regex("[:=]"), 2)
                if (pair.size == 2) {
                    val key = pair[0].trim().lowercase()
                    val value = pair[1].trim()
                    when {
                        key in listOf("med", "medicine", "name", "prod", "product", "item", "mat") -> name = value
                        key in listOf("batch", "batchno", "batch_no", "bno", "lot", "b.no", "b") -> batch = value
                        key in listOf("exp", "expiry", "expdate", "exp_date", "expdt", "e") -> expiry = normalizeExpiryDate(value)
                        key in listOf("mrp", "price", "maxprice") -> mrp = value.replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: 0.0
                        key in listOf("rate", "cost", "prate", "purchaserate") -> rate = value.replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: 0.0
                        key in listOf("qty", "quantity", "stock", "units", "count") -> qty = value.replace(Regex("[^0-9]"), "").toIntOrNull() ?: 10
                        key in listOf("gtin", "barcode", "ean", "code") -> barcode = value
                        key in listOf("mfg", "manufacturer", "company", "make") -> manufacturer = value
                    }
                }
            }

            if (batch.isNotBlank() || expiry.isNotBlank() || name.isNotBlank() || barcode.isNotBlank()) {
                val formattedExp = if (expiry.isNotBlank()) normalizeExpiryDate(expiry) else generateFutureExpiryDate(24)
                val (isRisk, alertLabel) = evaluateExpiryRisk(formattedExp)
                return BatchScannedMedicineItem(
                    rawQrPayload = payload,
                    medicineName = name,
                    manufacturer = manufacturer,
                    barcode = barcode,
                    scannedBatchNumber = batch.ifBlank { "KV-" + (System.currentTimeMillis() % 100000) },
                    scannedExpiryDate = formattedExp,
                    mrp = mrp,
                    purchaseRate = rate,
                    quantityToUpdate = if (qty > 0) qty else 10,
                    isNearExpiryOrExpired = isRisk,
                    expiryAlertLabel = alertLabel,
                    parsedFormat = "Key-Value Pharma QR",
                    status = BatchUpdateStatus.PENDING_REVIEW,
                    statusMessage = "Decoded Key-Value Medicine Tag"
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse Key-Value payload: ${e.message}")
        }
        return null
    }

    /**
     * Converts GS1 YYMMDD (e.g. "281231" or "270900") to standard "MM/yyyy" (e.g. "12/2028")
     */
    fun formatGs1Date(yymmdd: String): String {
        if (yymmdd.length < 4) return yymmdd
        return try {
            val yy = yymmdd.substring(0, 2).toInt()
            val mm = yymmdd.substring(2, 4).toInt()
            val year = 2000 + yy
            val monthStr = String.format(Locale.US, "%02d", mm)
            "$monthStr/$year"
        } catch (e: Exception) {
            yymmdd
        }
    }

    /**
     * Normalizes various date strings (e.g., "12/28", "2028-12", "12-2028", "Dec 2028", "2812") into "MM/yyyy"
     */
    fun normalizeExpiryDate(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return ""

        // Case 1: MM/yy (e.g. "09/27" -> "09/2027")
        if (Regex("""^\d{1,2}/\d{2}$""").matches(trimmed)) {
            val parts = trimmed.split("/")
            val month = String.format(Locale.US, "%02d", parts[0].toInt())
            val year = "20" + parts[1]
            return "$month/$year"
        }

        // Case 2: MM/yyyy (e.g. "09/2027")
        if (Regex("""^\d{1,2}/\d{4}$""").matches(trimmed)) {
            val parts = trimmed.split("/")
            val month = String.format(Locale.US, "%02d", parts[0].toInt())
            return "$month/${parts[1]}"
        }

        // Case 3: MM-yyyy or MM-yy
        if (Regex("""^\d{1,2}-\d{2,4}$""").matches(trimmed)) {
            val parts = trimmed.split("-")
            val month = String.format(Locale.US, "%02d", parts[0].toInt())
            val year = if (parts[1].length == 2) "20" + parts[1] else parts[1]
            return "$month/$year"
        }

        // Case 4: yyyy-MM
        if (Regex("""^\d{4}-\d{1,2}$""").matches(trimmed)) {
            val parts = trimmed.split("-")
            val month = String.format(Locale.US, "%02d", parts[1].toInt())
            return "$month/${parts[0]}"
        }

        // Case 5: 6-digit YYMMDD
        if (Regex("""^\d{6}$""").matches(trimmed)) {
            return formatGs1Date(trimmed)
        }

        return trimmed
    }

    /**
     * Evaluates whether an expiry date in MM/yyyy is expired or near expiry (< 90 days).
     */
    fun evaluateExpiryRisk(expiryStr: String): Pair<Boolean, String> {
        if (expiryStr.isBlank()) return Pair(false, "")
        try {
            val clean = normalizeExpiryDate(expiryStr)
            val parts = clean.split("/")
            if (parts.size == 2) {
                val month = parts[0].toIntOrNull() ?: return Pair(false, "")
                val year = parts[1].toIntOrNull() ?: return Pair(false, "")

                val cal = Calendar.getInstance()
                cal.set(Calendar.YEAR, year)
                cal.set(Calendar.MONTH, month - 1)
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)

                val expiryTime = cal.timeInMillis
                val currentTime = System.currentTimeMillis()
                val diffDays = ((expiryTime - currentTime) / (1000L * 60 * 60 * 24)).toInt()

                return when {
                    diffDays < 0 -> Pair(true, "🚨 EXPIRED (${-diffDays}d ago)")
                    diffDays <= 30 -> Pair(true, "⚠️ CRITICAL (≤${diffDays}d left)")
                    diffDays <= 90 -> Pair(true, "🟡 NEAR EXPIRY (${diffDays}d left)")
                    diffDays <= 180 -> Pair(false, "🟢 Normal (${diffDays}d left)")
                    else -> Pair(false, "🟢 Fresh (Valid)")
                }
            }
        } catch (e: Exception) {
            // Ignored
        }
        return Pair(false, "")
    }

    fun generateFutureExpiryDate(monthsAhead: Int = 24): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, monthsAhead)
        val mm = String.format(Locale.US, "%02d", cal.get(Calendar.MONTH) + 1)
        val yyyy = cal.get(Calendar.YEAR)
        return "$mm/$yyyy"
    }
}
