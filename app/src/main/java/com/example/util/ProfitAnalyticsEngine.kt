package com.example.util

import com.example.data.db.Invoice
import com.example.data.db.Medicine
import com.example.data.db.SaleInvoiceItem
import com.example.data.db.StaffMember
import com.example.data.db.SalaryPayment
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.*

data class ItemProfitDetail(
    val medicineName: String,
    val batch: String,
    val qty: Int,
    val sellingRate: Double,
    val purchaseRate: Double,
    val taxableAmount: Double,
    val costAmount: Double,
    val itemProfit: Double,
    val marginPercent: Double
)

data class BillProfitSummary(
    val invoiceId: Int,
    val invoiceNo: String,
    val date: Long,
    val dateFormatted: String,
    val retailerName: String,
    val grossAmount: Double,
    val totalAmount: Double,
    val totalTaxable: Double,
    val totalGst: Double,
    val totalCostOfGoods: Double,
    val grossProfit: Double,
    val deliveryCharge: Double,
    val netProfit: Double,
    val marginPercent: Double,
    val itemsCount: Int,
    val billedBy: String,
    val deliveryPerson: String,
    val paymentMode: String,
    val status: String,
    val itemProfits: List<ItemProfitDetail>
)

data class DailyProfitSummary(
    val dateMillis: Long,
    val dateFormatted: String,
    val totalBillsCount: Int,
    val totalRevenue: Double,
    val totalGrossTaxable: Double,
    val totalGstCollected: Double,
    val totalCostOfGoods: Double,
    val grossProfit: Double,
    val grossMarginPercent: Double,
    val totalDeliveryCharges: Double,
    val amortizedDailyStaffSalary: Double,
    val netOperatingProfit: Double,
    val netProfitMarginPercent: Double,
    val bills: List<BillProfitSummary>
)

data class MonthlyProfitSummary(
    val monthYear: String, // "08/2026"
    val monthFormatted: String, // "August 2026"
    val totalBillsCount: Int,
    val totalRevenue: Double,
    val totalGrossTaxable: Double,
    val totalGstCollected: Double,
    val totalCostOfGoods: Double,
    val grossProfit: Double,
    val grossMarginPercent: Double,
    val totalDeliveryCharges: Double,
    val totalStaffSalaries: Double,
    val netBottomLineProfit: Double,
    val netProfitMarginPercent: Double,
    val dailyBreakdown: List<DailyProfitSummary>
)

object ProfitAnalyticsEngine {

    private val json = Json { ignoreUnknownKeys = true }

    fun calculateBillProfit(
        invoice: Invoice,
        medicines: List<Medicine>
    ): BillProfitSummary {
        val parsedItems = try {
            if (invoice.itemsJson.isNotBlank()) {
                json.decodeFromString(ListSerializer(SaleInvoiceItem.serializer()), invoice.itemsJson)
            } else emptyList()
        } catch (e: Exception) {
            emptyList()
        }

        val medCostMap = medicines.associateBy({ it.name.trim().uppercase() }, { it.purchaseRate })
        val medBatchCostMap = medicines.associateBy({ "${it.name.trim().uppercase()}_${it.batch.trim().uppercase()}" }, { it.purchaseRate })

        var totalCost = 0.0
        val itemDetails = mutableListOf<ItemProfitDetail>()

        for (item in parsedItems) {
            val keyWithBatch = "${item.description.trim().uppercase()}_${item.batch.trim().uppercase()}"
            val keyName = item.description.trim().uppercase()
            
            // Lookup purchase cost; fallback to rate * 0.85 if not indexed
            val unitCost = medBatchCostMap[keyWithBatch] 
                ?: medCostMap[keyName] 
                ?: (if (item.rate > 0.0) item.rate * 0.85 else item.mrp * 0.70)

            val itemCostAmount = unitCost * item.qty
            val itemTaxable = item.taxable
            val itemProfit = itemTaxable - itemCostAmount
            val itemMargin = if (itemTaxable > 0.0) (itemProfit / itemTaxable) * 100.0 else 0.0

            totalCost += itemCostAmount
            itemDetails.add(
                ItemProfitDetail(
                    medicineName = item.description,
                    batch = item.batch,
                    qty = item.qty,
                    sellingRate = item.rate,
                    purchaseRate = unitCost,
                    taxableAmount = itemTaxable,
                    costAmount = itemCostAmount,
                    itemProfit = itemProfit,
                    marginPercent = itemMargin
                )
            )
        }

        // If items are empty (e.g. legacy bill), estimate cost at 85% of gross
        val totalTaxable = if (invoice.grossAmount > 0.0) invoice.grossAmount - invoice.discountAmount else invoice.totalAmount - invoice.totalGst
        if (totalCost == 0.0 && totalTaxable > 0.0) {
            totalCost = totalTaxable * 0.85
        }

        val grossProfit = totalTaxable - totalCost
        val deliveryFee = invoice.deliveryCharge
        val netProfit = grossProfit + deliveryFee
        val marginPercent = if (totalTaxable > 0.0) (grossProfit / totalTaxable) * 100.0 else 0.0

        val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.US)

