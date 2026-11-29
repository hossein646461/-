package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendar
import com.example.core.PersianFormatters
import com.example.domain.DashboardSummary
import com.example.domain.JournalEntryWithLines
import com.example.ui.components.EmptyLedgerPlaceholder
import com.example.ui.components.MoneyText
import com.example.ui.components.MonochromeCard
import com.example.ui.navigation.AppRoute

@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    recentEntries: List<JournalEntryWithLines>,
    businessName: String,
    currencyUnit: CurrencyUnit,
    hideAmounts: Boolean,
    onToggleHideAmounts: () -> Unit,
    onOpenQuickEntry: (initialTab: Int) -> Unit,
    onShareMonthlyCard: () -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val today = remember { JalaliCalendar.today() }
    val holiday = remember(today) { JalaliCalendar.getHoliday(today) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = businessName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(JalaliCalendar.dayOfWeekName(System.currentTimeMillis()))
                            append(" ")
                            append(today.formatVerbose())
                            if (holiday != null) append(" • ${holiday.title}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(
                        onClick = onToggleHideAmounts,
                        modifier = Modifier.testTag("dashboard_privacy_toggle")
                    ) {
                        Icon(
                            imageVector = if (hideAmounts) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "مخفی‌سازی مبالغ"
                        )
                    }
                    IconButton(
                        onClick = onShareMonthlyCard,
                        modifier = Modifier.testTag("dashboard_share_card")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "کارت گزارش تصویری"
                        )
                    }
                }
            }
        }

        // Hero Card: Total Cash & Bank Balance + Receivables / Payables
        item {
            MonochromeCard(
                inverted = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "موجودی کل (صندوق و بانک‌ها)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "${PersianFormatters.formatNumber(summary.transactionCount.toLong())} تراکنش",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                MoneyText(
                    amountToman = summary.totalCashAndBankToman,
                    unit = currencyUnit,
                    hidden = hideAmounts,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f))
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigate(AppRoute.DebtorsCreditors) }
                    ) {
                        Text(
                            text = "مجموع طلب‌ها (بدهکاران)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        MoneyText(
                            amountToman = summary.totalReceivablesToman,
                            unit = currencyUnit,
                            hidden = hideAmounts,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigate(AppRoute.DebtorsCreditors) },
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "مجموع بدهی‌ها (بستانکاران)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        MoneyText(
                            amountToman = summary.totalPayablesToman,
                            unit = currencyUnit,
                            hidden = hideAmounts,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }

        // Large Attractive Quick Transaction CTA + Smart Persian Input Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onOpenQuickEntry(0) },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(54.dp)
                        .testTag("dashboard_quick_tx_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Outlined.AddCircleOutline, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ثبت سریع تراکنش", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onOpenQuickEntry(1) },
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("dashboard_smart_text_button"),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ثبت با متن", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Monthly Income / Expense / Profit-Loss Summary
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MonochromeCard(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("درآمد این ماه", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        MoneyText(
                            amountToman = summary.monthlyIncomeToman,
                            unit = currencyUnit,
                            hidden = hideAmounts,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    MonochromeCard(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("هزینه این ماه", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        MoneyText(
                            amountToman = summary.monthlyExpenseToman,
                            unit = currencyUnit,
                            hidden = hideAmounts,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                MonochromeCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onNavigate(AppRoute.Reports) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (summary.monthlyProfitToman >= 0) "سود خالص این ماه" else "زیان خالص این ماه",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            MoneyText(
                                amountToman = summary.monthlyProfitToman,
                                unit = currencyUnit,
                                hidden = hideAmounts,
                                style = MaterialTheme.typography.titleLarge,
                                showPositiveSign = true
                            )
                        }
                        FilledTonalButton(
                            onClick = onShareMonthlyCard,
                            modifier = Modifier.height(42.dp)
                        ) {
                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("کارت گزارش", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Upcoming Cheque Due Reminder Banner
        if (summary.upcomingChequesCount > 0) {
            item {
                MonochromeCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onNavigate(AppRoute.Cheques) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "یادآوری سررسید چک (${PersianFormatters.toPersianDigits(summary.upcomingChequesCount.toString())} فقره)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "مبلغ کل: ${PersianFormatters.formatMoney(summary.upcomingChequesAmountToman, currencyUnit, hidden = hideAmounts)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text("مشاهده", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Quick Module Shortcuts Grid (access to all 14 screens cleanly)
        item {
            Text(
                text = "بخش‌های حسابداری",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            val shortcuts = listOf(
                Triple("دفتر کل", Icons.AutoMirrored.Outlined.MenuBook, AppRoute.GeneralLedger),
                Triple("دفتر روزنامه", Icons.AutoMirrored.Outlined.ReceiptLong, AppRoute.JournalBook),
                Triple("حساب‌ها و بانک", Icons.Outlined.AccountBalance, AppRoute.Accounts),
                Triple("مشتریان", Icons.Outlined.PeopleOutline, AppRoute.Parties),
                Triple("بدهکار/بستانکار", Icons.Outlined.SwapHoriz, AppRoute.DebtorsCreditors),
                Triple("چک‌های صیادی", Icons.Outlined.Payments, AppRoute.Cheques),
                Triple("فاکتورها و PDF", Icons.Outlined.Description, AppRoute.Invoices),
                Triple("گزارش‌های مالی", Icons.Outlined.Assessment, AppRoute.Reports),
                Triple("دستیار مالی", Icons.Outlined.AutoAwesome, AppRoute.Assistant)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shortcuts.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { (label, icon, route) ->
                            ShortcutTile(
                                title = label,
                                icon = icon,
                                onClick = { onNavigate(route) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Recent Activities
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "آخرین فعالیت‌ها",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { onNavigate(AppRoute.Transactions) }) {
                    Text("همه تراکنش‌ها")
                }
            }
        }

        if (recentEntries.isEmpty()) {
            item {
                EmptyLedgerPlaceholder(
                    title = "هنوز سندی ثبت نشده است",
                    description = "با دکمه ثبت سریع تراکنش یا نوشتن یک جمله فارسی اولین سند حسابداری خود را ثبت کنید.",
                    actionLabel = "ثبت اولین تراکنش",
                    onActionClick = { onOpenQuickEntry(0) }
                )
            }
        } else {
            items(recentEntries.take(6), key = { it.entry.id }) { item ->
                JournalSummaryRowCard(
                    entry = item,
                    currencyUnit = currencyUnit,
                    hideAmounts = hideAmounts,
                    onClick = { onNavigate(AppRoute.JournalBook) }
                )
            }
        }
    }
}

@Composable
private fun ShortcutTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(78.dp)
            .clickable(onClick = onClick)
            .testTag("shortcut_$title"),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = title, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun JournalSummaryRowCard(
    entry: JournalEntryWithLines,
    currencyUnit: CurrencyUnit,
    hideAmounts: Boolean,
    onClick: () -> Unit
) {
    val dateStr = remember(entry.entry.dateMillis) {
        JalaliCalendar.fromEpochMillis(entry.entry.dateMillis).formatNumeric(true)
    }
    MonochromeCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.entry.description,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append("سند ")
                        append(PersianFormatters.toPersianDigits(entry.entry.docNumber.toString()))
                        append(" • ")
                        append(dateStr)
                        if (!entry.partyName.isNullOrBlank()) {
                            append(" • ")
                            append(entry.partyName)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            MoneyText(
                amountToman = entry.entry.totalAmountToman,
                unit = currencyUnit,
                hidden = hideAmounts,
                style = MaterialTheme.typography.titleSmall
            )
        }
    }
}
