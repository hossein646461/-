package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.NotificationsActive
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
import com.example.data.local.ChequeDirection
import com.example.data.local.ChequeEntity
import com.example.data.local.ChequeStatus
import com.example.data.local.GodLedgerDatabase
import com.example.domain.AccountWithBalance
import com.example.ui.components.*

@Composable
fun ChequesScreen(
    cheques: List<ChequeEntity>,
    accounts: List<AccountWithBalance>,
    currencyUnit: CurrencyUnit,
    hideAmounts: Boolean,
    onSaveCheque: (direction: String, sayadiId: String, bankName: String, amountToman: Long, dueMillis: Long, issueMillis: Long, partyName: String, notes: String, () -> Unit) -> Unit,
    onUpdateStatus: (chequeId: Long, status: String, targetAccountId: Long?) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0: All/Due Soon, 1: Receivable, 2: Payable
    var showAddDialog by remember { mutableStateOf(false) }

    val now = remember { System.currentTimeMillis() }
    val nearDueList = remember(cheques) {
        val in14Days = now + 14L * 86_400_000L
        cheques.filter { it.status == ChequeStatus.PENDING && it.dueDateMillis <= in14Days }
    }

    val displayed = remember(cheques, selectedTab) {
        when (selectedTab) {
            1 -> cheques.filter { it.direction == ChequeDirection.RECEIVABLE }
            2 -> cheques.filter { it.direction == ChequeDirection.PAYABLE }
            else -> cheques
        }
    }

    val defaultBankId = remember(accounts) {
        accounts.firstOrNull {
            it.account.level == AccountLevel.TAFSILI &&
                (it.account.parentCode == GodLedgerDatabase.CODE_MOEIN_BANK || it.account.parentCode == GodLedgerDatabase.CODE_MOEIN_CASH)
        }?.account?.id
    }

    Scaffold(
        topBar = {
            GodLedgerTopBar(
                title = "چک‌های دریافتی و پرداختی",
                subtitle = "مدیریت چک‌های صیادی و یادآوری سررسید",
                onBackClick = onBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("ثبت چک صیادی") },
                modifier = Modifier.testTag("add_cheque_fab")
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (nearDueList.isNotEmpty()) {
                MonochromeCard(inverted = true, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${PersianFormatters.toPersianDigits(nearDueList.size.toString())} چک نزدیک به سررسید یا سررسیدشده دارید!",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "جمع مبلغ: ${PersianFormatters.formatMoney(nearDueList.sumOf { it.amountToman }, currencyUnit, hidden = hideAmounts)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("همه چک‌ها") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("دریافتی") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("پرداختی") })
            }

            if (displayed.isEmpty()) {
                EmptyLedgerPlaceholder(
                    title = "چکی ثبت نشده است",
                    description = "چک‌های دریافتی و پرداختی را با شماره ۱۶ رقمی صیادی و تاریخ سررسید ثبت کنید.",
                    actionLabel = "ثبت چک جدید",
                    onActionClick = { showAddDialog = true }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(displayed, key = { it.id }) { cheque ->
                        ChequeCard(
                            cheque = cheque,
                            currencyUnit = currencyUnit,
                            hideAmounts = hideAmounts,
                            onChangeStatus = { newStatus ->
                                onUpdateStatus(cheque.id, newStatus, defaultBankId)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddChequeDialog(
            currencyUnit = currencyUnit,
            onDismiss = { showAddDialog = false },
            onSave = { dir, sayadi, bank, amt, due, issue, party, notes ->
                onSaveCheque(dir, sayadi, bank, amt, due, issue, party, notes) {
                    showAddDialog = false
                }
            }
        )
    }
}

@Composable
private fun ChequeCard(
    cheque: ChequeEntity,
    currencyUnit: CurrencyUnit,
    hideAmounts: Boolean,
    onChangeStatus: (String) -> Unit
) {
    val dueStr = remember(cheque.dueDateMillis) {
        JalaliCalendar.fromEpochMillis(cheque.dueDateMillis).formatNumeric(true)
    }
    val dirLabel = if (cheque.direction == ChequeDirection.RECEIVABLE) "چک دریافتی" else "چک پرداختی"
    val statusLabel = when (cheque.status) {
        ChequeStatus.CLEARED -> "وصول‌شده"
        ChequeStatus.BOUNCED -> "برگشتی"
        ChequeStatus.ENDORSED -> "خرج‌شده"
        else -> "در انتظار"
    }

    MonochromeCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("$dirLabel • ${cheque.bankName}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Surface(
                color = if (cheque.status == ChequeStatus.PENDING) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (cheque.status == ChequeStatus.PENDING) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(cheque.partyName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "صیادی: ${PersianFormatters.formatSayadiId(cheque.sayadiId)}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "سررسید: $dueStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MoneyText(
                amountToman = cheque.amountToman,
                unit = currencyUnit,
                hidden = hideAmounts,
                style = MaterialTheme.typography.titleMedium
            )
        }
        if (cheque.status == ChequeStatus.PENDING) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { onChangeStatus(ChequeStatus.CLEARED) },
                    modifier = Modifier.weight(1f)
                ) { Text("وصول شد", style = MaterialTheme.typography.labelSmall) }
                OutlinedButton(
                    onClick = { onChangeStatus(ChequeStatus.ENDORSED) },
                    modifier = Modifier.weight(1f)
                ) { Text("خرج شد", style = MaterialTheme.typography.labelSmall) }
                OutlinedButton(
                    onClick = { onChangeStatus(ChequeStatus.BOUNCED) },
                    modifier = Modifier.weight(1f)
                ) { Text("برگشت", style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

@Composable
private fun AddChequeDialog(
    currencyUnit: CurrencyUnit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, Long, Long, String, String) -> Unit
) {
    var direction by remember { mutableStateOf(ChequeDirection.RECEIVABLE) }
    var sayadiId by remember { mutableStateOf("") }
    var bankName by remember { mutableStateOf("بانک ملت") }
    var amountText by remember { mutableStateOf("") }
    var partyName by remember { mutableStateOf("") }
    var dueDateMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 30L * 86_400_000L) }
    var issueDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("ثبت چک صیادی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = direction == ChequeDirection.RECEIVABLE,
                        onClick = { direction = ChequeDirection.RECEIVABLE },
                        label = { Text("چک دریافتی") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = direction == ChequeDirection.PAYABLE,
                        onClick = { direction = ChequeDirection.PAYABLE },
                        label = { Text("چک پرداختی") },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = sayadiId,
                    onValueChange = { input ->
                        val digits = PersianFormatters.toEnglishDigits(input).filter { it.isDigit() }.take(16)
                        sayadiId = digits
                    },
                    label = { Text("شناسه ۱۶ رقمی صیادی *") },
                    supportingText = { Text("${PersianFormatters.toPersianDigits(sayadiId.length.toString())} / ۱۶ رقم") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cheque_sayadi_input")
                )
                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = { Text("نام بانک") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("مبلغ چک (${currencyUnit.label}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = partyName,
                    onValueChange = { partyName = it },
                    label = { Text(if (direction == ChequeDirection.RECEIVABLE) "نام صادرکننده *" else "در وجه (دریافت‌کننده) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                JalaliDateField(label = "تاریخ سررسید", selectedMillis = dueDateMillis, onDateSelected = { dueDateMillis = it })
                JalaliDateField(label = "تاریخ صدور", selectedMillis = issueDateMillis, onDateSelected = { issueDateMillis = it })
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("توضیحات") }, modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error!!, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (!PersianFormatters.isValidSayadiId(sayadiId)) {
                    error = "شماره صیادی باید دقیقاً ۱۶ رقم باشد."
                    return@Button
                }
                val amt = PersianFormatters.parseAmountToToman(amountText, currencyUnit)
                if (amt == null || amt <= 0L) {
                    error = "مبلغ معتبر وارد کنید."
                    return@Button
                }
                if (partyName.isBlank()) {
                    error = "نام طرف حساب الزامی است."
                    return@Button
                }
                onSave(direction, sayadiId, bankName.ifBlank { "بانک" }, amt, dueDateMillis, issueDateMillis, partyName, notes)
            }) { Text("ثبت چک") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
