package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendar
import com.example.core.PersianFormatters
import com.example.domain.JournalEntryWithLines
import com.example.ui.components.EmptyLedgerPlaceholder
import com.example.ui.components.GodLedgerTopBar
import com.example.ui.components.JalaliDateRangeDialog

@Composable
fun TransactionsScreen(
    entries: List<JournalEntryWithLines>,
    currencyUnit: CurrencyUnit,
    hideAmounts: Boolean,
    onOpenQuickEntry: () -> Unit,
    onOpenJournalBook: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    var searchQuery by remember { mutableStateOf("") }
    var fromMillis by remember { mutableStateOf<Long?>(null) }
    var toMillis by remember { mutableStateOf<Long?>(null) }
    var showDateRangeDialog by remember { mutableStateOf(false) }

    val filtered = remember(entries, searchQuery, fromMillis, toMillis) {
        entries.filter { ewl ->
            val e = ewl.entry
            val dateOk = (fromMillis == null || e.dateMillis >= fromMillis!!) &&
                (toMillis == null || e.dateMillis <= toMillis!!)
            val jDate = JalaliCalendar.fromEpochMillis(e.dateMillis).formatNumeric(false)
            val searchable = "${e.description} ${e.docNumber} ${e.totalAmountToman} ${ewl.partyName.orEmpty()} $jDate"
            dateOk && PersianFormatters.matchesSearch(searchable, searchQuery)
        }
    }

    Scaffold(
        topBar = {
            GodLedgerTopBar(
                title = "تراکنش‌ها",
                subtitle = "جستجوی هوشمند اعداد فارسی/انگلیسی و بازه تاریخ شمسی",
                onBackClick = onBack,
                actions = {
                    IconButton(
                        onClick = { showDateRangeDialog = true },
                        modifier = Modifier.testTag("transactions_date_filter_button")
                    ) {
                        Icon(Icons.Outlined.DateRange, contentDescription = "فیلتر بازه تاریخ شمسی")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onOpenQuickEntry,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("ثبت تراکنش") }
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
                label = { Text("جستجو در شرح، مبلغ، طرف حساب یا تاریخ...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transactions_search_input")
            )

            if (fromMillis != null || toMillis != null) {
                val rangeLabel = buildString {
                    append("بازه: ")
                    append(fromMillis?.let { JalaliCalendar.fromEpochMillis(it).formatNumeric(true) } ?: "ابتدا")
                    append(" تا ")
                    append(toMillis?.let { JalaliCalendar.fromEpochMillis(it).formatNumeric(true) } ?: "امروز")
                }
                InputChip(
                    selected = true,
                    onClick = { showDateRangeDialog = true },
                    label = { Text(rangeLabel) }
                )
            }

            if (filtered.isEmpty()) {
                EmptyLedgerPlaceholder(
                    title = "تراکنشی یافت نشد",
                    description = "فیلترها را تغییر دهید یا یک تراکنش جدید ثبت کنید.",
                    actionLabel = "ثبت تراکنش جدید",
                    onActionClick = onOpenQuickEntry
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.entry.id }) { item ->
                        JournalSummaryRowCard(
                            entry = item,
                            currencyUnit = currencyUnit,
                            hideAmounts = hideAmounts,
                            onClick = onOpenJournalBook
                        )
                    }
                }
            }
        }
    }

    if (showDateRangeDialog) {
        JalaliDateRangeDialog(
            initialFromMillis = fromMillis,
            initialToMillis = toMillis,
            onDismiss = { showDateRangeDialog = false },
            onApply = { f, t ->
                fromMillis = f
                toMillis = t
                showDateRangeDialog = false
            }
        )
    }
}