        return BillProfitSummary(
            invoiceId = invoice.id,
            invoiceNo = invoice.invoiceNo.ifBlank { "WH-${invoice.id}" },
            date = invoice.date,
            dateFormatted = dateFormat.format(Date(invoice.date)),
            retailerName = invoice.retailerName,
            grossAmount = invoice.grossAmount,
            totalAmount = invoice.totalAmount,
            totalTaxable = totalTaxable,
            totalGst = invoice.totalGst,
            totalCostOfGoods = totalCost,
            grossProfit = grossProfit,
            deliveryCharge = deliveryFee,
            netProfit = netProfit,
            marginPercent = marginPercent,
            itemsCount = if (parsedItems.isNotEmpty()) parsedItems.size else 1,
            billedBy = invoice.billedBy.ifBlank { "Admin" },
            deliveryPerson = invoice.deliveryPerson,
            paymentMode = invoice.paymentMode.ifBlank { "CASH" },
            status = invoice.status,
            itemProfits = itemDetails
        )
    }

    fun calculateDailyProfit(
        targetDateMillis: Long,
        invoices: List<Invoice>,
        medicines: List<Medicine>,
        staffMembers: List<StaffMember>
    ): DailyProfitSummary {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = targetDateMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = calendar.timeInMillis
        val endOfDay = startOfDay + 86400000L

        val dayInvoices = invoices.filter { it.date in startOfDay until endOfDay }
        val billSummaries = dayInvoices.map { calculateBillProfit(it, medicines) }

        val totalRevenue = billSummaries.sumOf { it.totalAmount }
        val totalTaxable = billSummaries.sumOf { it.totalTaxable }
        val totalGst = billSummaries.sumOf { it.totalGst }
        val totalCOGS = billSummaries.sumOf { it.totalCostOfGoods }
        val grossProfit = totalTaxable - totalCOGS
        val grossMargin = if (totalTaxable > 0.0) (grossProfit / totalTaxable) * 100.0 else 0.0
        val totalDeliveryCharges = billSummaries.sumOf { it.deliveryCharge }

        // Daily staff expense amortized: active staff monthlySalary / 30 or dailyWage
        val dailyStaffExpense = staffMembers.filter { it.active }.sumOf { staff ->
            if (staff.salaryType == "DAILY") staff.dailyWage else (staff.monthlySalary / 30.0)
        }

        val netOperatingProfit = grossProfit + totalDeliveryCharges - dailyStaffExpense
        val netMargin = if (totalRevenue > 0.0) (netOperatingProfit / totalRevenue) * 100.0 else 0.0

        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)

        return DailyProfitSummary(
            dateMillis = startOfDay,
            dateFormatted = dateFormat.format(Date(targetDateMillis)),
            totalBillsCount = billSummaries.size,
            totalRevenue = totalRevenue,
            totalGrossTaxable = totalTaxable,
            totalGstCollected = totalGst,
            totalCostOfGoods = totalCOGS,
            grossProfit = grossProfit,
            grossMarginPercent = grossMargin,
            totalDeliveryCharges = totalDeliveryCharges,
            amortizedDailyStaffSalary = dailyStaffExpense,
            netOperatingProfit = netOperatingProfit,
            netProfitMarginPercent = netMargin,
            bills = billSummaries.sortedByDescending { it.date }
        )
    }

    fun calculateMonthlyProfit(
        yearMonthKey: String, // "08/2026"
        invoices: List<Invoice>,
        medicines: List<Medicine>,
        staffMembers: List<StaffMember>,
        salaryPayments: List<SalaryPayment>
    ): MonthlyProfitSummary {
        val parts = yearMonthKey.split("/")
        val monthInt = parts.getOrNull(0)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)
        val yearInt = parts.getOrNull(1)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)

        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, yearInt)
            set(Calendar.MONTH, monthInt - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfMonth = cal.timeInMillis
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, daysInMonth)
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        val endOfMonth = cal.timeInMillis

        val monthInvoices = invoices.filter { it.date in startOfMonth..endOfMonth }
        val billSummaries = monthInvoices.map { calculateBillProfit(it, medicines) }

        val totalRevenue = billSummaries.sumOf { it.totalAmount }
        val totalTaxable = billSummaries.sumOf { it.totalTaxable }
        val totalGst = billSummaries.sumOf { it.totalGst }
        val totalCOGS = billSummaries.sumOf { it.totalCostOfGoods }
        val grossProfit = totalTaxable - totalCOGS
        val grossMargin = if (totalTaxable > 0.0) (grossProfit / totalTaxable) * 100.0 else 0.0
        val totalDeliveryCharges = billSummaries.sumOf { it.deliveryCharge }

        // Actual paid or accrued salary for this month
        val monthlyPaidSalaries = salaryPayments.filter { it.monthYear == yearMonthKey }.sumOf { it.netPaidAmount }
        val totalStaffSalaries = if (monthlyPaidSalaries > 0.0) {
            monthlyPaidSalaries
        } else {
            // Accrued salaries of active staff for the month
            staffMembers.filter { it.active }.sumOf { staff ->
                if (staff.salaryType == "DAILY") staff.dailyWage * staff.workingDaysThisMonth else staff.monthlySalary
            }
        }

        val netBottomLineProfit = grossProfit + totalDeliveryCharges - totalStaffSalaries
        val netMargin = if (totalRevenue > 0.0) (netBottomLineProfit / totalRevenue) * 100.0 else 0.0

        // Compute daily breakdown for each day of the month
        val dailySummaries = mutableListOf<DailyProfitSummary>()
        val dayCal = Calendar.getInstance().apply {
            timeInMillis = startOfMonth
        }
        for (day in 1..daysInMonth) {
            dayCal.set(Calendar.DAY_OF_MONTH, day)
            val dayStart = dayCal.timeInMillis
            val daily = calculateDailyProfit(dayStart, invoices, medicines, staffMembers)
            if (daily.totalBillsCount > 0) {
                dailySummaries.add(daily)
            }
        }

        val monthNameFormat = SimpleDateFormat("MMMM yyyy", Locale.US)
        val formattedMonth = monthNameFormat.format(Date(startOfMonth))

        return MonthlyProfitSummary(
            monthYear = yearMonthKey,
            monthFormatted = formattedMonth,
            totalBillsCount = billSummaries.size,
            totalRevenue = totalRevenue,
            totalGrossTaxable = totalTaxable,
            totalGstCollected = totalGst,
            totalCostOfGoods = totalCOGS,
            grossProfit = grossProfit,
            grossMarginPercent = grossMargin,
            totalDeliveryCharges = totalDeliveryCharges,
            totalStaffSalaries = totalStaffSalaries,
            netBottomLineProfit = netBottomLineProfit,
            netProfitMarginPercent = netMargin,
            dailyBreakdown = dailySummaries.sortedByDescending { it.dateMillis }
        )
    }
}
