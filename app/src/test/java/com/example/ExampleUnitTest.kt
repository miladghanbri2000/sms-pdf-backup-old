package com.example

import com.example.data.filter.CategoryFilter
import com.example.data.filter.DateRangeBounds
import com.example.data.filter.RecordFilterEngine
import com.example.data.model.CommunicationRecord
import com.example.data.model.RecordCategory
import com.example.data.model.RecordDirection
import com.example.data.parser.BackupFileParser
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.PersianFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun jalaliCalendar_conversionsAreAccurate() {
        val nowruz1405 = JalaliCalendar.gregorianToJalali(2026, 3, 21)
        assertEquals(JalaliDate(1405, 1, 1), nowruz1405)

        val greg = JalaliCalendar.jalaliToGregorian(1405, 1, 1)
        assertEquals(Triple(2026, 3, 21), greg)

        assertEquals(JalaliDate(1405, 9, 10), JalaliCalendar.gregorianToJalali(2026, 12, 1))

        assertTrue(JalaliCalendar.isLeapYear(1403))
        assertEquals(30, JalaliCalendar.daysInMonth(1403, 12))
        assertFalse(JalaliCalendar.isLeapYear(1404))
        assertEquals(29, JalaliCalendar.daysInMonth(1404, 12))
    }

    @Test
    fun persianFormatter_normalizesPhonesAndFormatsDigits() {
        assertEquals("09123456789", PersianFormatter.normalizePhoneNumber("+98 912 345 6789"))
        assertEquals("09123456789", PersianFormatter.normalizePhoneNumber("00989123456789"))
        assertEquals("09123456789", PersianFormatter.normalizePhoneNumber("۰۹۱۲۳۴۵۶۷۸۹"))
        assertEquals("۱۴۰۵/۰۹/۱۰", PersianFormatter.toPersianDigits("1405/09/10"))
    }

    @Test
    fun backupParser_parsesCsvRecordsCorrectly() {
        val csv = """
            name,phone,category,direction,date,body,duration
            علی رضایی,+989121112233,sms,incoming,1405/09/10 14:30,سلام وقت بخیر,0
            مریم احمدی,09129998877,call,outgoing,1405/09/09 10:15,,125
        """.trimIndent()

        val parsed = BackupFileParser.parseTextContent(csv, "تست")
        assertEquals(2, parsed.size)
        assertEquals("علی رضایی", parsed[0].contactName)
        assertEquals("09121112233", parsed[0].normalizedNumber)
        assertEquals(RecordCategory.SMS, parsed[0].category)
        assertEquals(RecordDirection.INCOMING, parsed[0].direction)
        assertEquals("سلام وقت بخیر", parsed[0].body)

        assertEquals("مریم احمدی", parsed[1].contactName)
        assertEquals(RecordCategory.CALL, parsed[1].category)
        assertEquals(RecordDirection.OUTGOING, parsed[1].direction)
        assertEquals(125, parsed[1].durationSeconds)
    }

    @Test
    fun recordFilterEngine_filtersDateRangeInclusivelyAndGroupsChats() {
        val day1 = JalaliCalendar.toMillis(JalaliDate(1405, 9, 1), 8, 15)
        val day5 = JalaliCalendar.toMillis(JalaliDate(1405, 9, 5), 23, 50)
        val day10 = JalaliCalendar.toMillis(JalaliDate(1405, 9, 10), 12, 0)

        val records = listOf(
            CommunicationRecord(
                id = 1,
                contactName = "علی",
                phoneNumber = "09121112233",
                normalizedNumber = "09121112233",
                category = RecordCategory.SMS,
                direction = RecordDirection.INCOMING,
                timestampMillis = day1,
                body = "پیام اول"
            ),
            CommunicationRecord(
                id = 2,
                contactName = "علی",
                phoneNumber = "09121112233",
                normalizedNumber = "09121112233",
                category = RecordCategory.CALL,
                direction = RecordDirection.MISSED,
                timestampMillis = day5,
                durationSeconds = 0
            ),
            CommunicationRecord(
                id = 3,
                contactName = "سارا",
                phoneNumber = "09124445566",
                normalizedNumber = "09124445566",
                category = RecordCategory.SMS,
                direction = RecordDirection.OUTGOING,
                timestampMillis = day5,
                body = "پیام سارا"
            ),
            CommunicationRecord(
                id = 4,
                contactName = "سارا",
                phoneNumber = "09124445566",
                normalizedNumber = "09124445566",
                category = RecordCategory.SMS,
                direction = RecordDirection.INCOMING,
                timestampMillis = day10,
                body = "خارج از بازه"
            )
        )

        val filtered = RecordFilterEngine.filterRecords(
            records = records,
            dateRange = DateRangeBounds(
                startDate = JalaliDate(1405, 9, 1),
                endDate = JalaliDate(1405, 9, 5)
            ),
            category = CategoryFilter.ALL
        )
        assertEquals(listOf(1L, 2L, 3L), filtered.map { it.id })

        val chatGroups = RecordFilterEngine.groupByChat(filtered)
        assertEquals(2, chatGroups.size)
        assertEquals(2, chatGroups.first { it.chatKey == "09121112233" }.records.size)
        assertEquals(1, chatGroups.first { it.chatKey == "09124445566" }.records.size)
    }

    @Test
    fun pdfGenerator_buildsStructuredFileName() {
        val tempDir = java.io.File(System.getProperty("java.io.tmpdir"), "pdf_name_test_${System.currentTimeMillis()}")
        tempDir.mkdirs()
        try {
            val fileName = com.example.data.pdf.PdfBackupGenerator.buildStructuredFileName(
                backupsDir = tempDir,
                baseFileName = "SMS_PDF_Backup",
                contactName = "علی رضایی",
                phoneNumber = "۰۹۱۲۳۴۵۶۷۸۹"
            )
            assertEquals("SMS_PDF_Backup - علی رضایی - 09123456789.pdf", fileName)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
