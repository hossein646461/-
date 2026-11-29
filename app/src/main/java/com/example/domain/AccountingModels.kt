package com.example.domain

import com.example.data.local.AuditLogEntity
import com.example.data.local.ChequeEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceItemEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.JournalLineEntity
import com.example.data.local.LedgerAccountEntity
import com.example.data.local.PartyEntity
import kotlinx.serialization.Serializable

data class AccountWithBalance(
    val account: LedgerAccountEntity,
    val totalDebitToman: Long,
    val totalCreditToman: Long,
    val balanceToman: Long
)

data class PartyWithBalance(
    val party: PartyEntity,
    val receivableToman: Long, // مبلغی که طرف حساب به ما بدهکار است
    val payableToman: Long,    // مبلغی که ما به طرف حساب بدهکاریم
    val netBalanceToman: Long, // مثبت = بدهکار به ما (طلب ما) | منفی = بستانکار از ما (بدهی ما)
    val totalSalesToman: Long,
    val totalPurchasesToman: Long
)

data class JournalLineDetail(
    val line: JournalLineEntity,
    val accountName: String,
    val accountCode: String,
    val partyName: String?
)

data class JournalEntryWithLines(
    val entry: JournalEntryEntity,
    val lines: List<JournalLineDetail>,
    val partyName: String?
)

data class InvoiceWithItems(
    val invoice: InvoiceEntity,
    val items: List<InvoiceItemEntity>
)

data class TrialBalanceRow(
    val accountCode: String,
    val accountName: String,
    val level: String,
    val debitTurnoverToman: Long,
    val creditTurnoverToman: Long,
    val debitBalanceToman: Long,
    val creditBalanceToman: Long
)

data class ProfitAndLossReport(
    val salesRevenueToman: Long,
    val otherIncomeToman: Long,
    val totalRevenueToman: Long,
    val purchasesCostToman: Long,
    val operatingExpensesToman: Long,
    val totalExpenseToman: Long,
    val netProfitToman: Long
)

data class AccountStatementRow(
    val dateMillis: Long,
    val docNumber: Long,
    val description: String,
    val debitToman: Long,
    val creditToman: Long,
    val runningBalanceToman: Long
)

data class DashboardSummary(
    val totalCashAndBankToman: Long = 0L,
    val totalReceivablesToman: Long = 0L,
    val totalPayablesToman: Long = 0L,
    val monthlyIncomeToman: Long = 0L,
    val monthlyExpenseToman: Long = 0L,
    val monthlyProfitToman: Long = 0L,
    val transactionCount: Int = 0,
    val upcomingChequesCount: Int = 0,
    val upcomingChequesAmountToman: Long = 0L
)

data class ManualVoucherLineInput(
    val accountId: Long,
    val partyId: Long? = null,
    val debitToman: Long = 0L,
    val creditToman: Long = 0L,
    val memo: String = ""
)

data class InvoiceLineInput(
    val title: String,
    val quantity: Long,
    val unitPriceToman: Long,
    val discountToman: Long = 0L
)

data class AssistantMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class EncryptedBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long,
    val accounts: List<LedgerAccountEntity>,
    val parties: List<PartyEntity>,
    val journalEntries: List<JournalEntryEntity>,
    val journalLines: List<JournalLineEntity>,
    val cheques: List<ChequeEntity>,
    val invoices: List<InvoiceEntity>,
    val invoiceItems: List<InvoiceItemEntity>,
    val auditLogs: List<AuditLogEntity>
)
