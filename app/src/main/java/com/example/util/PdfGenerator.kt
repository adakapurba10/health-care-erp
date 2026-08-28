package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintManager
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.db.PurchaseReturnItem
import com.example.data.db.SaleInvoiceItem
import com.example.data.db.NoteItem
import com.example.service.ExpiryScanReport
import com.example.service.ExpiryUrgency
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UnifiedNotePrintModel(
    val noteNo: String,
    val noteType: String, // "PURCHASE_CREDIT_NOTE", "PURCHASE_DEBIT_NOTE", "SALE_CREDIT_NOTE", "SALE_DEBIT_NOTE"
    val date: Long,
    val originalBillNo: String,
    val originalBillDate: Long,
    val partyType: String = "SUPPLIER", // "SUPPLIER" or "RETAILER"
    val partyName: String,
    val partyAddress: String = "KOLKATA, WEST BENGAL",
    val partyGstin: String = "",
    val partyPhone: String = "",
    val items: List<NoteItem>,
    val taxableAmount: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val roundOff: Double,
    val grandTotal: Double,
    val reasonSummary: String = "",
    val daysSinceBillDate: Int = 0,
    val isWithin7Days: Boolean = true
)

data class CreditNotePrintModel(
    val creditNoteNo: String,
    val date: Long,
    val originalInvoiceNo: String,
    val originalInvoiceDate: Long,
    val supplierName: String,
    val supplierAddress: String = "KOLKATA, WEST BENGAL",
    val supplierGstin: String = "",
    val supplierPhone: String = "",
    val items: List<PurchaseReturnItem>,
    val taxableAmount: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val roundOff: Double,
    val grandTotalCredit: Double,
    val reasonSummary: String = "Goods Return / Damage / Expiry"
)

data class InvoicePrintModel(
    val invoiceNo: String,
    val date: Long,
    val paymentMode: String,
    val customerName: String,
    val customerAddress: String,
    val customerPhone: String,
    val customerGstin: String,
    val customerBcdaNo: String,
    val items: List<SaleInvoiceItem>,
    val grossAmount: Double,
    val discountAmount: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val roundOff: Double,
    val grandTotal: Double,
    val signatureBlob: ByteArray? = null,
    val receivedByName: String = "",
    val deliveredAt: Long = 0L,
    val doctorName: String = ""
)

object PdfGenerator {

    const val COMPANY_NAME = "M/S HEALTH CARE"
    const val COMPANY_SUBTITLE = "Wholesale Medicine Distributor"
    const val COMPANY_PROPRIETOR = "APURBA ADAK"
    const val COMPANY_ADDRESS = "28 No. Mujibar Rahaman Road, P.O. Achipur, P.S. Budge Budge, Dist. South 24 Parganas, Kolkata - 700138"
    const val COMPANY_ADDRESS_LINE1 = "28 No. Mujibar Rahaman Road, P.O. Achipur, P.S. Budge Budge"
    const val COMPANY_ADDRESS_LINE2 = "Dist. South 24 Parganas, Kolkata - 700138, West Bengal"
    const val COMPANY_BCDA = "24S/4648"
    const val COMPANY_MOBILE = "+91 6289643928 / adakapurba10@gmail.com"
    const val COMPANY_PHONE = "6289643928"
    const val COMPANY_EMAIL = "adakapurba10@gmail.com"
    const val COMPANY_GST = "19CPZPA8994P1ZC"
    const val COMPANY_STATE = "West Bengal (State Code: 19)"
    const val COMPANY_DL = "WB/PGS/NBO/W/708325, WB/PGS/BIO/W/708325"
    const val COMPANY_BANK_NAME = "INDIAN BANK"
    const val COMPANY_BANK_BRANCH = "NISCHINDRAPUR BRANCH"
    const val COMPANY_BANK_IFSC = "IDIB000N601"
    const val COMPANY_BANK_AC = "7435557693"
    const val COMPANY_BANK = "INDIAN BANK, BRANCH: NISCHINDRAPUR, IFSC: IDIB000N601, A/C: 7435557693"
    const val COMPANY_JURISDICTION = "All Disputes Subject to KOLKATA Jurisdiction Only."

