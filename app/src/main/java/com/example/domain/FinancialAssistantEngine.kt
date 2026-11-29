package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendar
import com.example.core.PersianFormatters
import com.example.data.local.AccountLevel
import com.example.data.local.ChequeDirection
import com.example.data.local.ChequeStatus
import com.example.data.local.GodLedgerDatabase
import com.example.data.repository.AccountingRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class FinancialAssistantEngine @Inject constructor(
    private val repository: AccountingRepository
) {
    val suggestedQuestions: List<String> = listOf(
        "این ماه چقدر هزینه کردم؟",
        "چه کسانی به من بدهکار هستند؟",
        "سود این ماه چقدر بوده؟",
        "کدام مشتری بیشترین خرید را داشته؟",
        "چقدر چک سررسید دارم؟",
        "موجودی کل صندوق و بانک‌ها چقدر است؟"
    )

    suspend fun answerQuestion(rawQuery: String, unit: CurrencyUnit): String {
        val q = PersianFormatters.normalizePersianSearch(rawQuery)
        if (q.isBlank()) {
            return "لطفاً سؤال مالی خود را بنویسید یا از پرسش‌های آماده زیر استفاده کنید."
        }

        val summary = repository.dashboardSummaryFlow.first()
        val parties = repository.partiesWithBalancesFlow.first()
        val cheques = repository.chequesFlow.first()
        val accounts = repository.accountsWithBalancesFlow.first()
        val (monthStart, monthEnd) = JalaliCalendar.currentMonthRangeMillis()
        val pnl = repository.computeProfitAndLoss(monthStart, monthEnd)

        return when {
            q.contains("هزینه") -> {
                val monthName = JalaliCalendar.monthName(JalaliCalendar.today().month)
                buildString {
                    appendLine("جمع هزینه‌ها و خریدهای ثبت‌شده در ماه $monthName:")
                    appendLine("• کل هزینه و بهای تمام‌شده: ${PersianFormatters.formatMoney(pnl.totalExpenseToman, unit)}")
                    appendLine("• هزینه‌های جاری روزانه: ${PersianFormatters.formatMoney(pnl.operatingExpensesToman, unit)}")
                    append("• خرید کالا و خدمات: ${PersianFormatters.formatMoney(pnl.purchasesCostToman, unit)}")
                }
            }

            q.contains("بدهکار") && !q.contains("من به") && !q.contains("بدهی") -> {
                val debtors = parties.filter { it.netBalanceToman > 0L }
                    .sortedByDescending { it.netBalanceToman }
                if (debtors.isEmpty()) {
                    "در حال حاضر هیچ مشتری یا طرف حسابی به شما بدهکار نیست."
                } else {
                    buildString {
                        appendLine("لیست بدهکاران (${PersianFormatters.toPersianDigits(debtors.size.toString())} نفر) — مجموع طلب: ${PersianFormatters.formatMoney(summary.totalReceivablesToman, unit)}")
                        debtors.take(8).forEachIndexed { idx, p ->
                            appendLine("${PersianFormatters.toPersianDigits((idx + 1).toString())}. ${p.party.name}: ${PersianFormatters.formatMoney(p.netBalanceToman, unit)}")
                        }
                    }.trimEnd()
                }
            }

            q.contains("بستانکار") || q.contains("بدهی") || q.contains("بدهکارم") -> {
                val creditors = parties.filter { it.netBalanceToman < 0L }
                    .sortedBy { it.netBalanceToman }
                if (creditors.isEmpty()) {
                    "شما در حال حاضر بدهی ثبت‌شده‌ای به هیچ فروشنده یا طرف حسابی ندارید."
                } else {
                    buildString {
                        appendLine("لیست بستانکاران (بدهی‌های شما) — مجموع: ${PersianFormatters.formatMoney(summary.totalPayablesToman, unit)}")
                        creditors.take(8).forEachIndexed { idx, p ->
                            appendLine("${PersianFormatters.toPersianDigits((idx + 1).toString())}. ${p.party.name}: ${PersianFormatters.formatMoney(abs(p.netBalanceToman), unit)}")
                        }
                    }.trimEnd()
                }
            }

            q.contains("سود") || q.contains("زیان") -> {
                val monthName = JalaliCalendar.monthName(JalaliCalendar.today().month)
                val statusWord = if (pnl.netProfitToman >= 0L) "سود خالص" else "زیان خالص"
                buildString {
                    appendLine("وضعیت سود و زیان ماه $monthName:")
                    appendLine("• جمع درآمدها: ${PersianFormatters.formatMoney(pnl.totalRevenueToman, unit)}")
                    appendLine("• جمع هزینه‌ها: ${PersianFormatters.formatMoney(pnl.totalExpenseToman, unit)}")
                    append("• $statusWord: ${PersianFormatters.formatMoney(pnl.netProfitToman, unit, showPositiveSign = true)}")
                }
            }

            q.contains("بیشترین خرید") || q.contains("بهترین مشتری") || q.contains("بیشترین فروش") -> {
                val topBuyer = parties.filter { it.totalSalesToman > 0L }
                    .maxByOrNull { it.totalSalesToman }
                if (topBuyer != null) {
                    buildString {
                        appendLine("مشتری با بیشترین خرید از شما (بر اساس فاکتورهای فروش):")
                        appendLine("• نام مشتری: ${topBuyer.party.name}")
                        append("• مجموع خرید: ${PersianFormatters.formatMoney(topBuyer.totalSalesToman, unit)}")
                    }
                } else {
                    val topDebtor = parties.maxByOrNull { it.receivableToman }
                    if (topDebtor != null && topDebtor.receivableToman > 0L) {
                        "هنوز فاکتور فروشی ثبت نشده است؛ بیشترین گردش فروش/طلب متعلق به «${topDebtor.party.name}» با مبلغ ${PersianFormatters.formatMoney(topDebtor.receivableToman, unit)} است."
                    } else {
                        "هنوز فاکتور فروش یا خریدی برای مشتریان ثبت نشده است."
                    }
                }
            }

            q.contains("چک") || q.contains("سررسید") || q.contains("صیادی") -> {
                val pending = cheques.filter { it.status == ChequeStatus.PENDING }
                val recPending = pending.filter { it.direction == ChequeDirection.RECEIVABLE }
                val payPending = pending.filter { it.direction == ChequeDirection.PAYABLE }
                val now = System.currentTimeMillis()
                val in14Days = now + 14L * 86_400_000L
                val nearDue = pending.filter { it.dueDateMillis <= in14Days }

                if (pending.isEmpty()) {
                    "در حال حاضر هیچ چک در انتظار سررسیدی ثبت نشده است."
                } else {
                    buildString {
                        appendLine("وضعیت چک‌های در انتظار (${PersianFormatters.toPersianDigits(pending.size.toString())} فقره):")
                        appendLine("• چک‌های دریافتی در انتظار: ${PersianFormatters.toPersianDigits(recPending.size.toString())} فقره (${PersianFormatters.formatMoney(recPending.sumOf { it.amountToman }, unit)})")
                        appendLine("• چک‌های پرداختی در انتظار: ${PersianFormatters.toPersianDigits(payPending.size.toString())} فقره (${PersianFormatters.formatMoney(payPending.sumOf { it.amountToman }, unit)})")
                        if (nearDue.isNotEmpty()) {
                            append("• چک‌های نزدیک به سررسید (تا ۱۴ روز آینده): ${PersianFormatters.toPersianDigits(nearDue.size.toString())} فقره به مبلغ ${PersianFormatters.formatMoney(nearDue.sumOf { it.amountToman }, unit)}")
                        } else {
                            append("• تا ۱۴ روز آینده چک سررسیدشده یا نزدیک به سررسید ندارید.")
                        }
                    }
                }
            }

            q.contains("موجودی") || q.contains("صندوق") || q.contains("بانک") -> {
                val cashBanks = accounts.filter {
                    it.account.level == AccountLevel.TAFSILI &&
                        (it.account.parentCode == GodLedgerDatabase.CODE_MOEIN_CASH ||
                            it.account.parentCode == GodLedgerDatabase.CODE_MOEIN_BANK)
                }
                buildString {
                    appendLine("موجودی کل نقد و بانک‌ها: ${PersianFormatters.formatMoney(summary.totalCashAndBankToman, unit)}")
                    cashBanks.filter { it.balanceToman != 0L || it.account.isCashBox }.forEach {
                        appendLine("• ${it.account.name}: ${PersianFormatters.formatMoney(it.balanceToman, unit)}")
                    }
                }.trimEnd()
            }

            q.contains("درآمد") || q.contains("فروش") -> {
                val monthName = JalaliCalendar.monthName(JalaliCalendar.today().month)
                buildString {
                    appendLine("گزارش درآمد ماه $monthName:")
                    appendLine("• درآمد فروش کالا و خدمات: ${PersianFormatters.formatMoney(pnl.salesRevenueToman, unit)}")
                    appendLine("• سایر درآمدها: ${PersianFormatters.formatMoney(pnl.otherIncomeToman, unit)}")
                    append("• جمع کل درآمد ماه: ${PersianFormatters.formatMoney(pnl.totalRevenueToman, unit)}")
                }
            }

            else -> {
                buildString {
                    appendLine("خلاصه وضعیت فعلی دفتر کل:")
                    appendLine("• موجودی کل نقد و بانک‌ها: ${PersianFormatters.formatMoney(summary.totalCashAndBankToman, unit)}")
                    appendLine("• درآمد این ماه: ${PersianFormatters.formatMoney(summary.monthlyIncomeToman, unit)}")
                    appendLine("• هزینه این ماه: ${PersianFormatters.formatMoney(summary.monthlyExpenseToman, unit)}")
                    appendLine("• سود/زیان ماه: ${PersianFormatters.formatMoney(summary.monthlyProfitToman, unit, showPositiveSign = true)}")
                    append("برای پاسخ دقیق‌تر می‌توانید درباره هزینه ماه، بدهکاران، سود، بهترین مشتری یا چک‌های سررسید بپرسید.")
                }
            }
        }
    }
}
