package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendar
import com.example.core.PersianFormatters
import com.example.data.local.AuditLogEntity
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.ui.components.GodLedgerTopBar
import com.example.ui.components.MonochromeCard

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    auditLogs: List<AuditLogEntity>,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetCurrencyUnit: (CurrencyUnit) -> Unit,
    onToggleHideAmounts: () -> Unit,
    onSetPin: (String) -> Unit,
    onRemovePin: () -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onUpdateBusinessProfile: (name: String, phone: String, nationalId: String, economicCode: String, taxPercent: Int) -> Unit,
    onExportBackup: (Uri, String) -> Unit,
    onRestoreBackup: (Uri, String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var showPinDialog by remember { mutableStateOf(false) }
    var showBusinessDialog by remember { mutableStateOf(false) }
    var showAuditLogDialog by remember { mutableStateOf(false) }

    var pendingExportPassword by remember { mutableStateOf<String?>(null) }
    var pendingRestorePassword by remember { mutableStateOf<String?>(null) }
    var backupPasswordDialogMode by remember { mutableStateOf<String?>(null) } // "EXPORT" or "RESTORE"

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val pwd = pendingExportPassword
        if (uri != null && !pwd.isNullOrBlank()) {
            onExportBackup(uri, pwd)
        }
        pendingExportPassword = null
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val pwd = pendingRestorePassword
        if (uri != null && !pwd.isNullOrBlank()) {
            onRestoreBackup(uri, pwd)
        }
        pendingRestorePassword = null
    }

    Scaffold(
        topBar = {
            GodLedgerTopBar(
                title = "تنظیمات و امنیت",
                subtitle = "شخصی‌سازی ظاهر، رمزنگاری و پشتیبان‌گیری آفلاین",
                onBackClick = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Theme Mode
            item {
                MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                    Text("ظاهر برنامه (سیاه و سفید)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Currency Unit & Hide Amounts
            item {
                MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                    Text("واحد پول و حریم خصوصی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CurrencyUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = preferences.currencyUnit == unit,
                                onClick = { onSetCurrencyUnit(unit) },
                                label = { Text("واحد: ${unit.label}") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("currency_${unit.name}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("مخفی‌سازی مبالغ", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text("نمایش مبالغ به صورت ••• در داشبورد و گزارش‌ها", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = preferences.hideAmounts, onCheckedChange = { onToggleHideAmounts() })
                    }
                }
            }

            // Security: PIN & Biometric
            item {
                MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                    Text("امنیت و قفل برنامه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("قفل رمز عبور (۴ رقمی)", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (preferences.isLockEnabled) "فعال است" else "غیرفعال",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (preferences.isLockEnabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { showPinDialog = true }) { Text("تغییر رمز") }
                                TextButton(onClick = onRemovePin) { Text("حذف") }
                            }
                        } else {
                            Button(onClick = { showPinDialog = true }) { Text("تنظیم رمز") }
                        }
                    }
                    if (preferences.isLockEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("قفل با اثر انگشت", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text("باز کردن سریع با حسگر بیومتریک گوشی", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = preferences.biometricEnabled, onCheckedChange = onSetBiometric)
                        }
                    }
                }
            }

            // Encrypted Backup & Restore
            item {
                MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                    Text("پشتیبان‌گیری رمزگذاری‌شده و بازیابی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "فایل پشتیبان با استاندارد AES-256-GCM و رمز انتخابی شما رمزنگاری می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { backupPasswordDialogMode = "EXPORT" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("پشتیبان‌گیری")
                        }
                        OutlinedButton(
                            onClick = { backupPasswordDialogMode = "RESTORE" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("بازیابی فایل")
                        }
                    }
                }
            }

            // Business Profile & Audit Log
            item {
                MonochromeCard(modifier = Modifier.fillMaxWidth(), onClick = { showBusinessDialog = true }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("مشخصات کسب‌وکار و نرخ مالیات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${preferences.businessName} • مالیات پیش‌فرض ${PersianFormatters.toPersianDigits(preferences.defaultTaxPercent.toString())}٪", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Outlined.Storefront, contentDescription = null)
                    }
                }
            }

            item {
                MonochromeCard(modifier = Modifier.fillMaxWidth(), onClick = { showAuditLogDialog = true }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تاریخچه تغییرات و ممیزی سیستم", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${PersianFormatters.toPersianDigits(auditLogs.size.toString())} رویداد ثبت شده", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Outlined.History, contentDescription = null)
                    }
                }
            }

            item {
                MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                    Text("درباره دفتر کل | GOD LEDGER", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(stringResource(R.string.bank_disclaimer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        var pinErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("تنظیم رمز عبور ۴ رقمی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = PersianFormatters.toEnglishDigits(it).filter { c -> c.isDigit() }.take(4) },
                        label = { Text("رمز ۴ رقمی") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinErr != null) Text(pinErr!!, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (pinInput.length != 4) {
                        pinErr = "رمز عبور باید دقیقاً ۴ رقم باشد."
                    } else {
                        onSetPin(pinInput)
                        showPinDialog = false
                    }
                }) { Text("تأیید") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("انصراف") } }
        )
    }

    backupPasswordDialogMode?.let { mode ->
        var pwd by remember { mutableStateOf("") }
        var pwdErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { backupPasswordDialogMode = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    if (mode == "EXPORT") "رمزگذاری فایل پشتیبان" else "رمزگشایی فایل پشتیبان",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (mode == "EXPORT") "یک رمز حداقل ۴ کاراکتری برای محافظت از فایل پشتیبان وارد کنید:" else "رمز فایل پشتیبان انتخابی را وارد کنید:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pwd,
                        onValueChange = { pwd = it },
                        label = { Text("رمز عبور پشتیبان") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pwdErr != null) Text(pwdErr!!, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (pwd.length < 4) {
                        pwdErr = "حداقل ۴ کاراکتر لازم است."
                        return@Button
                    }
                    if (mode == "EXPORT") {
                        pendingExportPassword = pwd
                        val dateKey = JalaliCalendar.today().formatNumeric(false).replace("/", "-")
                        exportLauncher.launch("god_ledger_backup_$dateKey.glbk")
                    } else {
                        pendingRestorePassword = pwd
                        restoreLauncher.launch(arrayOf("*/*"))
                    }
                    backupPasswordDialogMode = null
                }) { Text("ادامه") }
            },
            dismissButton = { TextButton(onClick = { backupPasswordDialogMode = null }) { Text("انصراف") } }
        )
    }

    if (showBusinessDialog) {
        var bName by remember { mutableStateOf(preferences.businessName) }
        var bPhone by remember { mutableStateOf(preferences.businessPhone) }
        var bNid by remember { mutableStateOf(preferences.businessNationalId) }
        var bEco by remember { mutableStateOf(preferences.businessEconomicCode) }
        var bTax by remember { mutableStateOf(preferences.defaultTaxPercent.toString()) }

        AlertDialog(
            onDismissRequest = { showBusinessDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("مشخصات فروشگاه / کسب‌وکار", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = bName, onValueChange = { bName = it }, label = { Text("نام کسب‌وکار") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bPhone, onValueChange = { bPhone = it }, label = { Text("شماره تماس") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bNid, onValueChange = { bNid = it }, label = { Text("شناسه ملی") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bEco, onValueChange = { bEco = it }, label = { Text("کد اقتصادی") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = bTax,
                        onValueChange = { bTax = it },
                        label = { Text("نرخ پیش‌فرض مالیات فاکتور (٪)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val tax = PersianFormatters.toEnglishDigits(bTax).toIntOrNull() ?: 10
                    onUpdateBusinessProfile(bName, bPhone, bNid, bEco, tax)
                    showBusinessDialog = false
                }) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { showBusinessDialog = false }) { Text("انصراف") } }
        )
    }

    if (showAuditLogDialog) {
        AlertDialog(
            onDismissRequest = { showAuditLogDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("تاریخچه تغییرات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
            text = {
                if (auditLogs.isEmpty()) {
                    Text("هنوز رویدادی ثبت نشده است.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(auditLogs, key = { it.id }) { log ->
                            val dt = JalaliCalendar.fromEpochMillis(log.timestamp).formatNumeric(true)
                            MonochromeCard(modifier = Modifier.fillMaxWidth()) {
                                Text("${log.action} • $dt", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAuditLogDialog = false }) { Text("بستن") } }
        )
    }
}
