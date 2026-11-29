package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendar
import com.example.core.ParsedEntryKind
import com.example.core.PersianFormatters
import com.example.data.local.AccountLevel
import com.example.data.local.GodLedgerDatabase
import com.example.data.local.LedgerAccountEntity
import com.example.domain.AccountWithBalance
import com.example.domain.PartyWithBalance

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickTransactionSheet(
    accounts: List<AccountWithBalance>,
    parties: List<PartyWithBalance>,
    currencyUnit: CurrencyUnit,
    initialTab: Int = 0,
    onParseSentence: (String) -> com.example.core.ParsedTransactionDraft?,
    onSave: (
        kind: ParsedEntryKind,
        amountToman: Long,
        accountId: Long,
        partyName: String?,
        partyId: Long?,
        description: String,
        dateMillis: Long
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val cashBankAccounts = remember(accounts) {
        accounts.map { it.account }.filter {
            it.level == AccountLevel.TAFSILI &&
                (it.parentCode == GodLedgerDatabase.CODE_MOEIN_CASH || it.parentCode == GodLedgerDatabase.CODE_MOEIN_BANK)
        }
    }

    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var selectedKind by remember { mutableStateOf(ParsedEntryKind.PAYMENT) }
    var amountText by remember { mutableStateOf("") }
    var partyNameText by remember { mutableStateOf("") }
    var selectedPartyId by remember { mutableStateOf<Long?>(null) }
    var selectedAccountId by remember(cashBankAccounts) {
        mutableStateOf(cashBankAccounts.firstOrNull()?.id ?: 0L)
    }
    var descriptionText by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Smart Persian NLP State
    var smartInput by remember { mutableStateOf("") }
    var parsedPreviewReady by remember { mutableStateOf(false) }
    var confidenceHint by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "ثبت سریع سند و تراکنش",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("فرم سریع") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("متن هوشمند فارسی") }
                )
            }

            if (selectedTab == 1) {
                MonochromeCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "به فارسی بنویسید، برنامه سند را آماده می‌کند",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = smartInput,
                        onValueChange = { smartInput = it },
                        label = { Text("مثال: امروز ۱۵ میلیون تومان به آقای احمدی بابت خرید کاشی پرداخت کردم.") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_persian_input"),
                        minLines = 2
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val examples = listOf(
                        "امروز ۱۵ میلیون تومان به آقای احمدی بابت خرید کاشی پرداخت کردم.",
                        "دیروز ۳ میلیون و ۵۰۰ هزار تومان از خانم کریمی دریافت کردم.",
                        "۴۸۰ هزار تومان هزینه پیک و حمل بار دادم."
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        examples.forEach { sample ->
                            SuggestionChip(
                                onClick = { smartInput = sample },
                                label = { Text(sample, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val parsed = onParseSentence(smartInput)
                            if (parsed == null) {
                                errorMsg = "متن قابل تحلیل نبود. لطفاً مبلغ و شرح را مشخص‌تر بنویسید."
                            } else {
                                errorMsg = null
                                selectedKind = parsed.kind
                                amountText = PersianFormatters.displayInputAmount(parsed.amountToman, currencyUnit)
                                partyNameText = parsed.partyName
                                selectedPartyId = parties.firstOrNull {
                                    PersianFormatters.normalizePersianSearch(it.party.name) ==
                                        PersianFormatters.normalizePersianSearch(parsed.partyName)
                                }?.party?.id
                                descriptionText = parsed.description
                                dateMillis = parsed.dateMillis
                                if (parsed.bankHint != null) {
                                    cashBankAccounts.firstOrNull { it.name.contains(parsed.bankHint) }?.let {
                                        selectedAccountId = it.id
                                    }
                                }
                                confidenceHint = parsed.confidenceHint
                                parsedPreviewReady = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("analyze_persian_button")
                    ) {
                        Text("تحلیل متن و پیش‌نمایش سند")
                    }
                }
            }

            AnimatedVisibility(visible = selectedTab == 0 || parsedPreviewReady) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (parsedPreviewReady && selectedTab == 1) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("پیش‌نمایش خودکار تکمیل شد — لطفاً بررسی و تأیید کنید", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(confidenceHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    // Kind Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ParsedEntryKind.entries.forEach { kind ->
                            FilterChip(
                                selected = selectedKind == kind,
                                onClick = { selectedKind = kind },
                                label = { Text(kind.persianTitle, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("مبلغ (${currencyUnit.label})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_amount_input"),
                        supportingText = {
                            val parsed = PersianFormatters.parseAmountToToman(amountText, currencyUnit)
                            if (parsed != null && parsed > 0) {
                                Text(PersianFormatters.formatMoney(parsed, currencyUnit))
                            }
                        }
                    )

                    // Cash / Bank Selector
                    var accountMenuExpanded by remember { mutableStateOf(false) }
                    val selectedAccountName = cashBankAccounts.firstOrNull { it.id == selectedAccountId }?.name ?: "انتخاب حساب"
                    ExposedDropdownMenuBox(
                        expanded = accountMenuExpanded,
                        onExpandedChange = { accountMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedAccountName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("حساب صندوق یا بانک") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountMenuExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = accountMenuExpanded,
                            onDismissRequest = { accountMenuExpanded = false }
                        ) {
                            cashBankAccounts.forEach { acc: LedgerAccountEntity ->
                                DropdownMenuItem(
                                    text = { Text(acc.name) },
                                    onClick = {
                                        selectedAccountId = acc.id
                                        accountMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Party Input + Quick Suggestions
                    OutlinedTextField(
                        value = partyNameText,
                        onValueChange = {
                            partyNameText = it
                            selectedPartyId = parties.firstOrNull { p -> p.party.name == it }?.party?.id
                        },
                        label = { Text("طرف حساب (مشتری / فروشنده - اختیاری)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_party_input")
                    )
                    if (parties.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            parties.take(3).forEach { p ->
                                AssistChip(
                                    onClick = {
                                        partyNameText = p.party.name
                                        selectedPartyId = p.party.id
                                    },
                                    label = { Text(p.party.name, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    JalaliDateField(
                        label = "تاریخ سند",
                        selectedMillis = dateMillis,
                        onDateSelected = { dateMillis = it }
                    )

                    OutlinedTextField(
                        value = descriptionText,
                        onValueChange = { descriptionText = it },
                        label = { Text("شرح تراکنش") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_description_input")
                    )

                    if (errorMsg != null) {
                        Text(
                            text = errorMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = {
                            val amountToman = PersianFormatters.parseAmountToToman(amountText, currencyUnit)
                            if (amountToman == null || amountToman <= 0L) {
                                errorMsg = "لطفاً مبلغ معتبر بزرگتر از صفر وارد کنید."
                                return@Button
                            }
                            if (selectedAccountId == 0L) {
                                errorMsg = "لطفاً یک حساب صندوق یا بانک انتخاب کنید."
                                return@Button
                            }
                            onSave(
                                selectedKind,
                                amountToman,
                                selectedAccountId,
                                partyNameText.ifBlank { null },
                                selectedPartyId,
                                descriptionText.ifBlank { selectedKind.persianTitle },
                                dateMillis
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("confirm_save_transaction_button")
                    ) {
                        Text("تأیید و ثبت نهایی سند", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
