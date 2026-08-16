package com.liuguang.ledger.ui.screens

import android.os.Build
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuguang.ledger.Nav
import com.liuguang.ledger.Prefill
import com.liuguang.ledger.R
import com.liuguang.ledger.data.Account
import com.liuguang.ledger.data.AppState
import com.liuguang.ledger.data.Transaction
import com.liuguang.ledger.data.TxType
import com.liuguang.ledger.ui.AccountBadge
import com.liuguang.ledger.ui.EmojiBadge
import com.liuguang.ledger.ui.FrostedTopBand
import com.liuguang.ledger.ui.GlassCard
import com.liuguang.ledger.ui.GlassChip
import com.liuguang.ledger.ui.LocalBackdrop
import com.liuguang.ledger.ui.TopBarHeight
import com.liuguang.ledger.ui.components.AccountEditorDialog
import com.liuguang.ledger.ui.components.ConfirmDialog
import com.liuguang.ledger.ui.components.TransferDetailDialog
import com.liuguang.ledger.ui.theme.ExpenseRed
import com.liuguang.ledger.ui.theme.IncomeGreen
import com.liuguang.ledger.util.formatTime
import com.liuguang.ledger.util.monthLabel
import com.liuguang.ledger.util.openNotificationAccessSettings
import com.liuguang.ledger.util.signedYuanText
import com.liuguang.ledger.util.yuanText

