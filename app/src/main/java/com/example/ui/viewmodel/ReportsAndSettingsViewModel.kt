package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendar
import com.example.core.VisualReportCardGenerator
import com.example.data.local.AuditLogEntity
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AccountingRepository
import com.example.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ReportsAndSettingsViewModel @Inject constructor(
    private val repository: AccountingRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val assistantEngine: FinancialAssistantEngine
) : ViewModel() {

    private val _trialBalance = MutableStateFlow<List<TrialBalanceRow>>(emptyList())
    val trialBalance: StateFlow<List<TrialBalanceRow>> = _trialBalance.asStateFlow()

    private val _profitAndLoss = MutableStateFlow(ProfitAndLossReport(0, 0, 0, 0, 0, 0, 0))
    val profitAndLoss: StateFlow<ProfitAndLossReport> = _profitAndLoss.asStateFlow()

    private val _statementRows = MutableStateFlow<List<AccountStatementRow>>(emptyList())
    val statementRows: StateFlow<List<AccountStatementRow>> = _statementRows.asStateFlow()

    val auditLogs: StateFlow<List<AuditLogEntity>> = repository.auditLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _assistantMessages = MutableStateFlow(
        listOf(
            AssistantMessage(
                id = "welcome",
                isUser = false,
                text = "سلام! من دستیار مالی آفلاین شما هستم. هر سؤالی درباره هزینه‌ها، سود، طلب‌ها، بدهی‌ها، مشتریان یا چک‌های سررسید دارید بپرسید."
            )
        )
    )
    val assistantMessages: StateFlow<List<AssistantMessage>> = _assistantMessages.asStateFlow()

    val suggestedQuestions: List<String> = assistantEngine.suggestedQuestions

    private val _statusMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val statusMessage: SharedFlow<String> = _statusMessage.asSharedFlow()

    fun loadReports(fromMillis: Long? = null, toMillis: Long? = null) {
        viewModelScope.launch {
            _trialBalance.value = repository.computeTrialBalance(fromMillis, toMillis)
            _profitAndLoss.value = repository.computeProfitAndLoss(fromMillis, toMillis)
        }
    }

    fun loadAccountStatement(accountId: Long) {
        viewModelScope.launch {
            _statementRows.value = repository.computeAccountStatement(accountId)
        }
    }

    fun askAssistant(question: String, unit: CurrencyUnit) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        val userMsg = AssistantMessage(id = UUID.randomUUID().toString(), isUser = true, text = trimmed)
        _assistantMessages.value = _assistantMessages.value + userMsg

        viewModelScope.launch {
            val answer = assistantEngine.answerQuestion(trimmed, unit)
            val botMsg = AssistantMessage(id = UUID.randomUUID().toString(), isUser = false, text = answer)
            _assistantMessages.value = _assistantMessages.value + botMsg
        }
    }

    fun generateAndShareVisualReport(context: Context, summary: DashboardSummary, businessName: String, unit: CurrencyUnit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    VisualReportCardGenerator.generateMonthlyCard(context, summary, businessName, unit)
                }
            }.onSuccess { file: File ->
                VisualReportCardGenerator.shareImage(context, file)
            }.onFailure { err ->
                _statusMessage.tryEmit("خطا در ساخت کارت گزارش: ${err.message}")
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setCurrencyUnit(unit: CurrencyUnit) {
        viewModelScope.launch { preferencesRepository.setCurrencyUnit(unit) }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            if (pin.length < 4) {
                _statusMessage.tryEmit("رمز عبور باید حداقل ۴ رقم باشد.")
            } else {
                preferencesRepository.setPin(pin)
                _statusMessage.tryEmit("رمز عبور امن با موفقیت فعال شد.")
            }
        }
    }

    fun removePin() {
        viewModelScope.launch {
            preferencesRepository.clearPin()
            _statusMessage.tryEmit("قفل برنامه غیرفعال شد.")
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBiometricEnabled(enabled)
        }
    }

    fun updateBusinessProfile(
        name: String,
        phone: String,
        nationalId: String,
        economicCode: String,
        defaultTaxPercent: Int
    ) {
        viewModelScope.launch {
            preferencesRepository.updateBusinessProfile(name, phone, nationalId, economicCode, defaultTaxPercent)
            _statusMessage.tryEmit("مشخصات کسب‌وکار ذخیره شد.")
        }
    }

    fun exportEncryptedBackupToUri(context: Context, uri: Uri, password: String) {
        viewModelScope.launch {
            runCatching {
                val bytes = withContext(Dispatchers.IO) {
                    repository.exportEncryptedBackup(password)
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                    } ?: error("دسترسی به مسیر ذخیره‌سازی ممکن نیست.")
                }
            }.onSuccess {
                _statusMessage.tryEmit("پشتیبان رمزگذاری‌شده AES-256 با موفقیت ذخیره شد.")
            }.onFailure { err ->
                _statusMessage.tryEmit(err.message ?: "خطا در پشتیبان‌گیری")
            }
        }
    }

    fun restoreEncryptedBackupFromUri(context: Context, uri: Uri, password: String) {
        viewModelScope.launch {
            runCatching {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("امکان خواندن فایل پشتیبان وجود ندارد.")
                }
                withContext(Dispatchers.IO) {
                    repository.restoreEncryptedBackup(bytes, password)
                }
            }.onSuccess {
                _statusMessage.tryEmit("بازیابی اطلاعات با موفقیت انجام شد.")
            }.onFailure { err ->
                _statusMessage.tryEmit("خطا در بازیابی (رمز اشتباه یا فایل نامعتبر): ${err.message}")
            }
        }
    }
}
