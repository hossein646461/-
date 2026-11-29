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
import com.example.core.ParsedEntryKind
import com.example.data.local.AccountLevel
import com.example.data.local.GodLedgerDatabase
import com.example.domain.AccountWithBalance
import com.example.domain.PartyWithBalance
import com.example.ui.components.EmptyLedgerPlaceholder
import com.example.ui.components.GodLedgerTopBar
import com.example.ui.components.MoneyText
import com.example.ui.components.MonochromeCard
import kotlin.math.abs

@Composable
fun DebtorsCreditorsScreen(
    parties: List<PartyWithBalance>,
    accounts: List<AccountWithBalance>,
    currencyUnit: CurrencyUnit,
    hideAmounts: Boolean,
    onSettleParty: (kind: ParsedEntryKind, amountToman: Long, accountId: Long, partyId: Long, partyName: String, desc: String) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val debtors = remember(parties) { parties.filter { it.netBalanceToman > 0L }.sortedByDescending { it.netBalanceToman } }
    val creditors = remember(parties) { parties.filter { it.netBalanceToman < 0L }.sortedBy { it.netBalanceToman } }
    val defaultCashId = remember(accounts) {
        accounts.firstOrNull {
            it.account.level == AccountLevel.TAFSILI &&
                (it.account.parentCode == GodLedgerDatabase.CODE_MOEIN_CASH || it.account.parentCode == GodLedgerDatabase.CODE_MOEIN_BANK)
        }?.account?.id ?: 0L
    }

    Scaffold(
        topBar = {
            GodLedgerTopBar(
                title = "بدهکاران و بستانکاران",
                subtitle = "وضعیت طلب‌ها و بدهی‌های باز",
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("بدهکاران (طلب شما)") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("بستانکاران (بدهی شما)") }
                )
            }

            val currentList = if (selectedTab == 0) debtors else creditors
            val totalAmount = currentList.sumOf { abs(it.netBalanceToman) }

            MonochromeCard(inverted = true, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (selectedTab == 0) "مجموع طلب از بدهکاران" else "مجموع بدهی به بستانکاران",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                MoneyText(
                    amountToman = totalAmount,
                    unit = currencyUnit,
                    hidden = hideAmounts,
                    style = MaterialTheme.typography.headlineSmall
                )
            }

            if (currentList.isEmpty()) {
                EmptyLedgerPlaceholder(
                    title = if (selectedTab == 0) "هیچ بدهکاری وجود ندارد" else "هیچ بدهی بازی ندارید",
                    description = "تمام حساب‌های این بخش تسویه شده است."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(currentList, key = { it.party.id }) { item ->
                        val absAmount = abs(item.netBalanceToman)
                        MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.party.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    MoneyText(
                                        amountToman = absAmount,
                                        unit = currencyUnit,
                                        hidden = hideAmounts,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (defaultCashId != 0L) {
                                            val kind = if (selectedTab == 0) ParsedEntryKind.RECEIPT else ParsedEntryKind.PAYMENT
                                            val desc = if (selectedTab == 0) "تسویه طلب از ${item.party.name}" else "تسویه بدهی به ${item.party.name}"
                                            onSettleParty(kind, absAmount, defaultCashId, item.party.id, item.party.name, desc)
                                        }
                                    },
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Text("تسویه کامل")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
