package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

enum class CurrencyUnit(val label: String) {
    TOMAN("تومان"),
    RIAL("ریال")
}

object PersianFormatters {
    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> sb.append(persianDigits[ch - '0'])
                in '٠'..'٩' -> sb.append(persianDigits[ch - '٠'])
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

    fun normalizePersianSearch(input: String): String {
        return toEnglishDigits(input)
            .replace('ي', 'ی')
            .replace('ى', 'ی')
            .replace('ك', 'ک')
            .replace("‌", " ")
            .replace(",", "")
            .replace("٬", "")
            .trim()
            .lowercase()
    }

    fun matchesSearch(haystack: String, query: String): Boolean {
        val q = normalizePersianSearch(query)
        if (q.isEmpty()) return true
        return normalizePersianSearch(haystack).contains(q)
    }

    fun formatNumber(value: Long, usePersianDigits: Boolean = true): String {
        val isNeg = value < 0
        val absStr = abs(value).toString()
        val sb = StringBuilder()
        var count = 0
        for (i in absStr.length - 1 downTo 0) {
            sb.append(absStr[i])
            count++
            if (count % 3 == 0 && i != 0) {
                sb.append('٬')
            }
        }
        val formatted = sb.reverse().toString()
        val withSign = if (isNeg) "-$formatted" else formatted
        return if (usePersianDigits) toPersianDigits(withSign) else withSign
    }

    fun formatMoney(
        amountToman: Long,
        unit: CurrencyUnit,
        hidden: Boolean = false,
        showUnit: Boolean = true,
        showPositiveSign: Boolean = false
    ): String {
        if (hidden) {
            return if (showUnit) "••• ${unit.label}" else "•••"
        }
        val displayValue = when (unit) {
            CurrencyUnit.TOMAN -> amountToman
            CurrencyUnit.RIAL -> amountToman * 10L
        }
        val prefix = when {
            displayValue < 0 -> "-"
            showPositiveSign && displayValue > 0 -> "+"
            else -> ""
        }
        val numStr = formatNumber(abs(displayValue), usePersianDigits = true)
        return if (showUnit) "$prefix$numStr ${unit.label}" else "$prefix$numStr"
    }

    fun parseAmountToToman(input: String, unit: CurrencyUnit): Long? {
        val cleaned = toEnglishDigits(input)
            .replace(",", "")
            .replace("٬", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty()) return null
        return try {
            val decimal = BigDecimal(cleaned)
            if (decimal < BigDecimal.ZERO) return null
            when (unit) {
                CurrencyUnit.TOMAN -> decimal.setScale(0, RoundingMode.DOWN).longValueExact()
                CurrencyUnit.RIAL -> decimal.divide(BigDecimal(10), 0, RoundingMode.DOWN).longValueExact()
            }
        } catch (_: Exception) {
            null
        }
    }

    fun displayInputAmount(amountToman: Long, unit: CurrencyUnit): String {
        val v = if (unit == CurrencyUnit.RIAL) amountToman * 10L else amountToman
        return if (v == 0L) "" else v.toString()
    }

    fun formatSayadiId(raw: String, persianDigits: Boolean = true): String {
        val digits = toEnglishDigits(raw).filter { it.isDigit() }.take(16)
        val grouped = digits.chunked(4).joinToString("-")
        return if (persianDigits) toPersianDigits(grouped) else grouped
    }

    fun isValidSayadiId(raw: String): Boolean {
        val digits = toEnglishDigits(raw).filter { it.isDigit() }
        return digits.length == 16
    }
}
