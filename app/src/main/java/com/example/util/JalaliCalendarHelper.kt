package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object JalaliCalendarHelper {

    private val persianMonths = arrayOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    data class JalaliDate(val year: Int, val month: Int, val day: Int)

    /**
     * Converts a Gregorian year, month (1-12), and day to Jalali (Solar Hijri)
     */
    fun gregorianToJalali(gYear: Int, gMonth: Int, gDay: Int): JalaliDate {
        val gDaysInMonth = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        val jDaysInMonth = intArrayOf(31, 31, 31, 31, 31, 31, 30, 30, 30, 30, 30, 29)

        var gy = gYear - 1600
        var gm = gMonth - 1
        var gd = gDay - 1

        var gDayNo = 365 * gy + (gy + 3) / 4 - (gy + 99) / 100 + (gy + 399) / 400

        for (i in 0 until gm) {
            gDayNo += gDaysInMonth[i]
        }
        if (gm > 1 && ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0))) {
            gDayNo++
        }
        gDayNo += gd

        var jDayNo = gDayNo - 79

        val jNp = jDayNo / 12053
        jDayNo %= 12053

        var jy = 979 + 33 * jNp + 4 * (jDayNo / 1461)
        jDayNo %= 1461

        if (jDayNo >= 366) {
            jy += (jDayNo - 1) / 365
            jDayNo = (jDayNo - 1) % 365
        }

        var jm = 0
        for (i in 0..11) {
            if (jDayNo < jDaysInMonth[i]) {
                jm = i
                break
            }
            jDayNo -= jDaysInMonth[i]
        }
        val jd = jDayNo + 1

        return JalaliDate(jy, jm + 1, jd)
    }

    fun formatJalali(timestamp: Long, includeTime: Boolean = true, usePersianDigits: Boolean = true): String {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestamp

        val gYear = calendar.get(Calendar.YEAR)
        val gMonth = calendar.get(Calendar.MONTH) + 1
        val gDay = calendar.get(Calendar.DAY_OF_MONTH)
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        val second = calendar.get(Calendar.SECOND)

        val jalali = gregorianToJalali(gYear, gMonth, gDay)
        val monthName = persianMonths[jalali.month - 1]

        val dateStr = "${jalali.day} $monthName ${jalali.year}"
        val fullStr = if (includeTime) {
            val timeStr = String.format(Locale.US, "%02d:%02d:%02d", hour, minute, second)
            "$dateStr - $timeStr"
        } else {
            dateStr
        }

        return if (usePersianDigits) NumberFormatterHelper.toPersianDigits(fullStr) else fullStr
    }

    fun formatJalaliTimestamp(timestamp: Long, usePersianDigits: Boolean = true): String {
        return formatJalali(timestamp, includeTime = true, usePersianDigits = usePersianDigits)
    }

    fun formatJalaliShort(timestamp: Long, usePersianDigits: Boolean = true): String {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestamp

        val gYear = calendar.get(Calendar.YEAR)
        val gMonth = calendar.get(Calendar.MONTH) + 1
        val gDay = calendar.get(Calendar.DAY_OF_MONTH)

        val jalali = gregorianToJalali(gYear, gMonth, gDay)
        val dateStr = String.format(Locale.US, "%d/%02d/%02d", jalali.year, jalali.month, jalali.day)
        return if (usePersianDigits) NumberFormatterHelper.toPersianDigits(dateStr) else dateStr
    }

    fun formatDateBasedOnSettings(
        timestamp: Long,
        calendarType: String,
        usePersianDigits: Boolean,
        includeTime: Boolean = true
    ): String {
        return if (calendarType == "JALALI") {
            formatJalali(timestamp, includeTime, usePersianDigits)
        } else {
            val pattern = if (includeTime) "yyyy-MM-dd HH:mm:ss" else "yyyy-MM-dd"
            val sdf = SimpleDateFormat(pattern, Locale.getDefault())
            val formatted = sdf.format(Date(timestamp))
            if (usePersianDigits) NumberFormatterHelper.toPersianDigits(formatted) else formatted
        }
    }

    fun formatTimeOnly(timestamp: Long, usePersianDigits: Boolean): String {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val formatted = sdf.format(Date(timestamp))
        return if (usePersianDigits) NumberFormatterHelper.toPersianDigits(formatted) else formatted
    }
}