    /**
     * Generates a high-quality professional PDF invoice file and saves it in the internal cache directory.
     */
    fun generateGstInvoicePdf(
        context: Context,
        model: InvoicePrintModel
    ): File? {
        val pdfDocument = PdfDocument()
        val pageWidth = 842  // Landscape A4 (842 x 595 pt)
        val pageHeight = 595

        val itemsPerPage = 8
        val totalPages = if (model.items.isEmpty()) 1 else ((model.items.size - 1) / itemsPerPage) + 1

        val paint = Paint().apply { isAntiAlias = true }
        val strokePaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            color = Color.rgb(80, 80, 80)
        }
        val thinStrokePaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 0.5f
            color = Color.rgb(180, 180, 180)
        }
        val fillHeaderPaint = Paint().apply {
            style = Paint.Style.FILL
            color = Color.rgb(238, 244, 250) // Crisp pharmaceutical subtle blue-grey
        }
        val altRowPaint = Paint().apply {
            style = Paint.Style.FILL
            color = Color.rgb(250, 252, 255)
        }

        val leftMargin = 22f
        val rightMargin = pageWidth - 22f

        for (pageIndex in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            var y = 26f

            // Double outer border for premium wholesale tax invoice look
            canvas.drawRect(leftMargin, 14f, rightMargin, pageHeight - 14f, strokePaint)
            canvas.drawRect(leftMargin + 2f, 16f, rightMargin - 2f, pageHeight - 16f, thinStrokePaint)

            // 1. Top Title & Copy Type
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 12f
            paint.color = Color.rgb(27, 94, 32) // Forest green theme
            canvas.drawText("TAX INVOICE (PHARMACEUTICAL WHOLESALE)", leftMargin + 8f, y, paint)

            val pageStr = "Page ${pageIndex + 1} of $totalPages"
            val copyText = "Original for Buyer • $pageStr"
            paint.textSize = 8.5f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.color = Color.DKGRAY
            val copyWidth = paint.measureText(copyText)
            canvas.drawText(copyText, rightMargin - copyWidth - 8f, y, paint)

            y += 12f
            canvas.drawLine(leftMargin, y, rightMargin, y, strokePaint)
            y += 13f

            // 2. Company & Customer Header Section
            val colMid = leftMargin + (rightMargin - leftMargin) * 0.50f

            // Company Branding
            paint.textSize = 14f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.color = Color.BLACK
            canvas.drawText(COMPANY_NAME, leftMargin + 8f, y, paint)

            paint.textSize = 8f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.color = Color.rgb(20, 80, 40)
            canvas.drawText("GSTIN: $COMPANY_GST", colMid + 8f, y - 2f, paint)

            y += 10f
            paint.textSize = 7f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            paint.color = Color.DKGRAY
            canvas.drawText(COMPANY_ADDRESS_LINE1, leftMargin + 8f, y, paint)
            paint.color = Color.BLACK
            canvas.drawText("DL NO: $COMPANY_DL", colMid + 8f, y, paint)

            y += 9.5f
            paint.color = Color.DKGRAY
            canvas.drawText(COMPANY_ADDRESS_LINE2, leftMargin + 8f, y, paint)
            paint.color = Color.BLACK
            canvas.drawText("B.C.D.A. REG: $COMPANY_BCDA   |   STATE: WB (19)", colMid + 8f, y, paint)

            y += 9.5f
            paint.color = Color.DKGRAY
            canvas.drawText("CONTACT: $COMPANY_MOBILE", leftMargin + 8f, y, paint)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.color = Color.rgb(180, 30, 30)
            canvas.drawText("INVOICE NO: ${model.invoiceNo}", colMid + 8f, y, paint)

            y += 4f
            canvas.drawLine(leftMargin, y, rightMargin, y, strokePaint)
            y += 10f

            val sdfDate = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            val sdfTime = SimpleDateFormat("hh:mm a", Locale.getDefault())
            val invoiceDate = Date(model.date)

            // Customer Info Box
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 8.5f
            paint.color = Color.BLACK
            canvas.drawText("BILLED TO: ${model.customerName.uppercase(Locale.getDefault())}", leftMargin + 8f, y, paint)
            if (model.doctorName.isNotBlank()) {
                canvas.drawText("Ref. Dr: ${model.doctorName}", leftMargin + 280f, y, paint)
            }
            paint.color = Color.DKGRAY
            canvas.drawText("DATE: ${sdfDate.format(invoiceDate)}  ${sdfTime.format(invoiceDate)}", colMid + 8f, y, paint)

            y += 9.5f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            paint.textSize = 7.5f
            paint.color = Color.BLACK
            val custAddr = if (model.customerAddress.isNotBlank()) model.customerAddress else "WEST BENGAL"
            canvas.drawText("ADDRESS: $custAddr", leftMargin + 8f, y, paint)
            val custBcda = if (model.customerBcdaNo.isNotBlank()) model.customerBcdaNo else "24S/4648"
            canvas.drawText("PAYMENT MODE: ${model.paymentMode.uppercase(Locale.getDefault())}  |  CHEMIST BCDA: $custBcda", colMid + 8f, y, paint)

            y += 9.5f
            val custPhoneText = if (model.customerPhone.isNotBlank()) "PHONE: ${model.customerPhone}" else "PHONE: -"
            val custGstText = if (model.customerGstin.isNotBlank()) "   |   GSTIN / PAN: ${model.customerGstin}" else "   |   GSTIN: UNREGISTERED"
            canvas.drawText(custPhoneText + custGstText, leftMargin + 8f, y, paint)
            canvas.drawText("REVERSE CHARGE: NO  |  PLACE OF SUPPLY: WEST BENGAL (19)", colMid + 8f, y, paint)

            y += 4f
            canvas.drawLine(leftMargin, y, rightMargin, y, strokePaint)

            // 3. Grid Table Columns (15 Columns exact standard wholesale)
            val tableTop = y
            val tableHeaderHeight = 15f
            canvas.drawRect(leftMargin, tableTop, rightMargin, tableTop + tableHeaderHeight, fillHeaderPaint)
            canvas.drawLine(leftMargin, tableTop + tableHeaderHeight, rightMargin, tableTop + tableHeaderHeight, strokePaint)

            // Column Coordinates & Widths
            val colX = floatArrayOf(
                leftMargin,          // 0: Sr
                leftMargin + 24f,    // 1: Description
                leftMargin + 192f,   // 2: HSN
                leftMargin + 230f,   // 3: MFG
                leftMargin + 268f,   // 4: Qty
                leftMargin + 296f,   // 5: Unit
                leftMargin + 338f,   // 6: Batch
                leftMargin + 396f,   // 7: ExpDt
                leftMargin + 436f,   // 8: MRP
                leftMargin + 478f,   // 9: Rate
                leftMargin + 520f,   // 10: Disc%
                leftMargin + 554f,   // 11: Taxable
                leftMargin + 606f,   // 12: CGST%
                leftMargin + 648f,   // 13: SGST%
                leftMargin + 690f,   // 14: Net Amt
                rightMargin          // 15: End
            )

            val headers = arrayOf(
                "Sr.", "Description of Medicine", "HSN", "MFG", "Qty", "Unit", "Batch",
                "ExpDt", "MRP ₹", "Rate ₹", "Disc%", "Taxable ₹", "CGST%", "SGST%", "Amount ₹"
            )

            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 7.2f
            paint.color = Color.BLACK
            for (i in headers.indices) {
                val text = headers[i]
                canvas.drawText(text, colX[i] + 2f, tableTop + 10.5f, paint)
            }

            // Table Rows for current page
            val startIdx = pageIndex * itemsPerPage
            val endIdx = minOf(startIdx + itemsPerPage, model.items.size)
            var rowY = tableTop + tableHeaderHeight + 11f
            val rowHeight = 13.5f

            var pageTotalQty = 0

            for (i in startIdx until endIdx) {
                val item = model.items[i]
                pageTotalQty += item.qty

                if ((i - startIdx) % 2 == 1) {
                    canvas.drawRect(leftMargin, rowY - 9.5f, rightMargin, rowY + 4f, altRowPaint)
                }

                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                paint.textSize = 7.0f
                paint.color = Color.BLACK

                canvas.drawText("${i + 1}", colX[0] + 2f, rowY, paint)
                canvas.drawText(item.description.take(25), colX[1] + 2f, rowY, paint)
                canvas.drawText(item.hsn.ifBlank { "3004" }, colX[2] + 2f, rowY, paint)
                canvas.drawText(item.mfg.ifBlank { "GEN" }.take(6), colX[3] + 2f, rowY, paint)

                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("${item.qty}", colX[4] + 2f, rowY, paint)
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

                canvas.drawText(item.unit.take(7), colX[5] + 2f, rowY, paint)
                canvas.drawText(item.batch.take(9), colX[6] + 2f, rowY, paint)
                canvas.drawText(item.expDt.take(6), colX[7] + 2f, rowY, paint)
                canvas.drawText(String.format(Locale.US, "%.2f", item.mrp), colX[8] + 2f, rowY, paint)
                canvas.drawText(String.format(Locale.US, "%.2f", item.rate), colX[9] + 2f, rowY, paint)
                canvas.drawText(String.format(Locale.US, "%.1f%%", item.discountPercent), colX[10] + 2f, rowY, paint)
                canvas.drawText(String.format(Locale.US, "%.2f", item.taxable), colX[11] + 2f, rowY, paint)
                canvas.drawText(String.format(Locale.US, "%.1f", item.cgstPercent), colX[12] + 2f, rowY, paint)
                canvas.drawText(String.format(Locale.US, "%.1f", item.sgstPercent), colX[13] + 2f, rowY, paint)

                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText(String.format(Locale.US, "%.2f", item.amount), colX[14] + 2f, rowY, paint)

                rowY += rowHeight
            }

            // Fill vertical grid lines for table
            val tableBottom = 335f
            for (i in colX.indices) {
                canvas.drawLine(colX[i], tableTop, colX[i], tableBottom, strokePaint)
            }
            canvas.drawLine(leftMargin, tableBottom, rightMargin, tableBottom, strokePaint)

            // If this is the last page, draw the comprehensive Tax Slab breakdown & Financial totals & Signatures
            if (pageIndex == totalPages - 1) {
                // 4. Financial Summary Bar
                var sumY = tableBottom + 11f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.textSize = 7.5f
                paint.color = Color.DKGRAY

                canvas.drawText("GROSS AMOUNT", leftMargin + 6f, sumY, paint)
                canvas.drawText("LESS DISCOUNT", leftMargin + 105f, sumY, paint)
                canvas.drawText("ADD CGST", leftMargin + 195f, sumY, paint)
                canvas.drawText("ADD SGST", leftMargin + 275f, sumY, paint)
                canvas.drawText("OTHER ADJ.", leftMargin + 355f, sumY, paint)
                canvas.drawText("R/OFF AMT.", leftMargin + 430f, sumY, paint)

                paint.textSize = 9.5f
                paint.color = Color.rgb(27, 94, 32)
                canvas.drawText("GRAND TOTAL (₹)", rightMargin - 150f, sumY, paint)

                sumY += 12f
                paint.textSize = 8.5f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                paint.color = Color.BLACK
                canvas.drawText(String.format(Locale.US, "₹%.2f", model.grossAmount), leftMargin + 6f, sumY, paint)
                canvas.drawText(String.format(Locale.US, "₹%.2f", model.discountAmount), leftMargin + 105f, sumY, paint)
                canvas.drawText(String.format(Locale.US, "₹%.2f", model.cgstAmount), leftMargin + 195f, sumY, paint)
                canvas.drawText(String.format(Locale.US, "₹%.2f", model.sgstAmount), leftMargin + 275f, sumY, paint)
                canvas.drawText("₹0.00", leftMargin + 355f, sumY, paint)
                canvas.drawText(String.format(Locale.US, "₹%.2f", model.roundOff), leftMargin + 430f, sumY, paint)

                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.textSize = 13.5f
                paint.color = Color.rgb(27, 94, 32)
                canvas.drawText(String.format(Locale.US, "₹%.2f", model.grandTotal), rightMargin - 150f, sumY, paint)
                paint.color = Color.BLACK

                sumY += 6f
                canvas.drawLine(leftMargin, sumY, rightMargin, sumY, strokePaint)
                sumY += 10f

                val totalAllUnits = model.items.sumOf { it.qty }
                paint.textSize = 7.5f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("NUMBER OF ITEMS: ${model.items.size}", rightMargin - 300f, sumY, paint)
                canvas.drawText("TOTAL PRODUCT QUANTITY: $totalAllUnits Units", rightMargin - 160f, sumY, paint)

                // 5. Dynamic Tax Breakdown Table (0%, 5%, 12%, 18%, 28%)
                var taxable0 = 0.0; var cgst0 = 0.0; var sgst0 = 0.0
                var taxable5 = 0.0; var cgst5 = 0.0; var sgst5 = 0.0
                var taxable12 = 0.0; var cgst12 = 0.0; var sgst12 = 0.0
                var taxable18 = 0.0; var cgst18 = 0.0; var sgst18 = 0.0

                for (item in model.items) {
                    val totalGstPct = item.cgstPercent + item.sgstPercent
                    val itemTaxable = if (item.taxable > 0.0) item.taxable else (item.rate * item.qty) * (1.0 - (item.discountPercent / 100.0))
                    val itemCgst = itemTaxable * (item.cgstPercent / 100.0)
                    val itemSgst = itemTaxable * (item.sgstPercent / 100.0)

                    when {
                        totalGstPct <= 0.1 -> {
                            taxable0 += itemTaxable; cgst0 += itemCgst; sgst0 += itemSgst
                        }
                        totalGstPct in 4.0..6.0 -> {
                            taxable5 += itemTaxable; cgst5 += itemCgst; sgst5 += itemSgst
                        }
                        totalGstPct in 10.0..14.0 -> {
                            taxable12 += itemTaxable; cgst12 += itemCgst; sgst12 += itemSgst
                        }
                        totalGstPct in 16.0..20.0 -> {
                            taxable18 += itemTaxable; cgst18 += itemCgst; sgst18 += itemSgst
                        }
                        else -> {
                            taxable5 += itemTaxable; cgst5 += itemCgst; sgst5 += itemSgst
                        }
                    }
                }

                val taxTableTop = sumY + 3f
                val taxTableHeight = 44f
                canvas.drawRect(leftMargin, taxTableTop, leftMargin + 320f, taxTableTop + taxTableHeight, strokePaint)
                canvas.drawLine(leftMargin, taxTableTop + 11f, leftMargin + 320f, taxTableTop + 11f, strokePaint)

                // Tax Slabs Header
                paint.textSize = 7.2f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("TAX SUMMARY", leftMargin + 4f, taxTableTop + 8.5f, paint)
                canvas.drawText("0%", leftMargin + 80f, taxTableTop + 8.5f, paint)
                canvas.drawText("5%", leftMargin + 138f, taxTableTop + 8.5f, paint)
                canvas.drawText("12%", leftMargin + 198f, taxTableTop + 8.5f, paint)
                canvas.drawText("18%", leftMargin + 258f, taxTableTop + 8.5f, paint)

                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                paint.textSize = 6.8f
                canvas.drawText("TAXABLE", leftMargin + 4f, taxTableTop + 19f, paint)
                canvas.drawText(if (taxable0 > 0) String.format(Locale.US, "%.2f", taxable0) else "0.00", leftMargin + 80f, taxTableTop + 19f, paint)
                canvas.drawText(if (taxable5 > 0) String.format(Locale.US, "%.2f", taxable5) else "0.00", leftMargin + 138f, taxTableTop + 19f, paint)
                canvas.drawText(if (taxable12 > 0) String.format(Locale.US, "%.2f", taxable12) else "0.00", leftMargin + 198f, taxTableTop + 19f, paint)
                canvas.drawText(if (taxable18 > 0) String.format(Locale.US, "%.2f", taxable18) else "0.00", leftMargin + 258f, taxTableTop + 19f, paint)

                canvas.drawText("CGST", leftMargin + 4f, taxTableTop + 29f, paint)
                canvas.drawText(if (cgst0 > 0) String.format(Locale.US, "%.2f", cgst0) else "0.00", leftMargin + 80f, taxTableTop + 29f, paint)
                canvas.drawText(if (cgst5 > 0) String.format(Locale.US, "%.2f", cgst5) else "0.00", leftMargin + 138f, taxTableTop + 29f, paint)
                canvas.drawText(if (cgst12 > 0) String.format(Locale.US, "%.2f", cgst12) else "0.00", leftMargin + 198f, taxTableTop + 29f, paint)
                canvas.drawText(if (cgst18 > 0) String.format(Locale.US, "%.2f", cgst18) else "0.00", leftMargin + 258f, taxTableTop + 29f, paint)

                canvas.drawText("SGST", leftMargin + 4f, taxTableTop + 39f, paint)
                canvas.drawText(if (sgst0 > 0) String.format(Locale.US, "%.2f", sgst0) else "0.00", leftMargin + 80f, taxTableTop + 39f, paint)
                canvas.drawText(if (sgst5 > 0) String.format(Locale.US, "%.2f", sgst5) else "0.00", leftMargin + 138f, taxTableTop + 39f, paint)
                canvas.drawText(if (sgst12 > 0) String.format(Locale.US, "%.2f", sgst12) else "0.00", leftMargin + 198f, taxTableTop + 39f, paint)
                canvas.drawText(if (sgst18 > 0) String.format(Locale.US, "%.2f", sgst18) else "0.00", leftMargin + 258f, taxTableTop + 39f, paint)

                // Amount in Words
                val wordsY = taxTableTop + 54f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.textSize = 8f
                val amountInWords = NumberToWords.convert(model.grandTotal)
                canvas.drawText("Amount In Words: $amountInWords", leftMargin + 6f, wordsY, paint)

                // 6. Bank Details, Terms & Signatory Section
                val footerY = wordsY + 12f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                paint.textSize = 7.2f
                paint.color = Color.rgb(20, 80, 40)
                canvas.drawText("BANK DETAILS FOR NEFT/RTGS/UPI: $COMPANY_BANK", leftMargin + 6f, footerY, paint)

                val jurisY = footerY + 10f
                paint.color = Color.DKGRAY
                canvas.drawText("TERMS: 1. Goods once sold will not be taken back without prior approval. 2. $COMPANY_JURISDICTION", leftMargin + 6f, jurisY, paint)

                val decY = jurisY + 10f
                canvas.drawText("DECLARATION: We declare that this invoice shows the actual price of goods described and particulars are true & correct.", leftMargin + 6f, decY, paint)

                // Receiver Signature Box
                val sigBoxLeft = leftMargin + 460f
                val sigBoxTop = wordsY - 6f
                val sigBoxRight = sigBoxLeft + 150f
                val sigBoxBottom = pageHeight - 22f

                val boxPaint = Paint().apply {
                    isAntiAlias = true
                    style = Paint.Style.STROKE
                    strokeWidth = 0.5f
                    color = Color.LTGRAY
                }
                canvas.drawRoundRect(RectF(sigBoxLeft, sigBoxTop, sigBoxRight, sigBoxBottom), 3f, 3f, boxPaint)

                paint.textSize = 6.5f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.color = Color.rgb(27, 94, 32)
                canvas.drawText("RETAILER RECEIPT CONFIRMATION", sigBoxLeft + 6f, sigBoxTop + 8.5f, paint)

                if (model.signatureBlob != null && model.signatureBlob.isNotEmpty()) {
                    try {
                        val sigBmp = BitmapFactory.decodeByteArray(model.signatureBlob, 0, model.signatureBlob.size)
                        if (sigBmp != null) {
                            val destRect = RectF(sigBoxLeft + 8f, sigBoxTop + 10f, sigBoxRight - 8f, sigBoxBottom - 12f)
                            canvas.drawBitmap(sigBmp, null, destRect, null)
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                paint.textSize = 6f
                paint.color = Color.DKGRAY
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                val receiverLabel = if (model.receivedByName.isNotBlank()) "Received: ${model.receivedByName}" else "Receiver Signature & Stamp"
                canvas.drawText(receiverLabel, sigBoxLeft + 6f, sigBoxBottom - 3f, paint)

                // Authorized Signatory on Right
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.textSize = 8.5f
                paint.color = Color.BLACK
                canvas.drawText("For $COMPANY_NAME", rightMargin - 150f, footerY, paint)
                paint.textSize = 7f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                canvas.drawText("Proprietor / Authorized Signatory", rightMargin - 145f, jurisY + 6f, paint)
            } else {
                // Continuation Footer for earlier pages
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.textSize = 8.5f
                paint.color = Color.DKGRAY
                canvas.drawText("...Continued on Page ${pageIndex + 2}", rightMargin - 150f, pageHeight - 24f, paint)
            }

            pdfDocument.finishPage(page)
        }

        // Save to cache directory
        val cacheDir = File(context.cacheDir, "invoices")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val cleanInvoiceNo = model.invoiceNo.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val pdfFile = File(cacheDir, "M_S_HEALTH_CARE_Invoice_${cleanInvoiceNo}.pdf")
        try {
            val fos = FileOutputStream(pdfFile)
            pdfDocument.writeTo(fos)
            fos.close()
            pdfDocument.close()
            return pdfFile
        } catch (e: Exception) {
            e.printStackTrace()
            pdfDocument.close()
            return null
        }
    }

    /**
     * Generates and downloads the professional PDF invoice to the device's Downloads directory,
     * indices it with MediaScanner, and optionally opens it directly with the system's PDF viewer.
     */
    fun downloadAndSaveGstInvoicePdf(
        context: Context,
        model: InvoicePrintModel,
        openImmediately: Boolean = true
    ): File? {
        val cachePdf = generateGstInvoicePdf(context, model) ?: return null

        try {
            val cleanInvoiceNo = model.invoiceNo.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val cleanCustomer = model.customerName.replace(Regex("[^a-zA-Z0-9]"), "_").take(20)
            val fileName = "M_S_HEALTH_CARE_Invoice_${cleanInvoiceNo}_${cleanCustomer}.pdf"

            // Target public Downloads directory
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val appInvoicesDir = File(downloadsDir, "M_S_HEALTH_CARE_Invoices")
            if (!appInvoicesDir.exists()) {
                appInvoicesDir.mkdirs()
            }

            val destFile = File(appInvoicesDir, fileName)
            val inputStream = FileInputStream(cachePdf)
            val outputStream = FileOutputStream(destFile)
            val buffer = ByteArray(4096)
            var bytesRead: Int
            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                outputStream.write(buffer, 0, bytesRead)
            }
            inputStream.close()
            outputStream.flush()
            outputStream.close()

            // Trigger MediaScanner so the PDF is immediately visible in file manager / Downloads app
            MediaScannerConnection.scanFile(
                context,
                arrayOf(destFile.absolutePath),
                arrayOf("application/pdf")
            ) { _, uri ->
                // Media scan complete
            }

            Toast.makeText(
                context,
                "✅ PDF Invoice Saved to Downloads:\n${destFile.name}",
                Toast.LENGTH_LONG
            ).show()

            if (openImmediately) {
                openPdfFile(context, destFile)
            }

            return destFile
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback: If public downloads write failed due to scoped storage, open cache copy
            Toast.makeText(context, "Invoice PDF Generated (${cachePdf.name})", Toast.LENGTH_SHORT).show()
            if (openImmediately) {
                openPdfFile(context, cachePdf)
            }
            return cachePdf
        }
    }

    /**
     * Opens a generated PDF file using the system's default PDF viewer (e.g., Google Drive PDF Viewer, Adobe).
     */
    fun openPdfFile(context: Context, file: File) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "No PDF Viewer installed. Please install a PDF reader or view via Share.", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Shares the GST invoice PDF via Android's native share sheet.
     */
    fun generateAndShareGstInvoice(
        context: Context,
        model: InvoicePrintModel
    ) {
        val pdfFile = generateGstInvoicePdf(context, model)
        if (pdfFile != null && pdfFile.exists()) {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Tax Invoice ${model.invoiceNo} - $COMPANY_NAME")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Tax Invoice ${model.invoiceNo} from $COMPANY_NAME.\nCustomer: ${model.customerName}\nGrand Total: ₹${String.format(Locale.US, "%.2f", model.grandTotal)}\n\nThank you for choosing $COMPANY_NAME!"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share Tax Invoice via").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }

    /**
     * Shares the invoice directly to WhatsApp or WhatsApp Business with full formatted message and attached PDF.
     */
    fun shareDirectToWhatsApp(
        context: Context,
        model: InvoicePrintModel,
        customMessage: String? = null,
        phoneNumber: String? = null
    ) {
        val pdfFile = generateGstInvoicePdf(context, model)
        val shareText = customMessage ?: generateWhatsAppShareText(model)
        val rawPhone = (phoneNumber ?: model.customerPhone).trim()
        val cleanDigits = rawPhone.replace(Regex("[^0-9]"), "")
        val formattedPhone = when {
            cleanDigits.length == 10 -> "91$cleanDigits"
            cleanDigits.startsWith("91") && cleanDigits.length == 12 -> cleanDigits
            else -> cleanDigits
        }

        if (pdfFile != null && pdfFile.exists()) {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )

            // Packages to try in order: WhatsApp Standard, WhatsApp Business
            val packagesToTry = listOf("com.whatsapp", "com.whatsapp.w4b")
            var launchedSuccessfully = false

            for (pkg in packagesToTry) {
                try {
                    context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, shareText)
                        putExtra(Intent.EXTRA_SUBJECT, "Tax Invoice ${model.invoiceNo} - $COMPANY_NAME")
                        if (formattedPhone.isNotBlank() && formattedPhone.length >= 10) {
                            putExtra("jid", "$formattedPhone@s.whatsapp.net")
                        }
                        setPackage(pkg)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(sendIntent)
                    launchedSuccessfully = true
                    break
                } catch (e: Exception) {
                    // Try next package or fallback
                }
            }

            if (!launchedSuccessfully) {
                // Fallback to standard chooser with PDF and pre-populated text
                try {
                    val chooserIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, shareText)
                        putExtra(Intent.EXTRA_SUBJECT, "Tax Invoice ${model.invoiceNo} - $COMPANY_NAME")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(Intent.createChooser(chooserIntent, "Share Invoice & Message via").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun generateWhatsAppShareText(model: InvoicePrintModel): String {
        return buildString {
            appendLine("🧾 *TAX INVOICE - $COMPANY_NAME*")
            appendLine("📄 *Invoice No:* ${model.invoiceNo}")
            appendLine("📅 *Date:* ${SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date(model.date))}")
            appendLine("👤 *Customer / Chemist:* ${model.customerName}")
            appendLine("💳 *Payment Mode:* ${model.paymentMode}")
            appendLine("─────────────────────")
            appendLine("*MEDICINE ITEMS & BATCH DETAILS:*")
            model.items.forEachIndexed { i, item ->
                appendLine("${i + 1}. *${item.description}* (${item.mfg})")
                appendLine("   Qty: ${item.qty} ${item.unit} | Batch: ${item.batch} | Exp: ${item.expDt}")
                appendLine("   MRP: ₹${item.mrp} | Rate: ₹${item.rate} | Taxable: ₹${item.taxable}")
                appendLine("   Amount: ₹${item.amount} (GST: ${item.cgstPercent + item.sgstPercent}%)")
            }
            appendLine("─────────────────────")
            appendLine("📊 *Gross Amount:* ₹${String.format(Locale.US, "%.2f", model.grossAmount)}")
            appendLine("➖ *Trade Discount:* ₹${String.format(Locale.US, "%.2f", model.discountAmount)}")
            appendLine("➕ *CGST:* ₹${String.format(Locale.US, "%.2f", model.cgstAmount)}")
            appendLine("➕ *SGST:* ₹${String.format(Locale.US, "%.2f", model.sgstAmount)}")
            appendLine("💰 *GRAND TOTAL:* *₹${String.format(Locale.US, "%.2f", model.grandTotal)}*")
            appendLine("📝 *In Words:* ${NumberToWords.convert(model.grandTotal)}")
            appendLine("─────────────────────")
            appendLine("🏦 *Bank Transfer / UPI Details:*")
            appendLine(COMPANY_BANK)
            appendLine("📍 *Address:* $COMPANY_ADDRESS")
            appendLine("GSTIN: $COMPANY_GST | DL: $COMPANY_DL | B.C.D.A: $COMPANY_BCDA")
            appendLine("Thank you for your business with $COMPANY_NAME!")
        }
    }

    // ==========================================
    // CREDIT NOTE / DEBIT NOTE SECTION
    // ==========================================

    fun generateAndShareCreditNote(
        context: Context,
        model: CreditNotePrintModel
    ) {
        val pdfFile = generateCreditNotePdf(context, model)
        if (pdfFile != null && pdfFile.exists()) {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Credit Note / Debit Note ${model.creditNoteNo} - $COMPANY_NAME")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Credit Note ${model.creditNoteNo} (Purchase Return) from $COMPANY_NAME.\nAddress: $COMPANY_ADDRESS\nSupplier: ${model.supplierName}\nOriginal Inv: ${model.originalInvoiceNo}\nTotal Credit: ₹${String.format(Locale.US, "%.2f", model.grandTotalCredit)}"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share Credit Note via").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }

    fun generateCreditNotePdf(
        context: Context,
        model: CreditNotePrintModel
    ): File? {
        val pdfDocument = PdfDocument()
        val pageWidth = 842
        val pageHeight = 595
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        val paint = Paint().apply { isAntiAlias = true }
        val strokePaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
            color = Color.DKGRAY
        }
        val fillHeaderPaint = Paint().apply {
            style = Paint.Style.FILL
            color = Color.rgb(254, 243, 242) // Light coral tint for credit/debit return
        }

        val leftMargin = 24f
        val rightMargin = pageWidth - 24f
        var y = 28f

        // Outer Border Box
        canvas.drawRect(leftMargin, 16f, rightMargin, pageHeight - 18f, strokePaint)

        // 1. Top Title & Badges
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 12f
        paint.color = Color.rgb(180, 35, 24)
        canvas.drawText("DEBIT NOTE / CREDIT NOTE (PURCHASE RETURN)", leftMargin + 8f, y, paint)

        val copyText = "Supplier Copy / Accounts"
        val copyWidth = paint.measureText(copyText)
        paint.textSize = 9.5f
        paint.color = Color.DKGRAY
        canvas.drawText(copyText, rightMargin - copyWidth - 8f, y, paint)

        y += 14f
        canvas.drawLine(leftMargin, y, rightMargin, y, strokePaint)
        y += 14f

        // 2. Company & Supplier Header Section
        val colMid = leftMargin + (rightMargin - leftMargin) * 0.52f

        // Company Name
        paint.textSize = 14f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.color = Color.BLACK
        canvas.drawText(COMPANY_NAME, leftMargin + 8f, y, paint)

        // Right side: GST & DL No
        paint.textSize = 8.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("GST NO : $COMPANY_GST", colMid + 10f, y - 2f, paint)

        y += 10f
        paint.textSize = 7f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(COMPANY_ADDRESS_LINE1, leftMargin + 8f, y, paint)
        canvas.drawText("DL.NO : $COMPANY_DL", colMid + 10f, y, paint)

        y += 9.5f
        canvas.drawText(COMPANY_ADDRESS_LINE2, leftMargin + 8f, y, paint)
        canvas.drawText("B.C.D.A. NO : $COMPANY_BCDA", colMid + 10f, y, paint)

        y += 9.5f
        canvas.drawText("MOBILE : $COMPANY_MOBILE", leftMargin + 8f, y, paint)
        canvas.drawText("CREDIT NOTE NO : ${model.creditNoteNo}", colMid + 10f, y, paint)

        y += 10f
        val sdfDate = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val sdfTime = SimpleDateFormat("hh:mm a", Locale.getDefault())
        val noteDate = Date(model.date)
        val origDate = if (model.originalInvoiceDate > 0L) Date(model.originalInvoiceDate) else Date(model.date)
        canvas.drawText("ORIGINAL INV NO : ${model.originalInvoiceNo}", leftMargin + 8f, y, paint)
        canvas.drawText("ORIGINAL INV DATE : ${sdfDate.format(origDate)}", colMid + 10f, y, paint)

        y += 4f
        canvas.drawLine(leftMargin, y, rightMargin, y, strokePaint)
        y += 10f

        // Supplier Info Strip
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("To Supplier : ${model.supplierName}", leftMargin + 8f, y, paint)
        canvas.drawText("Credit Note Date : ${sdfDate.format(noteDate)} ${sdfTime.format(noteDate)}", colMid + 10f, y, paint)

        y += 9f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Supplier GSTIN : ${model.supplierGstin.ifBlank { "N/A / UNREGISTERED" }}", leftMargin + 8f, y, paint)
        canvas.drawText("Supplier Address/Phone : ${model.supplierAddress} | ${model.supplierPhone.ifBlank { "N/A" }}", colMid + 10f, y, paint)

        y += 4f
        canvas.drawLine(leftMargin, y, rightMargin, y, strokePaint)

        // 3. Grid Table Columns for Return Items (12 Columns)
        val tableTop = y
        val tableHeaderHeight = 16f
        canvas.drawRect(leftMargin, tableTop, rightMargin, tableTop + tableHeaderHeight, fillHeaderPaint)
        canvas.drawLine(leftMargin, tableTop + tableHeaderHeight, rightMargin, tableTop + tableHeaderHeight, strokePaint)

        // Column Coordinates & Widths
        val colX = floatArrayOf(
            leftMargin,          // 0: Sr
            leftMargin + 24f,    // 1: Medicine Name
            leftMargin + 194f,   // 2: Mfg
            leftMargin + 242f,   // 3: Batch
            leftMargin + 302f,   // 4: Exp Dt
            leftMargin + 352f,   // 5: Ret Qty
            leftMargin + 394f,   // 6: Pur Rate
            leftMargin + 444f,   // 7: Taxable
            leftMargin + 500f,   // 8: GST%
            leftMargin + 544f,   // 9: CGST
            leftMargin + 590f,   // 10: SGST
            leftMargin + 638f,   // 11: Total Credit
            leftMargin + 704f,   // 12: Return Reason
            rightMargin          // 13: End
        )

        val headers = arrayOf(
            "Sr.", "Item Description", "MFG", "Batch", "ExpDt",
            "Ret.Qty", "Rate", "Taxable", "GST%", "CGST", "SGST", "Total Credit", "Reason"
        )

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 7.5f
        for (i in headers.indices) {
            val text = headers[i]
            canvas.drawText(text, colX[i] + 2f, tableTop + 11f, paint)
        }

        // Table Rows
        var rowY = tableTop + tableHeaderHeight + 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 7.2f

        var totalReturnQty = 0

        for (i in model.items.indices) {
            val item = model.items[i]
            totalReturnQty += item.returnQty

            canvas.drawText("${i + 1}", colX[0] + 2f, rowY, paint)
            canvas.drawText(item.name.take(24), colX[1] + 2f, rowY, paint)
            canvas.drawText(item.manufacturer.take(6).ifBlank { "GEN" }, colX[2] + 2f, rowY, paint)
            canvas.drawText(item.batch.take(9), colX[3] + 2f, rowY, paint)
            canvas.drawText(item.expiry.take(7), colX[4] + 2f, rowY, paint)
            canvas.drawText("${item.returnQty}", colX[5] + 2f, rowY, paint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.rate), colX[6] + 2f, rowY, paint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.taxableAmount), colX[7] + 2f, rowY, paint)
            canvas.drawText("${item.gstRate}%", colX[8] + 2f, rowY, paint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.cgstAmount), colX[9] + 2f, rowY, paint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.sgstAmount), colX[10] + 2f, rowY, paint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.totalCreditAmount), colX[11] + 2f, rowY, paint)
            canvas.drawText(item.reason.take(15), colX[12] + 2f, rowY, paint)

            rowY += 12f
        }

        // Fill vertical grid lines for table
        val tableBottom = 380f
        for (i in colX.indices) {
            canvas.drawLine(colX[i], tableTop, colX[i], tableBottom, strokePaint)
        }
        canvas.drawLine(leftMargin, tableBottom, rightMargin, tableBottom, strokePaint)

        // 4. Financial Summary Bar
        var sumY = tableBottom + 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 7.5f

        canvas.drawText("TAXABLE AMOUNT", leftMargin + 6f, sumY, paint)
        canvas.drawText("CGST CREDIT", leftMargin + 120f, sumY, paint)
        canvas.drawText("SGST CREDIT", leftMargin + 220f, sumY, paint)
        canvas.drawText("ROUND OFF", leftMargin + 320f, sumY, paint)
        canvas.drawText("TOTAL RETURNED ITEMS: ${model.items.size}", leftMargin + 420f, sumY, paint)

        paint.textSize = 10f
        paint.color = Color.rgb(180, 35, 24)
        canvas.drawText("NET CREDIT TOTAL", rightMargin - 160f, sumY, paint)
        paint.color = Color.BLACK

        sumY += 12f
        paint.textSize = 8.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(String.format(Locale.US, "%.2f", model.taxableAmount), leftMargin + 6f, sumY, paint)
        canvas.drawText(String.format(Locale.US, "%.2f", model.cgstAmount), leftMargin + 120f, sumY, paint)
        canvas.drawText(String.format(Locale.US, "%.2f", model.sgstAmount), leftMargin + 220f, sumY, paint)
        canvas.drawText(String.format(Locale.US, "%.2f", model.roundOff), leftMargin + 320f, sumY, paint)
        canvas.drawText("TOTAL QUANTITY: $totalReturnQty", leftMargin + 420f, sumY, paint)

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 13f
        paint.color = Color.rgb(180, 35, 24)
        canvas.drawText(String.format(Locale.US, "₹%.2f", model.grandTotalCredit), rightMargin - 160f, sumY, paint)
        paint.color = Color.BLACK

        sumY += 6f
        canvas.drawLine(leftMargin, sumY, rightMargin, sumY, strokePaint)
        sumY += 12f

        // Amount in Words
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 8.5f
        val amountInWords = NumberToWords.convert(model.grandTotalCredit)
        canvas.drawText("Credit Amount In Words : $amountInWords", leftMargin + 6f, sumY, paint)

        // Notes & Reasons
        sumY += 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 7.5f
        canvas.drawText("Remarks / Notes: The above goods are returned to supplier and credit has been debited in supplier ledger. Stock adjusted in inventory.", leftMargin + 6f, sumY, paint)

        // 5. Signatory Footer
        val footerY = sumY + 22f
        canvas.drawText(COMPANY_BANK, leftMargin + 6f, footerY, paint)
        canvas.drawText(COMPANY_JURISDICTION, leftMargin + 6f, footerY + 11f, paint)

        // Supplier acceptance & Healthcare signatory
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 8.5f
        canvas.drawText("Supplier / Vendor Acknowledgement", colMid + 10f, footerY, paint)
        canvas.drawText("For $COMPANY_NAME", rightMargin - 150f, footerY, paint)

        paint.textSize = 7.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("(Signature & Stamp with Date)", colMid + 10f, footerY + 12f, paint)
        canvas.drawText("(Authorized Signatory)", rightMargin - 145f, footerY + 12f, paint)

        pdfDocument.finishPage(page)

        // Save to File
        val cacheDir = File(context.cacheDir, "credit_notes")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val pdfFile = File(cacheDir, "${model.creditNoteNo.replace("/", "_")}_credit_note.pdf")
        try {
            val fos = FileOutputStream(pdfFile)
            pdfDocument.writeTo(fos)
            fos.close()
            pdfDocument.close()
            return pdfFile
        } catch (e: Exception) {
            e.printStackTrace()
            pdfDocument.close()
            return null
        }
    }

    fun shareCreditNoteToWhatsApp(
        context: Context,
        model: CreditNotePrintModel,
        phoneNumber: String? = null
    ) {
        val pdfFile = generateCreditNotePdf(context, model)
        val shareText = buildString {
            appendLine("📄 *CREDIT NOTE / DEBIT NOTE - $COMPANY_NAME*")
            appendLine("📝 *Credit Note No:* ${model.creditNoteNo}")
            appendLine("📅 *Date:* ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(model.date))}")
            appendLine("🏢 *Supplier:* ${model.supplierName}")
            appendLine("🧾 *Original Invoice Ref:* ${model.originalInvoiceNo}")
            appendLine("─────────────────────")
            appendLine("*RETURNED ITEMS:*")
            model.items.forEachIndexed { i, item ->
                appendLine("${i + 1}. *${item.name}* (Batch: ${item.batch})")
                appendLine("   Ret. Qty: ${item.returnQty} | Rate: ₹${item.rate} | Credit: ₹${item.totalCreditAmount}")
                appendLine("   Reason: ${item.reason}")
            }
            appendLine("─────────────────────")
            appendLine("📊 *Taxable Amount:* ₹${String.format(Locale.US, "%.2f", model.taxableAmount)}")
            appendLine("➕ *Total GST Credit:* ₹${String.format(Locale.US, "%.2f", model.cgstAmount + model.sgstAmount)}")
            appendLine("💰 *TOTAL CREDIT ADJUSTED:* *₹${String.format(Locale.US, "%.2f", model.grandTotalCredit)}*")
            appendLine("📝 *In Words:* ${NumberToWords.convert(model.grandTotalCredit)}")
            appendLine("─────────────────────")
            appendLine("GSTIN: $COMPANY_GST | DL: $COMPANY_DL")
        }

        val rawPhone = (phoneNumber ?: model.supplierPhone).trim()
        val cleanDigits = rawPhone.replace(Regex("[^0-9]"), "")
        val formattedPhone = when {
            cleanDigits.length == 10 -> "91$cleanDigits"
            cleanDigits.startsWith("91") && cleanDigits.length == 12 -> cleanDigits
            else -> cleanDigits
        }

        if (pdfFile != null && pdfFile.exists()) {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )

            val packagesToTry = listOf("com.whatsapp", "com.whatsapp.w4b")
            var launched = false

            for (pkg in packagesToTry) {
                try {
                    context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, shareText)
                        putExtra(Intent.EXTRA_SUBJECT, "Credit Note ${model.creditNoteNo} - $COMPANY_NAME")
                        if (formattedPhone.isNotBlank() && formattedPhone.length >= 10) {
                            putExtra("jid", "$formattedPhone@s.whatsapp.net")
                        }
                        setPackage(pkg)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(sendIntent)
                    launched = true
                    break
                } catch (e: Exception) {
                    // Try next
                }
            }

            if (!launched) {
                try {
                    val chooserIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, shareText)
                        putExtra(Intent.EXTRA_SUBJECT, "Credit Note ${model.creditNoteNo} - $COMPANY_NAME")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(Intent.createChooser(chooserIntent, "Share Credit Note via").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    // ==========================================
    // UNIFIED CREDIT & DEBIT NOTES (PURCHASE & SALE)
    // ==========================================

    fun generateAndShareUnifiedNote(
        context: Context,
        model: UnifiedNotePrintModel
    ) {
        val pdfFile = generateUnifiedNotePdf(context, model)
        if (pdfFile != null && pdfFile.exists()) {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val titleName = when (model.noteType) {
                "PURCHASE_DEBIT_NOTE" -> "Purchase Debit Note (Supplier Return)"
                "PURCHASE_CREDIT_NOTE" -> "Purchase Credit Note (Supplier Credit)"
                "SALE_CREDIT_NOTE" -> "Sale Credit Note (7-Day Customer Return)"
                "SALE_DEBIT_NOTE" -> "Sale Debit Note (Customer Charge)"
                else -> "Credit / Debit Note"
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "$titleName ${model.noteNo} - $COMPANY_NAME")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "$titleName ${model.noteNo} from $COMPANY_NAME.\nParty: ${model.partyName}\nOriginal Bill Ref: ${model.originalBillNo}\nAmount: ₹${String.format(Locale.US, "%.2f", model.grandTotal)}"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share Note PDF via").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }

    fun generateUnifiedNotePdf(
        context: Context,
        model: UnifiedNotePrintModel
    ): File? {
        val pdfDocument = PdfDocument()
        val pageWidth = 842
        val pageHeight = 595
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        val paint = Paint().apply { isAntiAlias = true }
        val strokePaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
            color = Color.DKGRAY
        }

        // Color coding based on note type
        val (headerTitle, headerColor, subTitle, badgeBgColor) = when (model.noteType) {
            "PURCHASE_DEBIT_NOTE" -> Quadruple(
                "DEBIT NOTE (PURCHASE RETURN / DAMAGE TO SUPPLIER)",
                Color.rgb(180, 35, 24),
                "Supplier / Stockist Copy",
                Color.rgb(254, 243, 242)
            )
            "PURCHASE_CREDIT_NOTE" -> Quadruple(
                "CREDIT NOTE (SUPPLIER DISCOUNT / CLAIM)",
                Color.rgb(21, 101, 192),
                "Supplier / Accounts Copy",
                Color.rgb(227, 242, 253)
            )
            "SALE_CREDIT_NOTE" -> Quadruple(
                "SALE CREDIT NOTE (CUSTOMER RETURN - 7-DAY POLICY)",
                Color.rgb(46, 125, 50),
                "Retailer / Chemist Copy",
                Color.rgb(232, 245, 233)
            )
            "SALE_DEBIT_NOTE" -> Quadruple(
                "SALE DEBIT NOTE (CUSTOMER REVISION / CHARGES)",
                Color.rgb(123, 31, 162),
                "Retailer / Chemist Copy",
                Color.rgb(243, 229, 245)
            )
            else -> Quadruple(
                "CREDIT / DEBIT NOTE",
                Color.rgb(180, 35, 24),
                "Accounts Copy",
                Color.rgb(254, 243, 242)
            )
        }

        val fillHeaderPaint = Paint().apply {
            style = Paint.Style.FILL
            color = badgeBgColor
        }

        val leftMargin = 24f
        val rightMargin = pageWidth - 24f
        var y = 28f

        // Outer Border Box
        canvas.drawRect(leftMargin, 16f, rightMargin, pageHeight - 18f, strokePaint)

        // 1. Top Title & Badges
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 12f
        paint.color = headerColor
        canvas.drawText(headerTitle, leftMargin + 8f, y, paint)

        val copyWidth = paint.measureText(subTitle)
        paint.textSize = 9.5f
        paint.color = Color.DKGRAY
        canvas.drawText(subTitle, rightMargin - copyWidth - 8f, y, paint)

        y += 14f
        canvas.drawLine(leftMargin, y, rightMargin, y, strokePaint)
        y += 14f

        // 2. Company & Party Header Section
        val colMid = leftMargin + (rightMargin - leftMargin) * 0.52f

        // Company Name
        paint.textSize = 14f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.color = Color.BLACK
        canvas.drawText(COMPANY_NAME, leftMargin + 8f, y, paint)

        // Right side: GST & DL No
        paint.textSize = 8.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("GST NO : $COMPANY_GST", colMid + 10f, y - 2f, paint)

        y += 10f
        paint.textSize = 7f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(COMPANY_ADDRESS_LINE1, leftMargin + 8f, y, paint)
        canvas.drawText("DL.NO : $COMPANY_DL", colMid + 10f, y, paint)

        y += 9.5f
        canvas.drawText(COMPANY_ADDRESS_LINE2, leftMargin + 8f, y, paint)
        canvas.drawText("B.C.D.A. NO : $COMPANY_BCDA", colMid + 10f, y, paint)

        y += 9.5f
        canvas.drawText("MOBILE : $COMPANY_MOBILE", leftMargin + 8f, y, paint)
        canvas.drawText("NOTE NO : ${model.noteNo}", colMid + 10f, y, paint)

        y += 10f
        val sdfDate = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val sdfTime = SimpleDateFormat("hh:mm a", Locale.getDefault())
        val noteDate = Date(model.date)
        val origDate = if (model.originalBillDate > 0L) Date(model.originalBillDate) else Date(model.date)

        val billLabel = if (model.partyType == "RETAILER" || model.noteType.startsWith("SALE")) "ORIGINAL SALE INV NO" else "ORIGINAL PUR BILL NO"
        val billDateLabel = if (model.partyType == "RETAILER" || model.noteType.startsWith("SALE")) "ORIGINAL SALE INV DATE" else "ORIGINAL PUR BILL DATE"

        canvas.drawText("$billLabel : ${model.originalBillNo}", leftMargin + 8f, y, paint)
        canvas.drawText("$billDateLabel : ${sdfDate.format(origDate)}", colMid + 10f, y, paint)

        y += 4f
        canvas.drawLine(leftMargin, y, rightMargin, y, strokePaint)
        y += 10f

        // Party Info Strip
        val partyPrefix = if (model.partyType == "RETAILER" || model.noteType.startsWith("SALE")) "To Retailer / Chemist" else "To Supplier / Vendor"
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("$partyPrefix : ${model.partyName}", leftMargin + 8f, y, paint)
        canvas.drawText("Note Issue Date : ${sdfDate.format(noteDate)} ${sdfTime.format(noteDate)}", colMid + 10f, y, paint)

        y += 9f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("GSTIN : ${model.partyGstin.ifBlank { "N/A / UNREGISTERED" }}", leftMargin + 8f, y, paint)

        // 7-Day Window compliance banner for sales notes
        if (model.noteType.startsWith("SALE")) {
            val complianceText = if (model.isWithin7Days) {
                "7-DAY RETURN POLICY: VERIFIED (Day ${model.daysSinceBillDate + 1} of 7)"
            } else {
                "7-DAY POLICY: Special Authorized Entry (${model.daysSinceBillDate} days old)"
            }
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.color = if (model.isWithin7Days) Color.rgb(46, 125, 50) else Color.rgb(198, 40, 40)
            canvas.drawText(complianceText, colMid + 10f, y, paint)
            paint.color = Color.BLACK
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        } else {
            canvas.drawText("Address/Phone : ${model.partyAddress} | ${model.partyPhone.ifBlank { "N/A" }}", colMid + 10f, y, paint)
        }

        y += 4f
        canvas.drawLine(leftMargin, y, rightMargin, y, strokePaint)

        // 3. Grid Table Columns for Note Items (13 Columns)
        val tableTop = y
        val tableHeaderHeight = 16f
        canvas.drawRect(leftMargin, tableTop, rightMargin, tableTop + tableHeaderHeight, fillHeaderPaint)
        canvas.drawLine(leftMargin, tableTop + tableHeaderHeight, rightMargin, tableTop + tableHeaderHeight, strokePaint)

        // Column Coordinates & Widths
        val colX = floatArrayOf(
            leftMargin,          // 0: Sr
            leftMargin + 24f,    // 1: Medicine Name
            leftMargin + 194f,   // 2: Mfg
            leftMargin + 242f,   // 3: Batch
            leftMargin + 302f,   // 4: Exp Dt
            leftMargin + 352f,   // 5: Qty
            leftMargin + 394f,   // 6: Rate
            leftMargin + 444f,   // 7: Taxable
            leftMargin + 500f,   // 8: GST%
            leftMargin + 544f,   // 9: CGST
            leftMargin + 590f,   // 10: SGST
            leftMargin + 638f,   // 11: Total
            leftMargin + 704f,   // 12: Reason
            rightMargin          // 13: End
        )

        val qtyLabel = if (model.noteType == "PURCHASE_DEBIT_NOTE" || model.noteType == "SALE_CREDIT_NOTE") "Ret.Qty" else "Adj.Qty"
        val totalLabel = if (model.noteType.contains("CREDIT")) "Total Credit" else "Total Debit"

        val headers = arrayOf(
            "Sr.", "Item Description", "MFG", "Batch", "ExpDt",
            qtyLabel, "Rate", "Taxable", "GST%", "CGST", "SGST", totalLabel, "Reason"
        )

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 7.5f
        for (i in headers.indices) {
            val text = headers[i]
            canvas.drawText(text, colX[i] + 2f, tableTop + 11f, paint)
        }

        // Table Rows
        var rowY = tableTop + tableHeaderHeight + 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 7.2f

        var totalQty = 0

        for (i in model.items.indices) {
            val item = model.items[i]
            totalQty += item.qty

            canvas.drawText("${i + 1}", colX[0] + 2f, rowY, paint)
            canvas.drawText(item.name.take(24), colX[1] + 2f, rowY, paint)
            canvas.drawText(item.manufacturer.take(6).ifBlank { "GEN" }, colX[2] + 2f, rowY, paint)
            canvas.drawText(item.batch.take(9), colX[3] + 2f, rowY, paint)
            canvas.drawText(item.expiry.take(7), colX[4] + 2f, rowY, paint)
            canvas.drawText("${item.qty}", colX[5] + 2f, rowY, paint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.rate), colX[6] + 2f, rowY, paint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.taxableAmount), colX[7] + 2f, rowY, paint)
            canvas.drawText("${item.gstRate}%", colX[8] + 2f, rowY, paint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.cgstAmount), colX[9] + 2f, rowY, paint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.sgstAmount), colX[10] + 2f, rowY, paint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.totalAmount), colX[11] + 2f, rowY, paint)
            canvas.drawText(item.reason.take(15), colX[12] + 2f, rowY, paint)

            rowY += 12f
        }

        // Fill vertical grid lines for table
        val tableBottom = 380f
        for (i in 0 until colX.size) {
            canvas.drawLine(colX[i], tableTop, colX[i], tableBottom, strokePaint)
        }
        canvas.drawLine(leftMargin, tableBottom, rightMargin, tableBottom, strokePaint)

        // 4. Financial Summary Bar
        var sumY = tableBottom + 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 7.5f

        canvas.drawText("TAXABLE AMOUNT", leftMargin + 6f, sumY, paint)
        canvas.drawText("CGST", leftMargin + 120f, sumY, paint)
        canvas.drawText("SGST", leftMargin + 220f, sumY, paint)
        canvas.drawText("ROUND OFF", leftMargin + 320f, sumY, paint)
        canvas.drawText("TOTAL ITEMS: ${model.items.size}", leftMargin + 420f, sumY, paint)

        paint.textSize = 10f
        paint.color = headerColor
        val netTotalLabel = if (model.noteType.contains("CREDIT")) "NET CREDIT TOTAL" else "NET DEBIT TOTAL"
        canvas.drawText(netTotalLabel, rightMargin - 160f, sumY, paint)
        paint.color = Color.BLACK

        sumY += 12f
        paint.textSize = 8.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(String.format(Locale.US, "%.2f", model.taxableAmount), leftMargin + 6f, sumY, paint)
        canvas.drawText(String.format(Locale.US, "%.2f", model.cgstAmount), leftMargin + 120f, sumY, paint)
        canvas.drawText(String.format(Locale.US, "%.2f", model.sgstAmount), leftMargin + 220f, sumY, paint)
        canvas.drawText(String.format(Locale.US, "%.2f", model.roundOff), leftMargin + 320f, sumY, paint)
        canvas.drawText("TOTAL QUANTITY: $totalQty", leftMargin + 420f, sumY, paint)

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 13f
        paint.color = headerColor
        canvas.drawText(String.format(Locale.US, "₹%.2f", model.grandTotal), rightMargin - 160f, sumY, paint)
        paint.color = Color.BLACK

        sumY += 6f
        canvas.drawLine(leftMargin, sumY, rightMargin, sumY, strokePaint)
        sumY += 12f

        // Amount in Words
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 8.5f
        val amountInWords = NumberToWords.convert(model.grandTotal)
        canvas.drawText("Amount In Words : $amountInWords", leftMargin + 6f, sumY, paint)

        // Notes & Reasons
        sumY += 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 7.5f
        val remarkText = when (model.noteType) {
            "SALE_CREDIT_NOTE" -> "Remarks / Policy: Medicine returned by chemist within mandatory 7-day billing window. Stock restored to inventory and retailer ledger credited."
            "SALE_DEBIT_NOTE" -> "Remarks / Policy: Price revision / adjustment debit note issued within 7-day billing cycle. Retailer outstanding updated."
            "PURCHASE_DEBIT_NOTE" -> "Remarks / Notes: Goods returned to supplier and credit adjusted against supplier ledger. Stock deducted from inventory."
            else -> "Remarks / Notes: Credit note recorded against supplier account. Ledger balance adjusted."
        }
        canvas.drawText(remarkText, leftMargin + 6f, sumY, paint)

        // 5. Signatory Footer
        val footerY = sumY + 22f
        canvas.drawText(COMPANY_BANK, leftMargin + 6f, footerY, paint)
        canvas.drawText(COMPANY_JURISDICTION, leftMargin + 6f, footerY + 11f, paint)

        // Party acknowledgement & Healthcare signatory
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 8.5f
        val partyAckTitle = if (model.partyType == "RETAILER" || model.noteType.startsWith("SALE")) "Retailer / Chemist Signature & Stamp" else "Supplier / Vendor Acknowledgement"
        canvas.drawText(partyAckTitle, colMid + 10f, footerY, paint)
        canvas.drawText("For $COMPANY_NAME", rightMargin - 150f, footerY, paint)

        paint.textSize = 7.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("(Signature & Stamp with Date)", colMid + 10f, footerY + 12f, paint)
        canvas.drawText("(Authorized Signatory)", rightMargin - 145f, footerY + 12f, paint)

        pdfDocument.finishPage(page)

        // Save to File
        val cacheDir = File(context.cacheDir, "credit_debit_notes")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val pdfFile = File(cacheDir, "${model.noteNo.replace("/", "_")}_note.pdf")
        try {
            val fos = FileOutputStream(pdfFile)
            pdfDocument.writeTo(fos)
            fos.close()
            pdfDocument.close()
            return pdfFile
        } catch (e: Exception) {
            e.printStackTrace()
            pdfDocument.close()
            return null
        }
    }

    fun shareUnifiedNoteToWhatsApp(
        context: Context,
        model: UnifiedNotePrintModel,
        phoneNumber: String? = null
    ) {
        val pdfFile = generateUnifiedNotePdf(context, model)
        val noteTitle = when (model.noteType) {
            "PURCHASE_DEBIT_NOTE" -> "PURCHASE DEBIT NOTE (SUPPLIER RETURN)"
            "PURCHASE_CREDIT_NOTE" -> "PURCHASE CREDIT NOTE (SUPPLIER CLAIM)"
            "SALE_CREDIT_NOTE" -> "SALE CREDIT NOTE (CUSTOMER RETURN - 7 DAYS)"
            "SALE_DEBIT_NOTE" -> "SALE DEBIT NOTE (CUSTOMER CHARGE)"
            else -> "CREDIT / DEBIT NOTE"
        }

        val shareText = buildString {
            appendLine("📄 *$noteTitle - $COMPANY_NAME*")
            appendLine("📝 *Note No:* ${model.noteNo}")
            appendLine("📅 *Date:* ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(model.date))}")
            val partyLabel = if (model.partyType == "RETAILER" || model.noteType.startsWith("SALE")) "Chemist/Retailer" else "Supplier"
            appendLine("🏢 *$partyLabel:* ${model.partyName}")
            appendLine("🧾 *Original Bill/Inv Ref:* ${model.originalBillNo}")
            val sdfOrig = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            appendLine("🗓️ *Original Bill Date:* ${sdfOrig.format(Date(model.originalBillDate))}")

            if (model.noteType.startsWith("SALE")) {
                if (model.isWithin7Days) {
                    appendLine("⏱️ *7-Day Return Compliance:* ✅ VERIFIED (Day ${model.daysSinceBillDate + 1} of 7)")
                } else {
                    appendLine("⏱️ *7-Day Policy Notice:* ⚠️ Issued on day ${model.daysSinceBillDate}")
                }
            }

            appendLine("─────────────────────")
            appendLine("*ITEMS DETAIL (WITH BATCH & EXPIRY):*")
            model.items.forEachIndexed { i, item ->
                appendLine("${i + 1}. *${item.name}*")
                appendLine("   📦 *Batch:* ${item.batch} | ⏳ *Exp:* ${item.expiry}")
                appendLine("   Qty: ${item.qty} | Rate: ₹${item.rate} | Amount: ₹${item.totalAmount}")
                if (item.reason.isNotBlank()) appendLine("   Reason: ${item.reason}")
            }
            appendLine("─────────────────────")
            appendLine("📊 *Taxable Amount:* ₹${String.format(Locale.US, "%.2f", model.taxableAmount)}")
            appendLine("➕ *Total GST:* ₹${String.format(Locale.US, "%.2f", model.cgstAmount + model.sgstAmount)}")
            appendLine("💰 *GRAND TOTAL ADJUSTED:* *₹${String.format(Locale.US, "%.2f", model.grandTotal)}*")
            appendLine("📝 *In Words:* ${NumberToWords.convert(model.grandTotal)}")
            appendLine("─────────────────────")
            appendLine("GSTIN: $COMPANY_GST | DL: $COMPANY_DL | Phone: $COMPANY_PHONE")
        }

        val rawPhone = (phoneNumber ?: model.partyPhone).trim()
        val cleanDigits = rawPhone.replace(Regex("[^0-9]"), "")
        val formattedPhone = when {
            cleanDigits.length == 10 -> "91$cleanDigits"
            cleanDigits.startsWith("91") && cleanDigits.length == 12 -> cleanDigits
            else -> cleanDigits
        }

        if (pdfFile != null && pdfFile.exists()) {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )

            val packagesToTry = listOf("com.whatsapp", "com.whatsapp.w4b")
            var launched = false

            for (pkg in packagesToTry) {
                try {
                    context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        setPackage(pkg)
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, shareText)
                        if (formattedPhone.isNotBlank()) {
                            putExtra("jid", "$formattedPhone@s.whatsapp.net")
                        }
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(sendIntent)
                    launched = true
                    break
                } catch (e: Exception) {
                    // Try next package
                }
            }

            if (!launched) {
                try {
                    val chooserIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, shareText)
                        putExtra(Intent.EXTRA_SUBJECT, "$noteTitle ${model.noteNo} - $COMPANY_NAME")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(Intent.createChooser(chooserIntent, "Share Note via").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    /**
     * Generates a clean A4 Landscape Expiry Audit & Risk Report PDF
     */
    fun generateExpiryAuditPdf(context: Context, report: ExpiryScanReport): File? {
        return try {
            val pageWidth = 842
            val pageHeight = 595
            val pdfDoc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page = pdfDoc.startPage(pageInfo)
            val canvas = page.canvas

            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                color = Color.DKGRAY
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }

            val leftMargin = 16f
            val rightMargin = pageWidth - 16f
            val topMargin = 16f

            // Outer Border
            strokePaint.strokeWidth = 1.5f
            strokePaint.color = Color.BLACK
            canvas.drawRect(leftMargin, topMargin, rightMargin, pageHeight - 16f, strokePaint)

            // Header Banner
            fillPaint.color = 0xFFD32F2F.toInt()
            canvas.drawRect(leftMargin + 1.5f, topMargin + 1.5f, rightMargin - 1.5f, topMargin + 28f, fillPaint)

            paint.color = Color.WHITE
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 12f
            canvas.drawText("M/S HEALTH CARE - PHARMACEUTICAL EXPIRY AUDIT & RISK REPORT", leftMargin + 12f, topMargin + 18f, paint)

            val dateStr = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date(report.scanTimestamp))
            paint.textSize = 8.5f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("Generated: $dateStr", rightMargin - 140f, topMargin + 18f, paint)

            // Business info
            paint.color = Color.BLACK
            paint.textSize = 8f
            canvas.drawText("Proprietor: $COMPANY_PROPRIETOR | GSTIN: $COMPANY_GST | DL: $COMPANY_DL | Phone: $COMPANY_PHONE", leftMargin + 12f, topMargin + 42f, paint)
            canvas.drawText("Address: $COMPANY_ADDRESS", leftMargin + 12f, topMargin + 54f, paint)

            canvas.drawLine(leftMargin, topMargin + 60f, rightMargin, topMargin + 60f, strokePaint)

            // KPI Summary Boxes
            val kpiTop = topMargin + 66f
            val kpiHeight = 36f
            val boxWidth = (rightMargin - leftMargin - 30f) / 4f

            // Box 1: Expired
            fillPaint.color = 0xFFFFEBEE.toInt()
            canvas.drawRoundRect(RectF(leftMargin + 6f, kpiTop, leftMargin + 6f + boxWidth, kpiTop + kpiHeight), 4f, 4f, fillPaint)
            paint.color = 0xFFC62828.toInt()
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 8f
            canvas.drawText("🚨 ALREADY EXPIRED", leftMargin + 12f, kpiTop + 13f, paint)
            paint.textSize = 14f
            canvas.drawText("${report.expiredCount} Batches", leftMargin + 12f, kpiTop + 29f, paint)

            // Box 2: Critical <= 30 Days
            fillPaint.color = 0xFFFFF3E0.toInt()
            val box2Left = leftMargin + 12f + boxWidth
            canvas.drawRoundRect(RectF(box2Left, kpiTop, box2Left + boxWidth, kpiTop + kpiHeight), 4f, 4f, fillPaint)
            paint.color = 0xFFE65100.toInt()
            paint.textSize = 8f
            canvas.drawText("⚠️ CRITICAL (≤ 30 DAYS)", box2Left + 6f, kpiTop + 13f, paint)
            paint.textSize = 14f
            canvas.drawText("${report.critical30Count} Batches", box2Left + 6f, kpiTop + 29f, paint)

            // Box 3: Total At Risk
            fillPaint.color = 0xFFE3F2FD.toInt()
            val box3Left = leftMargin + 18f + (boxWidth * 2)
            canvas.drawRoundRect(RectF(box3Left, kpiTop, box3Left + boxWidth, kpiTop + kpiHeight), 4f, 4f, fillPaint)
            paint.color = 0xFF1565C0.toInt()
            paint.textSize = 8f
            canvas.drawText("⏳ EXPIRING (31-90 DAYS)", box3Left + 6f, kpiTop + 13f, paint)
            paint.textSize = 14f
            canvas.drawText("${report.expiring60Count + report.expiring90Count} Batches", box3Left + 6f, kpiTop + 29f, paint)

            // Box 4: Capital Risk
            fillPaint.color = 0xFFFFCDD2.toInt()
            val box4Left = leftMargin + 24f + (boxWidth * 3)
            canvas.drawRoundRect(RectF(box4Left, kpiTop, box4Left + boxWidth, kpiTop + kpiHeight), 4f, 4f, fillPaint)
            paint.color = 0xFFB71C1C.toInt()
            paint.textSize = 8f
            canvas.drawText("💰 CAPITAL AT RISK", box4Left + 6f, kpiTop + 13f, paint)
            paint.textSize = 13f
            canvas.drawText("₹${String.format(Locale.US, "%.2f", report.totalPurchaseValueAtRisk)}", box4Left + 6f, kpiTop + 29f, paint)

            // Table Section
            val tableTop = kpiTop + kpiHeight + 10f
            val tableHeaderHeight = 16f

            fillPaint.color = 0xFFECEFF1.toInt()
            canvas.drawRect(leftMargin, tableTop, rightMargin, tableTop + tableHeaderHeight, fillPaint)
            strokePaint.strokeWidth = 1f
            strokePaint.color = Color.BLACK
            canvas.drawLine(leftMargin, tableTop + tableHeaderHeight, rightMargin, tableTop + tableHeaderHeight, strokePaint)

            val colX = floatArrayOf(
                leftMargin,          // 0: Sr
                leftMargin + 26f,    // 1: Medicine Name
                leftMargin + 250f,   // 2: MFG
                leftMargin + 320f,   // 3: Batch
                leftMargin + 390f,   // 4: Expiry
                leftMargin + 450f,   // 5: Days Left / Status
                leftMargin + 550f,   // 6: Stock Qty
                leftMargin + 610f,   // 7: Purchase Rate
                leftMargin + 680f,   // 8: Capital Risk
                rightMargin          // 9: End
            )

            val headers = arrayOf(
                "Sr.", "Medicine Description", "MFG", "Batch No", "Exp Date", "Urgency / Days Left", "Stock Qty", "Pur. Rate", "Capital Loss (₹)"
            )

            paint.color = Color.BLACK
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 7.5f
            for (i in headers.indices) {
                canvas.drawText(headers[i], colX[i] + 3f, tableTop + 11f, paint)
            }

            var rowY = tableTop + tableHeaderHeight + 12f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            paint.textSize = 7.2f

            val itemsToShow = report.alertItems.take(24)
            for (i in itemsToShow.indices) {
                val item = itemsToShow[i]
                val isExp = item.urgency == ExpiryUrgency.EXPIRED

                if (isExp) {
                    fillPaint.color = 0xFFFFF0F0.toInt()
                    canvas.drawRect(leftMargin + 0.5f, rowY - 9f, rightMargin - 0.5f, rowY + 3f, fillPaint)
                }

                paint.color = Color.BLACK
                canvas.drawText("${i + 1}", colX[0] + 3f, rowY, paint)
                canvas.drawText(item.medicine.name.take(34), colX[1] + 3f, rowY, paint)
                canvas.drawText(item.medicine.manufacturer.take(10).ifBlank { "GEN" }, colX[2] + 3f, rowY, paint)
                canvas.drawText(item.medicine.batch.take(10).ifBlank { "N/A" }, colX[3] + 3f, rowY, paint)
                canvas.drawText(item.medicine.expiry, colX[4] + 3f, rowY, paint)

                // Urgency text
                paint.color = if (isExp) 0xFFC62828.toInt() else if (item.urgency == ExpiryUrgency.CRITICAL_30) 0xFFE65100.toInt() else 0xFF1565C0.toInt()
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                val status = when (item.urgency) {
                    ExpiryUrgency.EXPIRED -> "EXPIRED (${Math.abs(item.daysRemaining)}d ago)"
                    ExpiryUrgency.CRITICAL_30 -> "Exp in ${item.daysRemaining} days"
                    ExpiryUrgency.EXPIRING_60 -> "Exp in ${item.daysRemaining} days"
                    ExpiryUrgency.EXPIRING_90 -> "Exp in ${item.daysRemaining} days"
                    ExpiryUrgency.SAFE -> "Safe (${item.daysRemaining}d)"
                }
                canvas.drawText(status, colX[5] + 3f, rowY, paint)

                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                paint.color = Color.BLACK
                canvas.drawText("${item.medicine.stockQty}", colX[6] + 3f, rowY, paint)
                canvas.drawText("₹${String.format(Locale.US, "%.2f", item.medicine.purchaseRate)}", colX[7] + 3f, rowY, paint)

                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.color = 0xFFB71C1C.toInt()
                canvas.drawText("₹${String.format(Locale.US, "%.2f", item.purchaseValueAtRisk)}", colX[8] + 3f, rowY, paint)
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

                rowY += 12f
            }

            // Bottom Footer
            val footerY = pageHeight - 32f
            strokePaint.strokeWidth = 1f
            canvas.drawLine(leftMargin, footerY, rightMargin, footerY, strokePaint)

            paint.color = Color.BLACK
            paint.textSize = 7.5f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("SUMMARY: Total Scanned: ${report.totalScannedCount} | Expired: ${report.expiredCount} | Near Expiry: ${report.totalAtRiskCount - report.expiredCount} | Total Risk: ₹${String.format(Locale.US, "%.2f", report.totalPurchaseValueAtRisk)}", leftMargin + 8f, footerY + 12f, paint)
            canvas.drawText("ACTION: Forward expired list to Company/Distributor for 100% Credit Note replacement.", leftMargin + 8f, footerY + 22f, paint)

            pdfDoc.finishPage(page)

            val dir = File(context.cacheDir, "expiry_reports")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "Expiry_Audit_Report_${System.currentTimeMillis()}.pdf")
            val outputStream = FileOutputStream(file)
            pdfDoc.writeTo(outputStream)
            outputStream.flush()
            outputStream.close()
            pdfDoc.close()

            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Downloads and saves the Expiry Audit PDF to the public Downloads folder
     */
    fun downloadAndSaveExpiryAuditPdf(context: Context, report: ExpiryScanReport, openImmediately: Boolean = true): File? {
        val tempPdf = generateExpiryAuditPdf(context, report) ?: return null
        return try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val appReportsDir = File(downloadsDir, "M_S_HEALTH_CARE_Expiry_Reports")
            if (!appReportsDir.exists()) {
                appReportsDir.mkdirs()
            }

            val fileName = "Expiry_Audit_Report_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.pdf"
            val destFile = File(appReportsDir, fileName)

            FileInputStream(tempPdf).use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }

            MediaScannerConnection.scanFile(
                context,
                arrayOf(destFile.absolutePath),
                arrayOf("application/pdf")
            ) { _, _ -> }

            Toast.makeText(context, "✅ Expiry Report downloaded to Downloads/M_S_HEALTH_CARE_Expiry_Reports/", Toast.LENGTH_LONG).show()

            if (openImmediately) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(intent)
                } catch (e: Exception) {
                    Toast.makeText(context, "PDF saved. No PDF viewer installed to open automatically.", Toast.LENGTH_SHORT).show()
                }
            }
            destFile
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Saved to cache: ${tempPdf.name}", Toast.LENGTH_SHORT).show()
            tempPdf
        }
    }
}
