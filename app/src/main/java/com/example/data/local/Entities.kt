package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

object AccountCategory {
    const val ASSET = "ASSET"
    const val LIABILITY = "LIABILITY"
    const val EQUITY = "EQUITY"
    const val REVENUE = "REVENUE"
    const val EXPENSE = "EXPENSE"
}

object AccountLevel {
    const val KOL = "KOL"
    const val MOEIN = "MOEIN"
    const val TAFSILI = "TAFSILI"
}

object NormalBalance {
    const val DEBIT = "DEBIT"
    const val CREDIT = "CREDIT"
}

object EntryType {
    const val RECEIPT = "RECEIPT"
    const val PAYMENT = "PAYMENT"
    const val EXPENSE = "EXPENSE"
    const val INCOME = "INCOME"
    const val SALES_INVOICE = "SALES_INVOICE"
    const val PURCHASE_INVOICE = "PURCHASE_INVOICE"
    const val CHEQUE_CLEAR = "CHEQUE_CLEAR"
    const val TRANSFER = "TRANSFER"
    const val MANUAL = "MANUAL"
}

object ChequeDirection {
    const val RECEIVABLE = "RECEIVABLE"
    const val PAYABLE = "PAYABLE"
}

object ChequeStatus {
    const val PENDING = "PENDING"
    const val CLEARED = "CLEARED"
    const val BOUNCED = "BOUNCED"
    const val ENDORSED = "ENDORSED"
}

@Serializable
@Entity(
    tableName = "ledger_accounts",
    indices = [Index(value = ["code"], unique = true)]
)
data class LedgerAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val name: String,
    val level: String, // KOL, MOEIN, TAFSILI
    val parentCode: String? = null,
    val category: String, // ASSET, LIABILITY, EQUITY, REVENUE, EXPENSE
    val normalBalance: String, // DEBIT, CREDIT
    val bankName: String? = null,
    val accountNumber: String? = null,
    val isCashBox: Boolean = false,
    val isSystem: Boolean = false,
    val openingBalanceToman: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "parties")
data class PartyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String = "BOTH", // CUSTOMER, VENDOR, BOTH
    val phone: String = "",
    val nationalId: String = "",
    val economicCode: String = "",
    val address: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "journal_entries",
    indices = [
        Index(value = ["docNumber"], unique = true),
        Index(value = ["dateMillis"])
    ]
)
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val docNumber: Long,
    val dateMillis: Long,
    val jalaliDateKey: String,
    val entryType: String,
    val description: String,
    val referenceHash: String = "",
    val partyId: Long? = null,
    val invoiceId: Long? = null,
    val chequeId: Long? = null,
    val totalAmountToman: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "journal_lines",
    foreignKeys = [
        ForeignKey(
            entity = JournalEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = LedgerAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["entryId"]), Index(value = ["accountId"]), Index(value = ["partyId"])]
)
data class JournalLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: Long,
    val accountId: Long,
    val partyId: Long? = null,
    val debitToman: Long = 0L,
    val creditToman: Long = 0L,
    val lineMemo: String = ""
)

@Serializable
@Entity(tableName = "cheques", indices = [Index(value = ["dueDateMillis"])])
data class ChequeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val direction: String, // RECEIVABLE, PAYABLE
    val sayadiId: String,
    val bankName: String,
    val amountToman: Long,
    val dueDateMillis: Long,
    val issueDateMillis: Long,
    val partyName: String,
    val partyId: Long? = null,
    val status: String = ChequeStatus.PENDING,
    val targetAccountId: Long? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "invoices",
    indices = [Index(value = ["invoiceNumber"], unique = true)]
)
data class InvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val type: String, // SALE, PURCHASE
    val dateMillis: Long,
    val sellerName: String,
    val sellerPhone: String = "",
    val sellerNationalId: String = "",
    val sellerEconomicCode: String = "",
    val buyerName: String,
    val buyerPhone: String = "",
    val buyerNationalId: String = "",
    val buyerEconomicCode: String = "",
    val partyId: Long? = null,
    val accountId: Long? = null,
    val isPaid: Boolean = true,
    val taxPercent: Int = 10,
    val discountTotalToman: Long = 0L,
    val subtotalToman: Long = 0L,
    val taxAmountToman: Long = 0L,
    val finalAmountToman: Long = 0L,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "invoice_items",
    foreignKeys = [
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["invoiceId"])]
)
data class InvoiceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val title: String,
    val quantity: Long,
    val unitPriceToman: Long,
    val discountToman: Long = 0L,
    val lineTotalToman: Long
)

@Serializable
@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val action: String,
    val entityType: String,
    val entityId: Long? = null,
    val details: String
)
