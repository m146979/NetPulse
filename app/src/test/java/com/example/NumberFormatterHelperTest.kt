package com.example

import com.example.util.NumberFormatterHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class NumberFormatterHelperTest {

    @Test
    fun converts_english_digits_to_persian() {
        assertEquals("۱۲۳", NumberFormatterHelper.toPersianDigits("123"))
        assertEquals("۲۴ ms", NumberFormatterHelper.toPersianDigits("24 ms"))
    }

    @Test
    fun converts_persian_digits_back_to_english() {
        assertEquals("123", NumberFormatterHelper.toEnglishDigits("۱۲۳"))
    }

    @Test
    fun number_formatting_respects_digit_mode() {
        assertEquals("12.5", NumberFormatterHelper.formatNumber(12.5, usePersianDigits = false))
        assertEquals("۱۲.۵", NumberFormatterHelper.formatNumber(12.5, usePersianDigits = true))
    }
}
