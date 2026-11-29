package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendar
import com.example.core.JalaliDate
import com.example.core.PersianFormatters

@Composable
fun MonochromeCard(
    modifier: Modifier = Modifier,
    inverted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val containerColor = if (inverted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val contentColor = if (inverted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val borderColor = if (inverted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline

    Surface(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun MoneyText(
    amountToman: Long,
    unit: CurrencyUnit,
    hidden: Boolean,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium,
    fontWeight: FontWeight = FontWeight.Bold,
    showUnit: Boolean = true,
    showPositiveSign: Boolean = false
) {
    Text(
        text = PersianFormatters.formatMoney(
            amountToman = amountToman,
            unit = unit,
            hidden = hidden,
            showUnit = showUnit,
            showPositiveSign = showPositiveSign
        ),
        style = style,
        fontWeight = fontWeight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GodLedgerTopBar(
    title: String,
    subtitle: String? = null,
    onBackClick: (() -> Unit)? = null,
    hideAmounts: Boolean? = null,
    onToggleHideAmounts: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (onBackClick != null) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("top_bar_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "بازگشت"
                    )
                }
            }
        },
        actions = {
            if (hideAmounts != null && onToggleHideAmounts != null) {
                IconButton(
                    onClick = onToggleHideAmounts,
                    modifier = Modifier.testTag("toggle_privacy_button")
                ) {
                    Icon(
                        imageVector = if (hideAmounts) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (hideAmounts) "نمایش مبالغ" else "مخفی‌سازی مبالغ"
                    )
                }
            }
            actions()
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

@Composable
fun EmptyLedgerPlaceholder(
    title: String,
    description: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_ledger),
            contentDescription = title,
            modifier = Modifier
                .size(180.dp)
                .clip(RoundedCornerShape(20.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onActionClick,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_state_action_button"),
                shape = MaterialTheme.shapes.small
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun JalaliDateField(
    label: String,
    selectedMillis: Long,
    onDateSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPicker by remember { mutableStateOf(false) }
    val jDate = remember(selectedMillis) { JalaliCalendar.fromEpochMillis(selectedMillis) }
    val holiday = remember(jDate) { JalaliCalendar.getHoliday(jDate) }

    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable { showPicker = true },
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${JalaliCalendar.dayOfWeekName(selectedMillis)} ${jDate.formatNumeric(true)}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (holiday != null) {
                    Text(
                        text = holiday.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.Outlined.CalendarMonth,
                contentDescription = "انتخاب تاریخ شمسی"
            )
        }
    }

    if (showPicker) {
        JalaliDatePickerDialog(
            initialDate = jDate,
            onDismiss = { showPicker = false },
            onConfirm = { picked ->
                onDateSelected(JalaliCalendar.toEpochMillis(picked))
                showPicker = false
            }
        )
    }
}

@Composable
fun JalaliDatePickerDialog(
    initialDate: JalaliDate,
    onDismiss: () -> Unit,
    onConfirm: (JalaliDate) -> Unit
) {
    var viewYear by remember { mutableIntStateOf(initialDate.year) }
    var viewMonth by remember { mutableIntStateOf(initialDate.month) }
    var selectedDate by remember { mutableStateOf(initialDate) }

    val daysInMonth = remember(viewYear, viewMonth) { JalaliCalendar.daysInMonth(viewYear, viewMonth) }
    val firstDayWeekIdx = remember(viewYear, viewMonth) {
        JalaliCalendar.dayOfWeekIndex(JalaliDate(viewYear, viewMonth, 1))
    }
    val selectedHoliday = remember(selectedDate) { JalaliCalendar.getHoliday(selectedDate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column {
                Text("تقویم شمسی جلالی", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = selectedDate.formatVerbose(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                if (selectedHoliday != null) {
                    Text(
                        text = "تعطیل رسمی: ${selectedHoliday.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (viewMonth == 1) {
                            viewMonth = 12
                            viewYear--
                        } else viewMonth--
                    }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "ماه قبل")
                    }
                    Text(
                        text = "${JalaliCalendar.monthName(viewMonth)} ${PersianFormatters.toPersianDigits(viewYear.toString())}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = {
                        if (viewMonth == 12) {
                            viewMonth = 1
                            viewYear++
                        } else viewMonth++
                    }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "ماه بعد")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                val weekHeaders = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekHeaders.forEach { w ->
                        Text(
                            text = w,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                val totalCells = firstDayWeekIdx + daysInMonth
                LazyVerticalGrid(
                    columns = GridCells.Fixed(7),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp),
                    userScrollEnabled = false
                ) {
                    items(totalCells) { index ->
                        if (index < firstDayWeekIdx) {
                            Box(modifier = Modifier.size(34.dp))
                        } else {
                            val day = index - firstDayWeekIdx + 1
                            val cellDate = JalaliDate(viewYear, viewMonth, day)
                            val isSelected = cellDate == selectedDate
                            val isHoliday = JalaliCalendar.getHoliday(cellDate) != null
                            Box(
                                modifier = Modifier
                                    .padding(2.dp)
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isHoliday -> MaterialTheme.colorScheme.surfaceVariant
                                            else -> MaterialTheme.colorScheme.surface
                                        }
                                    )
                                    .then(
                                        if (isHoliday && !isSelected) {
                                            Modifier.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        } else Modifier
                                    )
                                    .clickable { selectedDate = cellDate },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = PersianFormatters.toPersianDigits(day.toString()),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected || isHoliday) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedDate) },
                modifier = Modifier.testTag("date_picker_confirm")
            ) {
                Text("تأیید تاریخ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}

@Composable
fun JalaliDateRangeDialog(
    initialFromMillis: Long?,
    initialToMillis: Long?,
    onDismiss: () -> Unit,
    onApply: (Long?, Long?) -> Unit
) {
    val todayMillis = remember { System.currentTimeMillis() }
    var fromMillis by remember { mutableStateOf(initialFromMillis ?: JalaliCalendar.currentMonthRangeMillis().first) }
    var toMillis by remember { mutableStateOf(initialToMillis ?: todayMillis) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("جستجو بر اساس بازه تاریخ شمسی", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                JalaliDateField(
                    label = "از تاریخ",
                    selectedMillis = fromMillis,
                    onDateSelected = { fromMillis = JalaliCalendar.toStartOfDayMillis(JalaliCalendar.fromEpochMillis(it)) }
                )
                JalaliDateField(
                    label = "تا تاریخ",
                    selectedMillis = toMillis,
                    onDateSelected = { toMillis = JalaliCalendar.toEpochMillis(JalaliCalendar.fromEpochMillis(it), endOfDay = true) }
                )
            }
        },
        confirmButton = {
            Button(onClick = { onApply(fromMillis, toMillis) }) {
                Text("اعمال بازه")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onApply(null, null) }) {
                    Text("حذف فیلتر")
                }
                TextButton(onClick = onDismiss) {
                    Text("بستن")
                }
            }
        }
    )
}
