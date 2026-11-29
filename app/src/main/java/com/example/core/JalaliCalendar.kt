package com.example.core

import java.util.Calendar
import java.util.TimeZone

data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int
) : Comparable<JalaliDate> {
    override fun compareTo(other: JalaliDate): Int {
        return compareValuesBy(this, other, { it.year }, { it.month }, { it.day })
    }

    fun formatNumeric(persianDigits: Boolean = true): String {
        val raw = "%04d/%02d/%02d".format(year, month, day)
        return if (persianDigits) PersianFormatters.toPersianDigits(raw) else raw
    }

    fun formatVerbose(): String {
        val dayStr = PersianFormatters.toPersianDigits(day.toString())
        val yearStr = PersianFormatters.toPersianDigits(year.toString())
        return "$dayStr ${JalaliCalendar.monthName(month)} $yearStr"
    }

    fun toSortableInt(): Int = year * 10000 + month * 100 + day
}

data class IranianHoliday(
    val title: String,
    val isOfficial: Boolean = true
)

object JalaliCalendar {
    private val tehranTz: TimeZone = TimeZone.getTimeZone("Asia/Tehran")

    private val monthNames = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    private val weekDayNames = listOf(
        "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه"
    )

    fun monthName(month: Int): String = monthNames.getOrElse(month - 1) { "" }

    fun allMonthNames(): List<String> = monthNames

    fun isLeapJalaliYear(year: Int): Boolean {
        val breaks = intArrayOf(
            -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
            1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
        )
        var bl = breaks.size
        var gy = year + 621
        var leapJ = -14
        var jp = breaks[0]
        var jm: Int
        var jump = 0
        for (i in 1 until bl) {
            jm = breaks[i]
            jump = jm - jp
            if (year < jm) {
                break
            }
            leapJ += (jump / 33) * 8 + ((jump % 33) / 4)
            jp = jm
        }
        var n = year - jp
        leapJ += (n / 33) * 8 + (((n % 33) + 3) / 4)
        if ((jump % 33) == 4 && jump - n == 4) {
            leapJ += 1
        }
        val leapG = (gy / 4) - (((gy / 100) + 1) * 3 / 4) - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) {
            n = n - jump + ((jump + 4) / 33) * 33
        }
        var leap = (((n + 1) % 33) - 1) % 4
        if (leap == -1) leap = 4
        return leap == 0
    }

    fun daysInMonth(year: Int, month: Int): Int {
        return when {
            month <= 6 -> 31
            month <= 11 -> 30
            isLeapJalaliYear(year) -> 30
            else -> 29
        }
    }

    fun gregorianToJalali(gYear: Int, gMonth: Int, gDay: Int): JalaliDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gMonth > 2) gYear + 1 else gYear
        var days = 355666 + (365 * gYear) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gDay + gdm[gMonth - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(jy, jm, jd)
    }

    fun jalaliToGregorian(jYear: Int, jMonth: Int, jDay: Int): Triple<Int, Int, Int> {
        val jy = jYear + 1595
        var days = -355668 + (365 * jy) + ((jy / 33) * 8) + (((jy % 33) + 3) / 4) + jDay +
            if (jMonth < 7) (jMonth - 1) * 31 else ((jMonth - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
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
            0, 31,
            if ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)) 29 else 28,
            31, 30, 31, 30, 31, 31, 30, 31, 30, 31
        )
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }

    fun fromEpochMillis(millis: Long): JalaliDate {
        val cal = Calendar.getInstance(tehranTz)
        cal.timeInMillis = millis
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun toEpochMillis(date: JalaliDate, endOfDay: Boolean = false): Long {
        val (gy, gm, gd) = jalaliToGregorian(date.year, date.month, date.day)
        val cal = Calendar.getInstance(tehranTz)
        cal.set(Calendar.YEAR, gy)
        cal.set(Calendar.MONTH, gm - 1)
        cal.set(Calendar.DAY_OF_MONTH, gd)
        if (endOfDay) {
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
        } else {
            cal.set(Calendar.HOUR_OF_DAY, 12)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun toStartOfDayMillis(date: JalaliDate): Long {
        val (gy, gm, gd) = jalaliToGregorian(date.year, date.month, date.day)
        val cal = Calendar.getInstance(tehranTz)
        cal.set(Calendar.YEAR, gy)
        cal.set(Calendar.MONTH, gm - 1)
        cal.set(Calendar.DAY_OF_MONTH, gd)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun today(): JalaliDate = fromEpochMillis(System.currentTimeMillis())

    fun dayOfWeekName(millis: Long): String {
        val cal = Calendar.getInstance(tehranTz)
        cal.timeInMillis = millis
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> weekDayNames[0]
            Calendar.SUNDAY -> weekDayNames[1]
            Calendar.MONDAY -> weekDayNames[2]
            Calendar.TUESDAY -> weekDayNames[3]
            Calendar.WEDNESDAY -> weekDayNames[4]
            Calendar.THURSDAY -> weekDayNames[5]
            Calendar.FRIDAY -> weekDayNames[6]
            else -> ""
        }
    }

    fun dayOfWeekIndex(date: JalaliDate): Int {
        val millis = toEpochMillis(date)
        val cal = Calendar.getInstance(tehranTz)
        cal.timeInMillis = millis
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

    fun currentMonthRangeMillis(referenceMillis: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val date = fromEpochMillis(referenceMillis)
        val start = toStartOfDayMillis(JalaliDate(date.year, date.month, 1))
        val lastDay = daysInMonth(date.year, date.month)
        val end = toEpochMillis(JalaliDate(date.year, date.month, lastDay), endOfDay = true)
        return start to end
    }

    fun getHoliday(date: JalaliDate): IranianHoliday? {
        val isFriday = dayOfWeekIndex(date) == 6
        val fixedHoliday = when (date.month to date.day) {
            1 to 1 -> IranianHoliday("جشن نوروز")
            1 to 2 -> IranianHoliday("عید نوروز")
            1 to 3 -> IranianHoliday("عید نوروز")
            1 to 4 -> IranianHoliday("عید نوروز")
            1 to 12 -> IranianHoliday("روز جمهوری اسلامی ایران")
            1 to 13 -> IranianHoliday("روز طبیعت")
            3 to 14 -> IranianHoliday("رحلت امام خمینی (ره)")
            3 to 15 -> IranianHoliday("قیام ۱۵ خرداد")
            11 to 22 -> IranianHoliday("پیروزی انقلاب اسلامی")
            12 to 29 -> IranianHoliday("روز ملی شدن صنعت نفت")
            else -> null
        }
        return fixedHoliday ?: if (isFriday) IranianHoliday("جمعه (تعطیل هفتگی)", isOfficial = true) else null
    }

    fun parseJalaliString(input: String): JalaliDate? {
        val cleaned = PersianFormatters.toEnglishDigits(input).trim()
        val parts = cleaned.split("/", "-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (y !in 1300..1500 || m !in 1..12) return null
        val maxD = daysInMonth(y, m)
        if (d !in 1..maxD) return null
        return JalaliDate(y, m, d)
    }

    fun addDays(date: JalaliDate, days: Int): JalaliDate {
        val millis = toEpochMillis(date) + days * 86_400_000L
        return fromEpochMillis(millis)
    }
}
