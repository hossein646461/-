package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendar
import com.example.core.PersianFormatters
import com.example.data.local.AccountLevel
import com.example.domain.AccountStatementRow
import com.example.domain.AccountWithBalance
import com.example.ui.components.GodLedgerTopBar
import com.example.ui.components.MoneyText
import com.example.ui.components.MonochromeCard

@Composable
fun GeneralLedgerScreen(
    accounts: List<AccountWithBalance>,
    statementRows: List<AccountStatementRow>,
    currencyUnit: CurrencyUnit,
    hideAmounts: Boolean,
    onLoadStatement: (Long) -> Unit,
    onBack: () -> Unit
) {
    var selectedLevel by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedAccountForStatement by remember { mutableStateOf<AccountWithBalance?>(null) }

    val filtered = remember(accounts, selectedLevel, searchQuery) {
        accounts.filter { item ->
            val levelOk = selectedLevel == "ALL" || item.account.level == selectedLevel
            val searchOk = PersianFormatters.matchesSearch("${item.account.code} ${item.account.name}", searchQuery)
            levelOk && searchOk
        }
    }

    Scaffold(
        topBar = {
            GodLedgerTopBar(
                title = "دفتر کل، معین و تفصیلی",
                subtitle = "ساختار کدینگ استاندارد حسابداری ایران",
                onBackClick = onBack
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
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("جستجو با کد یا نام حساب (اعداد فارسی/انگلیسی)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tabs = listOf(
                    "ALL" to "همه",
                    AccountLevel.KOL to "کل",
                    AccountLevel.MOEIN to "معین",
                    AccountLevel.TAFSILI to "تفصیلی"
                )
                tabs.forEach { (key, label) ->
                    FilterChip(
                        selected = selectedLevel == key,
                        onClick = { selectedLevel = key },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filtered, key = { it.account.id }) { item ->
                    val levelBadge = when (item.account.level) {
                        AccountLevel.KOL -> "کل"
                        AccountLevel.MOEIN -> "معین"
                        else -> "تفصیلی"
                    }
                    MonochromeCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            selectedAccountForStatement = item
                            onLoadStatement(item.account.id)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text(
                                            text = levelBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = PersianFormatters.toPersianDigits(item.account.code),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.account.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "بدهکار: ${PersianFormatters.formatMoney(item.totalDebitToman, currencyUnit, hidden = hideAmounts)}  |  بستانکار: ${PersianFormatters.formatMoney(item.totalCreditToman, currencyUnit, hidden = hideAmounts)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            MoneyText(
                                amountToman = item.balanceToman,
                                unit = currencyUnit,
                                hidden = hideAmounts,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }
            }
        }
    }

    selectedAccountForStatement?.let { selected ->
        AlertDialog(
            onDismissRequest = { selectedAccountForStatement = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "گردش حساب: ${selected.account.name}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (statementRows.isEmpty()) {
                    Text("تاکنون هیچ گردشی در این سرفصل ثبت نشده است.")
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(statementRows) { row ->
                            MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "سند ${PersianFormatters.toPersianDigits(row.docNumber.toString())} • ${JalaliCalendar.fromEpochMillis(row.dateMillis).formatNumeric(true)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(row.description, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "بد: ${PersianFormatters.formatMoney(row.debitToman, currencyUnit, hidden = hideAmounts, showUnit = false)} | بس: ${PersianFormatters.formatMoney(row.creditToman, currencyUnit, hidden = hideAmounts, showUnit = false)} | مانده: ${PersianFormatters.formatMoney(row.runningBalanceToman, currencyUnit, hidden = hideAmounts)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedAccountForStatement = null }) {
                    Text("بستن")
                }
            }
        )
    }
}
