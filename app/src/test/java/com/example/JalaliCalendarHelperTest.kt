package com.example

import com.example.util.JalaliCalendarHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class JalaliCalendarHelperTest {

    @Test
    fun nowruz_2024_is_first_day_of_1403() {
        val date = JalaliCalendarHelper.gregorianToJalali(2024, 3, 20)
        assertEquals(JalaliCalendarHelper.JalaliDate(1403, 1, 1), date)
    }

    @Test
    fun nowruz_2025_is_first_day_of_1404() {
        val date = JalaliCalendarHelper.gregorianToJalali(2025, 3, 21)
        assertEquals(JalaliCalendarHelper.JalaliDate(1404, 1, 1), date)
    }

    @Test
    fun regular_date_conversion() {
        // 2024-06-15 == 1403/03/26
        val date = JalaliCalendarHelper.gregorianToJalali(2024, 6, 15)
        assertEquals(JalaliCalendarHelper.JalaliDate(1403, 3, 26), date)
    }
}
