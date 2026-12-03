package com.example.data.filter

import com.example.data.model.CommunicationRecord
import com.example.data.model.RecordCategory
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.PersianFormatter

enum class CategoryFilter(val label: String) {
    ALL("همه"),
    SMS("پیامک‌ها"),
    CALL("تماس‌ها")
}

data class DateRangeBounds(
    val startDate: JalaliDate? = null,
    val endDate: JalaliDate? = null
) {
    val startMillis: Long?
        get() = startDate?.let { JalaliCalendar.startOfDayMillis(it) }

    val endMillis: Long?
        get() = endDate?.let { JalaliCalendar.endOfDayMillis(it) }

    val isActive: Boolean
        get() = startDate != null || endDate != null

    fun formatLabel(): String {
        return when {
            startDate != null && endDate != null ->
                "از ${startDate.formatNumeric()} تا ${endDate.formatNumeric()}"
            startDate != null ->
                "از ${startDate.formatNumeric()} به بعد"
            endDate != null ->
                "تا ${endDate.formatNumeric()}"
            else -> "همه تاریخ‌ها"
        }
    }
}

data class ChatGroup(
    val chatKey: String,
    val contactName: String,
    val phoneNumber: String,
    val records: List<CommunicationRecord>
)

object RecordFilterEngine {

    /**
     * Filters records inclusively by Jalali date range [fromDate .. toDate],
     * category (SMS/CALL/ALL), optional contact key, and search query.
     */
    fun filterRecords(
        records: List<CommunicationRecord>,
        dateRange: DateRangeBounds,
        category: CategoryFilter = CategoryFilter.ALL,
        contactKey: String? = null,
        searchQuery: String = ""
    ): List<CommunicationRecord> {
        val orderedRange = normalizeBounds(dateRange)
        val startMs = orderedRange.startMillis
        val endMs = orderedRange.endMillis
        val normalizedQuery = PersianFormatter.toEnglishDigits(searchQuery).trim().lowercase()

        return records.filter { record ->
            val matchesDate = (startMs == null || record.timestampMillis >= startMs) &&
                (endMs == null || record.timestampMillis <= endMs)

            val matchesCategory = when (category) {
                CategoryFilter.ALL -> true
                CategoryFilter.SMS -> record.category == RecordCategory.SMS
                CategoryFilter.CALL -> record.category == RecordCategory.CALL
            }

            val recordChatKey = resolveChatKey(record)
            val matchesContact = contactKey == null || recordChatKey == contactKey

            val matchesQuery = if (normalizedQuery.isEmpty()) {
                true
            } else {
                record.contactName.lowercase().contains(normalizedQuery) ||
                    PersianFormatter.toEnglishDigits(record.phoneNumber).lowercase().contains(normalizedQuery) ||
                    record.normalizedNumber.contains(normalizedQuery) ||
                    record.body.lowercase().contains(normalizedQuery)
            }

            matchesDate && matchesCategory && matchesContact && matchesQuery
        }
    }

    /**
     * Groups records by chat/contact so each chat can be exported as its own separate PDF file.
     */
    fun groupByChat(records: List<CommunicationRecord>): List<ChatGroup> {
        return records
            .groupBy { resolveChatKey(it) }
            .map { (key, chatRecords) ->
                val sorted = chatRecords.sortedByDescending { it.timestampMillis }
                val bestName = sorted.firstOrNull { it.contactName.isNotBlank() }?.contactName.orEmpty()
                val bestPhone = sorted.firstOrNull { it.phoneNumber.isNotBlank() }?.phoneNumber ?: "بدون شماره"
                ChatGroup(
                    chatKey = key,
                    contactName = bestName,
                    phoneNumber = bestPhone,
                    records = sorted
                )
            }
            .sortedByDescending { it.records.maxOfOrNull { rec -> rec.timestampMillis } ?: 0L }
    }

    fun resolveChatKey(record: CommunicationRecord): String {
        return record.normalizedNumber.ifBlank {
            record.contactName.trim().ifBlank { "unknown" }
        }
    }

    fun normalizeBounds(bounds: DateRangeBounds): DateRangeBounds {
        val s = bounds.startDate
        val e = bounds.endDate
        return if (s != null && e != null && s > e) {
            DateRangeBounds(startDate = e, endDate = s)
        } else {
            bounds
        }
    }
}
