package com.example.service.gst

import android.util.Log
import com.example.data.db.Invoice
import com.example.data.db.PurchaseInvoice
import com.example.data.db.PurchaseItem
import com.example.data.db.PurchaseReturn
import com.example.data.db.PurchaseReturnItem
import com.example.data.db.SaleInvoiceItem
import com.example.data.gst.*
import com.example.util.PdfGenerator
import kotlinx.serialization.json.Json
import kotlinx.serialization.builtins.ListSerializer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Core engine for computing Indian GST Returns (GSTR-1, GSTR-3B, HSN Summary, ITC reconciliation)
 * for pharmaceutical distribution (West Bengal, POS 19).
 */
object GstReportEngine {

    private const val TAG = "GstReportEngine"
    private const val STATE_CODE = "19"
    private const val STATE_NAME = "West Bengal"
    private const val COMPANY_GSTIN = "19CPZPA8994P1ZC"
    private const val COMPANY_NAME = "M/S HEALTH CARE"

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    /**
     * Creates a GstTaxPeriod object for a specific month and year.
     * month is 1-indexed (1 = January, 8 = August, etc.)
     */
    fun createTaxPeriod(month: Int, year: Int): GstTaxPeriod {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.YEAR, year)
        calendar.set(Calendar.MONTH, month - 1)
        calendar.set(Calendar.DAY_OF_MONTH, 1)
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startTimestamp = calendar.timeInMillis

        val maxDay = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        calendar.set(Calendar.DAY_OF_MONTH, maxDay)
        calendar.set(Calendar.HOUR_OF_DAY, 23)
        calendar.set(Calendar.MINUTE, 59)
        calendar.set(Calendar.SECOND, 59)
        calendar.set(Calendar.MILLISECOND, 999)
        val endTimestamp = calendar.timeInMillis

        val monthName = SimpleDateFormat("MMMM", Locale.getDefault()).format(Date(startTimestamp))
        val monthStr = String.format(Locale.US, "%02d", month)
        val returnPeriodCode = "$monthStr$year" // e.g. "082026"

        val fyStartYear = if (month >= 4) year else year - 1
        val fyEndYear = (fyStartYear + 1) % 100
        val financialYear = "$fyStartYear-$fyEndYear"