@Composable
fun HomeScreen(
    accounts: List<Account>,
    transactions: List<Transaction>,
    editing: Boolean,
    onEditingChange: (Boolean) -> Unit,
    onNavigate: (Nav) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var deletingAccount by remember { mutableStateOf<Account?>(null) }
    var transferDetail by remember { mutableStateOf<Transaction?>(null) }
    var revealed by remember { mutableStateOf(false) }
    val hidden = AppState.balanceHidden.value
    val needSensitiveFix = Build.VERSION.SDK_INT >= 35 &&
        AppState.notificationAccessOn.value &&
        !AppState.sensitiveNotificationOn.value

    val totalCents = accounts.sumOf { it.balanceCents }
    val (monthExpense, monthIncome) = AppState.monthTotals()
    val recent = transactions.take(5)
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
            if (needSensitiveFix) {
                item {
                    val context = LocalContext.current
                    GlassCard(
                        onClick = { openNotificationAccessSettings(context) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = ExpenseRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "敏感通知权限已失效",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ExpenseRed
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "付款通知无法自动读取。点击进入“通知使用权”：先关闭本地记账，再重新打开。",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 16.sp
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "去修复",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = ExpenseRed
                            )
                        }
                    }
                }
            }

            item {
                val label = AppState.balanceLabel.value
                val (labelSize, amountSize, yenSize) = when (AppState.balanceTextSizeIndex.value) {
                    1 -> Triple(28.sp, 38.sp, 22.sp)
                    2 -> Triple(32.sp, 44.sp, 25.sp)
                    3 -> Triple(36.sp, 50.sp, 27.sp)
                    4 -> Triple(40.sp, 56.sp, 30.sp)
                    else -> Triple(24.sp, 32.sp, 20.sp)
                }
                val showAmount = !hidden || revealed
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "$label:",
                            fontSize = labelSize,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(Modifier.weight(1f))
                        if (hidden) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { revealed = !revealed },
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(
                                        if (revealed) R.drawable.ic_eye_off else R.drawable.ic_eye
                                    ),
                                    contentDescription = if (revealed) "隐藏余额" else "显示余额",
                                    modifier = Modifier.size(22.dp),
                                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (showAmount) {
                            Text(
                                text = "¥",
                                fontSize = yenSize,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = yuanText(totalCents),
                                fontSize = amountSize,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        } else {
                            Text(
                                text = "****",
                                fontSize = amountSize,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                letterSpacing = 2.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "已自动汇总 ${accounts.size} 个账户 · 无需手动计算",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "我的账户",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.weight(1f))
                        if (editing) {
                            Text(
                                text = "可改名、改余额",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (accounts.isEmpty()) {
                        Text(
                            text = "还没有账户，点右上角“编辑”添加第一张卡或微信钱包。",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    accounts.forEach { account ->
                        AccountRow(
                            account = account,
                            editing = editing,
                            masked = hidden && !revealed,
                            onEdit = { editingAccount = account },
                            onDelete = { deletingAccount = account },
                            onClick = {
                                onNavigate(Nav.Record(null, Prefill(accountId = account.id, source = account.name)))
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    if (editing) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAddDialog = true }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "添加账户",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "添加银行卡 / 微信钱包 / 现金",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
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
                            text = "本月支出",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = "¥" + yuanText(monthExpense),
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
                            text = "本月收入",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = "¥" + yuanText(monthIncome),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = IncomeGreen,
                            maxLines = 1
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "最近记录", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "查看全部 ›",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { onNavigate(Nav.History) }
                            .padding(4.dp)
                    )
                }
            }

            if (recent.isEmpty()) {
                item {
                    GlassCard(corner = 22.dp) {
                        Text(
                            text = "还没有记账记录",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "完成一笔支付后，我会自动提醒你；也可以点右下角“记一笔”手动添加。",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                    }
                }
            } else {
                items(recent, key = { it.id }) { tx ->
                    TxRow(
                        tx = tx,
                        onClick = {
                            if (tx.type == TxType.TRANSFER) {
                                transferDetail = tx
                            } else {
                                onNavigate(Nav.Record(tx.id, null))
                            }
                        }
                    )
                }
            }
        }

    }

    if (showAddDialog || editingAccount != null) {
        AccountEditorDialog(
            account = editingAccount,
            onSave = { name, type, cents ->
                AppState.upsertAccount(editingAccount?.id, name, type, cents)
                editingAccount = null
                showAddDialog = false
            },
            onDismiss = {
                editingAccount = null
                showAddDialog = false
            }
        )
    }

    deletingAccount?.let { account ->
        ConfirmDialog(
            title = "删除账户",
            message = "确定删除“${account.name}”吗？已记账的历史记录会保留，但账户余额将不再显示。",
            confirmText = "删除",
            onConfirm = {
                AppState.deleteAccount(account.id)
                deletingAccount = null
            },
            onDismiss = { deletingAccount = null }
        )
    }

    transferDetail?.let { tx ->
        TransferDetailDialog(
            tx = tx,
            onDelete = {
                AppState.deleteTransaction(tx.id)
                transferDetail = null
            },
            onDismiss = { transferDetail = null }
        )
    }
}

@Composable
private fun AccountRow(
    account: Account,
    editing: Boolean,
    masked: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !editing, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AccountBadge(
            type = account.type,
            modifier = Modifier.size(42.dp),
            iconSize = 24.dp,
            emojiSize = 22
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = account.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Text(
                text = account.type.label,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = if (masked) "****" else "¥" + yuanText(account.balanceCents),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (editing) {
            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "编辑",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "删除",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
fun TxRow(
    tx: Transaction,
    onClick: () -> Unit
) {
    GlassCard(
        corner = 20.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        onClick = onClick
    ) {
        val isTransfer = tx.type == TxType.TRANSFER
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiBadge(emoji = tx.categoryEmoji, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = tx.category,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Text(
                    text = when {
                        isTransfer -> buildString {
                            append("${tx.accountName} → ${tx.toAccountName}")
                            if (tx.feeCents > 0) append(" · 手续费 ¥${yuanText(tx.feeCents)}")
                            append(" · ${formatTime(tx.timestamp)}")
                        }
                        tx.note.isNotBlank() -> "${tx.note} · ${formatTime(tx.timestamp)}"
                        else -> "${tx.accountName} · ${formatTime(tx.timestamp)}"
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Text(
                text = if (isTransfer) "¥" + yuanText(tx.amountCents)
                else signedYuanText(tx.amountCents, tx.type),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    isTransfer -> MaterialTheme.colorScheme.onBackground
                    tx.type == TxType.EXPENSE -> ExpenseRed
                    else -> IncomeGreen
                }
            )
        }
    }
}
