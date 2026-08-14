package com.liuguang.ledger.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuguang.ledger.data.AppState
import com.liuguang.ledger.data.CategoryStat
import com.liuguang.ledger.data.PeriodStats
import com.liuguang.ledger.data.TransferItem
import com.liuguang.ledger.ui.GlassCard
import com.liuguang.ledger.ui.GlassChip
import com.liuguang.ledger.ui.FrostedTopBand
import com.liuguang.ledger.ui.LocalBackdrop
import com.liuguang.ledger.ui.TopBarHeight
import com.liuguang.ledger.ui.components.GlassDialog
import com.liuguang.ledger.ui.theme.ExpenseRed
import com.liuguang.ledger.ui.theme.IncomeGreen
import com.liuguang.ledger.ui.theme.LocalDarkTheme
import com.liuguang.ledger.util.yuanText
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val ChartPalette = listOf(
    Color(0xFF5B8DEF), Color(0xFF8E5CFF), Color(0xFFFF7A9E), Color(0xFF29C38F),
    Color(0xFFFFB020), Color(0xFF31B5C9), Color(0xFFEF6B6B), Color(0xFF7FC75C),
    Color(0xFFE48BDD), Color(0xFFA98B5B)
)

private enum class StatPeriod { WEEK, MONTH, YEAR, CUSTOM }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen() {
    val now = System.currentTimeMillis()
    var period by remember { mutableStateOf(StatPeriod.MONTH) }
    var weekOffset by remember { mutableStateOf(0) }
    var monthOffset by remember { mutableStateOf(0) }
    var yearOffset by remember { mutableStateOf(0) }
    var customStart by remember { mutableStateOf(startOfMonth(now)) }
    var customEnd by remember { mutableStateOf(now) }
    var stats by remember { mutableStateOf<PeriodStats?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var transfersExpanded by remember { mutableStateOf(false) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    val currentWeekStart = startOfWeek(now)
    val currentMonthStart = startOfMonth(now)
    val currentYearStart = startOfYear(now)

    val (rangeStart, rangeEndExclusive) = when (period) {
        StatPeriod.WEEK -> {
            val start = currentWeekStart + weekOffset * 7L * 24 * 60 * 60 * 1000
            start to start + 7L * 24 * 60 * 60 * 1000
        }
        StatPeriod.MONTH -> {
            val start = addMonths(currentMonthStart, monthOffset)
            start to addMonths(start, 1)
        }
        StatPeriod.YEAR -> {
            val start = addYears(currentYearStart, yearOffset)
            start to addYears(start, 1)
        }
        StatPeriod.CUSTOM -> startOfDay(customStart) to startOfDay(customEnd) + 24 * 60 * 60 * 1000L
    }

    LaunchedEffect(period, weekOffset, monthOffset, yearOffset, customStart, customEnd) {
        stats = AppState.loadPeriodStats(
            minOf(rangeStart, rangeEndExclusive),
            maxOf(rangeStart, rangeEndExclusive)
        )
    }
    val listState = rememberLazyListState()
    val backdrop = LocalBackdrop.current
    LaunchedEffect(listState, backdrop) {
        if (backdrop == null) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { backdrop.notifyContentChanged() }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = TopBarHeight() + 12.dp,
                bottom = 120.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (p in StatPeriod.entries) {
                    GlassChip(
                        text = when (p) {
                            StatPeriod.WEEK -> "周"
                            StatPeriod.MONTH -> "月"
                            StatPeriod.YEAR -> "年"
                            StatPeriod.CUSTOM -> "自定义"
                        },
                        selected = period == p,
                        onClick = { period = p },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            if (period == StatPeriod.CUSTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DateChip(
                        label = fullDate(rangeStart),
                        onClick = { showStartPicker = true },
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "→",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    DateChip(
                        label = fullDate(rangeEndExclusive - 24 * 60 * 60 * 1000L),
                        onClick = { showEndPicker = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "◀",
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                when (period) {
                                    StatPeriod.WEEK -> weekOffset--
                                    StatPeriod.MONTH -> monthOffset--
                                    StatPeriod.YEAR -> yearOffset--
                                    StatPeriod.CUSTOM -> Unit
                                }
                            }
                            .padding(10.dp)
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showPicker = true }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(text = "📅", fontSize = 13.sp)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = rangeLabel(period, rangeStart, rangeEndExclusive),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    val forwardEnabled = when (period) {
                        StatPeriod.WEEK -> weekOffset < 0
                        StatPeriod.MONTH -> monthOffset < 0
                        StatPeriod.YEAR -> yearOffset < 0
                        StatPeriod.CUSTOM -> false
                    }
                    Text(
                        text = "▶",
                        fontSize = 18.sp,
                        color = if (forwardEnabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = forwardEnabled) {
                                when (period) {
                                    StatPeriod.WEEK -> weekOffset++
                                    StatPeriod.MONTH -> monthOffset++
                                    StatPeriod.YEAR -> yearOffset++
                                    StatPeriod.CUSTOM -> Unit
                                }
                            }
                            .padding(10.dp)
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassCard(
                    modifier = Modifier.weight(1f),
                    corner = 22.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = "支出",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "¥" + yuanText(stats?.expenseTotal ?: 0L),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = ExpenseRed,
                        maxLines = 1
                    )
                }
                GlassCard(
                    modifier = Modifier.weight(1f),
                    corner = 22.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = "收入",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "¥" + yuanText(stats?.incomeTotal ?: 0L),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = IncomeGreen,
                        maxLines = 1
                    )
                }
            }
        }

        item {
            GlassCard(corner = 22.dp, contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { transfersExpanded = !transfersExpanded },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "资金调度",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (stats?.transferCount ?: 0 > 0) {
                            "${stats?.transferCount} 笔 · ¥${yuanText(stats?.transferTotal ?: 0L)}"
                        } else {
                            "本区间暂无"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (transfersExpanded) "▲" else "▼",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (transfersExpanded) {
                    Spacer(Modifier.height(10.dp))
                    val transfers = stats?.transfers ?: emptyList()
                    if (transfers.isEmpty()) {
                        Text(
                            text = "本区间没有资金调度记录",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        transfers.forEach { t ->
                            TransferRow(t)
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Text(
                    text = "支出构成",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(10.dp))
                BreakdownContent(
                    items = stats?.expenseCategories ?: emptyList(),
                    total = stats?.expenseTotal ?: 0L
                )
            }
        }

        item {
            GlassCard {
                Text(
                    text = "收入构成",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(10.dp))
                BreakdownContent(
                    items = stats?.incomeCategories ?: emptyList(),
                    total = stats?.incomeTotal ?: 0L
                )
            }
        }
        }

    }

    if (showPicker) {
        PeriodPickerDialog(
            mode = period,
            initialMillis = rangeStart,
            onSelect = { selected ->
                when (period) {
                    StatPeriod.WEEK ->
                        weekOffset = ((currentWeekStart - selected) / (7L * 24 * 60 * 60 * 1000)).toInt()
                    StatPeriod.MONTH -> monthOffset = monthsBetween(currentMonthStart, selected)
                    StatPeriod.YEAR -> {
                        val sel = Calendar.getInstance().apply { timeInMillis = selected }
                        val cur = Calendar.getInstance().apply { timeInMillis = now }
                        yearOffset = sel.get(Calendar.YEAR) - cur.get(Calendar.YEAR)
                    }
                    StatPeriod.CUSTOM -> Unit
                }
                showPicker = false
            },
            onDismiss = { showPicker = false }
        )
    }

    if (showStartPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = customStart)
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { customStart = it }
                        showStartPicker = false
                    }
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showStartPicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = state, showModeToggle = false)
        }
    }

    if (showEndPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = customEnd)
        DatePickerDialog(
            onDismissRequest = { showEndPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { customEnd = it }
                        showEndPicker = false
                    }
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showEndPicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = state, showModeToggle = false)
        }
    }
}

@Composable
private fun TransferRow(item: TransferItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "🔁", fontSize = 13.sp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = "${item.fromName} → ${item.toName}",
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        Text(
            text = "¥" + yuanText(item.amountCents),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun BreakdownContent(
    items: List<CategoryStat>,
    total: Long
) {
    if (items.isEmpty() || total <= 0) {
        Text(
            text = "本区间暂无记录",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 18.dp)
        )
        return
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        DonutChart(
            items = items,
            total = total,
            modifier = Modifier.size(230.dp)
        )
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, item ->
                LegendRow(item = item, total = total, index = index)
            }
        }
    }
}

