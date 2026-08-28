package com.example.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.data.db.Medicine
import com.example.data.db.SaleInvoiceItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.max

sealed class VoiceCommandResult {
    data class AddItems(val items: List<SaleInvoiceItem>, val rawText: String, val message: String) : VoiceCommandResult()
    data class RemoveItem(val query: String, val matchedItemName: String?) : VoiceCommandResult()
    data class SetCustomer(val customerName: String) : VoiceCommandResult()
    data class SetPaymentMode(val mode: String) : VoiceCommandResult()
    object ClearAll : VoiceCommandResult()
    data class Unrecognized(val rawText: String, val reason: String) : VoiceCommandResult()
}

data class ParsedVoiceItem(
    val medicineName: String,
    val quantity: Int,
    val unitHint: String = "10'S",
    val matchedMedicine: Medicine? = null
)

class VoiceBillingEngine(private val context: Context) {

    private val TAG = "VoiceBillingEngine"

    private var speechRecognizer: SpeechRecognizer? = null
    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _rmsDb = MutableStateFlow(0f)
    val rmsDb: StateFlow<Float> = _rmsDb.asStateFlow()

    private val _recognizedText = MutableStateFlow("")
    val recognizedText: StateFlow<String> = _recognizedText.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun isSpeechRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    fun startListening(
        onResult: (String) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        stopListening()
        _lastError.value = null

        if (!isSpeechRecognitionAvailable()) {
            val err = "Speech recognition is not available on this device."
            _lastError.value = err
            onError(err)
            return
        }

        try {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                        _lastError.value = null
                    }

                    override fun onBeginningOfSpeech() {
                        _isListening.value = true
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        _rmsDb.value = max(0f, rmsdB)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _isListening.value = false
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        val errorMsg = getErrorMessage(error)
                        _lastError.value = errorMsg
                        Log.w(TAG, "Speech recognition error: $errorMsg ($error)")
                        onError(errorMsg)
                    }

                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull() ?: ""
                        if (text.isNotBlank()) {
                            _recognizedText.value = text
                            onResult(text)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull() ?: ""
                        if (text.isNotBlank()) {
                            _recognizedText.value = text
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak product names & quantities (e.g. '20 Paracip 650, 10 Clobeta')")
            }

            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
            val err = e.localizedMessage ?: "Failed to start speech recognition"
            _lastError.value = err
            onError(err)
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping speech recognizer", e)
        } finally {
            speechRecognizer = null
            _isListening.value = false
            _rmsDb.value = 0f
        }
    }

