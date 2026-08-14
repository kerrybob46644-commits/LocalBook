package com.liuguang.ledger.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.liuguang.ledger.data.Account
import com.liuguang.ledger.data.AccountType
import com.liuguang.ledger.data.Transaction
import com.liuguang.ledger.data.TxType
import com.liuguang.ledger.ui.AccentButton
import com.liuguang.ledger.ui.GlassChip
import com.liuguang.ledger.ui.theme.ExpenseRed
import com.liuguang.ledger.ui.theme.IncomeGreen
import com.liuguang.ledger.ui.theme.LocalDarkTheme
import com.liuguang.ledger.util.launchableApps
import com.liuguang.ledger.util.formatDateTime
import com.liuguang.ledger.util.parseYuanToCents
import com.liuguang.ledger.util.plainYuanText
import com.liuguang.ledger.util.yuanText

@Composable
fun GlassDialog(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = LocalDarkTheme.current
    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(28.dp))
                .background(if (dark) Color(0xFF2A2A2A) else Color(0xFFFBFBFB))
                .border(
                    width = 1.dp,
                    color = if (dark) Color.White.copy(alpha = 0.12f) else Color(0x268C8C8C),
                    shape = RoundedCornerShape(28.dp)
                )
                .padding(24.dp)
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    fontSize: Int = 16
) {
    val dark = LocalDarkTheme.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.8f))
            .border(
                width = 1.dp,
                color = if (dark) Color.White.copy(alpha = 0.10f) else Color(0x268C8C8C),
                shape = RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(
                fontSize = fontSize.sp,
                color = MaterialTheme.colorScheme.onBackground
            ),
            singleLine = singleLine,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            fontSize = fontSize.sp
                        )
                    }
                    inner()
                }
            }
        )
    }
}

@Composable
fun AccountEditorDialog(
    account: Account?,
    initialType: AccountType = AccountType.BANK,
    onSave: (name: String, type: AccountType, balanceCents: Long) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(account?.name ?: "") }
    var type by remember { mutableStateOf(account?.type ?: initialType) }
    var balance by remember { mutableStateOf(account?.let { plainYuanText(it.balanceCents) } ?: "0") }
    var error by remember { mutableStateOf<String?>(null) }

    GlassDialog(onDismiss = onDismiss) {
        Text(
            text = if (account == null) "添加账户" else "编辑账户",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(18.dp))
        GlassTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = "账户名称（如：招商银行 尾号8888）"
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AccountType.entries.chunked(3).forEach { rowTypes ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (t in rowTypes) {
                        GlassChip(
                            text = t.label,
                            selected = type == t,
                            onClick = {
                                type = t
                                if (account == null) {
                                    name = if (t == AccountType.BANK) "" else t.label
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        GlassTextField(
            value = balance,
            onValueChange = { v ->
                if (v.isEmpty() || Regex("^\\d{0,9}(\\.\\d{0,2})?$").matches(v)) balance = v
            },
            placeholder = "余额（元）",
            keyboardType = KeyboardType.Decimal
        )
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(text = error.orEmpty(), color = ExpenseRed, fontSize = 12.sp)
        }
        Spacer(Modifier.height(22.dp))
        AccentButton(
            text = "保存",
            onClick = {
                val cents = parseYuanToCents(balance)
                when {
                    name.isBlank() -> error = "请输入账户名称"
                    cents == null || cents < 0 -> error = "请输入正确的余额"
                    else -> onSave(name.trim(), type, cents)
                }
            }
        )
        Spacer(Modifier.height(6.dp))
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "删除",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    GlassDialog(onDismiss = onDismiss) {
        Text(text = title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(
            text = message,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 21.sp
        )
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text("取消", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ExpenseRed)
                    .clickable(onClick = onConfirm),
                contentAlignment = Alignment.Center
            ) {
                Text(confirmText, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun CategoryDialog(
    type: TxType,
    onSave: (name: String, emoji: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("✨") }
    val emojis = listOf(
        "🍜", "🛒", "🚕", "🎮", "📱", "👗", "💡", "📶", "🏥", "📚",
        "🎁", "💰", "🧧", "📈", "🎬", "🎵", "🐱", "🐶", "🍰", "☕",
        "🎂", "✈️", "🚄", "⛽", "💊", "🔧", "🧸", "🌹", "📦", "✨"
    )

    GlassDialog(onDismiss = onDismiss) {
        Text(text = "添加分类 · ${type.label}", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        GlassTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = "分类名称"
        )
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            emojis.chunked(6).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (e in row) {
                        val selected = e == emoji
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(12.dp))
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
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            )
                                        )
                                    }
                                )
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = e, fontSize = 20.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        AccentButton(
            text = "保存",
            onClick = {
                if (name.isNotBlank()) onSave(name.trim(), emoji)
            }
        )
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun AppPickerDialog(
    monitored: Set<String>,
    onAdd: (packageName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val apps = remember { launchableApps(context).filter { it.packageName !in monitored } }
    var query by remember { mutableStateOf("") }

    GlassDialog(onDismiss = onDismiss) {
        Text(text = "添加监控应用", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        GlassTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = "搜索应用",
            fontSize = 14
        )
        Spacer(Modifier.height(12.dp))
        val filtered = apps.filter {
            it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
        }
        Column(
            modifier = Modifier
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState())
        ) {
            if (filtered.isEmpty()) {
                Text(
                    text = "没有匹配的应用",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }
            filtered.take(100).forEach { app ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onAdd(app.packageName)
                            onDismiss()
                        }
                        .padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = app.label, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(
                        text = app.packageName,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text("关闭", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun TransferDetailDialog(
    tx: Transaction,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    GlassDialog(onDismiss = onDismiss) {
        Text(
            text = "转账 · 资金调度",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = tx.accountName, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "→",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(8.dp))
            Text(text = tx.toAccountName, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "¥" + yuanText(tx.amountCents),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold
        )
        if (tx.feeCents > 0) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "含手续费 ¥" + yuanText(tx.feeCents),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (tx.clearOut) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "微信钱包余额已清零",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = formatDateTime(tx.timestamp),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text("关闭", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ExpenseRed)
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Text("删除", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun RecordTypeChooserDialog(
    onExpense: () -> Unit,
    onIncome: () -> Unit,
    onTransfer: () -> Unit,
    onDismiss: () -> Unit
) {
    GlassDialog(onDismiss = onDismiss) {
        Text(
            text = "记一笔",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TypeChoiceButton(
                label = "支出",
                accent = ExpenseRed,
                onClick = onExpense,
                modifier = Modifier.weight(1f)
            )
            TypeChoiceButton(
                label = "收入",
                accent = IncomeGreen,
                onClick = onIncome,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onTransfer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "资金调度",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TypeChoiceButton(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(
                width = 1.5.dp,
                color = accent.copy(alpha = 0.7f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
