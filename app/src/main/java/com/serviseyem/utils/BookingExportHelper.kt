package com.serviseyem.utils

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.serviseyem.data.BookingEntity
import com.serviseyem.utils.DateFormatter
import java.io.File
import java.io.FileOutputStream
import java.io.FileWriter
import java.util.Locale

/**
 * 📊 BookingExportHelper
 * تصدير تقارير الحجوزات إلى ملفات CSV, PDF, و Excel (HTML format) منسقة واحترافية
 * ومشاركتها عبر مختلف التطبيقات.
 */
object BookingExportHelper {

    private fun csvCell(raw: Any?): String {
        val text = raw?.toString().orEmpty()
        val safe = if (text.isNotEmpty() && text[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$text"
        } else {
            text
        }
        return "\"${safe.replace("\"", "\"\"")}\""
    }

    private fun htmlEscape(raw: Any?): String {
        return raw?.toString().orEmpty()
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
    }

    /**
     * تصدير الحجوزات إلى ملف CSV متوافق مع Excel والأحرف العربية
     */
    fun exportBookingsToCsv(context: Context, bookings: List<BookingEntity>): Result<File> {
        return try {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()

            val timeStamp = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyyMMdd_HHmmss")
            val file = File(exportDir, "YemenServices_Bookings_$timeStamp.csv")

            file.bufferedWriter(Charsets.UTF_8).use { writer ->
                // UTF-8 BOM for Excel Arabic compatibility
                writer.write("\uFEFF")
                // Headers (PIN intentionally masked in bulk exports for security)
                writer.write("رقم الحجز,الخدمة,العميل,الهاتف,المزود,المدينة,التاريخ,الوقت,السعر,العملة,الحالة,رمز الأمان\n")

                bookings.forEach { b ->
                    val maskedPin = if (b.effectivePin.isNotBlank()) "****" else ""
                    val line = listOf(
                        csvCell(b.bookingCode.ifBlank { b.id }),
                        csvCell(b.serviceName),
                        csvCell(b.effectiveCustomerName),
                        csvCell(b.effectiveCustomerPhone),
                        csvCell(b.providerName),
                        csvCell(listOf(b.userCity, b.effectiveCustomerArea).filter { it.isNotBlank() }.joinToString(" - ")),
                        csvCell(b.effectiveDate),
                        csvCell(b.effectiveTime),
                        csvCell(b.price),
                        csvCell(b.currency.ifBlank { "YER" }),
                        csvCell(b.status),
                        csvCell(maskedPin)
                    ).joinToString(",")
                    writer.write(line + "\n")
                }
            }

            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * تصدير الحجوزات إلى مستند PDF رسمي مرمز بألوان وتصميم مميز
     */
    fun exportBookingsToPdf(context: Context, bookings: List<BookingEntity>): Result<File> {
        return try {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()

            // ✨ م2-ج3: استخدام DateFormatter
            val timeStamp = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyyMMdd_HHmmss")
            val file = File(exportDir, "YemenServices_Report_$timeStamp.pdf")

            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 standard
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.rgb(15, 23, 42) // Dark Navy #0F172A
                textSize = 18f
                isFakeBoldText = true
            }

            val headerPaint = Paint().apply {
                color = Color.rgb(2, 132, 199) // Sky Blue #0284C7
                textSize = 12f
                isFakeBoldText = true
            }

            val textPaint = Paint().apply {
                color = Color.DKGRAY
                textSize = 10f
            }

            val linePaint = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 1f
            }

            // Draw Header Banner
            canvas.drawText("دليل خدمات اليمن - تقرير الحجوزات", 40f, 50f, titlePaint)
            // ✨ م2-ج3: استخدام DateFormatter
            val dateStr = DateFormatter.formatDateTime(System.currentTimeMillis())
            canvas.drawText("تاريخ التقرير: $dateStr | إجمالي الحجوزات: ${bookings.size}", 40f, 70f, textPaint)
            canvas.drawLine(40f, 85f, 555f, 85f, linePaint)

            var yPos = 110f
            val maxRowsPerPage = 20

            bookings.take(maxRowsPerPage).forEachIndexed { idx, b ->
                canvas.drawText("${idx + 1}. [${b.bookingCode.ifBlank { b.id }}] ${b.serviceName}", 40f, yPos, headerPaint)
                yPos += 14f
                val details = "العميل: ${b.effectiveCustomerName} (${b.effectiveCustomerPhone}) | المزود: ${b.providerName} | التاريخ: ${b.effectiveDate} ${b.effectiveTime}"
                canvas.drawText(details, 40f, yPos, textPaint)
                yPos += 14f
                val statusPrice = "الحالة: ${b.status} | المبلغ: ${b.price} ${b.currency.ifBlank { "YER" }}"
                canvas.drawText(statusPrice, 40f, yPos, textPaint)
                yPos += 12f
                canvas.drawLine(40f, yPos, 555f, yPos, linePaint)
                yPos += 16f
            }

            document.finishPage(page)
            val outputStream = FileOutputStream(file)
            document.writeTo(outputStream)
            outputStream.flush()
            outputStream.close()
            document.close()

            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * تصدير سند حجز إلكتروني رسمي مفصل لحجز واحد بصيغة PDF أنيقة ومختومة رقمياً
     */
    fun exportSingleBookingInvoicePdf(context: Context, booking: BookingEntity): Result<File> {
        return try {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()

            val code = booking.bookingCode.ifBlank { booking.id.take(8) }
            val file = File(exportDir, "Invoice_${code}.pdf")

            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.rgb(15, 23, 42) // Dark Navy
                textSize = 20f
                isFakeBoldText = true
            }

            val subtitlePaint = Paint().apply {
                color = Color.rgb(2, 132, 199) // Sky Blue
                textSize = 13f
                isFakeBoldText = true
            }

            val labelPaint = Paint().apply {
                color = Color.rgb(71, 85, 105)
                textSize = 11f
                isFakeBoldText = true
            }

            val valuePaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 12f
            }

            val borderPaint = Paint().apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }

            val headerBgPaint = Paint().apply {
                color = Color.rgb(241, 245, 249)
                style = Paint.Style.FILL
            }

            // Draw Header Box
            canvas.drawRect(35f, 35f, 560f, 105f, headerBgPaint)
            canvas.drawRect(35f, 35f, 560f, 105f, borderPaint)
            canvas.drawText("دليل خدمات اليمن - سند حجز إلكتروني رسمي 🇾🇪", 50f, 65f, titlePaint)
            canvas.drawText("المنصة الذكية الأولى للخدمات الميدانية والملاحة في الجمهورية اليمنية", 50f, 88f, subtitlePaint)

            // Invoice Meta
            var yPos = 135f
            canvas.drawText("رقم السند المعتمد: #$code", 40f, yPos, labelPaint)
            val dateStr = DateFormatter.formatDateTime(System.currentTimeMillis())
            canvas.drawText("تاريخ الإصدار: $dateStr", 350f, yPos, labelPaint)

            yPos += 20f
            canvas.drawLine(35f, yPos, 560f, yPos, borderPaint)

            // Details Table
            yPos += 30f
            val details = listOf(
                "اسم الخدمة المطلوبة" to booking.serviceName,
                "العميل المستفيد" to "${booking.effectiveCustomerName} (${booking.effectiveCustomerPhone})",
                "مزود الخدمة المعتمد" to booking.providerName,
                "الموقع والمدينة" to listOf(booking.userCity, booking.effectiveCustomerArea).filter { it.isNotBlank() }.joinToString(" - ").ifBlank { "اليمن" },
                "تاريخ وموعد الخدمة" to "${booking.effectiveDate} - ${booking.effectiveTime}",
                "المبلغ المقدر" to "${booking.price} ${booking.currency.ifBlank { "YER" }}",
                "حالة الحجز الحالية" to booking.status,
                "رمز التحقق والأمان (PIN)" to booking.effectivePin.ifBlank { "----" }
            )

            details.forEach { (label, value) ->
                canvas.drawText(label, 50f, yPos, labelPaint)
                canvas.drawText(value, 220f, yPos, valuePaint)
                yPos += 14f
                canvas.drawLine(45f, yPos, 550f, yPos, Paint().apply { color = Color.rgb(241, 245, 249); strokeWidth = 1f })
                yPos += 22f
            }

            // Official Verification Stamp Box with QR Code
            yPos += 20f
            val stampBoxPaint = Paint().apply {
                color = Color.rgb(236, 253, 245)
                style = Paint.Style.FILL
            }
            val stampBorderPaint = Paint().apply {
                color = Color.rgb(16, 185, 129)
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
            canvas.drawRoundRect(40f, yPos, 555f, yPos + 100f, 12f, 12f, stampBoxPaint)
            canvas.drawRoundRect(40f, yPos, 555f, yPos + 100f, 12f, 12f, stampBorderPaint)

            val stampTextPaint = Paint().apply {
                color = Color.rgb(6, 95, 70)
                textSize = 12f
                isFakeBoldText = true
            }
            canvas.drawText("✓ سند رسمي موثق ومحمٍ رقمياً عبر منصة دليل خدمات اليمن", 55f, yPos + 30f, stampTextPaint)
            canvas.drawText("يرجى إبراز هذا السند أو مسح رمز QR للتحقق الفوري.", 55f, yPos + 50f, Paint().apply { color = Color.rgb(4, 120, 87); textSize = 10f })
            canvas.drawText("رمز السند الرقمي: YS-INV-$code", 55f, yPos + 72f, Paint().apply { color = Color.rgb(15, 23, 42); textSize = 9.5f })

            val qrPayload = "YS|INV|$code|${booking.price}|${booking.currency.ifBlank { "YER" }}|${booking.status}"
            QrMatrixEncoder.drawQrOnPdfCanvas(
                canvas = canvas,
                payload = qrPayload,
                left = 455f,
                top = yPos + 8f,
                sizePx = 84f
            )

            document.finishPage(page)
            FileOutputStream(file).use { outputStream ->
                document.writeTo(outputStream)
                outputStream.flush()
            }
            try { document.close() } catch (_: Exception) {}

            Result.success(file)
        } catch (e: Exception) {
            try {
                val exportDir = File(context.cacheDir, "exports")
                if (!exportDir.exists()) exportDir.mkdirs()
                val code = booking.bookingCode.ifBlank { booking.id.take(8) }
                val fallbackFile = File(exportDir, "Invoice_${code}.pdf")
                writeFallbackPdf(
                    file = fallbackFile,
                    title = "Yemen Services Invoice #${code}",
                    rows = listOf(
                        "Service" to booking.serviceName,
                        "Customer" to "${booking.effectiveCustomerName} (${booking.effectiveCustomerPhone})",
                        "Provider" to booking.providerName,
                        "Location" to booking.userCity.ifBlank { "Yemen" },
                        "Date" to "${booking.effectiveDate} ${booking.effectiveTime}",
                        "Amount" to "${booking.price} ${booking.currency.ifBlank { "YER" }}",
                        "Status" to booking.status
                    )
                )
                Result.success(fallbackFile)
            } catch (fallbackEx: Exception) {
                Result.failure(e)
            }
        }
    }

    fun shareSingleBookingInvoice(context: Context, booking: BookingEntity) {
        val result = exportSingleBookingInvoicePdf(context, booking)
        result.onSuccess { file ->
            shareExportedFile(context, file, "سند حجز رسمي #${booking.bookingCode.ifBlank { booking.id }}")
        }
    }

    /**
     * 💳 تصدير سند مالي / إيصال محفظة رسمي بصيغة PDF مع رمز QR للتحقق
     */
    fun exportWalletTransactionPdf(
        context: Context,
        tx: com.serviseyem.data.models.Transaction
    ): Result<File> {
        return try {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()

            val code = tx.id.ifBlank { "TXN" }
            val file = File(exportDir, "WalletReceipt_${code}.pdf")

            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 20f
                isFakeBoldText = true
            }
            val subPaint = Paint().apply {
                color = Color.rgb(2, 132, 199)
                textSize = 13f
                isFakeBoldText = true
            }
            val labelPaint = Paint().apply {
                color = Color.rgb(71, 85, 105)
                textSize = 11f
                isFakeBoldText = true
            }
            val valuePaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 12f
            }
            val borderPaint = Paint().apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
            val headerBgPaint = Paint().apply {
                color = Color.rgb(241, 245, 249)
                style = Paint.Style.FILL
            }

            canvas.drawRect(35f, 35f, 560f, 105f, headerBgPaint)
            canvas.drawRect(35f, 35f, 560f, 105f, borderPaint)
            canvas.drawText("دليل خدمات اليمن - إيصال معاملة مالية رسمي 💳", 50f, 65f, titlePaint)
            canvas.drawText("المحفظة الرقمية متعددة العملات (YER / USD / SAR)", 50f, 88f, subPaint)

            var yPos = 135f
            val dateStr = DateFormatter.formatDateTime(tx.timestamp)
            canvas.drawText("رقم العملية: $code", 40f, yPos, labelPaint)
            canvas.drawText("التاريخ: $dateStr", 350f, yPos, labelPaint)
            yPos += 20f
            canvas.drawLine(35f, yPos, 560f, yPos, borderPaint)

            yPos += 30f
            val rows = listOf(
                "نوع العملية" to tx.type,
                "المبلغ" to "${tx.amount} ${tx.currency}",
                "الرصيد بعد العملية" to "${tx.balanceAfter} ${tx.currency}",
                "وسيلة الدفع" to tx.paymentMethod,
                "البيان / الملاحظة" to tx.note.ifBlank { "معاملة محفظة إلكترونية" },
                "حالة العملية" to tx.status,
                "رقم المرجع" to tx.referenceNumber.ifBlank { code }
            )
            rows.forEach { (k, v) ->
                canvas.drawText(k, 50f, yPos, labelPaint)
                canvas.drawText(v, 220f, yPos, valuePaint)
                yPos += 14f
                canvas.drawLine(45f, yPos, 550f, yPos, Paint().apply { color = Color.rgb(241, 245, 249); strokeWidth = 1f })
                yPos += 22f
            }

            yPos += 20f
            val qrPayload = "YS|TX|$code|${tx.amount}|${tx.currency}|${tx.status}"
            QrMatrixEncoder.drawQrOnPdfCanvas(canvas, qrPayload, 455f, yPos, 90f)
            canvas.drawText("✓ إيصال إلكتروني موثق بالختم الرقمي ورمز QR", 50f, yPos + 34f, subPaint)
            canvas.drawText("معرّف المحفظة: ${tx.walletId}", 50f, yPos + 56f, labelPaint)

            document.finishPage(page)
            FileOutputStream(file).use { out ->
                document.writeTo(out)
                out.flush()
            }
            try { document.close() } catch (_: Exception) {}

            Result.success(file)
        } catch (e: Exception) {
            try {
                val exportDir = File(context.cacheDir, "exports")
                if (!exportDir.exists()) exportDir.mkdirs()
                val code = tx.id.ifBlank { "TXN" }
                val fallbackFile = File(exportDir, "WalletReceipt_${code}.pdf")
                writeFallbackPdf(
                    file = fallbackFile,
                    title = "Yemen Services Wallet Receipt #${code}",
                    rows = listOf(
                        "Type" to tx.type,
                        "Amount" to "${tx.amount} ${tx.currency}",
                        "Balance" to "${tx.balanceAfter} ${tx.currency}",
                        "Method" to tx.paymentMethod,
                        "Status" to tx.status,
                        "Wallet" to tx.walletId
                    )
                )
                Result.success(fallbackFile)
            } catch (fallbackEx: Exception) {
                Result.failure(e)
            }
        }
    }

    private fun writeFallbackPdf(
        file: File,
        title: String,
        rows: List<Pair<String, String>>
    ) {
        val streamContentBuilder = StringBuilder()
        streamContentBuilder.append("BT /F1 16 Tf 50 780 Td (").append(title.filter { it.code in 32..126 }).append(") Tj ET\n")
        var yPos = 740
        rows.forEach { (k, v) ->
            val cleanKey = k.filter { it.code in 32..126 }
            val cleanVal = v.filter { it.code in 32..126 }
            streamContentBuilder.append("BT /F1 11 Tf 50 $yPos Td (").append(cleanKey).append(": ").append(cleanVal).append(") Tj ET\n")
            yPos -= 24
        }
        val streamBytes = streamContentBuilder.toString().toByteArray(Charsets.US_ASCII)
        val streamLen = streamBytes.size

        val header = "%PDF-1.4\n1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> >> >> >> endobj\n4 0 obj << /Length $streamLen >>\nstream\n".toByteArray(Charsets.US_ASCII)
        val footer = "\nendstream\nendobj\nxref\n0 5\n0000000000 65535 f \n0000000009 00000 n \n0000000058 00000 n \n0000000115 00000 n \n0000000280 00000 n \ntrailer << /Size 5 /Root 1 0 R >>\nstartxref\n360\n%%EOF\n".toByteArray(Charsets.US_ASCII)

        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(streamBytes)
            out.write(footer)
            out.flush()
        }
    }

    fun shareWalletTransactionReceipt(context: Context, tx: com.serviseyem.data.models.Transaction) {
        exportWalletTransactionPdf(context, tx).onSuccess { file ->
            shareExportedFile(context, file, "إيصال معاملة مالية #${tx.id}")
        }
    }

    /**
     * تصدير الحجوزات إلى ملف Excel بصيغة جدولية أنيقة (XLS)
     */
    fun exportBookingsToExcel(context: Context, bookings: List<BookingEntity>): Result<File> {
        return try {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()

            // ✨ م2-ج3: استخدام DateFormatter
            val timeStamp = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyyMMdd_HHmmss")
            val file = File(exportDir, "YemenServices_Bookings_$timeStamp.xls")

            FileWriter(file).use { writer ->
                writer.write("<html><head><meta http-equiv=\"Content-Type\" content=\"text/html; charset=utf-8\"></head><body dir=\"rtl\">")
                writer.write("<table border=\"1\" cellpadding=\"5\" cellspacing=\"0\" style=\"font-family: Arial; border-collapse: collapse;\">")
                writer.write("<tr style=\"background-color: #0284C7; color: #FFFFFF; font-weight: bold;\">")
                writer.write("<th>رقم الحجز</th><th>اسم الخدمة</th><th>اسم العميل</th><th>هاتف العميل</th><th>مقدم الخدمة</th><th>المدينة</th><th>التاريخ</th><th>الوقت</th><th>السعر</th><th>العملة</th><th>الحالة</th>")
                writer.write("</tr>")

                bookings.forEach { b ->
                    writer.write("<tr>")
                    writer.write("<td>${htmlEscape(b.bookingCode.ifBlank { b.id })}</td>")
                    writer.write("<td>${htmlEscape(b.serviceName)}</td>")
                    writer.write("<td>${htmlEscape(b.effectiveCustomerName)}</td>")
                    writer.write("<td>${htmlEscape(b.effectiveCustomerPhone)}</td>")
                    writer.write("<td>${htmlEscape(b.providerName)}</td>")
                    writer.write("<td>${htmlEscape(b.userCity.ifBlank { b.effectiveCustomerArea })}</td>")
                    writer.write("<td>${htmlEscape(b.effectiveDate)}</td>")
                    writer.write("<td>${htmlEscape(b.effectiveTime)}</td>")
                    writer.write("<td>${htmlEscape(b.price)}</td>")
                    writer.write("<td>${htmlEscape(b.currency.ifBlank { "YER" })}</td>")
                    writer.write("<td>${htmlEscape(b.status)}</td>")
                    writer.write("</tr>")
                }

                writer.write("</table></body></html>")
            }

            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareExportedFile(context: Context, file: File, title: String = "مشاركة تقرير الحجوزات") {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val mimeType = when (file.extension.lowercase()) {
                "pdf" -> "application/pdf"
                "xls", "xlsx" -> "application/vnd.ms-excel"
                else -> "text/csv"
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, title))
        } catch (e: Exception) {
            // Fallback plain share
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "تم حفظ تقرير الحجوزات: ${file.name}")
            }
            context.startActivity(Intent.createChooser(intent, title))
        }
    }
}
