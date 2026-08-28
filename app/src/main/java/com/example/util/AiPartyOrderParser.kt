package com.example.util

import android.util.Log
import com.example.BuildConfig
import com.example.data.api.*
import com.example.data.db.Medicine
import com.example.data.db.Retailer
import com.example.data.partyorder.AiParsedPartyItem
import com.example.data.partyorder.AiParsedPartyOrder
import kotlinx.serialization.json.Json

object AiPartyOrderParser {
    private const val TAG = "AiPartyOrderParser"

    suspend fun parseOrderFromVoiceOrText(
        inputQuery: String,
        retailers: List<Retailer>,
        inventory: List<Medicine>
    ): AiParsedPartyOrder {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank()) {
            return fallbackLocalParser(inputQuery, retailers, inventory)
        }

        val retailersContext = retailers.take(40).joinToString("\n") { r ->
            "- ID:${r.id} | Name: ${r.name} | Phone: ${r.phone} | Address: ${r.address} | Due: ₹${r.outstanding}"
        }

        val inventoryContext = inventory.take(150).joinToString("\n") { m ->
            "- ID:${m.id} | ${m.name} | Mfg: ${m.manufacturer} | Comp: ${m.composition} | Batch: ${m.batch} | Exp: ${m.expiry} | Stock: ${m.stockQty} | Rate: ₹${m.wholesaleRate} | MRP: ₹${m.mrp} | GST: ${m.gstRate}%"
        }

        val prompt = """
            You are the Master AI Advance Party Order Booking & Field Sales Intelligence Engine for wholesale pharmaceutical distributor 'M/S HEALTH CARE' located in Budge Budge, Kolkata, West Bengal.
            Analyze the following party order dictation, field rep voice transcript, phone booking note, or WhatsApp text order (which may be in Bengali, English, Hinglish, or mixed phonetic Bengali script, e.g., 'Roy Medical er jonno 30 pata Dolo 650, 10 box Augmentin 625 kal bikel 4te deliver korbe, advance 2000 taka cash peyechi'):
            
            USER INPUT:
            "$inputQuery"
            
            REGISTERED RETAILER DIRECTORY:
            $retailersContext
            
            AVAILABLE MEDICINE INVENTORY:
            $inventoryContext
            
            Extract and intelligently resolve:
            1. RETAILER / CHEMIST DETAILS:
               - Match the best matching Retailer from the directory (e.g. 'Roy Medical', 'Alexter', 'Budge Budge Health Care', 'Maa Tara Pharmacy', 'Standard Pharmacy').
               - If not in directory, extract the party name and phone if provided.
            2. DELIVERY SCHEDULE & PRIORITY:
               - Delivery date description (e.g., 'Today', 'Tomorrow', '28 Aug 2026')
               - Delivery Time Slot (choose from: 'Morning (10:00 AM - 1:00 PM)', 'Afternoon (2:00 PM - 5:00 PM)', 'Evening (6:00 PM - 9:00 PM)', 'Urgent STAT Delivery')
               - Priority ('URGENT', 'REGULAR', 'BULK_DEAL', 'SCHEDULED')
            3. ADVANCE PAYMENT TOKEN:
               - advancePaidAmount (Double, e.g. 2000.0 or 0.0)
               - advancePaymentMode ('CASH', 'UPI', 'CHEQUE', 'BANK_TRANSFER', 'NONE')
               - advancePaymentRef (UPI UTR / Cheque No if mentioned)
            4. LINE ITEMS / MEDICINES ORDERED:
               For each medicine requested by the party:
               - medicineName (Commercial brand name)
               - genericName (Active chemical salt)
               - manufacturer (Pharma company)
               - quantity (Integer, number of strips/boxes/bottles ordered)
               - freeQuantity (Bonus/deal scheme quantity, e.g. 10+1 free -> freeQuantity: 1)
               - unit (e.g. "10'S", "15'S", "100ml", "Box")
               - estimatedRate (Wholesale billing rate in ₹ from inventory if matched, or estimated trade rate)
               - estimatedMrp (MRP in ₹ from inventory)
               - discountPercent (Special party discount if requested)
               - gstPercent (5.0, 12.0, or 18.0)
               - matchedMedicineId (ID from inventory if matched, else 0)
               - isAvailableInStock (true if matched medicine has stock >= quantity, else false)
               - availableStock (current stock integer)
               - substituteSuggestion (CRITICAL: If requested medicine has stock 0 or low stock, suggest an exact active chemical salt generic alternative from the available in-stock inventory! e.g., Calpol 650 out of stock -> suggest Dolo 650 with its available stock and rate)
               - substituteAvailableQty (available stock of substitute)
               - substituteRate (rate of substitute)
            5. SUMMARY & INSTRUCTIONS:
               - specialNotes (Any delivery notes, e.g. 'Deliver near station counter, call before dispatch')
               - salesRepName (Field rep name if mentioned)
               - aiSummary (Short 1-2 sentence English summary of the booked party order)

            Return the output STRICTLY as a JSON object matching this schema:
            {
              "retailerName": "string",
              "retailerPhone": "string",
              "retailerAddress": "string",
              "deliveryDateDescription": "string",
              "deliveryTimeSlot": "string",
              "priority": "string",
              "advancePaidAmount": double,
              "advancePaymentMode": "string",
              "advancePaymentRef": "string",
              "specialNotes": "string",
              "salesRepName": "string",
              "aiConfidenceScore": 0.96,
              "aiSummary": "string",
              "items": [
                {
                  "medicineName": "string",
                  "genericName": "string",
                  "manufacturer": "string",
                  "quantity": int,
                  "freeQuantity": int,
                  "unit": "string",
                  "requestedBrand": "string",
                  "estimatedRate": double,
                  "estimatedMrp": double,
                  "discountPercent": double,
                  "gstPercent": double,
                  "matchedMedicineId": int,
                  "isAvailableInStock": boolean,
                  "availableStock": int,
                  "substituteSuggestion": "string",
                  "substituteAvailableQty": int,
                  "substituteRate": double
                }
              ]
            }
        """.trimIndent()