        return GstTaxPeriod(
            month = month,
            year = year,
            monthName = monthName,
            returnPeriodCode = returnPeriodCode,
            financialYear = financialYear,
            startTimestamp = startTimestamp,
            endTimestamp = endTimestamp
        )
    }

    /**
     * Generates a complete MonthlyGstReport from sales invoices, purchase invoices, and purchase returns.
     */
    fun generateMonthlyReport(
        period: GstTaxPeriod,
        allInvoices: List<Invoice>,
        allPurchaseInvoices: List<PurchaseInvoice>,
        allPurchaseReturns: List<PurchaseReturn>,
        dataSourceName: String = "Live Firestore Cloud & Local Room DB"
    ): MonthlyGstReport {
        // Filter entities within the given month period
        val monthlySales = allInvoices.filter { invoice ->
            invoice.date in period.startTimestamp..period.endTimestamp
        }.sortedBy { it.date }

        val monthlyPurchases = allPurchaseInvoices.filter { purchase ->
            purchase.date in period.startTimestamp..period.endTimestamp
        }.sortedBy { it.date }

        val monthlyReturns = allPurchaseReturns.filter { ret ->
            ret.date in period.startTimestamp..period.endTimestamp
        }.sortedBy { it.date }

        // Sales Aggregations
        var totalSalesGross = 0.0
        var totalSalesTaxable = 0.0
        var totalSalesCgst = 0.0
        var totalSalesSgst = 0.0
        var totalSalesIgst = 0.0
        var totalSalesGrandTotal = 0.0

        // Collections for GSTR-1
        val b2bInvoiceGroups = mutableMapOf<String, MutableList<Gstr1B2BInvoiceEntry>>()
        val b2bCustomerNames = mutableMapOf<String, String>()
        val rateWiseB2CS = mutableMapOf<Double, MutableList<Pair<Double, Double>>>() // Rate -> List of (Taxable, Tax)
        val hsnAccumulator = mutableMapOf<String, HsnBucket>()

        monthlySales.forEach { inv ->
            totalSalesGrandTotal += inv.totalAmount
            totalSalesGross += inv.grossAmount
            totalSalesCgst += inv.cgstAmount
            totalSalesSgst += inv.sgstAmount

            val items = parseSaleItems(inv.itemsJson)
            val invTaxable = if (items.isNotEmpty()) {
                items.sumOf { it.taxable }
            } else {
                (inv.totalAmount - inv.totalGst).coerceAtLeast(0.0)
            }
            totalSalesTaxable += invTaxable

            val isB2b = isValidGstin(inv.customerGstin)
            val invDateStr = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(inv.date))

            // Build GSTR-1 Rate Details for this invoice
            val rateGroups = mutableMapOf<Double, Double>() // Rate -> Taxable Amount
            if (items.isNotEmpty()) {
                items.forEach { item ->
                    val combinedRate = item.cgstPercent + item.sgstPercent
                    val normalizedRate = if (combinedRate > 0) combinedRate else 5.0
                    rateGroups[normalizedRate] = (rateGroups[normalizedRate] ?: 0.0) + item.taxable

                    // Accumulate HSN Table 12
                    val hsnCode = if (item.hsn.isNotBlank()) item.hsn.trim() else "3004"
                    val bucket = hsnAccumulator.getOrPut(hsnCode) {
                        HsnBucket(
                            hsnCode = hsnCode,
                            desc = if (hsnCode == "3004") "Medicaments / Pharmaceutical Formulations" else "Pharmaceutical Products",
                            uqc = if (item.unit.isNotBlank()) item.unit.uppercase(Locale.US) else "NOS"
                        )
                    }
                    bucket.qty += (item.qty + item.freeQty)
                    bucket.txval += item.taxable
                    bucket.totalVal += item.amount
                    val itemTax = item.taxable * (normalizedRate / 100.0)
                    bucket.camt += itemTax / 2.0
                    bucket.samt += itemTax / 2.0
                    bucket.rt = normalizedRate
                }
            } else {
                val effectiveRate = 5.0
                rateGroups[effectiveRate] = invTaxable

                val bucket = hsnAccumulator.getOrPut("3004") {
                    HsnBucket(
                        hsnCode = "3004",
                        desc = "Medicaments / Pharmaceutical Formulations",
                        uqc = "NOS"
                    )
                }
                bucket.qty += 1
                bucket.txval += invTaxable
                bucket.totalVal += inv.totalAmount
                bucket.camt += inv.cgstAmount
                bucket.samt += inv.sgstAmount
                bucket.rt = 5.0
            }

            if (isB2b) {
                val customerGstin = inv.customerGstin.trim().uppercase(Locale.US)
                val itmsList = rateGroups.entries.mapIndexed { idx, (rate, taxable) ->
                    val tax = taxable * (rate / 100.0)
                    val halfTax = tax / 2.0
                    GstRateItemDetail(
                        num = idx + 1,
                        itm_det = GstTaxValueBreakdown(
                            txval = round2(taxable),
                            rt = rate,
                            iamt = 0.0,
                            camt = round2(halfTax),
                            samt = round2(halfTax),
                            csamt = 0.0
                        )
                    )
                }

                val b2bInv = Gstr1B2BInvoiceEntry(
                    flag = "N",
                    updby = "R",
                    chksum = "",
                    inum = inv.invoiceNo.ifBlank { "INV-${inv.id}" },
                    idt = invDateStr,
                    valAmount = round2(inv.totalAmount),
                    pos = STATE_CODE,
                    rchrg = "N",
                    inv_typ = "R",
                    itms = itmsList
                )

                b2bInvoiceGroups.getOrPut(customerGstin) { mutableListOf() }.add(b2bInv)
                b2bCustomerNames[customerGstin] = inv.retailerName
            } else {
                // B2CS (Retail consumers & Unregistered chemists)
                rateGroups.forEach { (rate, taxable) ->
                    val tax = taxable * (rate / 100.0)
                    rateWiseB2CS.getOrPut(rate) { mutableListOf() }.add(taxable to tax)
                }
            }
        }

        val totalSalesGst = totalSalesCgst + totalSalesSgst + totalSalesIgst

        // Build B2B Group List
        val b2bList = b2bInvoiceGroups.map { (gstin, invList) ->
            Gstr1B2BGroup(
                ctin = gstin,
                cflag = "N",
                receiverName = b2bCustomerNames[gstin] ?: "",
                inv = invList
            )
        }

        // Build B2CS Entry List
        val b2csList = rateWiseB2CS.map { (rate, list) ->
            val sumTaxable = list.sumOf { it.first }
            val sumTax = list.sumOf { it.second }
            val halfTax = sumTax / 2.0
            Gstr1B2CSEntry(
                sply_ty = "INTRA",
                pos = STATE_CODE,
                typ = "OE",
                rt = rate,
                txval = round2(sumTaxable),
                iamt = 0.0,
                camt = round2(halfTax),
                samt = round2(halfTax),
                csamt = 0.0
            )
        }.sortedBy { it.rt }

        // Build HSN Table 12
        val hsnItemList = hsnAccumulator.values.mapIndexed { index, bucket ->
            Gstr1HsnItem(
                num = index + 1,
                hsn_sc = bucket.hsnCode,
                desc = bucket.desc,
                uqc = bucket.uqc,
                qty = bucket.qty,
                valAmount = round2(bucket.totalVal),
                txval = round2(bucket.txval),
                rt = bucket.rt,
                iamt = 0.0,
                camt = round2(bucket.camt),
                samt = round2(bucket.samt),
                csamt = 0.0
            )
        }

        // Build Table 13 Document Series
        val docDetail = if (monthlySales.isNotEmpty()) {
            val firstDoc = monthlySales.first().invoiceNo.ifBlank { "INV-${monthlySales.first().id}" }
            val lastDoc = monthlySales.last().invoiceNo.ifBlank { "INV-${monthlySales.last().id}" }
            val count = monthlySales.size
            Gstr1DocDetail(
                doc_num = 1,
                doc_typ = "Invoices for outward supply",
                docs = listOf(
                    Gstr1DocDetailRange(
                        num = 1,
                        from = firstDoc,
                        to = lastDoc,
                        totnum = count,
                        canc = 0,
                        net_issue = count
                    )
                )
            )
        } else {
            Gstr1DocDetail(
                doc_num = 1,
                doc_typ = "Invoices for outward supply",
                docs = emptyList()
            )
        }

        val gstr1Payload = Gstr1PortalPayload(
            gstin = COMPANY_GSTIN,
            fp = period.returnPeriodCode,
            gt = round2(totalSalesGrandTotal),
            cur_gt = round2(totalSalesGrandTotal),
            version = "GST3.2.3",
            hash = "hash",
            b2b = b2bList,
            b2cs = b2csList,
            hsn = Gstr1HsnDataWrapper(hsnItemList),
            doc_issue = Gstr1DocIssueWrapper(listOf(docDetail))
        )

        // Purchases Aggregations (Input Tax Credit - ITC)
        var totalPurchaseTaxable = 0.0
        var totalPurchaseCgst = 0.0
        var totalPurchaseSgst = 0.0
        var totalPurchaseIgst = 0.0
        var totalPurchaseGrandTotal = 0.0

        monthlyPurchases.forEach { pur ->
            totalPurchaseGrandTotal += pur.totalAmount
            val items = parsePurchaseItems(pur.itemsJson)
            if (items.isNotEmpty()) {
                items.forEach { itm ->
                    val lineTaxable = itm.qty * itm.purchaseRate
                    totalPurchaseTaxable += lineTaxable
                    val tax = lineTaxable * (itm.gstRate / 100.0)
                    totalPurchaseCgst += tax / 2.0
                    totalPurchaseSgst += tax / 2.0
                }
            } else {
                val tax = pur.totalGst
                val taxable = (pur.totalAmount - tax).coerceAtLeast(0.0)
                totalPurchaseTaxable += taxable
                totalPurchaseCgst += tax / 2.0
                totalPurchaseSgst += tax / 2.0
            }
        }
        val totalPurchaseGst = totalPurchaseCgst + totalPurchaseSgst + totalPurchaseIgst

        // Purchase Returns (ITC Reversal from Credit/Debit Notes)
        var totalReturnTaxable = 0.0
        var totalReturnCgst = 0.0
        var totalReturnSgst = 0.0
        var totalReturnGrandCredit = 0.0

        monthlyReturns.forEach { ret ->
            totalReturnGrandCredit += ret.grandTotalCredit
            totalReturnTaxable += ret.taxableAmount
            totalReturnCgst += ret.cgstAmount
            totalReturnSgst += ret.sgstAmount
        }

        // GSTR-3B Computation
        val outwardSupply = Gstr3bSupplySummary(
            taxableValue = round2(totalSalesTaxable),
            igst = round2(totalSalesIgst),
            cgst = round2(totalSalesCgst),
            sgst = round2(totalSalesSgst),
            cess = 0.0,
            totalTax = round2(totalSalesGst)
        )

        val netItcCgst = (totalPurchaseCgst - totalReturnCgst).coerceAtLeast(0.0)
        val netItcSgst = (totalPurchaseSgst - totalReturnSgst).coerceAtLeast(0.0)
        val netItcIgst = (totalPurchaseIgst - 0.0).coerceAtLeast(0.0)

        val itcSummary = Gstr3bItcSummary(
            purchaseTaxable = round2(totalPurchaseTaxable),
            availableCgst = round2(totalPurchaseCgst),
            availableSgst = round2(totalPurchaseSgst),
            availableIgst = round2(totalPurchaseIgst),
            reversedCgst = round2(totalReturnCgst),
            reversedSgst = round2(totalReturnSgst),
            reversedIgst = 0.0,
            netItcCgst = round2(netItcCgst),
            netItcSgst = round2(netItcSgst),
            netItcIgst = round2(netItcIgst),
            totalNetItc = round2(netItcCgst + netItcSgst + netItcIgst)
        )

        // Tax Payment Set-off
        val setoffCgst = minOf(totalSalesCgst, netItcCgst)
        val setoffSgst = minOf(totalSalesSgst, netItcSgst)
        val setoffIgst = minOf(totalSalesIgst, netItcIgst)

        val netPayableCgst = (totalSalesCgst - setoffCgst).coerceAtLeast(0.0)
        val netPayableSgst = (totalSalesSgst - setoffSgst).coerceAtLeast(0.0)
        val netPayableIgst = (totalSalesIgst - setoffIgst).coerceAtLeast(0.0)

        val taxPayment = Gstr3bTaxPaymentSummary(
            outwardCgst = round2(totalSalesCgst),
            outwardSgst = round2(totalSalesSgst),
            outwardIgst = round2(totalSalesIgst),
            itcSetoffCgst = round2(setoffCgst),
            itcSetoffSgst = round2(setoffSgst),
            itcSetoffIgst = round2(setoffIgst),
            netPayableCgst = round2(netPayableCgst),
            netPayableSgst = round2(netPayableSgst),
            netPayableIgst = round2(netPayableIgst),
            totalNetPayableTax = round2(netPayableCgst + netPayableSgst + netPayableIgst)
        )

        // B2B vs B2CS Totals
        val b2bTaxableSum = b2bList.flatMap { it.inv }.flatMap { it.itms }.sumOf { it.itm_det.txval }
        val b2bTaxSum = b2bList.flatMap { it.inv }.flatMap { it.itms }.sumOf { it.itm_det.camt + it.itm_det.samt + it.itm_det.iamt }
        val b2csTaxableSum = b2csList.sumOf { it.txval }
        val b2csTaxSum = b2csList.sumOf { it.camt + it.samt + it.iamt }

        val rateMap = b2csList.associateBy { it.rt }
        val rawJson = jsonParser.encodeToString(Gstr1PortalPayload.serializer(), gstr1Payload)

        return MonthlyGstReport(
            period = period,
            companyName = COMPANY_NAME,
            gstin = COMPANY_GSTIN,
            stateCode = STATE_CODE,
            stateName = STATE_NAME,
            totalSalesCount = monthlySales.size,
            totalSalesGross = round2(totalSalesGross),
            totalSalesTaxable = round2(totalSalesTaxable),
            totalSalesCgst = round2(totalSalesCgst),
            totalSalesSgst = round2(totalSalesSgst),
            totalSalesIgst = round2(totalSalesIgst),
            totalSalesGst = round2(totalSalesGst),
            totalSalesGrandTotal = round2(totalSalesGrandTotal),
            totalPurchaseCount = monthlyPurchases.size,
            totalPurchaseTaxable = round2(totalPurchaseTaxable),
            totalPurchaseCgst = round2(totalPurchaseCgst),
            totalPurchaseSgst = round2(totalPurchaseSgst),
            totalPurchaseIgst = round2(totalPurchaseIgst),
            totalPurchaseGst = round2(totalPurchaseGst),
            totalPurchaseGrandTotal = round2(totalPurchaseGrandTotal),
            totalReturnCount = monthlyReturns.size,
            totalReturnTaxable = round2(totalReturnTaxable),
            totalReturnCgst = round2(totalReturnCgst),
            totalReturnSgst = round2(totalReturnSgst),
            totalReturnGrandCredit = round2(totalReturnGrandCredit),
            gstr1Payload = gstr1Payload,
            b2bCount = b2bList.sumOf { it.inv.size },
            b2bTaxable = round2(b2bTaxableSum),
            b2bTax = round2(b2bTaxSum),
            b2csTaxable = round2(b2csTaxableSum),
            b2csTax = round2(b2csTaxSum),
            rateWiseTaxSummary = rateMap,
            outwardSupplies = outwardSupply,
            itcSummary = itcSummary,
            taxPayment = taxPayment,
            salesInvoices = monthlySales,
            purchaseInvoices = monthlyPurchases,
            purchaseReturns = monthlyReturns,
            rawJsonString = rawJson,
            generatedAt = System.currentTimeMillis(),
            dataSource = dataSourceName
        )
    }

    private fun parseSaleItems(jsonString: String): List<SaleInvoiceItem> {
        if (jsonString.isBlank()) return emptyList()
        return try {
            jsonParser.decodeFromString(ListSerializer(SaleInvoiceItem.serializer()), jsonString)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun parsePurchaseItems(jsonString: String): List<PurchaseItem> {
        if (jsonString.isBlank()) return emptyList()
        return try {
            jsonParser.decodeFromString(ListSerializer(PurchaseItem.serializer()), jsonString)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun isValidGstin(gstin: String?): Boolean {
        if (gstin == null) return false
        val clean = gstin.trim().uppercase(Locale.US)
        // Standard 15 character Indian GSTIN regex: 2 digits state code + 10 chars PAN + 1 entity num + 'Z' + 1 checksum char
        return clean.matches(Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$"))
    }

    private fun round2(value: Double): Double {
        return Math.round(value * 100.0) / 100.0
    }

    private class HsnBucket(
        val hsnCode: String,
        val desc: String,
        val uqc: String,
        var qty: Int = 0,
        var totalVal: Double = 0.0,
        var txval: Double = 0.0,
        var camt: Double = 0.0,
        var samt: Double = 0.0,
        var rt: Double = 5.0
    )
}
