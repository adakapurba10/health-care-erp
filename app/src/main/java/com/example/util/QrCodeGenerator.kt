package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object QrCodeGenerator {

    const val DEFAULT_UPI_VPA = "7435557693@indianbk"
    const val DEFAULT_PAYEE_NAME = "HEALTH CARE"

    /**
     * Generates a standard Indian UPI deep link URI string.
     */
    fun createUpiUri(
        vpa: String = DEFAULT_UPI_VPA,
        payeeName: String = DEFAULT_PAYEE_NAME,
        amount: Double? = null,
        transactionNote: String = "Medical Bill Payment",
        transactionRefId: String = ""
    ): String {
        val encodedName = URLEncoder.encode(payeeName, StandardCharsets.UTF_8.toString())
        val encodedNote = URLEncoder.encode(transactionNote, StandardCharsets.UTF_8.toString())
        
        val sb = StringBuilder("upi://pay?pa=$vpa&pn=$encodedName&cu=INR&tn=$encodedNote")
        if (amount != null && amount > 0) {
            sb.append("&am=${String.format(java.util.Locale.US, "%.2f", amount)}")
        }
        if (transactionRefId.isNotBlank()) {
            sb.append("&tr=${URLEncoder.encode(transactionRefId, StandardCharsets.UTF_8.toString())}")
        }
        return sb.toString()
    }

    /**
     * Encodes a string into an Android [Bitmap] QR Code.
     */
    fun generateQrBitmap(
        content: String,
        sizePx: Int = 512,
        darkColor: Int = Color.BLACK,
        lightColor: Int = Color.WHITE
    ): Bitmap? {
        if (content.isBlank()) return null
        return try {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
                EncodeHintType.MARGIN to 1
            )
            val bitMatrix = QRCodeWriter().encode(
                content,
                BarcodeFormat.QR_CODE,
                sizePx,
                sizePx,
                hints
            )
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix.get(x, y)) darkColor else lightColor
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Encodes content directly into a Jetpack Compose [ImageBitmap].
     */
    fun generateQrImageBitmap(
        content: String,
        sizePx: Int = 512
    ): ImageBitmap? {
        val bitmap = generateQrBitmap(content, sizePx) ?: return null
        return bitmap.asImageBitmap()
    }
}
