package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        LedgerAccountEntity::class,
        PartyEntity::class,
        JournalEntryEntity::class,
        JournalLineEntity::class,
        ChequeEntity::class,
        InvoiceEntity::class,
        InvoiceItemEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GodLedgerDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun partyDao(): PartyDao
    abstract fun journalDao(): JournalDao
    abstract fun chequeDao(): ChequeDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        const val CODE_KOL_ASSETS = "10"
        const val CODE_KOL_LIABILITIES = "20"
        const val CODE_KOL_EQUITY = "30"
        const val CODE_KOL_REVENUE = "40"
        const val CODE_KOL_EXPENSES = "50"

        const val CODE_MOEIN_CASH = "1001"
        const val CODE_MOEIN_BANK = "1002"
        const val CODE_MOEIN_AR = "1003" // بدهکاران / حساب‌های دریافتنی
        const val CODE_MOEIN_CHEQUE_REC = "1004" // اسناد دریافتنی

        const val CODE_MOEIN_AP = "2001" // بستانکاران / حساب‌های پرداختنی
        const val CODE_MOEIN_CHEQUE_PAY = "2002" // اسناد پرداختنی
        const val CODE_MOEIN_TAX_PAY = "2003" // مالیات ارزش افزوده

        const val CODE_MOEIN_CAPITAL = "3001" // سرمایه اولیه
        const val CODE_MOEIN_SALES = "4001" // درآمد فروش کالا و خدمات
        const val CODE_MOEIN_OTHER_INCOME = "4002" // سایر درآمدها
        const val CODE_MOEIN_PURCHASES = "5001" // خرید کالا و بهای تمام‌شده
        const val CODE_MOEIN_OPERATING_EXPENSE = "5002" // هزینه‌های روزانه و جاری

        const val CODE_TAFSILI_MAIN_CASH = "100101"

        val defaultAccounts: List<LedgerAccountEntity> = listOf(
            // حساب‌های کل
            LedgerAccountEntity(code = CODE_KOL_ASSETS, name = "دارایی‌های جاری", level = AccountLevel.KOL, category = AccountCategory.ASSET, normalBalance = NormalBalance.DEBIT, isSystem = true),
            LedgerAccountEntity(code = CODE_KOL_LIABILITIES, name = "بدهی‌های جاری", level = AccountLevel.KOL, category = AccountCategory.LIABILITY, normalBalance = NormalBalance.CREDIT, isSystem = true),
            LedgerAccountEntity(code = CODE_KOL_EQUITY, name = "سرمایه و حقوق مالکانه", level = AccountLevel.KOL, category = AccountCategory.EQUITY, normalBalance = NormalBalance.CREDIT, isSystem = true),
            LedgerAccountEntity(code = CODE_KOL_REVENUE, name = "درآمدها", level = AccountLevel.KOL, category = AccountCategory.REVENUE, normalBalance = NormalBalance.CREDIT, isSystem = true),
            LedgerAccountEntity(code = CODE_KOL_EXPENSES, name = "هزینه‌ها و بهای تمام‌شده", level = AccountLevel.KOL, category = AccountCategory.EXPENSE, normalBalance = NormalBalance.DEBIT, isSystem = true),

            // حساب‌های معین
            LedgerAccountEntity(code = CODE_MOEIN_CASH, name = "صندوق‌ها", level = AccountLevel.MOEIN, parentCode = CODE_KOL_ASSETS, category = AccountCategory.ASSET, normalBalance = NormalBalance.DEBIT, isSystem = true),
            LedgerAccountEntity(code = CODE_MOEIN_BANK, name = "موجودی بانک‌ها", level = AccountLevel.MOEIN, parentCode = CODE_KOL_ASSETS, category = AccountCategory.ASSET, normalBalance = NormalBalance.DEBIT, isSystem = true),
            LedgerAccountEntity(code = CODE_MOEIN_AR, name = "حساب‌های دریافتنی (بدهکاران)", level = AccountLevel.MOEIN, parentCode = CODE_KOL_ASSETS, category = AccountCategory.ASSET, normalBalance = NormalBalance.DEBIT, isSystem = true),
            LedgerAccountEntity(code = CODE_MOEIN_CHEQUE_REC, name = "اسناد دریافتنی (چک‌ها)", level = AccountLevel.MOEIN, parentCode = CODE_KOL_ASSETS, category = AccountCategory.ASSET, normalBalance = NormalBalance.DEBIT, isSystem = true),

            LedgerAccountEntity(code = CODE_MOEIN_AP, name = "حساب‌های پرداختنی (بستانکاران)", level = AccountLevel.MOEIN, parentCode = CODE_KOL_LIABILITIES, category = AccountCategory.LIABILITY, normalBalance = NormalBalance.CREDIT, isSystem = true),
            LedgerAccountEntity(code = CODE_MOEIN_CHEQUE_PAY, name = "اسناد پرداختنی (چک‌ها)", level = AccountLevel.MOEIN, parentCode = CODE_KOL_LIABILITIES, category = AccountCategory.LIABILITY, normalBalance = NormalBalance.CREDIT, isSystem = true),
            LedgerAccountEntity(code = CODE_MOEIN_TAX_PAY, name = "مالیات بر ارزش افزوده", level = AccountLevel.MOEIN, parentCode = CODE_KOL_LIABILITIES, category = AccountCategory.LIABILITY, normalBalance = NormalBalance.CREDIT, isSystem = true),

            LedgerAccountEntity(code = CODE_MOEIN_CAPITAL, name = "سرمایه اولیه", level = AccountLevel.MOEIN, parentCode = CODE_KOL_EQUITY, category = AccountCategory.EQUITY, normalBalance = NormalBalance.CREDIT, isSystem = true),
            LedgerAccountEntity(code = CODE_MOEIN_SALES, name = "درآمد فروش کالا و خدمات", level = AccountLevel.MOEIN, parentCode = CODE_KOL_REVENUE, category = AccountCategory.REVENUE, normalBalance = NormalBalance.CREDIT, isSystem = true),
            LedgerAccountEntity(code = CODE_MOEIN_OTHER_INCOME, name = "سایر درآمدها", level = AccountLevel.MOEIN, parentCode = CODE_KOL_REVENUE, category = AccountCategory.REVENUE, normalBalance = NormalBalance.CREDIT, isSystem = true),
            LedgerAccountEntity(code = CODE_MOEIN_PURCHASES, name = "خرید کالا و خدمات", level = AccountLevel.MOEIN, parentCode = CODE_KOL_EXPENSES, category = AccountCategory.EXPENSE, normalBalance = NormalBalance.DEBIT, isSystem = true),
            LedgerAccountEntity(code = CODE_MOEIN_OPERATING_EXPENSE, name = "هزینه‌های روزانه و جاری", level = AccountLevel.MOEIN, parentCode = CODE_KOL_EXPENSES, category = AccountCategory.EXPENSE, normalBalance = NormalBalance.DEBIT, isSystem = true),

            // حساب‌های تفصیلی پیش‌فرض صندوق و بانک‌های ایرانی
            LedgerAccountEntity(code = CODE_TAFSILI_MAIN_CASH, name = "صندوق اصلی فروشگاه", level = AccountLevel.TAFSILI, parentCode = CODE_MOEIN_CASH, category = AccountCategory.ASSET, normalBalance = NormalBalance.DEBIT, isCashBox = true, isSystem = true),
            LedgerAccountEntity(code = "100201", name = "بانک ملت", level = AccountLevel.TAFSILI, parentCode = CODE_MOEIN_BANK, category = AccountCategory.ASSET, normalBalance = NormalBalance.DEBIT, bankName = "بانک ملت", isSystem = false),
            LedgerAccountEntity(code = "100202", name = "بانک ملی", level = AccountLevel.TAFSILI, parentCode = CODE_MOEIN_BANK, category = AccountCategory.ASSET, normalBalance = NormalBalance.DEBIT, bankName = "بانک ملی", isSystem = false),
            LedgerAccountEntity(code = "100203", name = "بانک صادرات", level = AccountLevel.TAFSILI, parentCode = CODE_MOEIN_BANK, category = AccountCategory.ASSET, normalBalance = NormalBalance.DEBIT, bankName = "بانک صادرات", isSystem = false),
            LedgerAccountEntity(code = "100204", name = "بانک تجارت", level = AccountLevel.TAFSILI, parentCode = CODE_MOEIN_BANK, category = AccountCategory.ASSET, normalBalance = NormalBalance.DEBIT, bankName = "بانک تجارت", isSystem = false),
            LedgerAccountEntity(code = "100205", name = "بانک سپه", level = AccountLevel.TAFSILI, parentCode = CODE_MOEIN_BANK, category = AccountCategory.ASSET, normalBalance = NormalBalance.DEBIT, bankName = "بانک سپه", isSystem = false),
            LedgerAccountEntity(code = "100206", name = "بانک پاسارگاد", level = AccountLevel.TAFSILI, parentCode = CODE_MOEIN_BANK, category = AccountCategory.ASSET, normalBalance = NormalBalance.DEBIT, bankName = "بانک پاسارگاد", isSystem = false),
            LedgerAccountEntity(code = "100207", name = "بانک سامان", level = AccountLevel.TAFSILI, parentCode = CODE_MOEIN_BANK, category = AccountCategory.ASSET, normalBalance = NormalBalance.DEBIT, bankName = "بانک سامان", isSystem = false)
        )

        fun createCallback(databaseProvider: () -> GodLedgerDatabase): Callback {
            return object : Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    CoroutineScope(Dispatchers.IO).launch {
                        databaseProvider().accountDao().insertAll(defaultAccounts)
                    }
                }
            }
        }
    }
}
