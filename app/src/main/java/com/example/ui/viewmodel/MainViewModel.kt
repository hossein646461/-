package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.CurrencyUnit
import com.example.core.ParsedEntryKind
import com.example.core.ParsedTransactionDraft
import com.example.core.PersianAccountingParser
import com.example.core.SecurityCrypto
import com.example.data.local.ChequeEntity
import com.example.data.local.LedgerAccountEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AccountingRepository
import com.example.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: AccountingRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    private val _splashFinished = MutableStateFlow(false)
    val splashFinished: StateFlow<Boolean> = _splashFinished.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _lockError = MutableStateFlow<String?>(null)
    val lockError: StateFlow<String?> = _lockError.asStateFlow()

    private val _messageFlow = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messageFlow: SharedFlow<String> = _messageFlow.asSharedFlow()

    val dashboardSummary: StateFlow<DashboardSummary> = repository.dashboardSummaryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

    val accountsWithBalances: StateFlow<List<AccountWithBalance>> = repository.accountsWithBalancesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val journalEntries: StateFlow<List<JournalEntryWithLines>> = repository.journalEntriesWithLinesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val partiesWithBalances: StateFlow<List<PartyWithBalance>> = repository.partiesWithBalancesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cheques: StateFlow<List<ChequeEntity>> = repository.chequesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val invoices: StateFlow<List<InvoiceWithItems>> = repository.invoicesWithItemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureSeededAccounts()
        }
    }

    fun completeSplash() {
        _splashFinished.value = true
        if (!preferences.value.isLockEnabled) {
            _isUnlocked.value = true
        }
    }

    fun unlockWithPin(pin: String) {
        val prefs = preferences.value
        if (!prefs.isLockEnabled || SecurityCrypto.verifyPin(pin, prefs.pinSalt, prefs.pinHash)) {
            _lockError.value = null
            _isUnlocked.value = true
        } else {
            _lockError.value = "رمز عبور اشتباه است. دوباره تلاش کنید."
        }
    }

    fun unlockWithBiometric() {
        _lockError.value = null
        _isUnlocked.value = true
    }

    fun clearLockError() {
        _lockError.value = null
    }

    fun lockAppNow() {
        if (preferences.value.isLockEnabled) {
            _isUnlocked.value = false
        }
    }

    fun toggleHideAmounts() {
        viewModelScope.launch {
            preferencesRepository.toggleHideAmounts()
        }
    }

    fun parsePersianSentence(text: String): ParsedTransactionDraft? {
        return PersianAccountingParser.parse(text)
    }

    fun saveQuickTransaction(
        kind: ParsedEntryKind,
        amountToman: Long,
        accountId: Long,
        partyName: String?,
        partyId: Long?,
        description: String,
        dateMillis: Long,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.recordQuickTransaction(
                    kind = kind,
                    amountToman = amountToman,
                    accountId = accountId,
                    partyName = partyName,
                    partyId = partyId,
                    description = description,
                    dateMillis = dateMillis
                )
            }.onSuccess {
                _messageFlow.tryEmit("سند ${kind.persianTitle} با موفقیت ثبت شد.")
                onSuccess()
            }.onFailure { err ->
                _messageFlow.tryEmit(err.message ?: "خطا در ثبت تراکنش")
            }
        }
    }

    fun saveTransfer(
        fromAccountId: Long,
        toAccountId: Long,
        amountToman: Long,
        description: String,
        dateMillis: Long,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.recordTransfer(fromAccountId, toAccountId, amountToman, description, dateMillis)
            }.onSuccess {
                _messageFlow.tryEmit("انتقال وجه بین حساب‌ها ثبت شد.")
                onSuccess()
            }.onFailure { err ->
                _messageFlow.tryEmit(err.message ?: "خطا در انتقال وجه")
            }
        }
    }

    fun saveManualJournalVoucher(
        dateMillis: Long,
        description: String,
        lines: List<ManualVoucherLineInput>,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.recordManualJournalVoucher(dateMillis, description, lines)
            }.onSuccess {
                _messageFlow.tryEmit("سند روزنامه تراز با موفقیت ثبت شد.")
                onSuccess()
            }.onFailure { err ->
                _messageFlow.tryEmit(err.message ?: "خطا در ثبت سند روزنامه")
            }
        }
    }

    fun deleteJournalEntry(entryId: Long) {
        viewModelScope.launch {
            runCatching { repository.deleteJournalEntry(entryId) }
                .onSuccess { _messageFlow.tryEmit("سند حذف شد.") }
                .onFailure { _messageFlow.tryEmit(it.message ?: "امکان حذف سند وجود ندارد.") }
        }
    }

    fun addBankOrCashAccount(
        name: String,
        isCashBox: Boolean,
        bankName: String?,
        accountNumber: String?,
        openingBalanceToman: Long,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.addBankOrCashAccount(name, isCashBox, bankName, accountNumber, openingBalanceToman)
            }.onSuccess {
                _messageFlow.tryEmit("حساب جدید اضافه شد.")
                onSuccess()
            }.onFailure { err ->
                _messageFlow.tryEmit(err.message ?: "خطا در ایجاد حساب")
            }
        }
    }

    fun saveParty(
        id: Long = 0,
        name: String,
        type: String,
        phone: String,
        nationalId: String,
        economicCode: String,
        address: String,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.addOrUpdateParty(id, name, type, phone, nationalId, economicCode, address, notes)
            }.onSuccess {
                _messageFlow.tryEmit("اطلاعات طرف حساب ذخیره شد.")
                onSuccess()
            }.onFailure { err ->
                _messageFlow.tryEmit(err.message ?: "خطا در ذخیره طرف حساب")
            }
        }
    }

    fun saveCheque(
        direction: String,
        sayadiId: String,
        bankName: String,
        amountToman: Long,
        dueDateMillis: Long,
        issueDateMillis: Long,
        partyName: String,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.saveCheque(direction, sayadiId, bankName, amountToman, dueDateMillis, issueDateMillis, partyName, notes)
            }.onSuccess {
                _messageFlow.tryEmit("چک صیادی با موفقیت ثبت شد.")
                onSuccess()
            }.onFailure { err ->
                _messageFlow.tryEmit(err.message ?: "خطا در ثبت چک")
            }
        }
    }

    fun updateChequeStatus(chequeId: Long, status: String, targetAccountId: Long? = null) {
        viewModelScope.launch {
            runCatching {
                repository.updateChequeStatus(chequeId, status, targetAccountId)
            }.onSuccess {
                _messageFlow.tryEmit("وضعیت چک به‌روزرسانی شد.")
            }.onFailure { err ->
                _messageFlow.tryEmit(err.message ?: "خطا در تغییر وضعیت چک")
            }
        }
    }

    fun createInvoice(
        type: String,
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
        items: List<InvoiceLineInput>,
        onCreated: (InvoiceWithItems) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.createInvoiceWithItems(
                    type, dateMillis, sellerName, sellerPhone, sellerNationalId, sellerEconomicCode,
                    buyerName, buyerPhone, buyerNationalId, buyerEconomicCode,
                    taxPercent, isPaid, accountId, notes, items
                )
            }.onSuccess { created ->
                _messageFlow.tryEmit("فاکتور ${created.invoice.invoiceNumber} ثبت و در دفتر کل لحاظ شد.")
                onCreated(created)
            }.onFailure { err ->
                _messageFlow.tryEmit(err.message ?: "خطا در صدور فاکتور")
            }
        }
    }
}
