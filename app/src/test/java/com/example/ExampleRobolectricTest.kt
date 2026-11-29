package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.CurrencyUnit
import com.example.core.ParsedEntryKind
import com.example.data.local.ChequeDirection
import com.example.data.local.ChequeStatus
import com.example.data.local.GodLedgerDatabase
import com.example.data.repository.AccountingRepository
import com.example.domain.FinancialAssistantEngine
import com.example.domain.InvoiceLineInput
import com.example.domain.ManualVoucherLineInput
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: GodLedgerDatabase
    private lateinit var repository: AccountingRepository
    private lateinit var assistantEngine: FinancialAssistantEngine

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GodLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = AccountingRepository(db)
        assistantEngine = FinancialAssistantEngine(repository)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `read persian app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("دفتر کل | GOD LEDGER", appName)
    }

    @Test
    fun `double entry transactions maintain trial balance and profit loss accuracy`() = runTest {
        repository.ensureSeededAccounts()
        val accounts = repository.accountsWithBalancesFlow.first()
        val cashAccount = accounts.first { it.account.code == GodLedgerDatabase.CODE_TAFSILI_MAIN_CASH }.account
        val now = System.currentTimeMillis()

        // Record 15,000,000 Toman income & 4,000,000 Toman expense
        repository.recordQuickTransaction(
            kind = ParsedEntryKind.INCOME,
            amountToman = 15_000_000L,
            accountId = cashAccount.id,
            partyName = null,
            partyId = null,
            description = "فروش نقدی روزانه",
            dateMillis = now
        )
        repository.recordQuickTransaction(
            kind = ParsedEntryKind.EXPENSE,
            amountToman = 4_000_000L,
            accountId = cashAccount.id,
            partyName = null,
            partyId = null,
            description = "اجاره مغازه",
            dateMillis = now
        )

        val trial = repository.computeTrialBalance()
        val totalDebit = trial.sumOf { it.debitTurnoverToman }
        val totalCredit = trial.sumOf { it.creditTurnoverToman }
        assertEquals(totalDebit, totalCredit)
        assertEquals(19_000_000L, totalDebit)

        val pnl = repository.computeProfitAndLoss()
        assertEquals(15_000_000L, pnl.totalRevenueToman)
        assertEquals(4_000_000L, pnl.totalExpenseToman)
        assertEquals(11_000_000L, pnl.netProfitToman)

        val summary = repository.dashboardSummaryFlow.first()
        assertEquals(11_000_000L, summary.totalCashAndBankToman)
    }

    @Test
    fun `invoice creation and cheque clearance update ledger and assistant`() = runTest {
        repository.ensureSeededAccounts()
        val accounts = repository.accountsWithBalancesFlow.first()
        val cashId = accounts.first { it.account.code == GodLedgerDatabase.CODE_TAFSILI_MAIN_CASH }.account.id
        val now = System.currentTimeMillis()

        // Create unpaid credit sale invoice with 10% tax
        val inv = repository.createInvoiceWithItems(
            type = "SALE",
            dateMillis = now,
            sellerName = "فروشگاه ما",
            sellerPhone = "",
            sellerNationalId = "",
            sellerEconomicCode = "",
            buyerName = "آقای رضایی",
            buyerPhone = "09120000000",
            buyerNationalId = "",
            buyerEconomicCode = "",
            taxPercent = 10,
            isPaid = false,
            accountId = cashId,
            notes = "",
            itemsInput = listOf(InvoiceLineInput("سرامیک درجه یک", 10L, 1_000_000L, 0L))
        )
        assertEquals(10_000_000L, inv.invoice.subtotalToman)
        assertEquals(1_000_000L, inv.invoice.taxAmountToman)
        assertEquals(11_000_000L, inv.invoice.finalAmountToman)

        // Check debtor balance & assistant answer
        val debtorsAnswer = assistantEngine.answerQuestion("چه کسانی به من بدهکار هستند؟", CurrencyUnit.TOMAN)
        assertTrue(debtorsAnswer.contains("آقای رضایی"))

        // Register a 16-digit Sayadi receivable cheque and clear it
        val chqId = repository.saveCheque(
            direction = ChequeDirection.RECEIVABLE,
            sayadiId = "1234567890123456",
            bankName = "بانک ملت",
            amountToman = 5_000_000L,
            dueDateMillis = now + 86_400_000L,
            issueDateMillis = now,
            partyName = "آقای رضایی",
            notes = ""
        )
        repository.updateChequeStatus(chqId, ChequeStatus.CLEARED, cashId)

        val parties = repository.partiesWithBalancesFlow.first()
        val rezaei = parties.first { it.party.name == "آقای رضایی" }
        assertEquals(6_000_000L, rezaei.netBalanceToman)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `unbalanced manual journal voucher throws exception`() = runTest {
        repository.ensureSeededAccounts()
        val accounts = repository.accountsWithBalancesFlow.first()
        val a1 = accounts[0].account.id
        val a2 = accounts[1].account.id
        repository.recordManualJournalVoucher(
            dateMillis = System.currentTimeMillis(),
            description = "سند نامتوازن",
            lineInputs = listOf(
                ManualVoucherLineInput(accountId = a1, debitToman = 100_000L),
                ManualVoucherLineInput(accountId = a2, creditToman = 50_000L)
            )
        )
    }
}
