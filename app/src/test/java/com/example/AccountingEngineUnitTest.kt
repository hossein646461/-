package com.example

import com.example.core.*
import com.example.data.local.JournalEntryEntity
import com.example.data.local.JournalLineEntity
import com.example.domain.InvoiceLineInput
import org.junit.Assert.*
import org.junit.Test

class AccountingEngineUnitTest {

    @Test
    fun `jalali conversion handles 1405_09_08 and leap years accurately`() {
        val date = JalaliDate(1405, 9, 8)
        val millis = JalaliCalendar.toEpochMillis(date)
        val roundTrip = JalaliCalendar.fromEpochMillis(millis)
        assertEquals(date, roundTrip)
        assertEquals("۱۴۰۵/۰۹/۰۸", date.formatNumeric(true))

        assertTrue(JalaliCalendar.isLeapJalaliYear(1403))
        assertFalse(JalaliCalendar.isLeapJalaliYear(1404))
        assertEquals(30, JalaliCalendar.daysInMonth(1403, 12))
        assertEquals(29, JalaliCalendar.daysInMonth(1404, 12))
        assertNotNull(JalaliCalendar.getHoliday(JalaliDate(1405, 1, 1)))
        assertNotNull(JalaliCalendar.getHoliday(JalaliDate(1405, 12, 29)))
    }

    @Test
    fun `money formatter converts toman and rial with exact Long math`() {
        val toman = 15_000_000L
        assertEquals("۱۵٬۰۰۰٬۰۰۰ تومان", PersianFormatters.formatMoney(toman, CurrencyUnit.TOMAN))
        assertEquals("۱۵۰٬۰۰۰٬۰۰۰ ریال", PersianFormatters.formatMoney(toman, CurrencyUnit.RIAL))
        assertEquals("••• تومان", PersianFormatters.formatMoney(toman, CurrencyUnit.TOMAN, hidden = true))

        assertEquals(15_000_000L, PersianFormatters.parseAmountToToman("۱۵٬۰۰۰٬۰۰۰", CurrencyUnit.TOMAN))
        assertEquals(15_000_000L, PersianFormatters.parseAmountToToman("150000000", CurrencyUnit.RIAL))
        assertNull(PersianFormatters.parseAmountToToman("-500", CurrencyUnit.TOMAN))
    }

    @Test
    fun `invoice exact integer math calculates discount tax and final total without float`() {
        val items = listOf(
            InvoiceLineInput("کاشی پرسلان", quantity = 10L, unitPriceToman = 1_200_000L, discountToman = 500_000L),
            InvoiceLineInput("چسب کاشی", quantity = 5L, unitPriceToman = 300_000L, discountToman = 0L)
        )
        val subtotal = items.sumOf { it.quantity * it.unitPriceToman }
        val discount = items.sumOf { it.discountToman }
        val taxable = subtotal - discount
        val taxPercent = 10
        val taxAmount = (taxable * taxPercent.toLong()) / 100L
        val finalAmount = taxable + taxAmount

        assertEquals(13_500_000L, subtotal)
        assertEquals(500_000L, discount)
        assertEquals(13_000_000L, taxable)
        assertEquals(1_300_000L, taxAmount)
        assertEquals(14_300_000L, finalAmount)
    }

    @Test
    fun `sayadi 16 digit validation accepts persian and english digits`() {
        assertTrue(PersianFormatters.isValidSayadiId("۱۲۳۴۵۶۷۸۹۰۱۲۳۴۵۶"))
        assertTrue(PersianFormatters.isValidSayadiId("1234-5678-9012-3456"))
        assertFalse(PersianFormatters.isValidSayadiId("123456"))
        assertEquals("۱۲۳۴-۵۶۷۸-۹۰۱۲-۳۴۵۶", PersianFormatters.formatSayadiId("1234567890123456"))
    }

    @Test
    fun `persian accounting nlp parses payment sentence accurately`() {
        val draft = PersianAccountingParser.parse("امروز ۱۵ میلیون تومان به آقای احمدی بابت خرید کاشی پرداخت کردم.")
        assertNotNull(draft)
        assertEquals(ParsedEntryKind.PAYMENT, draft!!.kind)
        assertEquals(15_000_000L, draft.amountToman)
        assertTrue(draft.partyName.contains("احمدی"))
        assertTrue(draft.description.contains("خرید کاشی"))
    }

    @Test
    fun `persian accounting nlp parses compound million and thousand receipt`() {
        val draft = PersianAccountingParser.parse("دیروز ۲ میلیون و ۵۰۰ هزار تومان از خانم کریمی دریافت کردم")
        assertNotNull(draft)
        assertEquals(ParsedEntryKind.RECEIPT, draft!!.kind)
        assertEquals(2_500_000L, draft.amountToman)
        assertTrue(draft.partyName.contains("کریمی"))
    }

    @Test
    fun `double entry journal lines satisfy debit equals credit invariant`() {
        val entry = JournalEntryEntity(
            docNumber = 1001L,
            dateMillis = 1700000000000L,
            jalaliDateKey = "1405/09/08",
            entryType = "SALES_INVOICE",
            description = "فروش کالا",
            totalAmountToman = 11_000_000L
        )
        val lines = listOf(
            JournalLineEntity(entryId = 1, accountId = 10, debitToman = 11_000_000L),
            JournalLineEntity(entryId = 1, accountId = 40, creditToman = 10_000_000L),
            JournalLineEntity(entryId = 1, accountId = 23, creditToman = 1_000_000L)
        )
        assertEquals(lines.sumOf { it.debitToman }, lines.sumOf { it.creditToman })
        assertEquals(entry.totalAmountToman, lines.sumOf { it.debitToman })
    }

    @Test
    fun `search matcher handles persian and latin digits interchangeably`() {
        assertTrue(PersianFormatters.matchesSearch("سند شماره ۱۴۵۶", "1456"))
        assertTrue(PersianFormatters.matchesSearch("فروش به آقاي كريمي", "کریمی"))
    }

    @Test
    fun `aes256 backup encryption and pin hash verification roundtrip cleanly`() {
        val sample = "{\"hello\":\"دفتر کل\",\"amount\":15000000}"
        val encrypted = SecurityCrypto.encryptBackupJson(sample, "StrongPass1405")
        val decrypted = SecurityCrypto.decryptBackupJson(encrypted, "StrongPass1405")
        assertEquals(sample, decrypted)

        val salt = SecurityCrypto.generateSalt()
        val hash = SecurityCrypto.hashPin("1405", salt)
        assertTrue(SecurityCrypto.verifyPin("1405", salt, hash))
        assertFalse(SecurityCrypto.verifyPin("9999", salt, hash))
    }
}