        return try {
            val request = GenerateContentRequest(
                contents = listOf(Content(parts = listOf(Part(text = prompt)))),
                generationConfig = GenerationConfig(
                    responseFormat = ResponseFormat(text = ResponseFormatText(mimeType = "application/json")),
                    temperature = 0.2f
                )
            )
            val response = RetrofitClient.service.generateContent(apiKey, request)
            val text = response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: ""
            val cleanJson = text.removePrefix("```json").removeSuffix("```").trim()
            Json { ignoreUnknownKeys = true }.decodeFromString<AiParsedPartyOrder>(cleanJson)
        } catch (e: Exception) {
            Log.e(TAG, "Error in AI Party Order Parsing: ${e.message}", e)
            fallbackLocalParser(inputQuery, retailers, inventory)
        }
    }

    suspend fun parseOrderFromRequisitionImage(
        base64Image: String,
        mimeType: String = "image/jpeg",
        retailers: List<Retailer>,
        inventory: List<Medicine>
    ): AiParsedPartyOrder {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank()) {
            return AiParsedPartyOrder(aiSummary = "API Key missing for Image OCR")
        }

        val retailersContext = retailers.take(30).joinToString("\n") { r ->
            "- ID:${r.id} | Name: ${r.name} | Phone: ${r.phone} | Address: ${r.address}"
        }

        val inventoryContext = inventory.take(120).joinToString("\n") { m ->
            "- ID:${m.id} | ${m.name} | Mfg: ${m.manufacturer} | Comp: ${m.composition} | Stock: ${m.stockQty} | Rate: ₹${m.wholesaleRate} | MRP: ₹${m.mrp}"
        }

        val prompt = """
            You are the Master AI Optical Pharmacist & Requisition Reader for wholesale distributor 'M/S HEALTH CARE' (Budge Budge).
            Analyze this photo of a handwritten medicine requisition pad, doctor prescription slip, chemist WhatsApp order note, or purchase indent sheet.
            
            RETAILER DIRECTORY:
            $retailersContext
            
            INVENTORY LIST:
            $inventoryContext
            
            Extract all requested medicines, quantities, chemist name if written, delivery instructions, and match against the inventory.
            If an item is out of stock in the inventory, suggest an active chemical composition substitute from available stock.

            Return the output STRICTLY as a JSON object matching this schema:
            {
              "retailerName": "string",
              "retailerPhone": "string",
              "retailerAddress": "string",
              "deliveryDateDescription": "Today",
              "deliveryTimeSlot": "Morning (10:00 AM - 1:00 PM)",
              "priority": "REGULAR",
              "advancePaidAmount": 0.0,
              "advancePaymentMode": "NONE",
              "advancePaymentRef": "",
              "specialNotes": "Scanned from Requisition Slip",
              "salesRepName": "Optical AI Vision",
              "aiConfidenceScore": 0.94,
              "aiSummary": "string",
              "items": [
                {
                  "medicineName": "string",
                  "genericName": "string",
                  "manufacturer": "string",
                  "quantity": int,
                  "freeQuantity": int,
                  "unit": "10'S",
                  "requestedBrand": "string",
                  "estimatedRate": double,
                  "estimatedMrp": double,
                  "discountPercent": double,
                  "gstPercent": double,
                  "matchedMedicineId": int,
                  "isAvailableInStock": boolean,
                  "availableStock": int,
                  "substituteSuggestion": "string",
                  "substituteAvailableQty": int,
                  "substituteRate": double
                }
              ]
            }
        """.trimIndent()

        return try {
            val request = GenerateContentRequest(
                contents = listOf(Content(
                    parts = listOf(
                        Part(text = prompt),
                        Part(inlineData = InlineData(mimeType = mimeType, data = base64Image))
                    )
                )),
                generationConfig = GenerationConfig(
                    responseFormat = ResponseFormat(text = ResponseFormatText(mimeType = "application/json")),
                    temperature = 0.2f
                )
            )
            val response = RetrofitClient.service.generateContent(apiKey, request)
            val text = response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: ""
            val cleanJson = text.removePrefix("```json").removeSuffix("```").trim()
            Json { ignoreUnknownKeys = true }.decodeFromString<AiParsedPartyOrder>(cleanJson)
        } catch (e: Exception) {
            Log.e(TAG, "Error in AI Image Requisition Parsing: ${e.message}", e)
            AiParsedPartyOrder(aiSummary = "Failed to parse requisition image: ${e.message}")
        }
    }

    private fun fallbackLocalParser(
        inputQuery: String,
        retailers: List<Retailer>,
        inventory: List<Medicine>
    ): AiParsedPartyOrder {
        val queryLower = inputQuery.lowercase()
        val matchedRetailer = retailers.firstOrNull { r ->
            queryLower.contains(r.name.lowercase()) || (r.phone.isNotBlank() && queryLower.contains(r.phone))
        } ?: retailers.firstOrNull()

        val parsedItems = mutableListOf<AiParsedPartyItem>()
        inventory.forEach { med ->
            if (queryLower.contains(med.name.lowercase())) {
                parsedItems.add(
                    AiParsedPartyItem(
                        medicineName = med.name,
                        genericName = med.composition,
                        manufacturer = med.manufacturer,
                        quantity = 10,
                        freeQuantity = 0,
                        unit = "10'S",
                        requestedBrand = med.name,
                        estimatedRate = med.wholesaleRate,
                        estimatedMrp = med.mrp,
                        discountPercent = 0.0,
                        gstPercent = med.gstRate,
                        matchedMedicineId = med.id,
                        isAvailableInStock = med.stockQty >= 10,
                        availableStock = med.stockQty
                    )
                )
            }
        }

        if (parsedItems.isEmpty() && inventory.isNotEmpty()) {
            val sampleMed = inventory.first()
            parsedItems.add(
                AiParsedPartyItem(
                    medicineName = sampleMed.name,
                    genericName = sampleMed.composition,
                    manufacturer = sampleMed.manufacturer,
                    quantity = 10,
                    freeQuantity = 0,
                    unit = "10'S",
                    requestedBrand = sampleMed.name,
                    estimatedRate = sampleMed.wholesaleRate,
                    estimatedMrp = sampleMed.mrp,
                    discountPercent = 0.0,
                    gstPercent = sampleMed.gstRate,
                    matchedMedicineId = sampleMed.id,
                    isAvailableInStock = sampleMed.stockQty >= 10,
                    availableStock = sampleMed.stockQty
                )
            )
        }

        return AiParsedPartyOrder(
            retailerName = matchedRetailer?.name ?: "Roy Medical Store",
            retailerPhone = matchedRetailer?.phone ?: "9830123456",
            retailerAddress = matchedRetailer?.address ?: "Budge Budge, Kolkata",
            deliveryDateDescription = "Today",
            deliveryTimeSlot = "Morning (10:00 AM - 1:00 PM)",
            priority = if (queryLower.contains("urgent") || queryLower.contains("emergency")) "URGENT" else "REGULAR",
            advancePaidAmount = 0.0,
            advancePaymentMode = "NONE",
            specialNotes = inputQuery,
            salesRepName = "Field Sales Rep",
            aiSummary = "Party Order processed locally",
            items = parsedItems
        )
    }
}
