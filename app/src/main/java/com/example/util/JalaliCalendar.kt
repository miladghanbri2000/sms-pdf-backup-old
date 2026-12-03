package com.example.util

import java.util.Calendar
import java.util.Locale

data class JalaliDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<JalaliDate> {
    override fun compareTo(other: JalaliDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun formatNumeric(persianDigits: Boolean = true): String {
        val raw = String.format(Locale.US, "%04d/%02d/%02d", year, month, day)
        return if (persianDigits) PersianFormatter.toPersianDigits(raw) else raw
    }

    fun formatLong(persianDigits: Boolean = true): String {
        val monthName = JalaliCalendar.MONTH_NAMES.getOrElse(month - 1) { "" }
        val raw = "$day $monthName $year"
        return if (persianDigits) PersianFormatter.toPersianDigits(raw) else raw
    }
}

object JalaliCalendar {

    val MONTH_NAMES = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    val WEEKDAY_SHORT_NAMES = listOf(
        "ش", "ی", "د", "س", "چ", "پ", "ج"
    )

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + (days / 31) else 7 + ((days - 186) / 30)
        val jd = 1 + if (days < 186) (days % 31) else ((days - 186) % 30)
        return JalaliDate(jy, jm, jd)
    }

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val jy2 = jy + 1595
        var days = -355668 + (365 * jy2) + ((jy2 / 33) * 8) + (((jy2 % 33) + 3) / 4) + jd +
            if (jm < 7) ((jm - 1) * 31) else (((jm - 7) * 30) + 186)
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            days--
            gy += 100 * (days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val salA = intArrayOf(
            0, 31, if ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)) 29 else 28,
            31, 30, 31, 30, 31, 31, 30, 31, 30, 31
        )
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }

    fun fromMillis(millis: Long): JalaliDate {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun startOfDayMillis(date: JalaliDate): Long {
        val (gy, gm, gd) = jalaliToGregorian(date.year, date.month, date.day)
        return Calendar.getInstance().apply {
            set(gy, gm - 1, gd, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDayMillis(date: JalaliDate): Long {
        val (gy, gm, gd) = jalaliToGregorian(date.year, date.month, date.day)
        return Calendar.getInstance().apply {
            set(gy, gm - 1, gd, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun toMillis(date: JalaliDate, hour: Int = 12, minute: Int = 0): Long {
        val (gy, gm, gd) = jalaliToGregorian(date.year, date.month, date.day)
        return Calendar.getInstance().apply {
            set(gy, gm - 1, gd, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun isLeapYear(jy: Int): Boolean {
        val start = toMillis(JalaliDate(jy, 1, 1), 12, 0)
        val nextStart = toMillis(JalaliDate(jy + 1, 1, 1), 12, 0)
        val days = kotlin.math.round((nextStart - start) / 86_400_000.0).toInt()
        return days >= 366
    }

    fun daysInMonth(jy: Int, jm: Int): Int {
        return when {
            jm in 1..6 -> 31
            jm in 7..11 -> 30
            jm == 12 -> if (isLeapYear(jy)) 30 else 29
            else -> 30
        }
    }

    /**
     * Returns 0 for Saturday (شنبه) .. 6 for Friday (جمعه)
     */
    fun firstDayOfWeekInMonth(jy: Int, jm: Int): Int {
        val (gy, gm, gd) = jalaliToGregorian(jy, jm, 1)
        val cal = Calendar.getInstance().apply { set(gy, gm - 1, gd) }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> 0
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 2
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 5
            Calendar.FRIDAY -> 6
            else -> 0
        }
    }
}

object PersianFormatter {

    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> sb.append(PERSIAN_DIGITS[ch - '0'])
                in '٠'..'٩' -> sb.append(PERSIAN_DIGITS[ch - '٠'])
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toEnglishDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch - '۰')).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch - '٠')).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatNumber(value: Int): String = toPersianDigits(value.toString())

    fun formatJalaliDate(millis: Long): String {
        return JalaliCalendar.fromMillis(millis).formatNumeric(persianDigits = true)
    }

    fun formatJalaliDateTime(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val jDate = JalaliCalendar.fromMillis(millis)
        val time = String.format(
            Locale.US,
            "%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
        return toPersianDigits("${jDate.formatNumeric(false)} - $time")
    }

    fun formatJalaliDateTimeExact(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val jDate = JalaliCalendar.fromMillis(millis)
        val time = String.format(
            Locale.US,
            "%02d:%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            cal.get(Calendar.SECOND)
        )
        return "${jDate.formatNumeric(true)}\nساعت ${toPersianDigits(time)}"
    }

    fun formatTimeOnly(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val time = String.format(
            Locale.US,
            "%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
        return toPersianDigits(time)
    }

    fun formatDuration(seconds: Int): String {
        if (seconds <= 0) return "۰ ثانیه"
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        val parts = buildList {
            if (h > 0) add("${formatNumber(h)} ساعت")
            if (m > 0) add("${formatNumber(m)} دقیقه")
            if (s > 0 || isEmpty()) add("${formatNumber(s)} ثانیه")
        }
        return parts.joinToString(" و ")
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024) return "${toPersianDigits(bytes.toString())} بایت"
        val kb = bytes / 1024.0
        if (kb < 1024.0) {
            val formatted = String.format(Locale.US, "%.1f", kb)
            return "${toPersianDigits(formatted)} کیلوبایت"
        }
        val mb = kb / 1024.0
        val formatted = String.format(Locale.US, "%.2f", mb)
        return "${toPersianDigits(formatted)} مگابایت"
    }

    fun normalizePhoneNumber(raw: String): String {
        val english = toEnglishDigits(raw)
        val cleaned = english.filter { it.isDigit() || it == '+' }
        return when {
            cleaned.startsWith("+98") && cleaned.length >= 12 -> "0" + cleaned.substring(3)
            cleaned.startsWith("0098") && cleaned.length >= 13 -> "0" + cleaned.substring(4)
            cleaned.startsWith("98") && cleaned.length == 12 -> "0" + cleaned.substring(2)
            else -> cleaned
        }
    }

    fun formatPhoneForDisplay(raw: String): String {
        val english = toEnglishDigits(raw).trim()
        return if (english.isBlank()) "بدون شماره" else english
    }
}