@Composable
private fun DonutChart(
    items: List<CategoryStat>,
    total: Long,
    modifier: Modifier = Modifier
) {
    val dark = LocalDarkTheme.current
    val ringBg = if (dark) Color.White.copy(alpha = 0.08f) else Color(0xFFE8EDF5)
    val labelColor = if (dark) Color(0xFFE8EDF8) else Color(0xFF2A3040)
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 30.dp.toPx()
            val labelMargin = 38.dp.toPx()
            val cx = size.width / 2
            val cy = size.height / 2
            val radius = min(size.width, size.height) / 2 - stroke / 2 - labelMargin

            if (items.isEmpty() || total <= 0) {
                drawCircle(
                    color = ringBg,
                    radius = radius,
                    style = Stroke(width = stroke)
                )
            } else {
                var start = -90f
                items.forEachIndexed { index, item ->
                    val sweep = item.totalCents.toFloat() / total.toFloat() * 360f
                    drawArc(
                        color = ChartPalette[index % ChartPalette.size],
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(cx - radius, cy - radius),
                        size = Size(radius * 2, radius * 2),
                        style = Stroke(width = stroke, cap = StrokeCap.Butt)
                    )
                    start += sweep
                }

                start = -90f
                val labeled = items.take(8)
                labeled.forEachIndexed { index, item ->
                    val sweep = item.totalCents.toFloat() / total.toFloat() * 360f
                    if (sweep >= 6f) {
                        val mid = start + sweep / 2
                        val angleRad = Math.toRadians(mid.toDouble())
                        val labelRadius = radius + stroke / 2 + 8.dp.toPx()
                        val lx = cx + cos(angleRad).toFloat() * labelRadius
                        val ly = cy + sin(angleRad).toFloat() * labelRadius
                        val layout = textMeasurer.measure(
                            text = AnnotatedString("${item.emoji}${item.name}"),
                            style = labelStyle
                        )
                        val topLeft = Offset(
                            x = (lx - layout.size.width / 2f)
                                .coerceIn(2f, size.width - layout.size.width - 2f),
                            y = (ly - layout.size.height / 2f)
                                .coerceIn(2f, size.height - layout.size.height - 2f)
                        )
                        drawText(
                            textLayoutResult = layout,
                            color = labelColor,
                            topLeft = topLeft
                        )
                    }
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "¥" + yuanText(total),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = "合计",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LegendRow(
    item: CategoryStat,
    total: Long,
    index: Int
) {
    val pct = if (total > 0) item.totalCents * 100.0 / total else 0.0
    val pctText = if (pct == pct.toLong().toDouble()) {
        "${pct.toLong()}%"
    } else {
        String.format(Locale.US, "%.1f%%", pct)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(ChartPalette[index % ChartPalette.size])
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "${item.emoji} ${item.name}",
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        Text(
            text = pctText,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "¥" + yuanText(item.totalCents),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun PeriodPickerDialog(
    mode: StatPeriod,
    initialMillis: Long,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val cal = remember { Calendar.getInstance().apply { timeInMillis = initialMillis } }
    var year by remember { mutableStateOf(cal.get(Calendar.YEAR)) }
    val initialYear = remember { cal.get(Calendar.YEAR) }

    GlassDialog(onDismiss = onDismiss) {
        Text(
            text = when (mode) {
                StatPeriod.WEEK -> "选择周"
                StatPeriod.MONTH -> "选择月份"
                StatPeriod.YEAR -> "选择年份"
                StatPeriod.CUSTOM -> ""
            },
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(14.dp))

        if (mode != StatPeriod.YEAR) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "◀",
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { year-- }
                        .padding(8.dp)
                )
                Text(
                    text = "${year}年",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "▶",
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { year++ }
                        .padding(8.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        when (mode) {
            StatPeriod.MONTH -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..12).chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (m in row) {
                                PickerCell(
                                    label = "${m}月",
                                    onClick = { onSelect(monthStartOf(year, m)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
            StatPeriod.WEEK -> {
                Column(
                    modifier = Modifier
                        .heightIn(max = 340.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (w in 1..53) {
                        val start = weekStartOfYear(year, w)
                        val end = start + 6L * 24 * 60 * 60 * 1000
                        val startLabel = if (yearOf(start) != year) fullDate(start) else dateShort(start)
                        val endLabel = if (yearOf(end) != year) fullDate(end) else dateShort(end)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                .clickable { onSelect(start) }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "第${w}周",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$startLabel - $endLabel",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            StatPeriod.YEAR -> {
                val gridStart = (year / 12) * 12
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "◀",
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { year -= 12 }
                            .padding(8.dp)
                    )
                    Text(
                        text = "$gridStart - ${gridStart + 11}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "▶",
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { year += 12 }
                            .padding(8.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (gridStart..(gridStart + 11)).toList().chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (y in row) {
                                PickerCell(
                                    label = "$y",
                                    selected = y == initialYear,
                                    onClick = { onSelect(yearStartOf(y)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
            StatPeriod.CUSTOM -> Unit
        }

        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PickerCell(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DateChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = LocalDarkTheme.current
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.6f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

private fun rangeLabel(
    period: StatPeriod,
    start: Long,
    endExclusive: Long
): String = when (period) {
    StatPeriod.WEEK -> "${dateShort(start)} - ${dateShort(endExclusive - 24 * 60 * 60 * 1000L)}"
    StatPeriod.MONTH -> SimpleDateFormat("yyyy年M月", Locale.CHINA).format(Date(start))
    StatPeriod.YEAR -> SimpleDateFormat("yyyy年", Locale.CHINA).format(Date(start))
    StatPeriod.CUSTOM -> "${fullDate(start)} - ${fullDate(endExclusive - 24 * 60 * 60 * 1000L)}"
}

private fun dateShort(ts: Long): String =
    SimpleDateFormat("M月d日", Locale.CHINA).format(Date(ts))

private fun fullDate(ts: Long): String =
    SimpleDateFormat("yyyy年M月d日", Locale.CHINA).format(Date(ts))

private fun yearOf(ts: Long): Int =
    Calendar.getInstance().apply { timeInMillis = ts }.get(Calendar.YEAR)

private fun monthsBetween(from: Long, to: Long): Int {
    val a = Calendar.getInstance().apply { timeInMillis = from }
    val b = Calendar.getInstance().apply { timeInMillis = to }
    return (b.get(Calendar.YEAR) - a.get(Calendar.YEAR)) * 12 +
        (b.get(Calendar.MONTH) - a.get(Calendar.MONTH))
}

private fun startOfDay(ts: Long): Long {
    val c = Calendar.getInstance().apply {
        timeInMillis = ts
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return c.timeInMillis
}

private fun startOfWeek(ts: Long): Long {
    val c = Calendar.getInstance().apply {
        timeInMillis = ts
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
    }
    return startOfDay(c.timeInMillis)
}

private fun startOfMonth(ts: Long): Long {
    val c = Calendar.getInstance().apply {
        timeInMillis = ts
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return startOfDay(c.timeInMillis)
}

private fun startOfYear(ts: Long): Long {
    val c = Calendar.getInstance().apply {
        timeInMillis = ts
        set(Calendar.DAY_OF_YEAR, 1)
    }
    return startOfDay(c.timeInMillis)
}

private fun monthStartOf(year: Int, monthOneBased: Int): Long =
    startOfDay(
        Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthOneBased - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis
    )

private fun yearStartOf(year: Int): Long =
    startOfDay(
        Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
    )

private fun weekStartOfYear(year: Int, week: Int): Long =
    startOfWeek(yearStartOf(year)) + (week - 1) * 7L * 24 * 60 * 60 * 1000

private fun addMonths(ts: Long, months: Int): Long {
    val c = Calendar.getInstance().apply {
        timeInMillis = ts
        add(Calendar.MONTH, months)
    }
    return c.timeInMillis
}

private fun addYears(ts: Long, years: Int): Long {
    val c = Calendar.getInstance().apply {
        timeInMillis = ts
        add(Calendar.YEAR, years)
    }
    return c.timeInMillis
}
