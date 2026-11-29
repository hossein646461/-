package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.JalaliCalendar
import com.example.core.ParsedEntryKind
import com.example.core.PersianFormatters
import com.example.core.SecurityCrypto
import com.example.data.local.*
import com.example.domain.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class AccountingRepository @Inject constructor(
    private val db: GodLedgerDatabase
) {
    private val accountDao = db.accountDao()
    private val partyDao = db.partyDao()
    private val journalDao = db.journalDao()
    private val chequeDao = db.chequeDao()
    private val invoiceDao = db.invoiceDao()
    private val auditLogDao = db.auditLogDao()

    private val backupJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val accountsFlow: Flow<List<LedgerAccountEntity>> = accountDao.observeAll()
    val partiesFlow: Flow<List<PartyEntity>> = partyDao.observeAll()
    val chequesFlow: Flow<List<ChequeEntity>> = chequeDao.observeAll()
    val auditLogsFlow: Flow<List<AuditLogEntity>> = auditLogDao.observeRecent()

    val accountsWithBalancesFlow: Flow<List<AccountWithBalance>> = combine(
        accountDao.observeAll(),
        journalDao.observeLines()
    ) { accounts, lines ->
        val byAccount = lines.groupBy { it.accountId }
        accounts.map { account ->
            val accLines = byAccount[account.id].orEmpty()
            val debit = accLines.sumOf { it.debitToman }
            val credit = accLines.sumOf { it.creditToman }
            val balance = if (account.normalBalance == NormalBalance.DEBIT) {
                account.openingBalanceToman + debit - credit
            } else {
                account.openingBalanceToman + credit - debit
            }
            AccountWithBalance(
                account = account,
                totalDebitToman = debit,
                totalCreditToman = credit,
                balanceToman = balance
            )
        }
    }

    val journalEntriesWithLinesFlow: Flow<List<JournalEntryWithLines>> = combine(
        journalDao.observeEntries(),
        journalDao.observeLines(),
        accountDao.observeAll(),
        partyDao.observeAll()
    ) { entries, lines, accounts, parties ->
        val accMap = accounts.associateBy { it.id }
        val partyMap = parties.associateBy { it.id }
        val linesByEntry = lines.groupBy { it.entryId }
        entries.map { entry ->
            val entryLines = linesByEntry[entry.id].orEmpty().map { line ->
                val acc = accMap[line.accountId]
                val p = line.partyId?.let { partyMap[it] }
                JournalLineDetail(
                    line = line,
                    accountName = acc?.name ?: "حساب نامشخص",
                    accountCode = acc?.code ?: "-",
                    partyName = p?.name
                )
            }
            JournalEntryWithLines(
                entry = entry,
                lines = entryLines,
                partyName = entry.partyId?.let { partyMap[it]?.name }
            )
        }
    }

    val partiesWithBalancesFlow: Flow<List<PartyWithBalance>> = combine(
        partyDao.observeAll(),
        journalDao.observeLines(),
        accountDao.observeAll(),
        invoiceDao.observeInvoices()
    ) { parties, lines, accounts, invoices ->
        val arAccountId = accounts.firstOrNull { it.code == GodLedgerDatabase.CODE_MOEIN_AR }?.id
        val apAccountId = accounts.firstOrNull { it.code == GodLedgerDatabase.CODE_MOEIN_AP }?.id
        val linesByParty = lines.filter { it.partyId != null }.groupBy { it.partyId!! }
        val invoicesByParty = invoices.filter { it.partyId != null }.groupBy { it.partyId!! }

        parties.map { party ->
            val pLines = linesByParty[party.id].orEmpty()
            val arDebit = pLines.filter { it.accountId == arAccountId }.sumOf { it.debitToman }
            val arCredit = pLines.filter { it.accountId == arAccountId }.sumOf { it.creditToman }
            val apCredit = pLines.filter { it.accountId == apAccountId }.sumOf { it.creditToman }
            val apDebit = pLines.filter { it.accountId == apAccountId }.sumOf { it.debitToman }

            val receivableNet = arDebit - arCredit
            val payableNet = apCredit - apDebit
            val net = receivableNet - payableNet

            val pInvoices = invoicesByParty[party.id].orEmpty()
            val sales = pInvoices.filter { it.type == "SALE" }.sumOf { it.finalAmountToman }
            val purchases = pInvoices.filter { it.type == "PURCHASE" }.sumOf { it.finalAmountToman }

            PartyWithBalance(
                party = party,
                receivableToman = receivableNet.coerceAtLeast(0L),
                payableToman = payableNet.coerceAtLeast(0L),
                netBalanceToman = net,
                totalSalesToman = sales,
                totalPurchasesToman = purchases
            )
        }
    }

    val invoicesWithItemsFlow: Flow<List<InvoiceWithItems>> = combine(
        invoiceDao.observeInvoices(),
        invoiceDao.observeItems()
    ) { invoices, items ->
        val byInvoice = items.groupBy { it.invoiceId }
        invoices.map { inv ->
            InvoiceWithItems(inv, byInvoice[inv.id].orEmpty())
        }
    }

    val dashboardSummaryFlow: Flow<DashboardSummary> = combine(
        accountsWithBalancesFlow,
        partiesWithBalancesFlow,
        journalEntriesWithLinesFlow,
        chequesFlow
    ) { accounts, parties, entries, cheques ->
        val cashAndBank = accounts.filter {
            it.account.level == AccountLevel.TAFSILI &&
                (it.account.parentCode == GodLedgerDatabase.CODE_MOEIN_CASH ||
                    it.account.parentCode == GodLedgerDatabase.CODE_MOEIN_BANK)
        }.sumOf { it.balanceToman }

        val receivables = parties.sumOf { if (it.netBalanceToman > 0) it.netBalanceToman else 0L }
        val payables = parties.sumOf { if (it.netBalanceToman < 0) abs(it.netBalanceToman) else 0L }

        val (monthStart, monthEnd) = JalaliCalendar.currentMonthRangeMillis()
        val accMap = accounts.associateBy { it.account.id }
        var monthlyIncome = 0L
        var monthlyExpense = 0L
        for (ewl in entries) {
            if (ewl.entry.dateMillis in monthStart..monthEnd) {
                for (l in ewl.lines) {
                    val cat = accMap[l.line.accountId]?.account?.category
                    if (cat == AccountCategory.REVENUE) {
                        monthlyIncome += (l.line.creditToman - l.line.debitToman)
                    } else if (cat == AccountCategory.EXPENSE) {
                        monthlyExpense += (l.line.debitToman - l.line.creditToman)
                    }
                }
            }
        }

        val now = System.currentTimeMillis()
        val in14Days = now + 14L * 86_400_000L
        val upcomingCheques = cheques.filter {
            it.status == ChequeStatus.PENDING && it.dueDateMillis <= in14Days
        }

        DashboardSummary(
            totalCashAndBankToman = cashAndBank,
            totalReceivablesToman = receivables,
            totalPayablesToman = payables,
            monthlyIncomeToman = monthlyIncome,
            monthlyExpenseToman = monthlyExpense,
            monthlyProfitToman = monthlyIncome - monthlyExpense,
            transactionCount = entries.size,
            upcomingChequesCount = upcomingCheques.size,
            upcomingChequesAmountToman = upcomingCheques.sumOf { it.amountToman }
        )
    }

    suspend fun ensureSeededAccounts() {
        if (accountDao.getAll().isEmpty()) {
            accountDao.insertAll(GodLedgerDatabase.defaultAccounts)
        }
    }

    suspend fun recordQuickTransaction(
        kind: ParsedEntryKind,
        amountToman: Long,
        accountId: Long,
        partyName: String?,
        partyId: Long?,
        description: String,
        dateMillis: Long,
        isCreditSettlement: Boolean = false
    ): Long {
        require(amountToman > 0L) { "مبلغ تراکنش باید بزرگتر از صفر باشد." }
        ensureSeededAccounts()

        return db.withTransaction {
            val resolvedPartyId = when {
                partyId != null -> partyId
                !partyName.isNullOrBlank() -> findOrCreateParty(partyName.trim())
                else -> null
            }

            val refHash = computeSignatureHash("${kind.name}|$amountToman|$accountId|${resolvedPartyId ?: 0}|${description.trim()}|${JalaliCalendar.fromEpochMillis(dateMillis).toSortableInt()}")
            val recentDuplicate = journalDao.countRecentByHash(refHash, System.currentTimeMillis() - 15_000L)
            require(recentDuplicate == 0) { "این سند به‌تازگی ثبت شده است (جلوگیری از ثبت تکراری)." }

            val arId = requireAccount(GodLedgerDatabase.CODE_MOEIN_AR).id
            val apId = requireAccount(GodLedgerDatabase.CODE_MOEIN_AP).id
            val salesId = requireAccount(GodLedgerDatabase.CODE_MOEIN_SALES).id
            val otherIncomeId = requireAccount(GodLedgerDatabase.CODE_MOEIN_OTHER_INCOME).id
            val purchasesId = requireAccount(GodLedgerDatabase.CODE_MOEIN_PURCHASES).id
            val opExpenseId = requireAccount(GodLedgerDatabase.CODE_MOEIN_OPERATING_EXPENSE).id

            val entryType: String
            val lines = mutableListOf<JournalLineEntity>()

            when (kind) {
                ParsedEntryKind.RECEIPT -> {
                    entryType = EntryType.RECEIPT
                    lines += JournalLineEntity(entryId = 0, accountId = accountId, debitToman = amountToman, lineMemo = description)
                    val creditAccount = if (resolvedPartyId != null) arId else salesId
                    lines += JournalLineEntity(entryId = 0, accountId = creditAccount, partyId = resolvedPartyId, creditToman = amountToman, lineMemo = description)
                }
                ParsedEntryKind.PAYMENT -> {
                    entryType = EntryType.PAYMENT
                    val debitAccount = when {
                        resolvedPartyId != null && isCreditSettlement -> apId
                        resolvedPartyId != null -> apId
                        else -> purchasesId
                    }
                    lines += JournalLineEntity(entryId = 0, accountId = debitAccount, partyId = resolvedPartyId, debitToman = amountToman, lineMemo = description)
                    lines += JournalLineEntity(entryId = 0, accountId = accountId, creditToman = amountToman, lineMemo = description)
                }
                ParsedEntryKind.EXPENSE -> {
                    entryType = EntryType.EXPENSE
                    lines += JournalLineEntity(entryId = 0, accountId = opExpenseId, partyId = resolvedPartyId, debitToman = amountToman, lineMemo = description)
                    lines += JournalLineEntity(entryId = 0, accountId = accountId, creditToman = amountToman, lineMemo = description)
                }
                ParsedEntryKind.INCOME -> {
                    entryType = EntryType.INCOME
                    lines += JournalLineEntity(entryId = 0, accountId = accountId, debitToman = amountToman, lineMemo = description)
                    lines += JournalLineEntity(entryId = 0, accountId = otherIncomeId, partyId = resolvedPartyId, creditToman = amountToman, lineMemo = description)
                }
            }

            val docNumber = journalDao.getMaxDocNumber() + 1L
            val jalaliKey = JalaliCalendar.fromEpochMillis(dateMillis).formatNumeric(false)
            val entryId = journalDao.insertBalancedEntry(
                JournalEntryEntity(
                    docNumber = docNumber,
                    dateMillis = dateMillis,
                    jalaliDateKey = jalaliKey,
                    entryType = entryType,
                    description = description.ifBlank { kind.persianTitle },
                    referenceHash = refHash,
                    partyId = resolvedPartyId,
                    totalAmountToman = amountToman
                ),
                lines
            )
            auditLogDao.insert(
                AuditLogEntity(
                    action = "ثبت سند ${kind.persianTitle}",
                    entityType = "JournalEntry",
                    entityId = entryId,
                    details = "سند شماره ${PersianFormatters.toPersianDigits(docNumber.toString())} به مبلغ ${PersianFormatters.formatMoney(amountToman, com.example.core.CurrencyUnit.TOMAN)} ثبت شد."
                )
            )
            entryId
        }
    }

    suspend fun recordTransfer(
        fromAccountId: Long,
        toAccountId: Long,
        amountToman: Long,
        description: String,
        dateMillis: Long
    ): Long {
        require(fromAccountId != toAccountId) { "حساب مبدا و مقصد نمی‌توانند یکسان باشند." }
        require(amountToman > 0L) { "مبلغ انتقال باید بزرگتر از صفر باشد." }

        return db.withTransaction {
            val docNumber = journalDao.getMaxDocNumber() + 1L
            val jalaliKey = JalaliCalendar.fromEpochMillis(dateMillis).formatNumeric(false)
            val memo = description.ifBlank { "انتقال وجه بین حساب‌ها" }
            val lines = listOf(
                JournalLineEntity(entryId = 0, accountId = toAccountId, debitToman = amountToman, lineMemo = memo),
                JournalLineEntity(entryId = 0, accountId = fromAccountId, creditToman = amountToman, lineMemo = memo)
            )
            val entryId = journalDao.insertBalancedEntry(
                JournalEntryEntity(
                    docNumber = docNumber,
                    dateMillis = dateMillis,
                    jalaliDateKey = jalaliKey,
                    entryType = EntryType.TRANSFER,
                    description = memo,
                    referenceHash = computeSignatureHash("TRANSFER|$fromAccountId|$toAccountId|$amountToman|$jalaliKey"),
                    totalAmountToman = amountToman
                ),
                lines
            )
            auditLogDao.insert(
                AuditLogEntity(
                    action = "انتقال وجه",
                    entityType = "JournalEntry",
                    entityId = entryId,
                    details = "انتقال ${PersianFormatters.formatMoney(amountToman, com.example.core.CurrencyUnit.TOMAN)} ثبت شد."
                )
            )
            entryId
        }
    }

    suspend fun recordManualJournalVoucher(
        dateMillis: Long,
        description: String,
        lineInputs: List<ManualVoucherLineInput>
    ): Long {
        require(description.isNotBlank()) { "شرح سند الزامی است." }
        require(lineInputs.size >= 2) { "حداقل دو ردیف برای توازن سند لازم است." }
        val totalDebit = lineInputs.sumOf { it.debitToman }
        val totalCredit = lineInputs.sumOf { it.creditToman }
        require(totalDebit > 0L && totalDebit == totalCredit) {
            "سند تراز نیست! جمع بدهکار و بستانکار باید برابر و غیرصفر باشد."
        }

        return db.withTransaction {
            val docNumber = journalDao.getMaxDocNumber() + 1L
            val jalaliKey = JalaliCalendar.fromEpochMillis(dateMillis).formatNumeric(false)
            val lines = lineInputs.map {
                JournalLineEntity(
                    entryId = 0,
                    accountId = it.accountId,
                    partyId = it.partyId,
                    debitToman = it.debitToman,
                    creditToman = it.creditToman,
                    lineMemo = it.memo.ifBlank { description }
                )
            }
            val entryId = journalDao.insertBalancedEntry(
                JournalEntryEntity(
                    docNumber = docNumber,
                    dateMillis = dateMillis,
                    jalaliDateKey = jalaliKey,
                    entryType = EntryType.MANUAL,
                    description = description,
                    referenceHash = computeSignatureHash("MANUAL|$docNumber|$totalDebit"),
                    totalAmountToman = totalDebit
                ),
                lines
            )
            auditLogDao.insert(
                AuditLogEntity(
                    action = "ثبت سند روزنامه دستی",
                    entityType = "JournalEntry",
                    entityId = entryId,
                    details = "سند شماره ${PersianFormatters.toPersianDigits(docNumber.toString())} تراز ثبت شد."
                )
            )
            entryId
        }
    }

    suspend fun deleteJournalEntry(entryId: Long) {
        db.withTransaction {
            journalDao.deleteEntryById(entryId)
            auditLogDao.insert(
                AuditLogEntity(
                    action = "حذف سند حسابداری",
                    entityType = "JournalEntry",
                    entityId = entryId,
                    details = "سند با شناسه $entryId حذف گردید."
                )
            )
        }
    }

    suspend fun createInvoiceWithItems(
        type: String, // SALE or PURCHASE
        dateMillis: Long,
        sellerName: String,
        sellerPhone: String,
        sellerNationalId: String,
        sellerEconomicCode: String,
        buyerName: String,
        buyerPhone: String,
        buyerNationalId: String,
        buyerEconomicCode: String,
        taxPercent: Int,
        isPaid: Boolean,
        accountId: Long?,
        notes: String,
        itemsInput: List<InvoiceLineInput>
    ): InvoiceWithItems {
        require(itemsInput.isNotEmpty()) { "حداقل یک قلم کالا یا خدمات وارد کنید." }
        ensureSeededAccounts()

        return db.withTransaction {
            val jDate = JalaliCalendar.fromEpochMillis(dateMillis)
            val seq = invoiceDao.countInvoices() + 1001L
            val invoiceNumber = "${jDate.year}-$seq"

            val itemEntitiesPreview = itemsInput.map { input ->
                val gross = input.quantity * input.unitPriceToman
                val lineTotal = (gross - input.discountToman).coerceAtLeast(0L)
                InvoiceItemEntity(
                    invoiceId = 0L,
                    title = input.title.trim(),
                    quantity = input.quantity,
                    unitPriceToman = input.unitPriceToman,
                    discountToman = input.discountToman,
                    lineTotalToman = lineTotal
                )
            }
            val subtotal = itemEntitiesPreview.sumOf { it.quantity * it.unitPriceToman }
            val discountTotal = itemEntitiesPreview.sumOf { it.discountToman }
            val taxable = (subtotal - discountTotal).coerceAtLeast(0L)
            val taxAmount = (taxable * taxPercent.toLong()) / 100L
            val finalAmount = taxable + taxAmount
            require(finalAmount > 0L) { "مبلغ نهایی فاکتور باید بزرگتر از صفر باشد." }

            val counterpartyName = if (type == "SALE") buyerName.trim() else sellerName.trim()
            val partyId = if (counterpartyName.isNotBlank()) findOrCreateParty(counterpartyName, if (type == "SALE") "CUSTOMER" else "VENDOR") else null

            val invoice = InvoiceEntity(
                invoiceNumber = invoiceNumber,
                type = type,
                dateMillis = dateMillis,
                sellerName = sellerName.trim(),
                sellerPhone = sellerPhone.trim(),
                sellerNationalId = sellerNationalId.trim(),
                sellerEconomicCode = sellerEconomicCode.trim(),
                buyerName = buyerName.trim(),
                buyerPhone = buyerPhone.trim(),
                buyerNationalId = buyerNationalId.trim(),
                buyerEconomicCode = buyerEconomicCode.trim(),
                partyId = partyId,
                accountId = accountId,
                isPaid = isPaid,
                taxPercent = taxPercent,
                discountTotalToman = discountTotal,
                subtotalToman = subtotal,
                taxAmountToman = taxAmount,
                finalAmountToman = finalAmount,
                notes = notes.trim()
            )
            val invId = invoiceDao.insertInvoice(invoice)
            val boundItems = itemEntitiesPreview.map { it.copy(invoiceId = invId) }
            invoiceDao.insertItems(boundItems)

            // Post balanced Double-Entry Journal for Invoice
            val cashOrBankId = accountId ?: requireAccount(GodLedgerDatabase.CODE_TAFSILI_MAIN_CASH).id
            val arId = requireAccount(GodLedgerDatabase.CODE_MOEIN_AR).id
            val apId = requireAccount(GodLedgerDatabase.CODE_MOEIN_AP).id
            val salesId = requireAccount(GodLedgerDatabase.CODE_MOEIN_SALES).id
            val purchasesId = requireAccount(GodLedgerDatabase.CODE_MOEIN_PURCHASES).id
            val taxId = requireAccount(GodLedgerDatabase.CODE_MOEIN_TAX_PAY).id

            val docNumber = journalDao.getMaxDocNumber() + 1L
            val jalaliKey = jDate.formatNumeric(false)
            val desc = if (type == "SALE") "فاکتور فروش شماره $invoiceNumber - $buyerName" else "فاکتور خرید شماره $invoiceNumber - $sellerName"

            val lines = mutableListOf<JournalLineEntity>()
            if (type == "SALE") {
                val debitAcc = if (isPaid) cashOrBankId else arId
                lines += JournalLineEntity(entryId = 0, accountId = debitAcc, partyId = if (isPaid) null else partyId, debitToman = finalAmount, lineMemo = desc)
                lines += JournalLineEntity(entryId = 0, accountId = salesId, partyId = partyId, creditToman = taxable, lineMemo = desc)
                if (taxAmount > 0L) {
                    lines += JournalLineEntity(entryId = 0, accountId = taxId, creditToman = taxAmount, lineMemo = "مالیات فاکتور $invoiceNumber")
                }
            } else {
                val creditAcc = if (isPaid) cashOrBankId else apId
                lines += JournalLineEntity(entryId = 0, accountId = purchasesId, partyId = partyId, debitToman = taxable, lineMemo = desc)
                if (taxAmount > 0L) {
                    lines += JournalLineEntity(entryId = 0, accountId = taxId, debitToman = taxAmount, lineMemo = "مالیات خرید $invoiceNumber")
                }
                lines += JournalLineEntity(entryId = 0, accountId = creditAcc, partyId = if (isPaid) null else partyId, creditToman = finalAmount, lineMemo = desc)
            }

            journalDao.insertBalancedEntry(
                JournalEntryEntity(
                    docNumber = docNumber,
                    dateMillis = dateMillis,
                    jalaliDateKey = jalaliKey,
                    entryType = if (type == "SALE") EntryType.SALES_INVOICE else EntryType.PURCHASE_INVOICE,
                    description = desc,
                    referenceHash = computeSignatureHash("INV|$invoiceNumber"),
                    partyId = partyId,
                    invoiceId = invId,
                    totalAmountToman = finalAmount
                ),
                lines
            )
            auditLogDao.insert(
                AuditLogEntity(
                    action = if (type == "SALE") "صدور فاکتور فروش" else "ثبت فاکتور خرید",
                    entityType = "Invoice",
                    entityId = invId,
                    details = "فاکتور $invoiceNumber به مبلغ ${PersianFormatters.formatMoney(finalAmount, com.example.core.CurrencyUnit.TOMAN)} ثبت شد."
                )
            )
            InvoiceWithItems(invoice.copy(id = invId), boundItems)
        }
    }

    suspend fun saveCheque(
        direction: String,
        sayadiId: String,
        bankName: String,
        amountToman: Long,
        dueDateMillis: Long,
        issueDateMillis: Long,
        partyName: String,
        notes: String
    ): Long {
        require(PersianFormatters.isValidSayadiId(sayadiId)) { "شماره صیادی باید دقیقاً ۱۶ رقم باشد." }
        require(amountToman > 0L) { "مبلغ چک باید بزرگتر از صفر باشد." }
        require(partyName.isNotBlank()) { "نام صادرکننده یا دریافت‌کننده الزامی است." }
        ensureSeededAccounts()

        return db.withTransaction {
            val normalizedSayadi = PersianFormatters.toEnglishDigits(sayadiId).filter { it.isDigit() }
            val partyId = findOrCreateParty(partyName.trim())
            val chequeId = chequeDao.insert(
                ChequeEntity(
                    direction = direction,
                    sayadiId = normalizedSayadi,
                    bankName = bankName.trim(),
                    amountToman = amountToman,
                    dueDateMillis = dueDateMillis,
                    issueDateMillis = issueDateMillis,
                    partyName = partyName.trim(),
                    partyId = partyId,
                    status = ChequeStatus.PENDING,
                    notes = notes.trim()
                )
            )

            // Post Cheque Issuance / Receipt in Accounting Ledger (اسناد دریافتنی/پرداختنی)
            val recChequeAcc = requireAccount(GodLedgerDatabase.CODE_MOEIN_CHEQUE_REC).id
            val payChequeAcc = requireAccount(GodLedgerDatabase.CODE_MOEIN_CHEQUE_PAY).id
            val arAcc = requireAccount(GodLedgerDatabase.CODE_MOEIN_AR).id
            val apAcc = requireAccount(GodLedgerDatabase.CODE_MOEIN_AP).id
            val docNumber = journalDao.getMaxDocNumber() + 1L
            val jalaliKey = JalaliCalendar.fromEpochMillis(issueDateMillis).formatNumeric(false)
            val desc = if (direction == ChequeDirection.RECEIVABLE) {
                "دریافت چک صیادی $normalizedSayadi از $partyName"
            } else {
                "صدور چک صیادی $normalizedSayadi به $partyName"
            }
            val lines = if (direction == ChequeDirection.RECEIVABLE) {
                listOf(
                    JournalLineEntity(entryId = 0, accountId = recChequeAcc, partyId = partyId, debitToman = amountToman, lineMemo = desc),
                    JournalLineEntity(entryId = 0, accountId = arAcc, partyId = partyId, creditToman = amountToman, lineMemo = desc)
                )
            } else {
                listOf(
                    JournalLineEntity(entryId = 0, accountId = apAcc, partyId = partyId, debitToman = amountToman, lineMemo = desc),
                    JournalLineEntity(entryId = 0, accountId = payChequeAcc, partyId = partyId, creditToman = amountToman, lineMemo = desc)
                )
            }
            journalDao.insertBalancedEntry(
                JournalEntryEntity(
                    docNumber = docNumber,
                    dateMillis = issueDateMillis,
                    jalaliDateKey = jalaliKey,
                    entryType = EntryType.CHEQUE_CLEAR,
                    description = desc,
                    referenceHash = computeSignatureHash("CHQ_REG|$chequeId|$normalizedSayadi"),
                    partyId = partyId,
                    chequeId = chequeId,
                    totalAmountToman = amountToman
                ),
                lines
            )
            auditLogDao.insert(
                AuditLogEntity(
                    action = "ثبت چک صیادی",
                    entityType = "Cheque",
                    entityId = chequeId,
                    details = desc
                )
            )
            chequeId
        }
    }

    suspend fun updateChequeStatus(
        chequeId: Long,
        newStatus: String,
        targetBankAccountId: Long? = null
    ) {
        db.withTransaction {
            val cheque = chequeDao.getById(chequeId) ?: return@withTransaction
            if (cheque.status == newStatus) return@withTransaction
            val wasPending = cheque.status == ChequeStatus.PENDING
            chequeDao.update(cheque.copy(status = newStatus, targetAccountId = targetBankAccountId ?: cheque.targetAccountId))

            if (wasPending && newStatus == ChequeStatus.CLEARED) {
                val bankId = targetBankAccountId ?: requireAccount(GodLedgerDatabase.CODE_TAFSILI_MAIN_CASH).id
                val recChequeAcc = requireAccount(GodLedgerDatabase.CODE_MOEIN_CHEQUE_REC).id
                val payChequeAcc = requireAccount(GodLedgerDatabase.CODE_MOEIN_CHEQUE_PAY).id
                val now = System.currentTimeMillis()
                val docNumber = journalDao.getMaxDocNumber() + 1L
                val desc = "وصول چک صیادی ${cheque.sayadiId} (${cheque.partyName})"
                val lines = if (cheque.direction == ChequeDirection.RECEIVABLE) {
                    listOf(
                        JournalLineEntity(entryId = 0, accountId = bankId, debitToman = cheque.amountToman, lineMemo = desc),
                        JournalLineEntity(entryId = 0, accountId = recChequeAcc, partyId = cheque.partyId, creditToman = cheque.amountToman, lineMemo = desc)
                    )
                } else {
                    listOf(
                        JournalLineEntity(entryId = 0, accountId = payChequeAcc, partyId = cheque.partyId, debitToman = cheque.amountToman, lineMemo = desc),
                        JournalLineEntity(entryId = 0, accountId = bankId, creditToman = cheque.amountToman, lineMemo = desc)
                    )
                }
                journalDao.insertBalancedEntry(
                    JournalEntryEntity(
                        docNumber = docNumber,
                        dateMillis = now,
                        jalaliDateKey = JalaliCalendar.fromEpochMillis(now).formatNumeric(false),
                        entryType = EntryType.CHEQUE_CLEAR,
                        description = desc,
                        referenceHash = computeSignatureHash("CHQ_CLR|$chequeId"),
                        partyId = cheque.partyId,
                        chequeId = chequeId,
                        totalAmountToman = cheque.amountToman
                    ),
                    lines
                )
            } else if (wasPending && newStatus == ChequeStatus.BOUNCED) {
                // Reverse cheque back to Receivable/Payable
                val recChequeAcc = requireAccount(GodLedgerDatabase.CODE_MOEIN_CHEQUE_REC).id
                val payChequeAcc = requireAccount(GodLedgerDatabase.CODE_MOEIN_CHEQUE_PAY).id
                val arAcc = requireAccount(GodLedgerDatabase.CODE_MOEIN_AR).id
                val apAcc = requireAccount(GodLedgerDatabase.CODE_MOEIN_AP).id
                val now = System.currentTimeMillis()
                val docNumber = journalDao.getMaxDocNumber() + 1L
                val desc = "برگشت خوردن چک صیادی ${cheque.sayadiId} (${cheque.partyName})"
                val lines = if (cheque.direction == ChequeDirection.RECEIVABLE) {
                    listOf(
                        JournalLineEntity(entryId = 0, accountId = arAcc, partyId = cheque.partyId, debitToman = cheque.amountToman, lineMemo = desc),
                        JournalLineEntity(entryId = 0, accountId = recChequeAcc, partyId = cheque.partyId, creditToman = cheque.amountToman, lineMemo = desc)
                    )
                } else {
                    listOf(
                        JournalLineEntity(entryId = 0, accountId = payChequeAcc, partyId = cheque.partyId, debitToman = cheque.amountToman, lineMemo = desc),
                        JournalLineEntity(entryId = 0, accountId = apAcc, partyId = cheque.partyId, creditToman = cheque.amountToman, lineMemo = desc)
                    )
                }
                journalDao.insertBalancedEntry(
                    JournalEntryEntity(
                        docNumber = docNumber,
                        dateMillis = now,
                        jalaliDateKey = JalaliCalendar.fromEpochMillis(now).formatNumeric(false),
                        entryType = EntryType.CHEQUE_CLEAR,
                        description = desc,
                        referenceHash = computeSignatureHash("CHQ_BNC|$chequeId"),
                        partyId = cheque.partyId,
                        chequeId = chequeId,
                        totalAmountToman = cheque.amountToman
                    ),
                    lines
                )
            }

            auditLogDao.insert(
                AuditLogEntity(
                    action = "تغییر وضعیت چک",
                    entityType = "Cheque",
                    entityId = chequeId,
                    details = "وضعیت چک ${cheque.sayadiId} به $newStatus تغییر یافت."
                )
            )
        }
    }

    suspend fun addBankOrCashAccount(
        name: String,
        isCashBox: Boolean,
        bankName: String?,
        accountNumber: String?,
        openingBalanceToman: Long
    ): Long {
        require(name.isNotBlank()) { "نام حساب الزامی است." }
        return db.withTransaction {
            val parentCode = if (isCashBox) GodLedgerDatabase.CODE_MOEIN_CASH else GodLedgerDatabase.CODE_MOEIN_BANK
            val existing = accountDao.getAll().filter { it.parentCode == parentCode }
            val nextSuffix = (existing.size + 1).toString().padStart(2, '0')
            var code = "$parentCode$nextSuffix"
            while (accountDao.getByCode(code) != null) {
                code = "${parentCode}${(System.currentTimeMillis() % 900 + 100)}"
            }
            val id = accountDao.insert(
                LedgerAccountEntity(
                    code = code,
                    name = name.trim(),
                    level = AccountLevel.TAFSILI,
                    parentCode = parentCode,
                    category = AccountCategory.ASSET,
                    normalBalance = NormalBalance.DEBIT,
                    bankName = if (isCashBox) null else (bankName?.ifBlank { name.trim() }),
                    accountNumber = accountNumber?.trim(),
                    isCashBox = isCashBox,
                    openingBalanceToman = openingBalanceToman.coerceAtLeast(0L)
                )
            )
            auditLogDao.insert(
                AuditLogEntity(
                    action = if (isCashBox) "ایجاد صندوق جدید" else "افزودن حساب بانکی",
                    entityType = "LedgerAccount",
                    entityId = id,
                    details = "حساب ${name.trim()} با کد $code ایجاد شد."
                )
            )
            id
        }
    }

    suspend fun addOrUpdateParty(
        id: Long = 0,
        name: String,
        type: String,
        phone: String,
        nationalId: String,
        economicCode: String,
        address: String,
        notes: String
    ): Long {
        require(name.isNotBlank()) { "نام مشتری یا فروشنده الزامی است." }
        return db.withTransaction {
            val savedId = partyDao.insert(
                PartyEntity(
                    id = id,
                    name = name.trim(),
                    type = type,
                    phone = phone.trim(),
                    nationalId = nationalId.trim(),
                    economicCode = economicCode.trim(),
                    address = address.trim(),
                    notes = notes.trim()
                )
            )
            auditLogDao.insert(
                AuditLogEntity(
                    action = if (id == 0L) "ثبت طرف حساب جدید" else "ویرایش طرف حساب",
                    entityType = "Party",
                    entityId = savedId,
                    details = name.trim()
                )
            )
            savedId
        }
    }

    suspend fun computeTrialBalance(fromMillis: Long? = null, toMillis: Long? = null): List<TrialBalanceRow> {
        val accounts = accountDao.getAll().filter { it.level != AccountLevel.KOL }
        val entries = journalDao.getAllEntries().filter {
            (fromMillis == null || it.dateMillis >= fromMillis) &&
                (toMillis == null || it.dateMillis <= toMillis)
        }.associateBy { it.id }
        val lines = journalDao.getAllLines().filter { entries.containsKey(it.entryId) }
        val byAccount = lines.groupBy { it.accountId }

        return accounts.mapNotNull { acc ->
            val accLines = byAccount[acc.id].orEmpty()
            val debit = accLines.sumOf { it.debitToman } + if (acc.normalBalance == NormalBalance.DEBIT) acc.openingBalanceToman else 0L
            val credit = accLines.sumOf { it.creditToman } + if (acc.normalBalance == NormalBalance.CREDIT) acc.openingBalanceToman else 0L
            if (debit == 0L && credit == 0L) return@mapNotNull null
            val net = debit - credit
            TrialBalanceRow(
                accountCode = acc.code,
                accountName = acc.name,
                level = acc.level,
                debitTurnoverToman = debit,
                creditTurnoverToman = credit,
                debitBalanceToman = if (net > 0L) net else 0L,
                creditBalanceToman = if (net < 0L) abs(net) else 0L
            )
        }
    }

    suspend fun computeProfitAndLoss(fromMillis: Long? = null, toMillis: Long? = null): ProfitAndLossReport {
        val accounts = accountDao.getAll().associateBy { it.id }
        val entries = journalDao.getAllEntries().filter {
            (fromMillis == null || it.dateMillis >= fromMillis) &&
                (toMillis == null || it.dateMillis <= toMillis)
        }.map { it.id }.toSet()
        val lines = journalDao.getAllLines().filter { entries.contains(it.entryId) }

        var salesRev = 0L
        var otherRev = 0L
        var purchases = 0L
        var opEx = 0L

        for (line in lines) {
            val acc = accounts[line.accountId] ?: continue
            when (acc.code) {
                GodLedgerDatabase.CODE_MOEIN_SALES -> salesRev += (line.creditToman - line.debitToman)
                GodLedgerDatabase.CODE_MOEIN_OTHER_INCOME -> otherRev += (line.creditToman - line.debitToman)
                GodLedgerDatabase.CODE_MOEIN_PURCHASES -> purchases += (line.debitToman - line.creditToman)
                GodLedgerDatabase.CODE_MOEIN_OPERATING_EXPENSE -> opEx += (line.debitToman - line.creditToman)
                else -> {
                    if (acc.category == AccountCategory.REVENUE) salesRev += (line.creditToman - line.debitToman)
                    if (acc.category == AccountCategory.EXPENSE) opEx += (line.debitToman - line.creditToman)
                }
            }
        }
        val totalRev = salesRev + otherRev
        val totalExp = purchases + opEx
        return ProfitAndLossReport(
            salesRevenueToman = salesRev,
            otherIncomeToman = otherRev,
            totalRevenueToman = totalRev,
            purchasesCostToman = purchases,
            operatingExpensesToman = opEx,
            totalExpenseToman = totalExp,
            netProfitToman = totalRev - totalExp
        )
    }

    suspend fun computeAccountStatement(accountId: Long): List<AccountStatementRow> {
        val account = accountDao.getById(accountId) ?: return emptyList()
        val entries = journalDao.getAllEntries().associateBy { it.id }
        val lines = journalDao.getAllLines()
            .filter { it.accountId == accountId }
            .sortedBy { entries[it.entryId]?.dateMillis ?: 0L }

        var running = account.openingBalanceToman
        return lines.mapNotNull { line ->
            val entry = entries[line.entryId] ?: return@mapNotNull null
            running += if (account.normalBalance == NormalBalance.DEBIT) {
                line.debitToman - line.creditToman
            } else {
                line.creditToman - line.debitToman
            }
            AccountStatementRow(
                dateMillis = entry.dateMillis,
                docNumber = entry.docNumber,
                description = line.lineMemo.ifBlank { entry.description },
                debitToman = line.debitToman,
                creditToman = line.creditToman,
                runningBalanceToman = running
            )
        }
    }

    suspend fun exportEncryptedBackup(password: String): ByteArray {
        val payload = EncryptedBackupPayload(
            exportedAt = System.currentTimeMillis(),
            accounts = accountDao.getAll(),
            parties = partyDao.getAll(),
            journalEntries = journalDao.getAllEntries(),
            journalLines = journalDao.getAllLines(),
            cheques = chequeDao.getAll(),
            invoices = invoiceDao.getAllInvoices(),
            invoiceItems = invoiceDao.getAllItems(),
            auditLogs = auditLogDao.getAll()
        )
        val jsonStr = backupJson.encodeToString(payload)
        return SecurityCrypto.encryptBackupJson(jsonStr, password)
    }

    suspend fun restoreEncryptedBackup(cipherBytes: ByteArray, password: String) {
        val jsonStr = SecurityCrypto.decryptBackupJson(cipherBytes, password)
        val payload = backupJson.decodeFromString<EncryptedBackupPayload>(jsonStr)
        db.withTransaction {
            invoiceDao.deleteAllItems()
            invoiceDao.deleteAllInvoices()
            journalDao.deleteAllLines()
            journalDao.deleteAllEntries()
            chequeDao.deleteAll()
            partyDao.deleteAll()
            accountDao.deleteAll()
            auditLogDao.deleteAll()

            accountDao.insertAll(payload.accounts.ifEmpty { GodLedgerDatabase.defaultAccounts })
            partyDao.insertAll(payload.parties)
            journalDao.insertEntriesRaw(payload.journalEntries)
            journalDao.insertLinesRaw(payload.journalLines)
            chequeDao.insertAll(payload.cheques)
            invoiceDao.insertInvoicesRaw(payload.invoices)
            invoiceDao.insertItemsRaw(payload.invoiceItems)
            auditLogDao.insertAll(payload.auditLogs)
            auditLogDao.insert(
                AuditLogEntity(
                    action = "بازیابی نسخه پشتیبان",
                    entityType = "System",
                    details = "اطلاعات از فایل پشتیبان رمزگذاری‌شده بازیابی شد."
                )
            )
        }
    }

    private suspend fun findOrCreateParty(name: String, defaultType: String = "BOTH"): Long {
        val existing = partyDao.getAll().firstOrNull {
            PersianFormatters.normalizePersianSearch(it.name) == PersianFormatters.normalizePersianSearch(name)
        }
        if (existing != null) return existing.id
        return partyDao.insert(PartyEntity(name = name, type = defaultType))
    }

    private suspend fun requireAccount(code: String): LedgerAccountEntity {
        return accountDao.getByCode(code) ?: run {
            accountDao.insertAll(GodLedgerDatabase.defaultAccounts)
            accountDao.getByCode(code)!!
        }
    }

    private fun computeSignatureHash(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}
