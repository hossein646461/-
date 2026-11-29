package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

enum class ParsedEntryKind(val persianTitle: String) {
    PAYMENT("پرداخت"),
    RECEIPT("دریافت"),
    EXPENSE("هزینه روزانه"),
    INCOME("درآمد روزانه")
}

data class ParsedTransactionDraft(
    val kind: ParsedEntryKind,
    val amountToman: Long,
    val partyName: String,
    val description: String,
    val dateMillis: Long,
    val bankHint: String?,
    val confidenceHint: String
)

object PersianAccountingParser {

    private val numberWords = mapOf(
        "یک" to 1L, "یه" to 1L, "دو" to 2L, "سه" to 3L, "چهار" to 4L,
        "پنج" to 5L, "شش" to 6L, "شیش" to 6L, "هفت" to 7L, "هشت" to 8L, "نه" to 9L,
        "ده" to 10L, "یازده" to 11L, "دوازده" to 12L, "سیزده" to 13L, "چهارده" to 14L,
        "پانزده" to 15L, "پونزده" to 15L, "شانزده" to 16L, "شونزده" to 16L,
        "هفده" to 17L, "هجده" to 18L, "نوزده" to 19L, "بیست" to 20L,
        "سی" to 30L, "چهل" to 40L, "پنجاه" to 50L, "شصت" to 60L,
        "هفتاد" to 70L, "هشتاد" to 80L, "نود" to 90L,
        "صد" to 100L, "یکصد" to 100L, "دویست" to 200L, "سیصد" to 300L,
        "چهارصد" to 400L, "پانصد" to 500L, "ششصد" to 600L,
        "هفتصد" to 700L, "هشتصد" to 800L, "نهصد" to 900L
    )

    private val bankNames = listOf(
        "ملت", "ملی", "صادرات", "تجارت", "سپه", "پاسارگاد", "سامان", "کشاورزی", "مسکن", "رفاه", "صندوق"
    )

    fun parse(rawInput: String, nowMillis: Long = System.currentTimeMillis()): ParsedTransactionDraft? {
        val text = PersianFormatters.toEnglishDigits(rawInput)
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace("‌", " ")
            .replace("٬", "")
            .replace(",", "")
            .trim()
        if (text.isBlank()) return null

        val kind = detectKind(text)
        val dateMillis = detectDateMillis(text, nowMillis)
        val amountToman = extractAmountToman(text) ?: 0L
        val partyName = extractPartyName(text)
        val description = extractDescription(text, partyName)
        val bankHint = bankNames.firstOrNull { text.contains(it) }

        val hints = buildList {
            if (amountToman > 0) add("مبلغ شناسایی شد") else add("مبلغ نیاز به تکمیل دارد")
            if (partyName.isNotBlank()) add("طرف حساب: $partyName")
            if (bankHint != null) add("حساب: $bankHint")
        }.joinToString(" • ")

        return ParsedTransactionDraft(
            kind = kind,
            amountToman = amountToman,
            partyName = partyName,
            description = description,
            dateMillis = dateMillis,
            bankHint = bankHint,
            confidenceHint = hints
        )
    }

    private fun detectKind(text: String): ParsedEntryKind {
        val hasReceipt = listOf("دریافت", "گرفتم", "واریز شد", "فروختم", "فروش", "طلبم را", "بابت فروش").any { text.contains(it) }
        val hasExpense = listOf("هزینه", "قبض", "اجاره", "پیک", "اینترنت", "حمل", "تعمیر", "شارژ").any { text.contains(it) }
        val hasIncome = listOf("درآمد", "سود", "کارمزد دریافتی", "فروش نقدی").any { text.contains(it) }
        val hasPayment = listOf("پرداخت", "دادم", "واریز کردم", "خرید", "کارت کشیدم", "بابت خرید").any { text.contains(it) }

        return when {
            hasIncome && !hasPayment -> ParsedEntryKind.INCOME
            hasReceipt && !hasPayment -> ParsedEntryKind.RECEIPT
            hasExpense && !hasReceipt -> ParsedEntryKind.EXPENSE
            hasPayment -> ParsedEntryKind.PAYMENT
            hasExpense -> ParsedEntryKind.EXPENSE
            else -> ParsedEntryKind.PAYMENT
        }
    }

