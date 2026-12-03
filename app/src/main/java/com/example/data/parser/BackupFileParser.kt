package com.example.data.parser

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.data.model.CommunicationRecord
import com.example.data.model.RecordCategory
import com.example.data.model.RecordDirection
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.PersianFormatter
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale

object BackupFileParser {

    fun parseUri(context: Context, uri: Uri, sourceLabel: String = "فایل پشتیبان"): List<CommunicationRecord> {
        val text = context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
        } ?: return emptyList()
        return parseTextContent(text, sourceLabel)
    }

    fun parseTextContent(rawText: String, sourceLabel: String = "ورود متن"): List<CommunicationRecord> {
        val trimmed = rawText.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty()) return emptyList()

        return when {
            trimmed.startsWith("<") -> parseXml(trimmed, sourceLabel)
            trimmed.startsWith("[") || trimmed.startsWith("{") -> parseJson(trimmed, sourceLabel)
            looksLikeCsv(trimmed) -> parseCsv(trimmed, sourceLabel)
            else -> parsePlainText(trimmed, sourceLabel)
        }
    }

    private fun parseXml(xml: String, sourceLabel: String): List<CommunicationRecord> {
        val results = mutableListOf<CommunicationRecord>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(xml))
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase(Locale.US)) {
                        "sms" -> {
                            val address = parser.getAttributeValue(null, "address").orEmpty()
                            val dateStr = parser.getAttributeValue(null, "date").orEmpty()
                            val typeStr = parser.getAttributeValue(null, "type").orEmpty()
                            val body = parser.getAttributeValue(null, "body").orEmpty()
                            val contactName = parser.getAttributeValue(null, "contact_name")
                                ?.takeIf { it != "(Unknown)" && it != "null" }
                                .orEmpty()
                            val direction = when (typeStr) {
                                "2", "sent", "outgoing" -> RecordDirection.OUTGOING
                                else -> RecordDirection.INCOMING
                            }
                            if (address.isNotBlank() || body.isNotBlank()) {
                                results.add(
                                    CommunicationRecord(
                                        contactName = contactName,
                                        phoneNumber = PersianFormatter.formatPhoneForDisplay(address),
                                        normalizedNumber = PersianFormatter.normalizePhoneNumber(address),
                                        category = RecordCategory.SMS,
                                        direction = direction,
                                        timestampMillis = parseTimestamp(dateStr),
                                        body = body,
                                        sourceLabel = sourceLabel
                                    )
                                )
                            }
                        }

                        "call" -> {
                            val number = parser.getAttributeValue(null, "number").orEmpty()
                            val dateStr = parser.getAttributeValue(null, "date").orEmpty()
                            val durationStr = parser.getAttributeValue(null, "duration").orEmpty()
                            val typeStr = parser.getAttributeValue(null, "type").orEmpty()
                            val contactName = parser.getAttributeValue(null, "contact_name")
                                ?.takeIf { it != "(Unknown)" && it != "null" }
                                .orEmpty()
                            val direction = when (typeStr) {
                                "2", "outgoing" -> RecordDirection.OUTGOING
                                "3", "missed", "5", "rejected" -> RecordDirection.MISSED
                                else -> RecordDirection.INCOMING
                            }
                            if (number.isNotBlank()) {
                                results.add(
                                    CommunicationRecord(
                                        contactName = contactName,
                                        phoneNumber = PersianFormatter.formatPhoneForDisplay(number),
                                        normalizedNumber = PersianFormatter.normalizePhoneNumber(number),
                                        category = RecordCategory.CALL,
                                        direction = direction,
                                        timestampMillis = parseTimestamp(dateStr),
                                        durationSeconds = durationStr.toIntOrNull() ?: 0,
                                        sourceLabel = sourceLabel
                                    )
                                )
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
        }
        return results
    }

    private fun parseJson(jsonText: String, sourceLabel: String): List<CommunicationRecord> {
        val results = mutableListOf<CommunicationRecord>()
        runCatching {
            if (jsonText.startsWith("[")) {
                val array = JSONArray(jsonText)
                for (i in 0 until array.length()) {
                    array.optJSONObject(i)?.let { obj ->
                        parseJsonObject(obj, null, sourceLabel)?.let { results.add(it) }
                    }
                }
            } else {
                val root = JSONObject(jsonText)
                val listKeys = listOf("records", "items", "data", "messages", "sms", "smses")
                for (key in listKeys) {
                    val arr = root.optJSONArray(key) ?: continue
                    val defaultCat = if (key.contains("sms") || key.contains("message")) RecordCategory.SMS else null
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { obj ->
                            parseJsonObject(obj, defaultCat, sourceLabel)?.let { results.add(it) }
                        }
                    }
                }
                root.optJSONArray("calls")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { obj ->
                            parseJsonObject(obj, RecordCategory.CALL, sourceLabel)?.let { results.add(it) }
                        }
                    }
                }
                if (results.isEmpty()) {
                    parseJsonObject(root, null, sourceLabel)?.let { results.add(it) }
                }
            }
        }
        return results
    }

    private fun parseJsonObject(
        obj: JSONObject,
        forcedCategory: RecordCategory?,
        sourceLabel: String
    ): CommunicationRecord? {
        val number = obj.optStringAny("phoneNumber", "phone", "number", "address", "tel", "mobile")
        val name = obj.optStringAny("contactName", "contact_name", "name", "displayName")
        val body = obj.optStringAny("body", "message", "text", "content", "note")
        val duration = obj.optInt("duration", obj.optInt("durationSeconds", 0))
        val dateRaw = obj.optStringAny("timestampMillis", "timestamp", "date", "time", "createdAt")
        val catStr = obj.optStringAny("category", "kind", "recordType").lowercase(Locale.US)
        val dirStr = obj.optStringAny("direction", "type", "status").lowercase(Locale.US)

        if (number.isBlank() && name.isBlank() && body.isBlank()) return null

        val category = forcedCategory ?: when {
            catStr.contains("call") || catStr.contains("تماس") -> RecordCategory.CALL
            catStr.contains("sms") || catStr.contains("msg") || catStr.contains("پیام") -> RecordCategory.SMS
            duration > 0 && body.isBlank() -> RecordCategory.CALL
            else -> RecordCategory.SMS
        }

        val direction = when {
            dirStr.contains("miss") || dirStr == "3" || dirStr.contains("بی‌پاسخ") || dirStr.contains("از دست") ->
                RecordDirection.MISSED
            dirStr.contains("out") || dirStr.contains("sent") || dirStr == "2" || dirStr.contains("خروجی") || dirStr.contains("ارسال") ->
                RecordDirection.OUTGOING
            else -> RecordDirection.INCOMING
        }

        return CommunicationRecord(
            contactName = name,
            phoneNumber = PersianFormatter.formatPhoneForDisplay(number),
            normalizedNumber = PersianFormatter.normalizePhoneNumber(number),
            category = category,
            direction = direction,
            timestampMillis = parseTimestamp(dateRaw),
            body = body,
            durationSeconds = duration,
            sourceLabel = sourceLabel
        )
    }

    private fun JSONObject.optStringAny(vararg keys: String): String {
        for (key in keys) {
            if (has(key) && !isNull(key)) {
                val value = opt(key)?.toString()?.trim().orEmpty()
                if (value.isNotEmpty() && value != "null") return value
            }
        }
        return ""
    }

    private fun looksLikeCsv(text: String): Boolean {
        val firstLine = text.lineSequence().firstOrNull().orEmpty()
        return (firstLine.count { it == ',' } >= 2 || firstLine.count { it == ';' } >= 2)
    }

    private fun parseCsv(text: String, sourceLabel: String): List<CommunicationRecord> {
        val rows = parseCsvRows(text)
        if (rows.isEmpty()) return emptyList()

        val firstRowLower = rows.first().map { it.trim().lowercase(Locale.US) }
        val hasHeader = firstRowLower.any {
            it in setOf(
                "name", "contact", "contact_name", "phone", "number", "address",
                "type", "category", "date", "body", "message", "duration",
                "نام", "شماره", "نوع", "تاریخ", "متن", "پیام", "مدت"
            )
        }

        val dataRows = if (hasHeader) rows.drop(1) else rows
        val headerMap = if (hasHeader) firstRowLower.withIndex().associate { it.value to it.index } else emptyMap()

        return dataRows.mapNotNull { cols ->
            if (cols.all { it.isBlank() }) return@mapNotNull null

            val name = findCsvCol(cols, headerMap, "contact_name", "contactname", "name", "contact", "نام", "مخاطب")
                ?: cols.getOrNull(0)?.takeIf { !hasHeader && !looksLikePhone(it) }.orEmpty()
            val phone = findCsvCol(cols, headerMap, "phone", "number", "address", "phonenumber", "شماره", "تلفن")
                ?: cols.firstOrNull { looksLikePhone(it) }.orEmpty()
            val catRaw = findCsvCol(cols, headerMap, "category", "kind", "نوع")?.lowercase(Locale.US).orEmpty()
            val dirRaw = findCsvCol(cols, headerMap, "direction", "type", "status", "جهت", "وضعیت")?.lowercase(Locale.US).orEmpty()
            val dateRaw = findCsvCol(cols, headerMap, "date", "timestamp", "time", "تاریخ", "زمان").orEmpty()
            val body = findCsvCol(cols, headerMap, "body", "message", "text", "content", "متن", "پیام").orEmpty()
            val durStr = findCsvCol(cols, headerMap, "duration", "seconds", "مدت").orEmpty()
            val duration = PersianFormatter.toEnglishDigits(durStr).filter { it.isDigit() }.toIntOrNull() ?: 0

            val category = when {
                catRaw.contains("call") || catRaw.contains("تماس") -> RecordCategory.CALL
                catRaw.contains("sms") || catRaw.contains("پیام") -> RecordCategory.SMS
                duration > 0 && body.isBlank() -> RecordCategory.CALL
                else -> RecordCategory.SMS
            }
            val direction = when {
                dirRaw.contains("miss") || dirRaw.contains("بی‌پاسخ") || dirRaw == "3" -> RecordDirection.MISSED
                dirRaw.contains("out") || dirRaw.contains("sent") || dirRaw.contains("خروجی") || dirRaw.contains("ارسال") || dirRaw == "2" ->
                    RecordDirection.OUTGOING
                else -> RecordDirection.INCOMING
            }

            if (phone.isBlank() && body.isBlank() && name.isBlank()) return@mapNotNull null

            CommunicationRecord(
                contactName = name.trim(),
                phoneNumber = PersianFormatter.formatPhoneForDisplay(phone),
                normalizedNumber = PersianFormatter.normalizePhoneNumber(phone),
                category = category,
                direction = direction,
                timestampMillis = parseTimestamp(dateRaw),
                body = body.trim(),
                durationSeconds = duration,
                sourceLabel = sourceLabel
            )
        }
    }

    private fun findCsvCol(cols: List<String>, headerMap: Map<String, Int>, vararg keys: String): String? {
        for (key in keys) {
            val idx = headerMap[key]
            if (idx != null && idx in cols.indices) return cols[idx].trim()
        }
        return null
    }

    private fun parseCsvRows(text: String): List<List<String>> {
        val delimiter = if ((text.lineSequence().firstOrNull()?.count { it == ';' } ?: 0) >
            (text.lineSequence().firstOrNull()?.count { it == ',' } ?: 0)
        ) ';' else ','

        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val currentCell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < text.length && text[i + 1] == '"') {
                        currentCell.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    currentRow.add(currentCell.toString())
                    currentCell.clear()
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    currentRow.add(currentCell.toString())
                    currentCell.clear()
                    if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
                    currentRow = mutableListOf()
                }
                else -> currentCell.append(ch)
            }
            i++
        }
        if (currentCell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentCell.toString())
            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
        }
        return rows
    }

    private fun parsePlainText(text: String, sourceLabel: String): List<CommunicationRecord> {
        val phoneRegex = Regex("""(\+?\d[\d\s\-]{7,15}\d)""")
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()

        val records = mutableListOf<CommunicationRecord>()
        for (line in lines) {
            val phoneMatch = phoneRegex.find(PersianFormatter.toEnglishDigits(line))
            val phone = phoneMatch?.value?.replace(Regex("""[\s\-]"""), "").orEmpty()
            val body = if (phoneMatch != null) {
                line.replace(phoneMatch.value, "").trim(' ', '-', ':', '|', '،')
            } else {
                line
            }
            val isCall = line.contains("تماس") || line.contains("call", ignoreCase = true)
            val direction = when {
                line.contains("بی‌پاسخ") || line.contains("missed", ignoreCase = true) -> RecordDirection.MISSED
                line.contains("ارسال") || line.contains("خروجی") || line.contains("sent", ignoreCase = true) -> RecordDirection.OUTGOING
                else -> RecordDirection.INCOMING
            }
            records.add(
                CommunicationRecord(
                    contactName = "",
                    phoneNumber = PersianFormatter.formatPhoneForDisplay(phone),
                    normalizedNumber = PersianFormatter.normalizePhoneNumber(phone),
                    category = if (isCall) RecordCategory.CALL else RecordCategory.SMS,
                    direction = direction,
                    timestampMillis = System.currentTimeMillis(),
                    body = body,
                    sourceLabel = sourceLabel
                )
            )
        }
        return records
    }

    private fun looksLikePhone(value: String): Boolean {
        val digits = PersianFormatter.toEnglishDigits(value).count { it.isDigit() }
        return digits in 7..15 && !value.contains("/")
    }

    private fun parseTimestamp(raw: String): Long {
        val cleaned = PersianFormatter.toEnglishDigits(raw).trim()
        if (cleaned.isEmpty()) return System.currentTimeMillis()

        // Epoch millis or seconds
        cleaned.toLongOrNull()?.let { numeric ->
            return if (numeric < 10_000_000_000L) numeric * 1000L else numeric
        }

        // Jalali date like 1403/08/15 or 1403/08/15 14:30
        val jalaliMatch = Regex("""(1[34]\d{2})[/\-](\d{1,2})[/\-](\d{1,2})(?:\s+(\d{1,2}):(\d{1,2}))?""").find(cleaned)
        if (jalaliMatch != null) {
            val jy = jalaliMatch.groupValues[1].toIntOrNull() ?: 1405
            val jm = jalaliMatch.groupValues[2].toIntOrNull()?.coerceIn(1, 12) ?: 1
            val jd = jalaliMatch.groupValues[3].toIntOrNull()?.coerceIn(1, 31) ?: 1
            val hour = jalaliMatch.groupValues[4].toIntOrNull()?.coerceIn(0, 23) ?: 12
            val minute = jalaliMatch.groupValues[5].toIntOrNull()?.coerceIn(0, 59) ?: 0
            return JalaliCalendar.toMillis(JalaliDate(jy, jm, jd), hour, minute)
        }

        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy/MM/dd HH:mm:ss",
            "yyyy/MM/dd HH:mm",
            "yyyy-MM-dd",
            "yyyy/MM/dd"
        )
        for (pattern in formats) {
            runCatching {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.parse(cleaned)?.time?.let { return it }
            }
        }
        return System.currentTimeMillis()
    }
}
