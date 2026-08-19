package com.example.util

import java.util.Locale

object NumberFormatterHelper {

    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    private val englishDigits = charArrayOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9')

    fun toPersianDigits(input: String): String {
        val builder = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                builder.append(persianDigits[ch - '0'])
            } else {
                builder.append(ch)
            }
        }
        return builder.toString()
    }

    fun toEnglishDigits(input: String): String {
        val builder = StringBuilder(input.length)
        for (ch in input) {
            val idx = persianDigits.indexOf(ch)
            if (idx >= 0) {
                builder.append(englishDigits[idx])
            } else {
                builder.append(ch)
            }
        }
        return builder.toString()
    }

    fun formatTextWithDigits(text: String, usePersianDigits: Boolean): String {
        return if (usePersianDigits) toPersianDigits(text) else text
    }

    fun formatNumber(number: Long, usePersianDigits: Boolean): String {
        val formatted = number.toString()
        return if (usePersianDigits) toPersianDigits(formatted) else formatted
    }

    fun formatNumber(number: Int, usePersianDigits: Boolean): String {
        val formatted = number.toString()
        return if (usePersianDigits) toPersianDigits(formatted) else formatted
    }

    fun formatNumber(number: Double, usePersianDigits: Boolean, decimals: Int = 1): String {
        val formatStr = "%.${decimals}f"
        val formatted = String.format(Locale.US, formatStr, number)
        return if (usePersianDigits) toPersianDigits(formatted) else formatted
    }

    fun formatNumber(number: Float, usePersianDigits: Boolean, decimals: Int = 1): String {
        val formatStr = "%.${decimals}f"
        val formatted = String.format(Locale.US, formatStr, number)
        return if (usePersianDigits) toPersianDigits(formatted) else formatted
    }

    fun formatDouble(value: Double, decimals: Int = 1, usePersianDigits: Boolean): String {
        return formatNumber(value, usePersianDigits, decimals)
    }

    fun formatPing(pingMs: Number, usePersianDigits: Boolean, unitLabel: String = "ms"): String {
        val valueStr = if (pingMs is Double || pingMs is Float) {
            "%.0f".format(Locale.US, pingMs.toDouble())
        } else {
            pingMs.toLong().toString()
        }
        val formattedValue = if (usePersianDigits) toPersianDigits(valueStr) else valueStr
        return "$formattedValue $unitLabel"
    }

    fun formatSpeed(speedMbps: Double, usePersianDigits: Boolean, unitLabel: String = "Mbps"): String {
        val valueStr = String.format(Locale.US, "%.1f", speedMbps)
        val formattedValue = if (usePersianDigits) toPersianDigits(valueStr) else valueStr
        return "$formattedValue $unitLabel"
    }
}
