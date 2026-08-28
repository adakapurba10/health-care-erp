package com.example.service.gst

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.gst.MonthlyGstReport
import com.example.util.PdfGenerator
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handles exporting GST Reports to:
 * 1. GST Offline Tool / GST Portal compatible JSON (`.json`)
 * 2. Formatted Multi-Sheet CSV Spreadsheets (`.csv`)
 * 3. CA Audit & Accounting Ready PDF Document (`.pdf`)
 * 4. Clipboard text copy
 */
object GstExportHelper {

    /**
     * Copies the official GSTR-1 JSON string to the Android clipboard.
     */
    fun copyGstr1JsonToClipboard(context: Context, report: MonthlyGstReport) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("GSTR1_${report.gstin}_${report.period.returnPeriodCode}", report.rawJsonString)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "✅ GSTR-1 JSON copied to Clipboard! Ready to paste into GST Portal / Tools.", Toast.LENGTH_LONG).show()
    }

    /**
     * Creates and shares the official GSTR-1 JSON file for upload to the GST Offline Tool or GST Portal.
     */
    fun exportAndShareGstr1Json(context: Context, report: MonthlyGstReport): File? {
        return try {
            val fileName = "GSTR1_${report.gstin}_${report.period.returnPeriodCode}.json"
            val reportsDir = File(context.cacheDir, "gst_reports").apply { mkdirs() }
            val jsonFile = File(reportsDir, fileName)

            FileOutputStream(jsonFile).use { fos ->
                fos.write(report.rawJsonString.toByteArray(Charsets.UTF_8))
            }

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                jsonFile
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "GSTR-1 JSON - ${report.companyName} (${report.period.monthName} ${report.period.year})")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Official GSTR-1 Offline Tool JSON for ${report.companyName}\n" +
                            "GSTIN: ${report.gstin}\n" +
                            "Period: ${report.period.monthName} ${report.period.year} (${report.period.returnPeriodCode})\n" +
                            "Total Taxable Sales: ₹${String.format(Locale.US, "%.2f", report.totalSalesTaxable)}\n" +
                            "Total Output Tax: ₹${String.format(Locale.US, "%.2f", report.totalSalesGst)}\n\n" +
                            "Directly import this file into the official GST Offline Tool (v3.x) or upload to GST Portal."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(Intent.createChooser(intent, "Share GSTR-1 JSON File via"))
            jsonFile
        } catch (e: Exception) {
            Toast.makeText(context, "Failed to export JSON: ${e.message}", Toast.LENGTH_LONG).show()
            null
        }
    }

    /**
     * Generates and shares a comprehensive CSV file with GSTR-1 (B2B, B2CS, HSN) and GSTR-3B tables.
     */
    fun exportAndShareGstCsv(context: Context, report: MonthlyGstReport): File? {
        return try {
            val fileName = "GST_Report_${report.period.returnPeriodCode}_${report.companyName.replace(" ", "_")}.csv"
            val reportsDir = File(context.cacheDir, "gst_reports").apply { mkdirs() }
            val csvFile = File(reportsDir, fileName)

            val sb = StringBuilder()

            // Header Section
            sb.appendLine("\"M/S HEALTH CARE - MONTHLY GST AUDIT & TAX RETURN REPORT\"")
            sb.appendLine("\"GSTIN:\",\"${report.gstin}\",\"Period:\",\"${report.period.monthName} ${report.period.year} (${report.period.returnPeriodCode})\",\"State:\",\"${report.stateCode}-${report.stateName}\"")
            sb.appendLine("\"Generated At:\",\"${SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.getDefault()).format(Date(report.generatedAt))}\",\"Data Source:\",\"${report.dataSource}\"")
            sb.appendLine()

            // Executive Summary
            sb.appendLine("\"=== EXECUTIVE GST RETURN SNAPSHOT ===\"")
            sb.appendLine("\"Category\",\"Count\",\"Taxable Value (₹)\",\"CGST (₹)\",\"SGST (₹)\",\"IGST (₹)\",\"Total Tax (₹)\",\"Grand Total (₹)\"")
            sb.appendLine("\"Outward Sales (GSTR-1)\",\"${report.totalSalesCount}\",\"${f(report.totalSalesTaxable)}\",\"${f(report.totalSalesCgst)}\",\"${f(report.totalSalesSgst)}\",\"${f(report.totalSalesIgst)}\",\"${f(report.totalSalesGst)}\",\"${f(report.totalSalesGrandTotal)}\"")
            sb.appendLine("\"Inward Purchases (ITC)\",\"${report.totalPurchaseCount}\",\"${f(report.totalPurchaseTaxable)}\",\"${f(report.totalPurchaseCgst)}\",\"${f(report.totalPurchaseSgst)}\",\"${f(report.totalPurchaseIgst)}\",\"${f(report.totalPurchaseGst)}\",\"${f(report.totalPurchaseGrandTotal)}\"")
            sb.appendLine("\"Purchase Returns (Reversal)\",\"${report.totalReturnCount}\",\"${f(report.totalReturnTaxable)}\",\"${f(report.totalReturnCgst)}\",\"${f(report.totalReturnSgst)}\",\"0.00\",\"${f(report.totalReturnCgst + report.totalReturnSgst)}\",\"${f(report.totalReturnGrandCredit)}\"")
            sb.appendLine("\"Net ITC Available\",\"-\",\"-\",\"${f(report.itcSummary.netItcCgst)}\",\"${f(report.itcSummary.netItcSgst)}\",\"${f(report.itcSummary.netItcIgst)}\",\"${f(report.itcSummary.totalNetItc)}\",\"-\"")
            sb.appendLine("\"Net Tax Payable (Cash)\",\"-\",\"-\",\"${f(report.taxPayment.netPayableCgst)}\",\"${f(report.taxPayment.netPayableSgst)}\",\"${f(report.taxPayment.netPayableIgst)}\",\"${f(report.taxPayment.totalNetPayableTax)}\",\"-\"")
            sb.appendLine()

            // GSTR-1 Section B2B
            sb.appendLine("\"=== GSTR-1 TABLE 4A: B2B INVOICES (REGISTERED BUYERS) ===\"")
            sb.appendLine("\"GSTIN of Receiver\",\"Receiver Name\",\"Invoice No\",\"Invoice Date\",\"Invoice Value\",\"Place of Supply\",\"Reverse Charge\",\"Taxable Value\",\"Rate (%)\",\"CGST (₹)\",\"SGST (₹)\",\"IGST (₹)\"")
            if (report.gstr1Payload.b2b.isEmpty()) {
                sb.appendLine("\"No B2B registered invoices in this period.\"")
            } else {
                report.gstr1Payload.b2b.forEach { group ->
                    group.inv.forEach { inv ->
                        inv.itms.forEach { itm ->
                            sb.appendLine("\"${group.ctin}\",\"${group.receiverName}\",\"${inv.inum}\",\"${inv.idt}\",\"${f(inv.valAmount)}\",\"${inv.pos}\",\"${inv.rchrg}\",\"${f(itm.itm_det.txval)}\",\"${itm.itm_det.rt}\",\"${f(itm.itm_det.camt)}\",\"${f(itm.itm_det.samt)}\",\"${f(itm.itm_det.iamt)}\"")
                        }
                    }
                }
            }
            sb.appendLine()

            // GSTR-1 Section B2CS
            sb.appendLine("\"=== GSTR-1 TABLE 7: B2CS (UNREGISTERED RETAIL CONSUMERS) ===\"")
            sb.appendLine("\"Type\",\"Place of Supply\",\"Rate (%)\",\"Taxable Value (₹)\",\"Cess (₹)\",\"CGST (₹)\",\"SGST (₹)\",\"IGST (₹)\"")
            if (report.gstr1Payload.b2cs.isEmpty()) {
                sb.appendLine("\"No B2CS transactions in this period.\"")
            } else {
                report.gstr1Payload.b2cs.forEach { b2cs ->
                    sb.appendLine("\"${b2cs.typ}\",\"${b2cs.pos}\",\"${b2cs.rt}\",\"${f(b2cs.txval)}\",\"${f(b2cs.csamt)}\",\"${f(b2cs.camt)}\",\"${f(b2cs.samt)}\",\"${f(b2cs.iamt)}\"")
                }
            }
            sb.appendLine()

            // GSTR-1 HSN Summary
            sb.appendLine("\"=== GSTR-1 TABLE 12: HSN SUMMARY OF OUTWARD SUPPLIES ===\"")
            sb.appendLine("\"HSN Code\",\"Description\",\"UQC\",\"Total Quantity\",\"Total Value (₹)\",\"Taxable Value (₹)\",\"Rate (%)\",\"CGST (₹)\",\"SGST (₹)\",\"IGST (₹)\"")
            report.gstr1Payload.hsn.data.forEach { hsn ->
                sb.appendLine("\"${hsn.hsn_sc}\",\"${hsn.desc}\",\"${hsn.uqc}\",\"${hsn.qty}\",\"${f(hsn.valAmount)}\",\"${f(hsn.txval)}\",\"${hsn.rt}\",\"${f(hsn.camt)}\",\"${f(hsn.samt)}\",\"${f(hsn.iamt)}\"")
            }
            sb.appendLine()

            // GSTR-3B Summary Table
            sb.appendLine("\"=== GSTR-3B SUMMARY & TAX COMPUTATION ===\"")
            sb.appendLine("\"Table\",\"Description\",\"Taxable Value (₹)\",\"Integrated Tax (₹)\",\"Central Tax (₹)\",\"State/UT Tax (₹)\",\"Cess (₹)\"")
            sb.appendLine("\"3.1(a)\",\"Outward taxable supplies (other than zero rated, nil rated)\",\"${f(report.outwardSupplies.taxableValue)}\",\"${f(report.outwardSupplies.igst)}\",\"${f(report.outwardSupplies.cgst)}\",\"${f(report.outwardSupplies.sgst)}\",\"${f(report.outwardSupplies.cess)}\"")
            sb.appendLine("\"4(A)(5)\",\"All other ITC (from Purchase Invoices)\",\"${f(report.itcSummary.purchaseTaxable)}\",\"${f(report.itcSummary.availableIgst)}\",\"${f(report.itcSummary.availableCgst)}\",\"${f(report.itcSummary.availableSgst)}\",\"0.00\"")
            sb.appendLine("\"4(B)(2)\",\"ITC Reversed (Purchase Returns / Debit Notes)\",\"${f(report.totalReturnTaxable)}\",\"0.00\",\"${f(report.itcSummary.reversedCgst)}\",\"${f(report.itcSummary.reversedSgst)}\",\"0.00\"")
            sb.appendLine("\"4(C)\",\"Net ITC Available (A - B)\",\"-\",\"${f(report.itcSummary.netItcIgst)}\",\"${f(report.itcSummary.netItcCgst)}\",\"${f(report.itcSummary.netItcSgst)}\",\"0.00\"")
            sb.appendLine("\"6.1\",\"Tax Paid through ITC (Set-off)\",\"-\",\"${f(report.taxPayment.itcSetoffIgst)}\",\"${f(report.taxPayment.itcSetoffCgst)}\",\"${f(report.taxPayment.itcSetoffSgst)}\",\"0.00\"")
            sb.appendLine("\"6.1\",\"Tax Payable in Cash\",\"-\",\"${f(report.taxPayment.netPayableIgst)}\",\"${f(report.taxPayment.netPayableCgst)}\",\"${f(report.taxPayment.netPayableSgst)}\",\"0.00\"")

            FileOutputStream(csvFile).use { fos ->
                fos.write(sb.toString().toByteArray(Charsets.UTF_8))
            }

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                csvFile
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "GST Tax Report CSV - ${report.companyName} (${report.period.monthName} ${report.period.year})")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Monthly GST Tax Audit & Returns CSV for ${report.companyName}\n" +
                            "Period: ${report.period.monthName} ${report.period.year}\n" +
                            "Includes GSTR-1 B2B, B2CS, HSN Table 12, and GSTR-3B Net Liability."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(Intent.createChooser(intent, "Share GST CSV Report via"))
            csvFile
        } catch (e: Exception) {
            Toast.makeText(context, "Failed to export CSV: ${e.message}", Toast.LENGTH_LONG).show()
            null
        }
    }

    /**
     * Generates a multi-page, CA & audit ready PDF document for accounting and taxation.
     */
    fun exportAndShareGstPdf(context: Context, report: MonthlyGstReport): File? {
        return try {
            val fileName = "GST_Audit_Report_${report.period.returnPeriodCode}_${report.companyName.replace(" ", "_")}.pdf"
            val reportsDir = File(context.cacheDir, "gst_reports").apply { mkdirs() }
            val pdfFile = File(reportsDir, fileName)

            val pdfDocument = PdfDocument()
            val pageWidth = 595 // Standard A4 points at 72dpi
            val pageHeight = 842
            var pageNumber = 1

            // Helper to start a new page
            var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            var page = pdfDocument.startPage(pageInfo)
            var canvas = page.canvas

            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = Color.rgb(200, 205, 215)
                strokeWidth = 1f
            }

            var y = 30f

            fun checkPageOverflow(requiredHeight: Float) {
                if (y + requiredHeight > pageHeight - 40f) {
                    // Draw page footer
                    paint.color = Color.GRAY
                    paint.textSize = 8f
                    paint.typeface = Typeface.DEFAULT
                    canvas.drawText("Page $pageNumber | ${report.companyName} | GSTIN: ${report.gstin} | Period: ${report.period.monthName} ${report.period.year}", 30f, pageHeight - 20f, paint)

                    pdfDocument.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    page = pdfDocument.startPage(pageInfo)
                    canvas = page.canvas
                    y = 35f
                }
            }

            // Draw Header
            paint.color = Color.rgb(18, 48, 86) // Deep Navy
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 15f
            canvas.drawText(report.companyName, 30f, y, paint)

            paint.color = Color.rgb(80, 90, 100)
            paint.typeface = Typeface.DEFAULT
            paint.textSize = 8f
            y += 13f
            canvas.drawText(PdfGenerator.COMPANY_ADDRESS_LINE1, 30f, y, paint)
            y += 11f
            canvas.drawText(PdfGenerator.COMPANY_ADDRESS_LINE2, 30f, y, paint)
            y += 11f
            canvas.drawText("DL: ${PdfGenerator.COMPANY_DL} | BCDA: ${PdfGenerator.COMPANY_BCDA} | Mobile: ${PdfGenerator.COMPANY_MOBILE}", 30f, y, paint)

            // Header Banner
            y += 14f
            paint.color = Color.rgb(235, 242, 250)
            val bannerRect = RectF(30f, y, pageWidth - 30f, y + 26f)
            canvas.drawRoundRect(bannerRect, 4f, 4f, paint)
            paint.color = Color.rgb(15, 60, 120)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 11f
            canvas.drawText("MONTHLY GST TAX RETURN & AUDIT REPORT (GSTR-1 & GSTR-3B)", 40f, y + 17f, paint)

            y += 34f
            // Period Info Box
            paint.color = Color.rgb(245, 247, 250)
            canvas.drawRoundRect(RectF(30f, y, pageWidth - 30f, y + 36f), 4f, 4f, paint)
            canvas.drawRoundRect(RectF(30f, y, pageWidth - 30f, y + 36f), 4f, 4f, strokePaint)

            paint.color = Color.DKGRAY
            paint.textSize = 8.5f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("GSTIN: ${report.gstin}", 40f, y + 14f, paint)
            canvas.drawText("Return Period: ${report.period.monthName} ${report.period.year} (${report.period.returnPeriodCode})", 180f, y + 14f, paint)
            canvas.drawText("Financial Year: ${report.period.financialYear}", 370f, y + 14f, paint)

            paint.typeface = Typeface.DEFAULT
            canvas.drawText("State: ${report.stateCode} - ${report.stateName}", 40f, y + 28f, paint)
            canvas.drawText("Generated: ${SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.getDefault()).format(Date(report.generatedAt))}", 180f, y + 28f, paint)
            canvas.drawText("Data Source: ${report.dataSource}", 370f, y + 28f, paint)

            y += 46f

            // Executive 4-Card Summary
            val cardW = (pageWidth - 60f - 15f) / 4f
            val cardH = 45f

            drawSummaryCard(canvas, 30f, y, cardW, cardH, "Total Sales (Gross)", "₹${f(report.totalSalesGrandTotal)}", "${report.totalSalesCount} Bills", Color.rgb(232, 245, 233), Color.rgb(46, 125, 50))
            drawSummaryCard(canvas, 30f + (cardW + 5f), y, cardW, cardH, "Output Tax (GST)", "₹${f(report.totalSalesGst)}", "CGST+SGST", Color.rgb(227, 242, 253), Color.rgb(21, 101, 192))
            drawSummaryCard(canvas, 30f + (cardW + 5f) * 2, y, cardW, cardH, "Eligible ITC", "₹${f(report.itcSummary.totalNetItc)}", "${report.totalPurchaseCount} Purchases", Color.rgb(255, 243, 224), Color.rgb(230, 81, 0))
            drawSummaryCard(canvas, 30f + (cardW + 5f) * 3, y, cardW, cardH, "Net Tax to Pay", "₹${f(report.taxPayment.totalNetPayableTax)}", "Cash Ledger", Color.rgb(253, 237, 237), Color.rgb(198, 40, 40))

            y += cardH + 15f

            // Section 1: GSTR-3B Tax Computation & Net Liability
            checkPageOverflow(140f)
            paint.color = Color.rgb(18, 48, 86)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 10f
            canvas.drawText("1. GSTR-3B TAX COMPUTATION & ITC RECONCILIATION SUMMARY", 30f, y, paint)
            y += 8f

            drawTableHeaders(canvas, y, listOf("Table", "Description", "Taxable (₹)", "CGST (₹)", "SGST (₹)", "IGST (₹)", "Total Tax (₹)"))
            y += 16f

            drawTableRow(canvas, y, listOf("3.1(a)", "Outward taxable supplies (Sales)", f(report.outwardSupplies.taxableValue), f(report.outwardSupplies.cgst), f(report.outwardSupplies.sgst), f(report.outwardSupplies.igst), f(report.outwardSupplies.totalTax)))
            y += 14f
            drawTableRow(canvas, y, listOf("4(A)(5)", "Eligible ITC (Purchases)", f(report.itcSummary.purchaseTaxable), f(report.itcSummary.availableCgst), f(report.itcSummary.availableSgst), f(report.itcSummary.availableIgst), f(report.itcSummary.availableCgst + report.itcSummary.availableSgst)))
            y += 14f
            drawTableRow(canvas, y, listOf("4(B)(2)", "ITC Reversed (Returns)", f(report.totalReturnTaxable), f(report.itcSummary.reversedCgst), f(report.itcSummary.reversedSgst), "0.00", f(report.itcSummary.reversedCgst + report.itcSummary.reversedSgst)))
            y += 14f
            drawTableRow(canvas, y, listOf("4(C)", "Net ITC Available (A - B)", "-", f(report.itcSummary.netItcCgst), f(report.itcSummary.netItcSgst), f(report.itcSummary.netItcIgst), f(report.itcSummary.totalNetItc)), isHighlight = true)
            y += 14f
            drawTableRow(canvas, y, listOf("6.1", "Tax Paid via ITC Set-off", "-", f(report.taxPayment.itcSetoffCgst), f(report.taxPayment.itcSetoffSgst), f(report.taxPayment.itcSetoffIgst), f(report.taxPayment.itcSetoffCgst + report.taxPayment.itcSetoffSgst)))
            y += 14f
            drawTableRow(canvas, y, listOf("6.1", "Net Tax Payable (Cash)", "-", f(report.taxPayment.netPayableCgst), f(report.taxPayment.netPayableSgst), f(report.taxPayment.netPayableIgst), f(report.taxPayment.totalNetPayableTax)), isDanger = true)

            y += 24f

            // Section 2: GSTR-1 Table 12 HSN Summary
            checkPageOverflow(120f)
            paint.color = Color.rgb(18, 48, 86)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 10f
            canvas.drawText("2. GSTR-1 TABLE 12: HSN SUMMARY OF OUTWARD SUPPLIES", 30f, y, paint)
            y += 8f

            drawHsnTableHeaders(canvas, y)
            y += 16f

            report.gstr1Payload.hsn.data.forEach { hsn ->
                checkPageOverflow(18f)
                drawHsnTableRow(canvas, y, hsn)
                y += 14f
            }

            y += 15f

            // Section 3: GSTR-1 B2B Invoices (if any)
            if (report.gstr1Payload.b2b.isNotEmpty()) {
                checkPageOverflow(100f)
                paint.color = Color.rgb(18, 48, 86)
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.textSize = 10f
                canvas.drawText("3. GSTR-1 TABLE 4A: B2B REGISTERED BUYER INVOICES (${report.b2bCount} Invoices)", 30f, y, paint)
                y += 8f

                drawB2bTableHeaders(canvas, y)
                y += 16f

                report.gstr1Payload.b2b.forEach { group ->
                    group.inv.forEach { inv ->
                        inv.itms.forEach { itm ->
                            checkPageOverflow(18f)
                            drawB2bTableRow(canvas, y, group.ctin, group.receiverName, inv.inum, inv.idt, inv.valAmount, itm.itm_det.txval, itm.itm_det.rt, itm.itm_det.camt, itm.itm_det.samt)
                            y += 14f
                        }
                    }
                }
                y += 15f
            }

            // Section 4: GSTR-1 Table 7 B2CS Summary
            checkPageOverflow(90f)
            paint.color = Color.rgb(18, 48, 86)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 10f
            canvas.drawText("4. GSTR-1 TABLE 7: B2CS UNREGISTERED RETAIL SALES SUMMARY", 30f, y, paint)
            y += 8f

            drawB2csTableHeaders(canvas, y)
            y += 16f

            report.gstr1Payload.b2cs.forEach { b2cs ->
                checkPageOverflow(18f)
                drawB2csTableRow(canvas, y, b2cs)
                y += 14f
            }

            y += 20f

            // Section 5: Document Issue Summary (Table 13)
            checkPageOverflow(70f)
            paint.color = Color.rgb(18, 48, 86)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 10f
            canvas.drawText("5. GSTR-1 TABLE 13: DOCUMENTS ISSUED DURING THE TAX PERIOD", 30f, y, paint)
            y += 14f

            val docRange = report.gstr1Payload.doc_issue.doc_det.firstOrNull()?.docs?.firstOrNull()
            paint.typeface = Typeface.DEFAULT
            paint.color = Color.DKGRAY
            paint.textSize = 8.5f
            val docText = if (docRange != null && docRange.totnum > 0) {
                "Tax Invoices for Outward Supply: Range ${docRange.from} to ${docRange.to} (Total: ${docRange.totnum}, Cancelled: 0, Net Issued: ${docRange.net_issue})"
            } else {
                "No tax invoices issued in this period."
            }
            canvas.drawText(docText, 35f, y, paint)

            y += 35f

            // CA / Tax Practitioner Certification Box
            checkPageOverflow(90f)
            paint.color = Color.rgb(245, 247, 250)
            canvas.drawRoundRect(RectF(30f, y, pageWidth - 30f, y + 65f), 4f, 4f, paint)
            canvas.drawRoundRect(RectF(30f, y, pageWidth - 30f, y + 65f), 4f, 4f, strokePaint)

            paint.color = Color.rgb(18, 48, 86)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 8.5f
            canvas.drawText("VERIFICATION & DECLARATION", 40f, y + 14f, paint)

            paint.color = Color.DKGRAY
            paint.typeface = Typeface.DEFAULT
            paint.textSize = 7.5f
            canvas.drawText("I hereby declare that the information given above is true and correct to the best of my knowledge and belief,", 40f, y + 26f, paint)
            canvas.drawText("and nothing has been concealed therefrom. Figures are compiled from electronic books of accounts and Firestore cloud DB.", 40f, y + 36f, paint)

            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("For M/S HEALTH CARE", 400f, y + 26f, paint)
            canvas.drawText("Authorised Signatory / Tax Practitioner", 380f, y + 54f, paint)

            // Final Page Footer
            paint.color = Color.GRAY
            paint.textSize = 8f
            paint.typeface = Typeface.DEFAULT
            canvas.drawText("Page $pageNumber | ${report.companyName} | GSTIN: ${report.gstin} | Period: ${report.period.monthName} ${report.period.year}", 30f, pageHeight - 20f, paint)

            pdfDocument.finishPage(page)

            FileOutputStream(pdfFile).use { fos ->
                pdfDocument.writeTo(fos)
            }
            pdfDocument.close()

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "GST Tax Return & Audit Report - ${report.companyName} (${report.period.monthName} ${report.period.year})")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Monthly GST Audit Report for ${report.companyName}\n" +
                            "GSTIN: ${report.gstin}\n" +
                            "Period: ${report.period.monthName} ${report.period.year}\n" +
                            "Total Sales: ₹${f(report.totalSalesGrandTotal)} | Net Tax to Pay: ₹${f(report.taxPayment.totalNetPayableTax)}"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(Intent.createChooser(intent, "Share GST Audit PDF via"))
            pdfFile
        } catch (e: Exception) {
            Toast.makeText(context, "Failed to export PDF: ${e.message}", Toast.LENGTH_LONG).show()
            null
        }
    }

    private fun drawSummaryCard(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        title: String,
        amount: String,
        subtext: String,
        bgColor: Int,
        textColor: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = bgColor
        canvas.drawRoundRect(RectF(x, y, x + w, y + h), 4f, 4f, paint)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = textColor.and(0x00FFFFFF).or(0x33000000)
            strokeWidth = 1f
        }
        canvas.drawRoundRect(RectF(x, y, x + w, y + h), 4f, 4f, border)

        paint.color = Color.DKGRAY
        paint.textSize = 7.5f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText(title, x + 6f, y + 12f, paint)

        paint.color = textColor
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(amount, x + 6f, y + 26f, paint)

        paint.color = Color.GRAY
        paint.textSize = 7f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText(subtext, x + 6f, y + 38f, paint)
    }

    private fun drawTableHeaders(canvas: Canvas, y: Float, headers: List<String>) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.rgb(230, 235, 245)
        canvas.drawRect(30f, y, 565f, y + 14f, paint)

        paint.color = Color.rgb(18, 48, 86)
        paint.textSize = 7.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        val xCols = listOf(35f, 75f, 240f, 310f, 375f, 440f, 500f)
        headers.forEachIndexed { i, h ->
            if (i < xCols.size) {
                canvas.drawText(h, xCols[i], y + 10f, paint)
            }
        }
    }

    private fun drawTableRow(canvas: Canvas, y: Float, values: List<String>, isHighlight: Boolean = false, isDanger: Boolean = false) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (isHighlight) {
            paint.color = Color.rgb(235, 247, 238)
            canvas.drawRect(30f, y - 2f, 565f, y + 11f, paint)
        } else if (isDanger) {
            paint.color = Color.rgb(254, 242, 242)
            canvas.drawRect(30f, y - 2f, 565f, y + 11f, paint)
        }

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(235, 238, 245)
            strokeWidth = 0.5f
        }
        canvas.drawLine(30f, y + 11f, 565f, y + 11f, stroke)

        paint.textSize = 7.5f
        paint.color = if (isDanger) Color.rgb(180, 20, 20) else if (isHighlight) Color.rgb(20, 100, 30) else Color.DKGRAY
        paint.typeface = if (isHighlight || isDanger) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT

        val xCols = listOf(35f, 75f, 240f, 310f, 375f, 440f, 500f)
        values.forEachIndexed { i, v ->
            if (i < xCols.size) {
                canvas.drawText(v, xCols[i], y + 8f, paint)
            }
        }
    }

    private fun drawHsnTableHeaders(canvas: Canvas, y: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.rgb(230, 235, 245)
        canvas.drawRect(30f, y, 565f, y + 14f, paint)

        paint.color = Color.rgb(18, 48, 86)
        paint.textSize = 7.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        val headers = listOf("HSN", "Description", "UQC", "Qty", "Total (₹)", "Taxable (₹)", "Rate", "CGST (₹)", "SGST (₹)")
        val xCols = listOf(35f, 75f, 215f, 245f, 280f, 345f, 410f, 450f, 510f)
        headers.forEachIndexed { i, h ->
            canvas.drawText(h, xCols[i], y + 10f, paint)
        }
    }

    private fun drawHsnTableRow(canvas: Canvas, y: Float, hsn: com.example.data.gst.Gstr1HsnItem) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(235, 238, 245)
            strokeWidth = 0.5f
        }
        canvas.drawLine(30f, y + 11f, 565f, y + 11f, stroke)

        paint.textSize = 7.5f
        paint.color = Color.DKGRAY
        paint.typeface = Typeface.DEFAULT

        val xCols = listOf(35f, 75f, 215f, 245f, 280f, 345f, 410f, 450f, 510f)
        val vals = listOf(
            hsn.hsn_sc,
            if (hsn.desc.length > 25) hsn.desc.substring(0, 23) + ".." else hsn.desc,
            hsn.uqc,
            hsn.qty.toString(),
            f(hsn.valAmount),
            f(hsn.txval),
            "${hsn.rt}%",
            f(hsn.camt),
            f(hsn.samt)
        )
        vals.forEachIndexed { i, v ->
            canvas.drawText(v, xCols[i], y + 8f, paint)
        }
    }

    private fun drawB2bTableHeaders(canvas: Canvas, y: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.rgb(230, 235, 245)
        canvas.drawRect(30f, y, 565f, y + 14f, paint)

        paint.color = Color.rgb(18, 48, 86)
        paint.textSize = 7.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        val headers = listOf("GSTIN Receiver", "Receiver Name", "Invoice No", "Date", "Value (₹)", "Taxable (₹)", "Rate", "CGST", "SGST")
        val xCols = listOf(35f, 130f, 235f, 295f, 345f, 395f, 455f, 485f, 525f)
        headers.forEachIndexed { i, h ->
            canvas.drawText(h, xCols[i], y + 10f, paint)
        }
    }

    private fun drawB2bTableRow(
        canvas: Canvas,
        y: Float,
        gstin: String,
        name: String,
        inum: String,
        idt: String,
        valAmt: Double,
        txval: Double,
        rate: Double,
        camt: Double,
        samt: Double
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(235, 238, 245)
            strokeWidth = 0.5f
        }
        canvas.drawLine(30f, y + 11f, 565f, y + 11f, stroke)

        paint.textSize = 7.5f
        paint.color = Color.DKGRAY
        paint.typeface = Typeface.DEFAULT

        val xCols = listOf(35f, 130f, 235f, 295f, 345f, 395f, 455f, 485f, 525f)
        val shortName = if (name.length > 18) name.substring(0, 16) + ".." else name
        val vals = listOf(gstin, shortName, inum, idt, f(valAmt), f(txval), "$rate%", f(camt), f(samt))
        vals.forEachIndexed { i, v ->
            canvas.drawText(v, xCols[i], y + 8f, paint)
        }
    }

    private fun drawB2csTableHeaders(canvas: Canvas, y: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.rgb(230, 235, 245)
        canvas.drawRect(30f, y, 565f, y + 14f, paint)

        paint.color = Color.rgb(18, 48, 86)
        paint.textSize = 7.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        val headers = listOf("Type", "Place of Supply", "Supply Type", "Rate (%)", "Taxable Value (₹)", "CGST (₹)", "SGST (₹)", "Total Tax (₹)")
        val xCols = listOf(35f, 85f, 175f, 245f, 305f, 385f, 445f, 505f)
        headers.forEachIndexed { i, h ->
            canvas.drawText(h, xCols[i], y + 10f, paint)
        }
    }

    private fun drawB2csTableRow(canvas: Canvas, y: Float, b2cs: com.example.data.gst.Gstr1B2CSEntry) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(235, 238, 245)
            strokeWidth = 0.5f
        }
        canvas.drawLine(30f, y + 11f, 565f, y + 11f, stroke)

        paint.textSize = 7.5f
        paint.color = Color.DKGRAY
        paint.typeface = Typeface.DEFAULT

        val xCols = listOf(35f, 85f, 175f, 245f, 305f, 385f, 445f, 505f)
        val totalTax = b2cs.camt + b2cs.samt + b2cs.iamt
        val vals = listOf(
            b2cs.typ,
            "${b2cs.pos}-West Bengal",
            b2cs.sply_ty,
            "${b2cs.rt}%",
            f(b2cs.txval),
            f(b2cs.camt),
            f(b2cs.samt),
            f(totalTax)
        )
        vals.forEachIndexed { i, v ->
            canvas.drawText(v, xCols[i], y + 8f, paint)
        }
    }

    private fun f(value: Double): String {
        return String.format(Locale.US, "%.2f", value)
    }
}
