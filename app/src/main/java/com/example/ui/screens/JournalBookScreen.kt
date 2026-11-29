package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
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
import com.example.core.PersianFormatters
import com.example.data.local.AccountLevel
import com.example.domain.AccountWithBalance
import com.example.domain.JournalEntryWithLines
import com.example.domain.ManualVoucherLineInput
import com.example.ui.components.*

@Composable
fun JournalBookScreen(
    entries: List<JournalEntryWithLines>,
    accounts: List<AccountWithBalance>,
    currencyUnit: CurrencyUnit,
    hideAmounts: Boolean,
    onSaveManualVoucher: (Long, String, List<ManualVoucherLineInput>, () -> Unit) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onBack: () -> Unit
) {
    var showNewVoucherDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            GodLedgerTopBar(
                title = "دفتر روزنامه",
                subtitle = "ثبت دوطرفه بدهکار و بستانکار با توازن خودکار",
                onBackClick = onBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNewVoucherDialog = true },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("سند روزنامه دستی") },
                modifier = Modifier.testTag("add_manual_journal_fab")
            )
        }
    ) { padding ->
        if (entries.isEmpty()) {
            EmptyLedgerPlaceholder(
                title = "دفتر روزنامه خالی است",
                description = "هر تراکنش، فاکتور یا سند دستی به صورت دوطرفه و تراز در این دفتر ثبت می‌شود.",
                actionLabel = "ثبت سند روزنامه دستی",
                onActionClick = { showNewVoucherDialog = true },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(entries, key = { it.entry.id }) { ewl ->
                    val jDate = remember(ewl.entry.dateMillis) {
                        JalaliCalendar.fromEpochMillis(ewl.entry.dateMillis).formatNumeric(true)
                    }
                    MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "سند شماره ${PersianFormatters.toPersianDigits(ewl.entry.docNumber.toString())}  •  $jDate",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = ewl.entry.description,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(onClick = { onDeleteEntry(ewl.entry.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف سند")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(8.dp))
                        ewl.lines.forEach { lineDetail ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${PersianFormatters.toPersianDigits(lineDetail.accountCode)} - ${lineDetail.accountName}" +
                                        (lineDetail.partyName?.let { " ($it)" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1.4f)
                                )
                                Text(
                                    text = if (lineDetail.line.debitToman > 0) {
                                        "بد: ${PersianFormatters.formatMoney(lineDetail.line.debitToman, currencyUnit, hidden = hideAmounts, showUnit = false)}"
                                    } else {
                                        "بس: ${PersianFormatters.formatMoney(lineDetail.line.creditToman, currencyUnit, hidden = hideAmounts, showUnit = false)}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewVoucherDialog) {
        ManualJournalVoucherDialog(
            accounts = accounts,
            currencyUnit = currencyUnit,
            onDismiss = { showNewVoucherDialog = false },
            onSave = { dateMillis, desc, lines ->
                onSaveManualVoucher(dateMillis, desc, lines) {
                    showNewVoucherDialog = false
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualJournalVoucherDialog(
    accounts: List<AccountWithBalance>,
    currencyUnit: CurrencyUnit,
    onDismiss: () -> Unit,
    onSave: (Long, String, List<ManualVoucherLineInput>) -> Unit
) {
    val selectable = remember(accounts) {
        accounts.map { it.account }.filter { it.level != AccountLevel.KOL }
    }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var description by remember { mutableStateOf("") }
    var debitAccountId by remember(selectable) { mutableLongStateOf(selectable.firstOrNull()?.id ?: 0L) }
    var creditAccountId by remember(selectable) { mutableLongStateOf(selectable.getOrNull(1)?.id ?: selectable.firstOrNull()?.id ?: 0L) }
    var amountText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("ثبت سند روزنامه دوطرفه (تراز)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                JalaliDateField(
                    label = "تاریخ سند",
                    selectedMillis = dateMillis,
                    onDateSelected = { dateMillis = it }
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("شرح سند") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("مبلغ سند (${currencyUnit.label})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                AccountDropdownField(
                    label = "حساب بدهکار",
                    accounts = selectable,
                    selectedId = debitAccountId,
                    onSelected = { debitAccountId = it }
                )
                AccountDropdownField(
                    label = "حساب بستانکار",
                    accounts = selectable,
                    selectedId = creditAccountId,
                    onSelected = { creditAccountId = it }
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = PersianFormatters.parseAmountToToman(amountText, currencyUnit)
                if (description.isBlank()) {
                    errorMsg = "شرح سند الزامی است."
                    return@Button
                }
                if (amt == null || amt <= 0L) {
                    errorMsg = "مبلغ معتبر وارد کنید."
                    return@Button
                }
                if (debitAccountId == creditAccountId) {
                    errorMsg = "حساب بدهکار و بستانکار باید متفاوت باشند."
                    return@Button
                }
                onSave(
                    dateMillis,
                    description,
                    listOf(
                        ManualVoucherLineInput(accountId = debitAccountId, debitToman = amt, memo = description),
                        ManualVoucherLineInput(accountId = creditAccountId, creditToman = amt, memo = description)
                    )
                )
            }) {
                Text("ثبت سند تراز")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountDropdownField(
    label: String,
    accounts: List<com.example.data.local.LedgerAccountEntity>,
    selectedId: Long,
    onSelected: (Long) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val currentName = accounts.firstOrNull { it.id == selectedId }?.let { "${PersianFormatters.toPersianDigits(it.code)} - ${it.name}" } ?: "انتخاب کنید"
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = currentName,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            accounts.forEach { acc ->
                DropdownMenuItem(
                    text = { Text("${PersianFormatters.toPersianDigits(acc.code)} - ${acc.name}") },
                    onClick = {
                        onSelected(acc.id)
                        expanded = false
                    }
                )
            }
        }
    }
}
