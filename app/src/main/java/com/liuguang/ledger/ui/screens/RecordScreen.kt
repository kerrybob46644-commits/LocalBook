package com.liuguang.ledger.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.liuguang.ledger.Nav
import com.liuguang.ledger.Prefill
import com.liuguang.ledger.data.Account
import com.liuguang.ledger.data.AccountType
import com.liuguang.ledger.data.AppState
import com.liuguang.ledger.data.Category
import com.liuguang.ledger.data.TxType
import com.liuguang.ledger.ui.AccentButton
import com.liuguang.ledger.ui.AccountBadge
import com.liuguang.ledger.ui.EmojiBadge
import com.liuguang.ledger.ui.components.CategoryDialog
import com.liuguang.ledger.ui.components.ConfirmDialog
import com.liuguang.ledger.ui.components.GlassTextField
import com.liuguang.ledger.ui.theme.ExpenseRed
import com.liuguang.ledger.ui.theme.GlassBlue
import com.liuguang.ledger.ui.theme.IncomeGreen
import com.liuguang.ledger.ui.theme.LocalDarkTheme
import com.liuguang.ledger.util.formatDate
import com.liuguang.ledger.util.formatTime
import com.liuguang.ledger.util.parseYuanToCents
import com.liuguang.ledger.util.plainYuanText
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordScreen(
    record: Nav.Record,
    accounts: List<Account>,
    categories: List<Category>,
    onClose: () -> Unit,
    onSaved: () -> Unit
) {
    val existing = record.editId?.let { id ->
        AppState.transactions.value.firstOrNull { it.id == id }
    }

    var type by remember {
        mutableStateOf(existing?.type ?: record.prefill?.type ?: TxType.EXPENSE)
    }
    var amountText by remember {
        mutableStateOf(
            existing?.let { plainYuanText(it.amountCents) }
                ?: record.prefill?.amountCents?.let { plainYuanText(it) }
                ?: ""
        )
    }
    var selectedAccountId by remember {
        mutableStateOf(existing?.accountId ?: guessAccount(accounts, record.prefill))
    }
    var selectedCategory by remember {
        mutableStateOf(
            existing?.let { e -> categories.firstOrNull { it.name == e.category && it.type == e.type } }
                ?: initialCategory(record.prefill?.category, type, categories)
        )
    }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var dateMillis by remember { mutableStateOf(existing?.timestamp ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val catsForType = categories.filter { it.type == type }
    LaunchedEffect(type, categories) {
        if (selectedCategory == null || selectedCategory?.type != type) {
            selectedCategory = catsForType.firstOrNull()
        }
    }

    val amountCents = parseYuanToCents(amountText)
    val canSave = amountCents != null && amountCents > 0 && selectedAccountId != null &&
        selectedCategory != null && !saving

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "关闭",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = if (existing == null) "记一笔" else "编辑记录",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            if (existing != null) {
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "删除",
                        tint = ExpenseRed
                    )
                }
            } else {
                Spacer(Modifier.width(48.dp))
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TypeButton(
                    label = "支出",
                    accent = ExpenseRed,
                    selected = type == TxType.EXPENSE,
                    onClick = { type = TxType.EXPENSE },
                    modifier = Modifier.weight(1f)
                )
                TypeButton(
                    label = "收入",
                    accent = IncomeGreen,
                    selected = type == TxType.INCOME,
                    onClick = { type = TxType.INCOME },
                    modifier = Modifier.weight(1f)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "¥",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(
                        value = amountText,
                        onValueChange = { v ->
                            if (v.isEmpty() || Regex("^\\d{0,9}(\\.\\d{0,2})?$").matches(v)) amountText = v
                        },
                        textStyle = TextStyle(
                            fontSize = 46.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Start
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorationBox = { inner ->
                            Box {
                                if (amountText.isEmpty()) {
                                    Text(
                                        text = "0.00",
                                        fontSize = 46.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                    )
                                }
                                inner()
                            }
                        }
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "支付账户",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (accounts.isEmpty()) {
                    Text(
                        text = "还没有账户，请先回首页点“编辑”添加银行卡或微信钱包。",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        accounts.forEach { account ->
                            AccountChip(
                                account = account,
                                selected = account.id == selectedAccountId,
                                onClick = { selectedAccountId = account.id }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "分类",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "＋ 自定义",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { showCategoryDialog = true }
                            .padding(4.dp)
                    )
                }
                catsForType.chunked(4).forEach { rowCats ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (c in rowCats) {
                            CategoryTile(
                                category = c,
                                selected = c.id == selectedCategory?.id,
                                onClick = { selectedCategory = c },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        var i = rowCats.size
                        while (i < 4) {
                            Spacer(Modifier.weight(1f))
                            i++
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "时间",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PickerChip(
                        text = formatDate(dateMillis),
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f)
                    )
                    PickerChip(
                        text = formatTime(dateMillis),
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            record.prefill?.source?.let { source ->
                Text(
                    text = "检测来源：$source",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            GlassTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = "备注（可选）",
                singleLine = false
            )

            AccentButton(
                text = "保存",
                enabled = canSave,
                onClick = {
                    saving = true
                    val accountId = selectedAccountId ?: return@AccentButton
                    val category = selectedCategory ?: return@AccentButton
                    val cents = amountCents ?: return@AccentButton
                    if (existing == null) {
                        AppState.saveTransaction(
                            type = type,
                            amountCents = cents,
                            accountId = accountId,
                            category = category,
                            note = note.trim(),
                            timestamp = dateMillis,
                            source = record.prefill?.source?.let { "notification:$it" } ?: "manual"
                        ) { onSaved() }
                    } else {
                        AppState.updateTransaction(
                            id = existing.id,
                            type = type,
                            amountCents = cents,
                            accountId = accountId,
                            category = category,
                            note = note.trim(),
                            timestamp = dateMillis
                        ) { onSaved() }
                    }
                }
            )
            Spacer(Modifier.height(28.dp))
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { dateMillis = mergeDate(dateMillis, it) }
                        showDatePicker = false
                    }
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = state, showModeToggle = false)
        }
    }

    if (showTimePicker) {
        val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
        val state = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = true
        )
        val dark = LocalDarkTheme.current
        Dialog(onDismissRequest = { showTimePicker = false }) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(28.dp))
                    .background(if (dark) Color(0xFF2A2A2A) else Color(0xFFFBFBFB))
                    .padding(20.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "选择时间",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    TimePicker(state = state)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(
                                    if (dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.7f)
                                )
                                .clickable { showTimePicker = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("取消", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.primary
                                        )
                                    )
                                )
                                .clickable {
                                    dateMillis = mergeTime(dateMillis, state.hour, state.minute)
                                    showTimePicker = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "确定",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCategoryDialog) {
        CategoryDialog(
            type = type,
            onSave = { name, emoji ->
                AppState.addCategory(name, emoji, type) {
                    val added = AppState.categories.value.firstOrNull { it.name == name && it.type == type }
                    if (added != null) selectedCategory = added
                }
                showCategoryDialog = false
            },
            onDismiss = { showCategoryDialog = false }
        )
    }

    if (showDeleteConfirm && existing != null) {
        ConfirmDialog(
            title = "删除这条记录",
            message = "删除后账户余额会自动恢复这笔金额，确定删除吗？",
            confirmText = "删除",
            onConfirm = {
                AppState.deleteTransaction(existing.id) { onSaved() }
                showDeleteConfirm = false
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun TypeButton(
    label: String,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = LocalDarkTheme.current
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) {
                    accent.copy(alpha = if (dark) 0.28f else 0.15f)
                } else {
                    if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.55f)
                }
            )
            .border(
                width = 1.5.dp,
                color = if (selected) accent else if (dark) Color.White.copy(alpha = 0.10f) else Color.White,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AccountChip(
    account: Account,
    selected: Boolean,
    onClick: () -> Unit
) {
    val dark = LocalDarkTheme.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) {
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary
                        )
                    )
                } else {
                    Brush.linearGradient(
                        listOf(
                            if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.6f),
                            if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.6f)
                        )
                    )
                }
            )
            .border(
                width = 1.dp,
                color = if (selected) Color.Transparent else if (dark) Color.White.copy(alpha = 0.10f) else Color.White,
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccountBadge(
                type = account.type,
                modifier = Modifier.size(22.dp),
                iconTint = if (selected) Color.White else Color.Unspecified,
                iconSize = 13.dp,
                emojiSize = 12
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = account.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CategoryTile(
    category: Category,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = LocalDarkTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) {
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary
                        )
                    )
                } else {
                    Brush.linearGradient(
                        listOf(
                            if (dark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.55f),
                            if (dark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.55f)
                        )
                    )
                }
            )
            .border(
                width = 1.dp,
                color = if (selected) Color.Transparent else if (dark) Color.White.copy(alpha = 0.08f) else Color.White,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = category.emoji, fontSize = 22.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            text = category.name,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onBackground,
            maxLines = 1
        )
    }
}

@Composable
private fun PickerChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = LocalDarkTheme.current
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.6f))
            .border(
                width = 1.dp,
                color = if (dark) Color.White.copy(alpha = 0.10f) else Color.White,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

private fun initialCategory(
    prefillCategory: String?,
    type: TxType,
    categories: List<Category>
): Category? {
    if (prefillCategory != null) {
        categories.firstOrNull { it.name == prefillCategory && it.type == type }?.let { return it }
    }
    return categories.firstOrNull { it.type == type }
}

private fun guessAccount(accounts: List<Account>, prefill: Prefill?): Long? {
    if (prefill == null) return accounts.firstOrNull()?.id
    prefill.accountId?.let { return it }
    val src = prefill.source?.lowercase() ?: return accounts.firstOrNull()?.id
    val firstBank = accounts.firstOrNull { it.type == AccountType.BANK }?.id
    return when {
        "微信" in src || "tencent" in src -> accounts.firstOrNull { it.type == AccountType.WECHAT }?.id
        "招商" in src || "cmb" in src -> accounts.firstOrNull { "招商" in it.name }?.id ?: firstBank
        "中国银行" in src || "chinamworld" in src || "boc" in src ->
            accounts.firstOrNull { "中国银行" in it.name }?.id ?: firstBank
        "云闪付" in src || "unionpay" in src -> firstBank
        "支付宝" in src || "alipay" in src ->
            accounts.firstOrNull { it.type == AccountType.ALIPAY }?.id ?: firstBank
        "qq" in src ->
            accounts.firstOrNull { it.type == AccountType.QQ }?.id ?: firstBank
        "数字人民币" in src || "dcep" in src ->
            accounts.firstOrNull { it.type == AccountType.DIGITAL_YUAN }?.id ?: firstBank
        else -> firstBank ?: accounts.firstOrNull()?.id
    }
}

private fun mergeDate(current: Long, newDate: Long): Long {
    val c = Calendar.getInstance().apply { timeInMillis = current }
    val n = Calendar.getInstance().apply { timeInMillis = newDate }
    c.set(n.get(Calendar.YEAR), n.get(Calendar.MONTH), n.get(Calendar.DAY_OF_MONTH))
    return c.timeInMillis
}

private fun mergeTime(current: Long, hour: Int, minute: Int): Long {
    val c = Calendar.getInstance().apply {
        timeInMillis = current
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return c.timeInMillis
}
