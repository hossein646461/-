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
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendar
import com.example.core.PdfInvoiceExporter
import com.example.core.PersianFormatters
import com.example.data.local.AccountLevel
import com.example.data.local.GodLedgerDatabase
import com.example.data.preferences.UserPreferences
import com.example.domain.AccountWithBalance
import com.example.domain.InvoiceLineInput
import com.example.domain.InvoiceWithItems
import com.example.ui.components.*

@Composable
fun InvoicesScreen(
    invoices: List<InvoiceWithItems>,
    accounts: List<AccountWithBalance>,
    preferences: UserPreferences,
    onCreateInvoice: (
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
        onCreated: (InvoiceWithItems) -> Unit
    ) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            GodLedgerTopBar(
                title = "فاکتورهای خرید و فروش",
                subtitle = "صدور فاکتور رسمی ایرانی و خروجی PDF راست‌چین",
                onBackClick = onBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("صدور فاکتور") },
                modifier = Modifier.testTag("add_invoice_fab")
            )
        }
    ) { padding ->
        if (invoices.isEmpty()) {
            EmptyLedgerPlaceholder(
                title = "فاکتوری صادر نشده است",
                description = "فاکتور خرید یا فروش را با محاسبه خودکار مالیات، تخفیف و خروجی PDF فارسی بسازید.",
                actionLabel = "صدور اولین فاکتور",
                onActionClick = { showCreateDialog = true },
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
                items(invoices, key = { it.invoice.id }) { item ->
                    val inv = item.invoice
                    val dateStr = remember(inv.dateMillis) {
                        JalaliCalendar.fromEpochMillis(inv.dateMillis).formatNumeric(true)
                    }
                    MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (inv.type == "SALE") "فاکتور فروش" else "فاکتور خرید"} • شماره ${PersianFormatters.toPersianDigits(inv.invoiceNumber)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (inv.type == "SALE") "خریدار: ${inv.buyerName}" else "فروشنده: ${inv.sellerName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$dateStr • ${PersianFormatters.toPersianDigits(item.items.size.toString())} قلم • ${if (inv.isPaid) "تسویه‌شده" else "نسیه"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            MoneyText(
                                amountToman = inv.finalAmountToman,
                                unit = preferences.currencyUnit,
                                hidden = preferences.hideAmounts,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val pdf = PdfInvoiceExporter.generateInvoicePdf(context, item, preferences.currencyUnit)
                                    PdfInvoiceExporter.sharePdf(context, pdf)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("خروجی PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    val pdf = PdfInvoiceExporter.generateInvoicePdf(context, item, preferences.currencyUnit)
                                    PdfInvoiceExporter.printPdf(context, pdf, "فاکتور ${inv.invoiceNumber}")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("چاپ")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        InvoiceBuilderDialog(
            accounts = accounts,
            preferences = preferences,
            onDismiss = { showCreateDialog = false },
            onSubmit = { type, dateMillis, sName, sPhone, sNid, sEco, bName, bPhone, bNid, bEco, tax, paid, accId, notes, lines ->
                onCreateInvoice(
                    type, dateMillis, sName, sPhone, sNid, sEco,
                    bName, bPhone, bNid, bEco, tax, paid, accId, notes, lines
                ) {
                    showCreateDialog = false
                }
            }
        )
    }
}

private data class EditableInvoiceRow(
    val title: String = "",
    val qty: String = "1",
    val unitPrice: String = "",
    val discount: String = "0"
)

@Composable
private fun InvoiceBuilderDialog(
    accounts: List<AccountWithBalance>,
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onSubmit: (
        type: String, dateMillis: Long,
        sName: String, sPhone: String, sNid: String, sEco: String,
        bName: String, bPhone: String, bNid: String, bEco: String,
        taxPercent: Int, isPaid: Boolean, accountId: Long?, notes: String,
        items: List<InvoiceLineInput>
    ) -> Unit
) {
    val unit = preferences.currencyUnit
    var type by remember { mutableStateOf("SALE") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var counterpartyName by remember { mutableStateOf("") }
    var counterpartyPhone by remember { mutableStateOf("") }
    var counterpartyNationalId by remember { mutableStateOf("") }
    var counterpartyEconomicCode by remember { mutableStateOf("") }
    var taxPercentText by remember { mutableStateOf(preferences.defaultTaxPercent.toString()) }
    var isPaid by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }
    var rows by remember { mutableStateOf(listOf(EditableInvoiceRow())) }
    var error by remember { mutableStateOf<String?>(null) }

    val defaultAccountId = remember(accounts) {
        accounts.firstOrNull {
            it.account.level == AccountLevel.TAFSILI &&
                (it.account.parentCode == GodLedgerDatabase.CODE_MOEIN_CASH || it.account.parentCode == GodLedgerDatabase.CODE_MOEIN_BANK)
        }?.account?.id
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("صدور فاکتور ایرانی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == "SALE", onClick = { type = "SALE" }, label = { Text("فاکتور فروش") }, modifier = Modifier.weight(1f))
                    FilterChip(selected = type == "PURCHASE", onClick = { type = "PURCHASE" }, label = { Text("فاکتور خرید") }, modifier = Modifier.weight(1f))
                }
                JalaliDateField(label = "تاریخ فاکتور", selectedMillis = dateMillis, onDateSelected = { dateMillis = it })
                OutlinedTextField(
                    value = counterpartyName,
                    onValueChange = { counterpartyName = it },
                    label = { Text(if (type == "SALE") "نام خریدار *" else "نام فروشنده *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = counterpartyPhone,
                    onValueChange = { counterpartyPhone = it },
                    label = { Text("شماره تماس (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = counterpartyNationalId,
                        onValueChange = { counterpartyNationalId = it },
                        label = { Text("شناسه ملی") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = counterpartyEconomicCode,
                        onValueChange = { counterpartyEconomicCode = it },
                        label = { Text("کد اقتصادی") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("اقلام کالا و خدمات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                rows.forEachIndexed { idx, row ->
                    MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ردیف ${PersianFormatters.toPersianDigits((idx + 1).toString())}", style = MaterialTheme.typography.labelMedium)
                            if (rows.size > 1) {
                                IconButton(onClick = { rows = rows.filterIndexed { i, _ -> i != idx } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف ردیف")
                                }
                            }
                        }
                        OutlinedTextField(
                            value = row.title,
                            onValueChange = { v -> rows = rows.toMutableList().also { it[idx] = row.copy(title = v) } },
                            label = { Text("شرح کالا / خدمات *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = row.qty,
                                onValueChange = { v -> rows = rows.toMutableList().also { it[idx] = row.copy(qty = v) } },
                                label = { Text("تعداد") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(0.7f)
                            )
                            OutlinedTextField(
                                value = row.unitPrice,
                                onValueChange = { v -> rows = rows.toMutableList().also { it[idx] = row.copy(unitPrice = v) } },
                                label = { Text("قیمت واحد (${unit.label})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                        OutlinedTextField(
                            value = row.discount,
                            onValueChange = { v -> rows = rows.toMutableList().also { it[idx] = row.copy(discount = v) } },
                            label = { Text("تخفیف (${unit.label})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                TextButton(onClick = { rows = rows + EditableInvoiceRow() }) {
                    Text("+ افزودن ردیف کالا")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = taxPercentText,
                        onValueChange = { taxPercentText = it },
                        label = { Text("مالیات و عوارض (٪)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = isPaid,
                        onClick = { isPaid = !isPaid },
                        label = { Text(if (isPaid) "تسویه نقدی" else "نسیه / اعتباری") },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("توضیحات فاکتور") }, modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error!!, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (counterpartyName.isBlank()) {
                    error = "نام خریدار یا فروشنده الزامی است."
                    return@Button
                }
                val parsedItems = rows.mapNotNull { r ->
                    val qty = PersianFormatters.toEnglishDigits(r.qty).toLongOrNull() ?: 0L
                    val price = PersianFormatters.parseAmountToToman(r.unitPrice, unit) ?: 0L
                    val disc = if (r.discount.isBlank()) 0L else (PersianFormatters.parseAmountToToman(r.discount, unit) ?: 0L)
                    if (r.title.isBlank() || qty <= 0L || price <= 0L) null
                    else InvoiceLineInput(r.title, qty, price, disc)
                }
                if (parsedItems.isEmpty() || parsedItems.size != rows.size) {
                    error = "تمام ردیف‌های کالا باید شرح، تعداد و قیمت واحد معتبر داشته باشند."
                    return@Button
                }
                val tax = PersianFormatters.toEnglishDigits(taxPercentText).toIntOrNull()?.coerceIn(0, 50) ?: 10
                if (type == "SALE") {
                    onSubmit(
                        type, dateMillis,
                        preferences.businessName, preferences.businessPhone, preferences.businessNationalId, preferences.businessEconomicCode,
                        counterpartyName, counterpartyPhone, counterpartyNationalId, counterpartyEconomicCode,
                        tax, isPaid, defaultAccountId, notes, parsedItems
                    )
                } else {
                    onSubmit(
                        type, dateMillis,
                        counterpartyName, counterpartyPhone, counterpartyNationalId, counterpartyEconomicCode,
                        preferences.businessName, preferences.businessPhone, preferences.businessNationalId, preferences.businessEconomicCode,
                        tax, isPaid, defaultAccountId, notes, parsedItems
                    )
                }
            }) { Text("ثبت و صدور فاکتور") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
