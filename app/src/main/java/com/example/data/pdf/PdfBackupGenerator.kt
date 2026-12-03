package com.example.data.pdf

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.filter.ChatGroup
import com.example.data.model.CommunicationRecord
import com.example.data.model.PdfBackupRecord
import com.example.data.model.RecordCategory
import com.example.data.model.RecordDirection
import com.example.util.PersianFormatter
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import java.io.File
import java.io.FileOutputStream

object PdfBackupGenerator {

    // A4 dimensions in PostScript points (72 dpi)
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 30f
    private const val MARGIN_TOP = 30f
    private const val MARGIN_BOTTOM = 42f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_H * 2) // 535f
    private const val FIRST_PAGE_BANNER_AND_STATS_HEIGHT = 142f
    private const val TABLE_HEADER_HEIGHT = 28f

    // RTL Table column widths (Right-to-Left summing to 535f)
    private const val COL_INDEX_W = 34f
    private const val COL_CONTACT_W = 126f
    private const val COL_STATUS_W = 78f
    private const val COL_DATE_W = 92f
    private const val COL_DETAIL_W = 205f
    private const val CELL_PAD_H = 6f
    private const val CELL_PAD_V = 7f

    private data class PreparedTableRow(
        val rowNumber: Int,
        val record: CommunicationRecord,
        val indexLayout: StaticLayout,
        val contactLayout: StaticLayout,
        val statusLayout: StaticLayout,
        val dateLayout: StaticLayout,
        val detailLayout: StaticLayout,
        val rowHeight: Float
    )

    fun buildStructuredFileName(
        backupsDir: File,
        baseFileName: String,
        contactName: String,
        phoneNumber: String
    ): String {
        val safeBase = sanitizeFilenameSegment(baseFileName).ifBlank { "Backup" }
        val safeContact = sanitizeFilenameSegment(contactName).ifBlank { "مخاطب ناشناس" }
        val safePhone = sanitizeFilenameSegment(PersianFormatter.toEnglishDigits(phoneNumber))
            .ifBlank { "بدون شماره" }

        val stem = "$safeBase - $safeContact - $safePhone"
        var candidate = "$stem.pdf"
        var counter = 2
        while (File(backupsDir, candidate).exists()) {
            candidate = "$stem ($counter).pdf"
            counter++
        }
        return candidate
    }

    suspend fun generatePdf(
        context: Context,
        records: List<CommunicationRecord>,
        dateRangeLabel: String,
        contactFilterLabel: String,
        contactNameForFile: String = "همه مخاطبین",
        phoneNumberForFile: String = "همه شماره‌ها",
        baseFileName: String = "SMS_PDF_Backup",
        customTitle: String = "گزارش جدولی سوابق پیامک و تماس",
        onProgress: (suspend (processed: Int, total: Int, percent: Int) -> Unit)? = null
    ): PdfBackupRecord {
        val now = System.currentTimeMillis()
        val backupsDir = File(context.filesDir, "backups").apply { mkdirs() }
        val fileName = buildStructuredFileName(
            backupsDir = backupsDir,
            baseFileName = baseFileName,
            contactName = contactNameForFile,
            phoneNumber = phoneNumberForFile
        )
        val outFile = File(backupsDir, fileName)

        val typeface = ResourcesCompat.getFont(context, R.font.vazirmatn) ?: Typeface.DEFAULT
        val boldTypeface = Typeface.create(typeface, Typeface.BOLD)

        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#08514A") }
        val statsBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E8F5F2") }
        val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0D6B62") }
        val rowEvenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFFFFF") }
        val rowOddPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5FAF9") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C8DAD6")
            style = Paint.Style.STROKE
            strokeWidth = 0.85f
        }
        val headerGridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#358F86")
            style = Paint.Style.STROKE
            strokeWidth = 0.85f
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D5E3E0")
            strokeWidth = 0.8f
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = boldTypeface
            textSize = 15.5f
            color = Color.WHITE
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 9.8f
            color = Color.parseColor("#D6F2ED")
        }
        val statLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 9.2f
            color = Color.parseColor("#395753")
        }
        val statValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = boldTypeface
            textSize = 12f
            color = Color.parseColor("#08514A")
        }
        val thPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = boldTypeface
            textSize = 9.2f
            color = Color.WHITE
        }
        val cellIndexPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = boldTypeface
            textSize = 8.8f
            color = Color.parseColor("#3C5652")
        }
        val cellContactPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = boldTypeface
            textSize = 9.2f
            color = Color.parseColor("#11211F")
        }
        val cellDatePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 8.6f
            color = Color.parseColor("#2A423E")
        }
        val cellBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 9.2f
            color = Color.parseColor("#1A2E2B")
        }
        val cellStatusPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = boldTypeface
            textSize = 8.6f
            color = Color.parseColor("#0A6B62")
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 8.5f
            color = Color.parseColor("#657D79")
        }

        val smsCount = records.count { it.category == RecordCategory.SMS }
        val callCount = records.count { it.category == RecordCategory.CALL }
        val uniqueContacts = records.mapNotNull {
            it.normalizedNumber.takeIf { num -> num.isNotBlank() } ?: it.contactName.takeIf { n -> n.isNotBlank() }
        }.distinct().size

        val totalRecords = records.size.coerceAtLeast(1)
        val preparedRows = ArrayList<PreparedTableRow>(records.size)

        records.forEachIndexed { idx, record ->
            currentCoroutineContext().ensureActive()
            val contactDisplay = record.contactName.ifBlank { "مخاطب ناشناس" }
            val phoneDisplay = record.phoneNumber.ifBlank { "بدون شماره" }
            val contactText = "$contactDisplay\n$phoneDisplay"
            val exactDateText = PersianFormatter.formatJalaliDateTimeExact(record.timestampMillis)
            val statusText = when (record.category) {
                RecordCategory.SMS -> if (record.direction == RecordDirection.OUTGOING) "پیامک ارسالی" else "پیامک دریافتی"
                RecordCategory.CALL -> when (record.direction) {
                    RecordDirection.INCOMING -> "تماس ورودی"
                    RecordDirection.OUTGOING -> "تماس خروجی"
                    RecordDirection.MISSED -> "تماس بی‌پاسخ"
                }
            }
            val detailText = when (record.category) {
                RecordCategory.SMS -> record.body.ifBlank { "(پیام بدون متن)" }
                RecordCategory.CALL -> buildString {
                    append("مدت: ${PersianFormatter.formatDuration(record.durationSeconds)}")
                    if (record.body.isNotBlank()) {
                        append("\nیادداشت: ${record.body}")
                    }
                }
            }

            val indexLayout = buildCenteredLayout(
                PersianFormatter.formatNumber(idx + 1),
                cellIndexPaint,
                (COL_INDEX_W - 6f).toInt()
            )
            val contactLayout = buildRtlLayout(
                contactText,
                cellContactPaint,
                (COL_CONTACT_W - CELL_PAD_H * 2).toInt()
            )
            val statusLayout = buildCenteredLayout(
                statusText,
                TextPaint(cellStatusPaint).apply { color = statusColor(record) },
                (COL_STATUS_W - 6f).toInt()
            )
            val dateLayout = buildCenteredLayout(
                exactDateText,
                cellDatePaint,
                (COL_DATE_W - 6f).toInt()
            )
            val detailLayout = buildRtlLayout(
                detailText,
                cellBodyPaint,
                (COL_DETAIL_W - CELL_PAD_H * 2).toInt()
            )

            val maxContentHeight = maxOf(
                indexLayout.height,
                contactLayout.height,
                statusLayout.height,
                dateLayout.height,
                detailLayout.height
            )
            val rowHeight = (maxContentHeight + CELL_PAD_V * 2).coerceAtLeast(32f)

            preparedRows.add(
                PreparedTableRow(
                    rowNumber = idx + 1,
                    record = record,
                    indexLayout = indexLayout,
                    contactLayout = contactLayout,
                    statusLayout = statusLayout,
                    dateLayout = dateLayout,
                    detailLayout = detailLayout,
                    rowHeight = rowHeight
                )
            )
            if (onProgress != null && ((idx + 1) % 5 == 0 || idx + 1 == records.size)) {
                val pct = (((idx + 1).toFloat() / totalRecords) * 50f).toInt().coerceIn(1, 50)
                onProgress(idx + 1, totalRecords, pct)
                yield()
            }
        }

        val pageBuckets = mutableListOf<List<PreparedTableRow>>()
        if (preparedRows.isEmpty()) {
            pageBuckets.add(emptyList())
        } else {
            var currentRows = mutableListOf<PreparedTableRow>()
            var simulatedY = MARGIN_TOP + FIRST_PAGE_BANNER_AND_STATS_HEIGHT + TABLE_HEADER_HEIGHT
            for (row in preparedRows) {
                if (currentRows.isNotEmpty() && simulatedY + row.rowHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                    pageBuckets.add(currentRows)
                    currentRows = mutableListOf()
                    simulatedY = MARGIN_TOP + TABLE_HEADER_HEIGHT
                }
                currentRows.add(row)
                simulatedY += row.rowHeight
            }
            if (currentRows.isNotEmpty()) {
                pageBuckets.add(currentRows)
            }
        }

        val totalPages = pageBuckets.size
        val pdfDocument = PdfDocument()

        val tableRight = PAGE_WIDTH - MARGIN_H
        val colIndexLeft = tableRight - COL_INDEX_W
        val colContactLeft = colIndexLeft - COL_CONTACT_W
        val colStatusLeft = colContactLeft - COL_STATUS_W
        val colDateLeft = colStatusLeft - COL_DATE_W
        val colDetailLeft = MARGIN_H

        var renderedRowsCount = 0
        pageBuckets.forEachIndexed { pageIdx, rowsOnPage ->
            currentCoroutineContext().ensureActive()
            val pageNumber = pageIdx + 1
            val page = pdfDocument.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            val canvas = page.canvas
            var y = MARGIN_TOP

            if (pageNumber == 1) {
                val bannerRect = RectF(MARGIN_H, y, tableRight, y + 76f)
                canvas.drawRoundRect(bannerRect, 10f, 10f, bannerPaint)

                drawRtlText(
                    canvas,
                    customTitle,
                    titlePaint,
                    CONTENT_WIDTH - 24f,
                    MARGIN_H + 12f,
                    y + 11f
                )
                drawRtlText(
                    canvas,
                    "تاریخ تهیه گزارش: ${PersianFormatter.formatJalaliDateTime(now)}   |   مخاطب: $contactFilterLabel",
                    subtitlePaint,
                    CONTENT_WIDTH - 24f,
                    MARGIN_H + 12f,
                    y + 36f
                )
                drawRtlText(
                    canvas,
                    "بازه زمانی (تقویم خورشیدی): $dateRangeLabel",
                    subtitlePaint,
                    CONTENT_WIDTH - 24f,
                    MARGIN_H + 12f,
                    y + 52f
                )
                y += 86f

                val statsRect = RectF(MARGIN_H, y, tableRight, y + 44f)
                canvas.drawRoundRect(statsRect, 8f, 8f, statsBgPaint)
                val statColW = CONTENT_WIDTH / 4f
                val stats = listOf(
                    "کل ارتباطات" to PersianFormatter.formatNumber(records.size),
                    "پیامک‌ها" to PersianFormatter.formatNumber(smsCount),
                    "تماس‌ها" to PersianFormatter.formatNumber(callCount),
                    "مخاطبین" to PersianFormatter.formatNumber(uniqueContacts)
                )
                stats.forEachIndexed { idx, (label, value) ->
                    val colLeft = tableRight - ((idx + 1) * statColW)
                    drawCenteredText(canvas, value, statValuePaint, statColW, colLeft, y + 6f)
                    drawCenteredText(canvas, label, statLabelPaint, statColW, colLeft, y + 24f)
                }
                y += 56f
            }

            val headerRect = RectF(MARGIN_H, y, tableRight, y + TABLE_HEADER_HEIGHT)
            canvas.drawRect(headerRect, tableHeaderPaint)
            canvas.drawRect(headerRect, headerGridPaint)

            drawLayoutAt(canvas, buildCenteredLayout("ردیف", thPaint, (COL_INDEX_W - 4f).toInt()), colIndexLeft + 2f, y + 8f)
            drawLayoutAt(canvas, buildCenteredLayout("نام مخاطب و شماره", thPaint, (COL_CONTACT_W - 8f).toInt()), colContactLeft + 4f, y + 8f)
            drawLayoutAt(canvas, buildCenteredLayout("نوع / وضعیت", thPaint, (COL_STATUS_W - 6f).toInt()), colStatusLeft + 3f, y + 8f)
            drawLayoutAt(canvas, buildCenteredLayout("تاریخ و ساعت دقیق", thPaint, (COL_DATE_W - 6f).toInt()), colDateLeft + 3f, y + 8f)
            drawLayoutAt(canvas, buildCenteredLayout("متن پیام / شرح تماس", thPaint, (COL_DETAIL_W - 8f).toInt()), colDetailLeft + 4f, y + 8f)

            listOf(colIndexLeft, colContactLeft, colStatusLeft, colDateLeft).forEach { vx ->
                canvas.drawLine(vx, y, vx, y + TABLE_HEADER_HEIGHT, headerGridPaint)
            }
            y += TABLE_HEADER_HEIGHT

            if (rowsOnPage.isEmpty()) {
                val emptyRect = RectF(MARGIN_H, y, tableRight, y + 48f)
                canvas.drawRect(emptyRect, rowEvenPaint)
                canvas.drawRect(emptyRect, borderPaint)
                drawCenteredText(canvas, "هیچ سابقه‌ای در این بازه زمانی یافت نشد.", cellBodyPaint, CONTENT_WIDTH - 16f, MARGIN_H + 8f, y + 16f)
            } else {
                for (row in rowsOnPage) {
                    val rowBottom = y + row.rowHeight
                    val rowRect = RectF(MARGIN_H, y, tableRight, rowBottom)
                    canvas.drawRect(rowRect, if (row.rowNumber % 2 == 1) rowEvenPaint else rowOddPaint)
                    canvas.drawRect(rowRect, borderPaint)

                    listOf(colIndexLeft, colContactLeft, colStatusLeft, colDateLeft).forEach { vx ->
                        canvas.drawLine(vx, y, vx, rowBottom, borderPaint)
                    }

                    drawLayoutAt(canvas, row.indexLayout, colIndexLeft + 3f, y + (row.rowHeight - row.indexLayout.height) / 2f)
                    drawLayoutAt(canvas, row.contactLayout, colContactLeft + CELL_PAD_H, y + CELL_PAD_V)
                    drawLayoutAt(canvas, row.statusLayout, colStatusLeft + 3f, y + (row.rowHeight - row.statusLayout.height) / 2f)
                    drawLayoutAt(canvas, row.dateLayout, colDateLeft + 3f, y + (row.rowHeight - row.dateLayout.height) / 2f)
                    drawLayoutAt(canvas, row.detailLayout, colDetailLeft + CELL_PAD_H, y + CELL_PAD_V)

                    y = rowBottom
                    renderedRowsCount++
                }
            }

            val footerY = PAGE_HEIGHT - 26f
            canvas.drawLine(MARGIN_H, footerY - 8f, tableRight, footerY - 8f, dividerPaint)
            val pageText = "صفحه ${PersianFormatter.formatNumber(pageNumber)} از ${PersianFormatter.formatNumber(totalPages)}"
            drawLtrText(canvas, pageText, footerPaint, 140f, MARGIN_H, footerY)
            drawRtlText(canvas, "خروجی استاندارد PDF — SMS PDF Backup", footerPaint, CONTENT_WIDTH - 150f, MARGIN_H + 150f, footerY)

            pdfDocument.finishPage(page)

            if (onProgress != null) {
                val pct = 50 + (((pageNumber.toFloat() / totalPages.coerceAtLeast(1)) * 45f).toInt())
                onProgress(renderedRowsCount, totalRecords, pct.coerceIn(51, 95))
                yield()
            }
        }

        FileOutputStream(outFile).use { fos ->
            pdfDocument.writeTo(fos)
        }
        pdfDocument.close()
        onProgress?.invoke(totalRecords, totalRecords, 100)

        return PdfBackupRecord(
            fileName = fileName,
            filePath = outFile.absolutePath,
            createdAtMillis = now,
            recordCount = records.size,
            smsCount = smsCount,
            callCount = callCount,
            dateRangeLabel = dateRangeLabel,
            contactFilterLabel = contactFilterLabel,
            fileSizeBytes = outFile.length()
        )
    }

    /**
     * Generates a dedicated, separate PDF file for each chat/contact group, reporting progress per chat.
     */
    suspend fun generateSeparatePdfsPerChat(
        context: Context,
        chatGroups: List<ChatGroup>,
        dateRangeLabel: String,
        onChatProgress: suspend (completedChats: Int, totalChats: Int, currentChatName: String) -> Unit
    ): List<PdfBackupRecord> {
        val total = chatGroups.size
        val results = ArrayList<PdfBackupRecord>(total)
        chatGroups.forEachIndexed { idx, group ->
            currentCoroutineContext().ensureActive()
            val contactTitle = group.contactName.ifBlank { "مخاطب ناشناس" }
            onChatProgress(idx, total, contactTitle)
            yield()

            val pdf = generatePdf(
                context = context,
                records = group.records,
                dateRangeLabel = dateRangeLabel,
                contactFilterLabel = "$contactTitle (${group.phoneNumber})",
                contactNameForFile = contactTitle,
                phoneNumberForFile = group.phoneNumber,
                baseFileName = "SMS_PDF_Backup",
                customTitle = "پشتیبان گفتگوی $contactTitle"
            )
            results.add(pdf)
            onChatProgress(idx + 1, total, contactTitle)
            yield()
        }
        return results
    }

    private fun statusColor(record: CommunicationRecord): Int {
        return when {
            record.category == RecordCategory.SMS && record.direction == RecordDirection.INCOMING -> Color.parseColor("#0A6B62")
            record.category == RecordCategory.SMS && record.direction == RecordDirection.OUTGOING -> Color.parseColor("#285E8E")
            record.direction == RecordDirection.MISSED -> Color.parseColor("#C63B46")
            record.direction == RecordDirection.OUTGOING -> Color.parseColor("#B86B11")
            else -> Color.parseColor("#1D6E53")
        }
    }

    private fun sanitizeFilenameSegment(raw: String): String {
        val cleaned = raw.replace(Regex("""[/\\:*?"<>|\r\n\t]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned.take(40)
    }

    private fun buildRtlLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(2f, 1.15f)
            .setIncludePad(false)
            .build()
    }

    private fun buildCenteredLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(1.5f, 1.1f)
            .setIncludePad(false)
            .build()
    }

    private fun drawLayoutAt(canvas: Canvas, layout: StaticLayout, left: Float, top: Float) {
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawRtlText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        width: Float,
        left: Float,
        top: Float
    ) {
        val layout = buildRtlLayout(text, paint, width.toInt())
        drawLayoutAt(canvas, layout, left, top)
    }

    private fun drawLtrText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        width: Float,
        left: Float,
        top: Float
    ) {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.LTR)
            .setIncludePad(false)
            .build()
        drawLayoutAt(canvas, layout, left, top)
    }

    private fun drawCenteredText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        width: Float,
        left: Float,
        top: Float
    ) {
        val layout = buildCenteredLayout(text, paint, width.toInt())
        drawLayoutAt(canvas, layout, left, top)
    }

    suspend fun copyPdfToUri(
        context: Context,
        sourcePath: String,
        destUri: Uri,
        onPercent: (suspend (Int) -> Unit)? = null
    ): Boolean {
        return runCatching {
            val file = File(sourcePath)
            if (!file.exists()) return false
            val totalBytes = file.length().coerceAtLeast(1L)
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                file.inputStream().use { input ->
                    val buffer = ByteArray(8192)
                    var copied = 0L
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        currentCoroutineContext().ensureActive()
                        out.write(buffer, 0, read)
                        copied += read
                        val pct = ((copied.toDouble() / totalBytes) * 100.0).toInt().coerceIn(0, 100)
                        onPercent?.invoke(pct)
                        yield()
                    }
                }
            } ?: return false
            onPercent?.invoke(100)
            true
        }.getOrDefault(false)
    }

    suspend fun savePdfToDownloads(
        context: Context,
        backup: PdfBackupRecord,
        onPercent: (suspend (Int) -> Unit)? = null
    ): Boolean {
        val sourceFile = File(backup.filePath)
        if (!sourceFile.exists()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, backup.fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SMS_PDF_Backup")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                val totalBytes = sourceFile.length().coerceAtLeast(1L)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        val buffer = ByteArray(8192)
                        var copied = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            currentCoroutineContext().ensureActive()
                            out.write(buffer, 0, read)
                            copied += read
                            val pct = ((copied.toDouble() / totalBytes) * 100.0).toInt().coerceIn(0, 100)
                            onPercent?.invoke(pct)
                            yield()
                        }
                    }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                onPercent?.invoke(100)
                true
            }.getOrDefault(false)
        }
        return false
    }

    fun sharePdf(context: Context, backup: PdfBackupRecord) {
        val file = File(backup.filePath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, backup.fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری فایل PDF"))
    }
}
