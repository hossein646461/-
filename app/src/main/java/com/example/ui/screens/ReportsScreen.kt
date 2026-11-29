package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendar
import com.example.core.PersianFormatters
import com.example.data.local.ChequeEntity
import com.example.data.local.ChequeStatus
import com.example.domain.DashboardSummary
import com.example.domain.ProfitAndLossReport
import com.example.domain.TrialBalanceRow
import com.example.ui.components.*

@Composable
fun ReportsScreen(
    trialBalance: List<TrialBalanceRow>,
    profitAndLoss: ProfitAndLossReport,
    cheques: List<ChequeEntity>,
    summary: DashboardSummary,
    businessName: String,
    currencyUnit: CurrencyUnit,
    hideAmounts: Boolean,
    onLoadReports: (Long?, Long?) -> Unit,
    onShareVisualReport: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0: P&L, 1: Trial Balance, 2: Cheques Due
    var fromMillis by remember { mutableStateOf<Long?>(null) }
    var toMillis by remember { mutableStateOf<Long?>(null) }
    var showRangeDialog by remember { mutableStateOf(false) }

    LaunchedEffect(fromMillis, toMillis) {
        onLoadReports(fromMillis, toMillis)
    }

    val pendingCheques = remember(cheques) {
        cheques.filter { it.status == ChequeStatus.PENDING }.sortedBy { it.dueDateMillis }
    }

    Scaffold(
        topBar = {
            GodLedgerTopBar(
                title = "گزارش‌های مالی",
                subtitle = "تراز آزمایشی، سود و زیان و کارت گزارش تصویری",
                onBackClick = onBack,
                actions = {
                    IconButton(onClick = { showRangeDialog = true }) {
                        Icon(Icons.Outlined.DateRange, contentDescription = "فیلتر تاریخ")
                    }
                    IconButton(
                        onClick = onShareVisualReport,
                        modifier = Modifier.testTag("reports_share_visual_card")
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = "ساخت کارت گزارش تصویری")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Share Visual Monthly Report Card CTA
            MonochromeCard(inverted = true, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("کارت گزارش تصویری ماهانه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "طراحی سیاه و سفید آماده اشتراک در تلگرام و واتساپ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                        )
                    }
                    FilledTonalButton(onClick = onShareVisualReport) {
                        Text("ساخت و ارسال")
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("سود و زیان") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("تراز آزمایشی") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("چک‌های سررسید") })
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                        item {
                            MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                                Text("خلاصه عملکرد مالی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(10.dp))
                                ReportMetricRow("درآمد فروش کالا و خدمات", profitAndLoss.salesRevenueToman, currencyUnit, hideAmounts)
                                ReportMetricRow("سایر درآمدها", profitAndLoss.otherIncomeToman, currencyUnit, hideAmounts)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                ReportMetricRow("جمع کل درآمدها", profitAndLoss.totalRevenueToman, currencyUnit, hideAmounts, bold = true)
                                Spacer(modifier = Modifier.height(10.dp))
                                ReportMetricRow("خرید کالا و بهای تمام‌شده", profitAndLoss.purchasesCostToman, currencyUnit, hideAmounts)
                                ReportMetricRow("هزینه‌های جاری و روزانه", profitAndLoss.operatingExpensesToman, currencyUnit, hideAmounts)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                ReportMetricRow("جمع کل هزینه‌ها", profitAndLoss.totalExpenseToman, currencyUnit, hideAmounts, bold = true)
                            }
                        }
                        item {
                            MonochromeCard(inverted = true, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (profitAndLoss.netProfitToman >= 0) "سود خالص دوره" else "زیان خالص دوره",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    MoneyText(
                                        amountToman = profitAndLoss.netProfitToman,
                                        unit = currencyUnit,
                                        hidden = hideAmounts,
                                        style = MaterialTheme.typography.headlineSmall,
                                        showPositiveSign = true
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (trialBalance.isEmpty()) {
                        EmptyLedgerPlaceholder(
                            title = "تراز آزمایشی خالی است",
                            description = "پس از ثبت اولین سند حسابداری، تراز آزمایشی بدهکار و بستانکار در اینجا نمایش داده می‌شود."
                        )
                    } else {
                        val totalDebitTurn = trialBalance.sumOf { it.debitTurnoverToman }
                        val totalCreditTurn = trialBalance.sumOf { it.creditTurnoverToman }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                            item {
                                MonochromeCard(inverted = true, modifier = Modifier.fillMaxWidth()) {
                                    Text("کنترل توازن تراز آزمایشی", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "جمع گردش بدهکار: ${PersianFormatters.formatMoney(totalDebitTurn, currencyUnit, hidden = hideAmounts)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "جمع گردش بستانکار: ${PersianFormatters.formatMoney(totalCreditTurn, currencyUnit, hidden = hideAmounts)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            items(trialBalance) { row ->
                                MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "${PersianFormatters.toPersianDigits(row.accountCode)} - ${row.accountName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    ReportMetricRow("گردش بدهکار", row.debitTurnoverToman, currencyUnit, hideAmounts)
                                    ReportMetricRow("گردش بستانکار", row.creditTurnoverToman, currencyUnit, hideAmounts)
                                    ReportMetricRow(
                                        label = if (row.debitBalanceToman > 0) "مانده بدهکار" else "مانده بستانکار",
                                        amount = if (row.debitBalanceToman > 0) row.debitBalanceToman else row.creditBalanceToman,
                                        unit = currencyUnit,
                                        hidden = hideAmounts,
                                        bold = true
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (pendingCheques.isEmpty()) {
                        EmptyLedgerPlaceholder(
                            title = "چک در انتظاری وجود ندارد",
                            description = "چک‌های ثبت‌شده با وضعیت در انتظار در این بخش بر اساس تاریخ سررسید مرتب می‌شوند."
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                            items(pendingCheques, key = { it.id }) { chq ->
                                val dueStr = JalaliCalendar.fromEpochMillis(chq.dueDateMillis).formatNumeric(true)
                                MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${chq.partyName} • ${chq.bankName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("سررسید: $dueStr • صیادی: ${PersianFormatters.formatSayadiId(chq.sayadiId)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        MoneyText(chq.amountToman, currencyUnit, hideAmounts)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRangeDialog) {
        JalaliDateRangeDialog(
            initialFromMillis = fromMillis,
            initialToMillis = toMillis,
            onDismiss = { showRangeDialog = false },
            onApply = { f, t ->
                fromMillis = f
                toMillis = t
                showRangeDialog = false
            }
        )
    }
}

@Composable
private fun ReportMetricRow(
    label: String,
    amount: Long,
    unit: CurrencyUnit,
    hidden: Boolean,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        MoneyText(
            amountToman = amount,
            unit = unit,
            hidden = hidden,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}
