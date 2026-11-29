package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyUnit
import com.example.core.PersianFormatters
import com.example.data.local.AccountLevel
import com.example.data.local.GodLedgerDatabase
import com.example.domain.AccountWithBalance
import com.example.ui.components.GodLedgerTopBar
import com.example.ui.components.MoneyText
import com.example.ui.components.MonochromeCard

@Composable
fun AccountsScreen(
    accounts: List<AccountWithBalance>,
    currencyUnit: CurrencyUnit,
    hideAmounts: Boolean,
    onAddAccount: (name: String, isCashBox: Boolean, bankName: String?, accountNumber: String?, openingToman: Long, () -> Unit) -> Unit,
    onTransfer: (fromId: Long, toId: Long, amountToman: Long, desc: String, dateMillis: Long, () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val cashAndBankAccounts = remember(accounts) {
        accounts.filter {
            it.account.level == AccountLevel.TAFSILI &&
                (it.account.parentCode == GodLedgerDatabase.CODE_MOEIN_CASH || it.account.parentCode == GodLedgerDatabase.CODE_MOEIN_BANK)
        }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            GodLedgerTopBar(
                title = "حساب‌ها (صندوق و بانک‌ها)",
                subtitle = "مدیریت حساب‌های ریالی و تومانی",
                onBackClick = onBack,
                actions = {
                    IconButton(
                        onClick = { showTransferDialog = true },
                        modifier = Modifier.testTag("accounts_transfer_button")
                    ) {
                        Icon(Icons.Outlined.SwapHoriz, contentDescription = "انتقال بین حساب‌ها")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("افزودن بانک / صندوق") },
                modifier = Modifier.testTag("add_account_fab")
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.bank_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(cashAndBankAccounts, key = { it.account.id }) { item ->
                MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (item.account.isCashBox) Icons.Outlined.PointOfSale else Icons.Outlined.AccountBalance,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = item.account.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = buildString {
                                        append(if (item.account.isCashBox) "صندوق نقد" else "دسته‌بندی بانکی")
                                        if (!item.account.accountNumber.isNullOrBlank()) {
                                            append(" • ")
                                            append(PersianFormatters.toPersianDigits(item.account.accountNumber))
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        MoneyText(
                            amountToman = item.balanceToman,
                            unit = currencyUnit,
                            hidden = hideAmounts,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddAccountDialog(
            currencyUnit = currencyUnit,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, isCash, bankName, accNum, opening ->
                onAddAccount(name, isCash, bankName, accNum, opening) {
                    showAddDialog = false
                }
            }
        )
    }

    if (showTransferDialog && cashAndBankAccounts.size >= 2) {
        TransferDialog(
            accounts = cashAndBankAccounts,
            currencyUnit = currencyUnit,
            onDismiss = { showTransferDialog = false },
            onConfirm = { fromId, toId, amt, desc ->
                onTransfer(fromId, toId, amt, desc, System.currentTimeMillis()) {
                    showTransferDialog = false
                }
            }
        )
    }
}

@Composable
private fun AddAccountDialog(
    currencyUnit: CurrencyUnit,
    onDismiss: () -> Unit,
    onConfirm: (String, Boolean, String?, String?, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var isCashBox by remember { mutableStateOf(false) }
    var accountNumber by remember { mutableStateOf("") }
    var openingText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("افزودن بانک یا صندوق جدید", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isCashBox,
                        onClick = { isCashBox = false },
                        label = { Text("حساب بانکی") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = isCashBox,
                        onClick = { isCashBox = true },
                        label = { Text("صندوق") },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isCashBox) "نام صندوق (مثلاً صندوق انبار)" else "نام بانک (مثلاً بانک شهر)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isCashBox) {
                    OutlinedTextField(
                        value = accountNumber,
                        onValueChange = { accountNumber = it },
                        label = { Text("شماره حساب / کارت (اختیاری)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = openingText,
                    onValueChange = { openingText = it },
                    label = { Text("موجودی اولیه (${currencyUnit.label} - اختیاری)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) Text(error!!, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) {
                    error = "نام حساب را وارد کنید."
                    return@Button
                }
                val opening = if (openingText.isBlank()) 0L else (PersianFormatters.parseAmountToToman(openingText, currencyUnit) ?: 0L)
                onConfirm(name, isCashBox, if (isCashBox) null else name, accountNumber.ifBlank { null }, opening)
            }) {
                Text("ذخیره حساب")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransferDialog(
    accounts: List<AccountWithBalance>,
    currencyUnit: CurrencyUnit,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long, Long, String) -> Unit
) {
    var fromId by remember { mutableLongStateOf(accounts.first().account.id) }
    var toId by remember { mutableLongStateOf(accounts[1].account.id) }
    var amountText by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("انتقال وجه بین حساب‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SimpleAccountPicker("از حساب (مبدا)", accounts, fromId) { fromId = it }
                SimpleAccountPicker("به حساب (مقصد)", accounts, toId) { toId = it }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("مبلغ انتقال (${currencyUnit.label})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("شرح انتقال") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) Text(error!!, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = PersianFormatters.parseAmountToToman(amountText, currencyUnit)
                if (fromId == toId) {
                    error = "مبدا و مقصد نباید یکی باشند."
                    return@Button
                }
                if (amt == null || amt <= 0L) {
                    error = "مبلغ معتبر وارد کنید."
                    return@Button
                }
                onConfirm(fromId, toId, amt, desc)
            }) { Text("ثبت انتقال") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleAccountPicker(
    label: String,
    accounts: List<AccountWithBalance>,
    selectedId: Long,
    onSelect: (Long) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val name = accounts.firstOrNull { it.account.id == selectedId }?.account?.name ?: ""
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = name,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            accounts.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.account.name) },
                    onClick = {
                        onSelect(item.account.id)
                        expanded = false
                    }
                )
            }
        }
    }
}