    private fun detectDateMillis(text: String, nowMillis: Long): Long {
        val today = JalaliCalendar.fromEpochMillis(nowMillis)
        return when {
            text.contains("پریروز") -> JalaliCalendar.toEpochMillis(JalaliCalendar.addDays(today, -2))
            text.contains("دیروز") -> JalaliCalendar.toEpochMillis(JalaliCalendar.addDays(today, -1))
            text.contains("امروز") -> nowMillis
            else -> {
                val dateRegex = Regex("""(1[34]\d{2})[/\-](\d{1,2})[/\-](\d{1,2})""")
                val match = dateRegex.find(text)
                if (match != null) {
                    val y = match.groupValues[1].toIntOrNull()
                    val m = match.groupValues[2].toIntOrNull()
                    val d = match.groupValues[3].toIntOrNull()
                    if (y != null && m != null && d != null && m in 1..12 && d in 1..31) {
                        JalaliCalendar.toEpochMillis(JalaliDate(y, m, d))
                    } else nowMillis
                } else nowMillis
            }
        }
    }

    private fun extractAmountToman(text: String): Long? {
        val isRial = text.contains("ریال") && !text.contains("تومان")
        var totalToman = 0L

        // Match compound phrases like "15 میلیون و 500 هزار" or "2.5 میلیون"
        val compoundRegex = Regex("""(\d+(?:\.\d+)?)\s*(میلیارد|میلیون|هزار|تومان|تومن|ریال)?""")
        val matches = compoundRegex.findAll(text).toList()

        // Avoid capturing Jalali dates as amounts
        val dateSpans = Regex("""1[34]\d{2}[/\-]\d{1,2}[/\-]\d{1,2}""").findAll(text).map { it.range }.toList()

        var foundNumeric = false
        for (m in matches) {
            if (dateSpans.any { span -> m.range.first >= span.first && m.range.last <= span.last }) {
                continue
            }
            val numStr = m.groupValues[1]
            val unitWord = m.groupValues[2]
            val decimal = numStr.toBigDecimalOrNull() ?: continue
            val multiplier = when (unitWord) {
                "میلیارد" -> BigDecimal(1_000_000_000L)
                "میلیون" -> BigDecimal(1_000_000L)
                "هزار" -> BigDecimal(1_000L)
                else -> BigDecimal.ONE
            }
            // Skip tiny bare numbers if they look like quantities when a larger scaled amount exists
            val part = decimal.multiply(multiplier).setScale(0, RoundingMode.DOWN).longValueExact()
            if (unitWord.isNotEmpty() || part >= 1000L) {
                totalToman += part
                foundNumeric = true
            }
        }

        if (!foundNumeric) {
            // Fallback to Persian word amounts e.g. "پانزده میلیون"
            var current = 0L
            var acc = 0L
            for (token in text.split(Regex("""[\s،.]+"""))) {
                when (token) {
                    "و" -> Unit
                    "هزار" -> {
                        acc += (if (current == 0L) 1L else current) * 1_000L
                        current = 0L
                    }
                    "میلیون" -> {
                        acc += (if (current == 0L) 1L else current) * 1_000_000L
                        current = 0L
                    }
                    "میلیارد" -> {
                        acc += (if (current == 0L) 1L else current) * 1_000_000_000L
                        current = 0L
                    }
                    else -> {
                        val v = numberWords[token]
                        if (v != null) current += v
                    }
                }
            }
            val sumWords = acc + current
            if (sumWords > 0) {
                totalToman = sumWords
                foundNumeric = true
            }
        }

        if (!foundNumeric || totalToman <= 0L) return null
        return if (isRial) totalToman / 10L else totalToman
    }

    private fun extractPartyName(text: String): String {
        val patterns = listOf(
            Regex("""(?:به|از)\s+(آقای|خانم|شرکت|فروشگاه)?\s*([\u0600-\u06FF]+(?:\s+[\u0600-\u06FF]+){0,2}?)(?=\s+(?:بابت|برای|جهت|پرداخت|دریافت|واریز|خرید|فروش|دادم|گرفتم|شد|$))"""),
            Regex("""(?:به|از)\s+(آقای|خانم|شرکت|فروشگاه)\s+([\u0600-\u06FF]+(?:\s+[\u0600-\u06FF]+)?)""")
        )
        for (regex in patterns) {
            val match = regex.find(text)
            if (match != null) {
                val title = match.groupValues[1].trim()
                val name = match.groupValues[2].trim()
                if (name !in listOf("حساب", "بانک", "صندوق", "کارت", "مبلغ", "نقد")) {
                    return listOf(title, name).filter { it.isNotBlank() }.joinToString(" ")
                }
            }
        }
        return ""
    }

    private fun extractDescription(text: String, partyName: String): String {
        val reasonMatch = Regex("""(?:بابت|برای|جهت)\s+(.+?)(?=\s+(?:پرداخت|دریافت|واریز|دادم|گرفتم|شد)|$)""").find(text)
        if (reasonMatch != null) {
            return reasonMatch.groupValues[1].trim().trimEnd('.', '،')
        }
        return if (partyName.isNotBlank()) {
            text.take(60)
        } else {
            text.take(60)
        }
    }
}
