package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.PersianFormatters
import com.example.domain.PartyWithBalance
import com.example.ui.components.EmptyLedgerPlaceholder
import com.example.ui.components.GodLedgerTopBar
import com.example.ui.components.MoneyText
import com.example.ui.components.MonochromeCard
import kotlin.math.abs

@Composable
fun PartiesScreen(
    parties: List<PartyWithBalance>,
    currencyUnit: CurrencyUnit,
    hideAmounts: Boolean,
    onSaveParty: (id: Long, name: String, type: String, phone: String, nationalId: String, economicCode: String, address: String, notes: String, () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf("ALL") }
    var editingParty by remember { mutableStateOf<PartyWithBalance?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(parties, search, filterType) {
        parties.filter { p ->
            val typeOk = filterType == "ALL" || p.party.type == filterType || p.party.type == "BOTH"
            val searchOk = PersianFormatters.matchesSearch("${p.party.name} ${p.party.phone}", search)
            typeOk && searchOk
        }
    }

    Scaffold(
        topBar = {
            GodLedgerTopBar(
                title = "مشتریان و فروشندگان",
                subtitle = "مدیریت طرف‌های حساب و سوابق خرید و فروش",
                onBackClick = onBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Outlined.PersonAdd, contentDescription = null) },
                text = { Text("طرف حساب جدید") },
                modifier = Modifier.testTag("add_party_fab")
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
                value = search,
                onValueChange = { search = it },
                label = { Text("جستجوی نام یا شماره تماس") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "همه", "CUSTOMER" to "مشتریان", "VENDOR" to "فروشندگان").forEach { (k, label) ->
                    FilterChip(
                        selected = filterType == k,
                        onClick = { filterType = k },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyLedgerPlaceholder(
                    title = "طرف حسابی ثبت نشده است",
                    description = "مشتریان و فروشندگان خود را برای پیگیری دقیق طلب، بدهی و فاکتورها اضافه کنید.",
                    actionLabel = "افزودن مشتری یا فروشنده",
                    onActionClick = { showAddDialog = true }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.party.id }) { item ->
                        MonochromeCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { editingParty = item }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.party.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    val statusText = when {
                                        item.netBalanceToman > 0 -> "بدهکار به شما (طلب)"
                                        item.netBalanceToman < 0 -> "بستانکار از شما (بدهی)"
                                        else -> "تسویه کامل"
                                    }
                                    Text(
                                        text = buildString {
                                            append(statusText)
                                            if (item.party.phone.isNotBlank()) {
                                                append(" • ")
                                                append(PersianFormatters.toPersianDigits(item.party.phone))
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                MoneyText(
                                    amountToman = abs(item.netBalanceToman),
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
    }

    if (showAddDialog || editingParty != null) {
        PartyEditorDialog(
            initial = editingParty,
            onDismiss = {
                showAddDialog = false
                editingParty = null
            },
            onSave = { id, name, type, phone, nid, eco, addr, notes ->
                onSaveParty(id, name, type, phone, nid, eco, addr, notes) {
                    showAddDialog = false
                    editingParty = null
                }
            }
        )
    }
}

@Composable
private fun PartyEditorDialog(
    initial: PartyWithBalance?,
    onDismiss: () -> Unit,
    onSave: (Long, String, String, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.party?.name ?: "") }
    var type by remember { mutableStateOf(initial?.party?.type ?: "BOTH") }
    var phone by remember { mutableStateOf(initial?.party?.phone ?: "") }
    var nationalId by remember { mutableStateOf(initial?.party?.nationalId ?: "") }
    var economicCode by remember { mutableStateOf(initial?.party?.economicCode ?: "") }
    var address by remember { mutableStateOf(initial?.party?.address ?: "") }
    var notes by remember { mutableStateOf(initial?.party?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (initial == null) "افزودن طرف حساب" else "ویرایش مشخصات طرف حساب", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("نام و نام خانوادگی / شرکت *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CUSTOMER" to "مشتری", "VENDOR" to "فروشنده", "BOTH" to "هر دو").forEach { (k, lbl) ->
                        FilterChip(selected = type == k, onClick = { type = k }, label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("شماره تماس") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nationalId, onValueChange = { nationalId = it }, label = { Text("کد ملی / شناسه ملی") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = economicCode, onValueChange = { economicCode = it }, label = { Text("کد اقتصادی") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("نشانی") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("توضیحات") }, modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error!!, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) {
                    error = "نام طرف حساب الزامی است."
                    return@Button
                }
                onSave(initial?.party?.id ?: 0L, name, type, phone, nationalId, economicCode, address, notes)
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