    private fun getErrorMessage(errorCode: Int): String {
        return when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
            SpeechRecognizer.ERROR_CLIENT -> "Client error"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
            SpeechRecognizer.ERROR_NETWORK -> "Network connection error"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Please speak clearly."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer is busy. Retrying..."
            SpeechRecognizer.ERROR_SERVER -> "Server error"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected before timeout"
            else -> "Speech recognition error code: $errorCode"
        }
    }

    companion object {

        private val NUMBER_WORDS = mapOf(
            "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
            "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
            "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15,
            "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19, "twenty" to 20,
            "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60, "seventy" to 70,
            "eighty" to 80, "ninety" to 90, "hundred" to 100,
            // Bengali / Hindi phonetics
            "ek" to 1, "do" to 2, "duto" to 2, "teen" to 3, "tinte" to 3, "char" to 4, "charte" to 4,
            "panch" to 5, "paanch" to 5, "pachta" to 5, "chhah" to 6, "saat" to 7, "sat" to 7,
            "aath" to 8, "aat" to 8, "nau" to 9, "noy" to 9, "das" to 10, "dosh" to 10, "dashta" to 10,
            "gyarah" to 11, "barah" to 12, "baro" to 12, "pandrah" to 15, "ponero" to 15,
            "bees" to 20, "bish" to 20, "bishta" to 20, "pachees" to 25, "pnochish" to 25,
            "tees" to 30, "trish" to 30, "pachaas" to 50, "ponchas" to 50, "sau" to 100, "eksho" to 100
        )

        /**
         * Parses voice input text into a structured VoiceCommandResult
         */
        fun parseVoiceInput(
            input: String,
            inventory: List<Medicine>,
            currentItemsCount: Int = 0
        ): VoiceCommandResult {
            val text = input.trim()
            if (text.isBlank()) {
                return VoiceCommandResult.Unrecognized("", "Empty voice input")
            }

            val lower = text.lowercase(Locale.getDefault())

            // 1. Check for Reset / Clear command
            if (lower.contains("clear all") || lower.contains("clear items") || lower.contains("reset bill") || lower.contains("delete all")) {
                return VoiceCommandResult.ClearAll
            }

            // 2. Check for Payment Mode command
            if (lower.startsWith("payment") || lower.contains("payment mode") || lower.contains("pay with")) {
                val mode = when {
                    lower.contains("credit") || lower.contains("due") || lower.contains("khata") -> "CREDIT"
                    lower.contains("upi") || lower.contains("gpay") || lower.contains("phonepe") || lower.contains("paytm") || lower.contains("qr") -> "UPI"
                    else -> "CASH"
                }
                return VoiceCommandResult.SetPaymentMode(mode)
            }

            // 3. Check for Customer Name command
            if (lower.startsWith("customer") || lower.startsWith("retailer") || lower.startsWith("chemist") || lower.startsWith("party")) {
                val name = text.replace(Regex("^(customer|retailer|chemist|party|set customer|client)\\s*(name|is|to|:)?\\s*", RegexOption.IGNORE_CASE), "").trim()
                if (name.isNotBlank()) {
                    return VoiceCommandResult.SetCustomer(name.uppercase(Locale.getDefault()))
                }
            }

            // 4. Check for Remove / Delete item command
            if (lower.startsWith("remove") || lower.startsWith("delete") || lower.startsWith("cancel") || lower.startsWith("drop")) {
                val itemQuery = text.replace(Regex("^(remove|delete|cancel|drop|take off)\\s*(item|product|medicine)?\\s*", RegexOption.IGNORE_CASE), "").trim()
                val matched = findBestMatchingMedicine(itemQuery, inventory)?.name
                return VoiceCommandResult.RemoveItem(itemQuery, matched)
            }

            // 5. Parse Item Additions (Multi-item & Single-item supported)
            val parsedList = extractMedicinesAndQuantities(text, inventory)
            if (parsedList.isNotEmpty()) {
                var currentSr = currentItemsCount + 1
                val saleItems = parsedList.map { parsed ->
                    createSaleInvoiceItem(currentSr++, parsed)
                }
                val summary = saleItems.joinToString(", ") { "${it.qty}x ${it.description}" }
                return VoiceCommandResult.AddItems(
                    items = saleItems,
                    rawText = text,
                    message = "Added $summary"
                )
            }

            // Fallback: If no distinct quantity was detected, treat entire phrase as 1 unit of spoken medicine
            val singleMatch = findBestMatchingMedicine(text, inventory)
            val fallbackItem = createSaleInvoiceItem(
                sr = currentItemsCount + 1,
                parsed = ParsedVoiceItem(
                    medicineName = singleMatch?.name ?: text.uppercase(Locale.getDefault()),
                    quantity = 1,
                    unitHint = singleMatch?.category ?: "10'S",
                    matchedMedicine = singleMatch
                )
            )

            return VoiceCommandResult.AddItems(
                items = listOf(fallbackItem),
                rawText = text,
                message = "Added 1x ${fallbackItem.description}"
            )
        }

        /**
         * Splits multi-item spoken sentences (e.g. "20 Paracip 650, 10 Clobeta GM and 5 Ascodex LS")
         */
        private fun extractMedicinesAndQuantities(text: String, inventory: List<Medicine>): List<ParsedVoiceItem> {
            val results = mutableListOf<ParsedVoiceItem>()

            // Normalize conjunctions to commas: "and", "plus", "ar", "aur", "ebong"
            val normalized = text
                .replace(Regex("\\b(and|plus|aur|ar|ebong|then|also|with)\\b", RegexOption.IGNORE_CASE), ",")
                .replace(Regex("\\b(strips?|boxes?|box|bottles?|tab|tabs|tablets?|capsules?|syrup|syp|tube|tubes|pieces?|pcs?|ta|to)\\b", RegexOption.IGNORE_CASE), "")

            val segments = normalized.split(",", ";").map { it.trim() }.filter { it.isNotBlank() }

            for (seg in segments) {
                val parsed = parseSingleSegment(seg, inventory)
                if (parsed != null) {
                    results.add(parsed)
                }
            }

            return results
        }

        private fun parseSingleSegment(segment: String, inventory: List<Medicine>): ParsedVoiceItem? {
            var clean = segment.trim()
            if (clean.isBlank()) return null

            // Remove words like "add", "give", "put", "take", "daao", "dijiye"
            clean = clean.replace(Regex("^(add|give|put|take|please add|bill|dictate|daao|dijiye)\\s+", RegexOption.IGNORE_CASE), "").trim()

            var qty = 0
            var namePart = clean

            // Check if starts with a digit: "20 Paracip 650"
            val leadingDigitsMatch = Regex("^(\\d+)\\s+(.+)").find(clean)
            if (leadingDigitsMatch != null) {
                qty = leadingDigitsMatch.groupValues[1].toIntOrNull() ?: 1
                namePart = leadingDigitsMatch.groupValues[2].trim()
            } else {
                // Check if starts with a word number: "twenty Paracip 650"
                val words = clean.split("\\s+".toRegex())
                val firstWord = words.firstOrNull()?.lowercase(Locale.getDefault())
                if (firstWord != null && NUMBER_WORDS.containsKey(firstWord)) {
                    qty = NUMBER_WORDS[firstWord] ?: 1
                    namePart = words.drop(1).joinToString(" ").trim()
                } else {
                    // Check if ends with a number or "quantity 20": "Paracip 650 quantity 20" or "Dolo 650 10"
                    val trailingDigitsMatch = Regex("(.+?)\\s+(?:qty|quantity|x|count)?\\s*(\\d+)$", RegexOption.IGNORE_CASE).find(clean)
                    if (trailingDigitsMatch != null) {
                        val potentialName = trailingDigitsMatch.groupValues[1].trim()
                        val potentialQty = trailingDigitsMatch.groupValues[2].toIntOrNull() ?: 1
                        // If potentialName isn't just a number itself
                        if (potentialName.any { it.isLetter() }) {
                            namePart = potentialName
                            qty = potentialQty
                        }
                    }
                }
            }

            if (qty <= 0) {
                qty = 1
            }

            if (namePart.isBlank()) return null

            // Clean up filler phrases
            val cleanedName = namePart
                .replace(Regex("\\b(pieces?|pcs?|strips?|bottles?|nos?|packet|pkt)\\b", RegexOption.IGNORE_CASE), "")
                .trim()

            if (cleanedName.isBlank()) return null

            val matched = findBestMatchingMedicine(cleanedName, inventory)

            return ParsedVoiceItem(
                medicineName = matched?.name ?: cleanedName.uppercase(Locale.getDefault()),
                quantity = qty,
                unitHint = when {
                    cleanedName.contains("syp", true) || cleanedName.contains("syrup", true) -> "SYP"
                    cleanedName.contains("ointment", true) || cleanedName.contains("oint", true) || cleanedName.contains("cream", true) -> "OINT"
                    cleanedName.contains("drop", true) -> "DROPS"
                    else -> "10'S"
                },
                matchedMedicine = matched
            )
        }

        private fun findBestMatchingMedicine(spokenQuery: String, inventory: List<Medicine>): Medicine? {
            if (inventory.isEmpty() || spokenQuery.isBlank()) return null

            val cleanQuery = spokenQuery.lowercase(Locale.getDefault())
                .replace("-", " ")
                .replace(".", " ")
                .trim()

            // 1. Exact or startsWith match
            val exactMatch = inventory.find {
                it.name.lowercase(Locale.getDefault()) == cleanQuery ||
                it.name.lowercase(Locale.getDefault()).replace("-", " ") == cleanQuery
            }
            if (exactMatch != null) return exactMatch

            // 2. Contains full query
            val containsMatch = inventory.find {
                it.name.lowercase(Locale.getDefault()).contains(cleanQuery)
            }
            if (containsMatch != null) return containsMatch

            // 3. Word token matching
            val queryWords = cleanQuery.split("\\s+".toRegex()).filter { it.length > 1 }
            var bestMed: Medicine? = null
            var maxMatches = 0

            for (med in inventory) {
                val medNameClean = med.name.lowercase(Locale.getDefault()).replace("-", " ")
                val matchCount = queryWords.count { word -> medNameClean.contains(word) }
                if (matchCount > maxMatches) {
                    maxMatches = matchCount
                    bestMed = med
                }
            }

            if (maxMatches >= 1) return bestMed

            return null
        }

        private fun createSaleInvoiceItem(sr: Int, parsed: ParsedVoiceItem): SaleInvoiceItem {
            val med = parsed.matchedMedicine
            val description = med?.name ?: parsed.medicineName
            val mfg = med?.manufacturer ?: if (description.contains("ACEMIZ", true)) "LUPI" else if (description.contains("CIPL", true) || description.contains("PARACIP", true) || description.contains("MUPICIP", true)) "CIPL" else "GEN"
            val hsn = "3004"
            val unit = when {
                med != null && med.category.isNotBlank() -> med.category
                parsed.unitHint.isNotBlank() -> parsed.unitHint
                description.contains("SYP", true) || description.contains("LS", true) -> "SYP"
                description.contains("OINT", true) || description.contains("CREAM", true) -> "5G OINT"
                else -> "10 TAB"
            }
            val batch = med?.batch?.ifBlank { "VOC${(100..999).random()}" } ?: "BAT${(1000..9999).random()}"
            val expDt = med?.expiry?.ifBlank { "12/28" } ?: "12/28"
            val mrp = if (med != null && med.mrp > 0) med.mrp else 120.0
            val purchaseCost = if (med != null && med.purchaseRate > 0) med.purchaseRate else (mrp * 0.70)
            val baseWholesale = if (med != null && med.wholesaleRate > 0) med.wholesaleRate else purchaseCost * 1.10
            val rate = maxOf(baseWholesale, purchaseCost * 1.05)

            val qty = parsed.quantity
            val discountPercent = 0.0
            val taxable = Math.round((qty * rate * (1.0 - discountPercent / 100.0)) * 100.0) / 100.0
            val gstRate = med?.gstRate ?: 5.0
            val cgstPercent = gstRate / 2.0
            val sgstPercent = gstRate / 2.0
            val totalTax = taxable * (gstRate / 100.0)
            val amount = Math.round((taxable + totalTax) * 100.0) / 100.0

            return SaleInvoiceItem(
                sr = sr,
                description = description,
                hsn = hsn,
                mfg = mfg,
                qty = qty,
                unit = unit,
                batch = batch,
                expDt = expDt,
                mrp = Math.round(mrp * 100.0) / 100.0,
                rate = Math.round(rate * 100.0) / 100.0,
                discountPercent = discountPercent,
                taxable = taxable,
                cgstPercent = cgstPercent,
                sgstPercent = sgstPercent,
                amount = amount
            )
        }
    }
}
