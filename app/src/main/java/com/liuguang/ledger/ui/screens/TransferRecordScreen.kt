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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuguang.ledger.Nav
import com.liuguang.ledger.data.Account
import com.liuguang.ledger.data.AccountType
import com.liuguang.ledger.data.AppState
import com.liuguang.ledger.ui.AccentButton
import com.liuguang.ledger.ui.AccountBadge
import com.liuguang.ledger.ui.components.AccountEditorDialog
import com.liuguang.ledger.ui.components.GlassTextField
import com.liuguang.ledger.ui.theme.GlassBlue
import com.liuguang.ledger.ui.theme.LocalDarkTheme
import com.liuguang.ledger.util.parseYuanToCents
import com.liuguang.ledger.util.plainYuanText
import com.liuguang.ledger.util.WeChatFee
import com.liuguang.ledger.util.yuanText

@Composable
fun TransferRecordScreen(
    record: Nav.Transfer,
    accounts: List<Account>,
    onClose: () -> Unit,
    onSaved: () -> Unit
) {
    var amountText by remember {
        mutableStateOf(if (record.amountCents > 0) plainYuanText(record.amountCents) else "")
    }
    var fromId by remember {
        mutableStateOf(record.fromAccountId)
    }
    var toId by remember { mutableStateOf(record.toAccountId) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var showAddAccount by remember { mutableStateOf(false) }
    var feeText by remember { mutableStateOf("0") }
    var fullWithdrawal by remember { mutableStateOf(false) }

    val amountCents = parseYuanToCents(amountText)
    val canSave = fromId != null && toId != null && fromId != toId &&
        amountCents != null && amountCents > 0 && !saving

    fun updateFee(newAmount: Long?) {
        val acc = accounts.firstOrNull { it.id == fromId }
        if (acc?.type == AccountType.WECHAT && newAmount != null && newAmount > 0) {
            val autoFee = WeChatFee.calculate(newAmount)
            if (newAmount + autoFee == acc.balanceCents) {
                feeText = "0"
                fullWithdrawal = true
            } else {
                feeText = plainYuanText(autoFee)
                fullWithdrawal = false
            }
        } else {
            feeText = "0"
            fullWithdrawal = false
        }
    }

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
                text = "记转账 · 资金调度",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.width(48.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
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
                            if (v.isEmpty() || Regex("^\\d{0,9}(\\.\\d{0,2})?$").matches(v)) {
                                amountText = v
                                updateFee(parseYuanToCents(v))
                            }
                        },
                        textStyle = TextStyle(
                            fontSize = 46.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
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

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "手续费（元）",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GlassTextField(
                    value = feeText,
                    onValueChange = { v ->
                        if (v.isEmpty() || Regex("^\\d{0,9}(\\.\\d{0,2})?$").matches(v)) {
                            feeText = v
                            val acc = accounts.firstOrNull { it.id == fromId }
                            val amt = parseYuanToCents(amountText)
                            val fee = parseYuanToCents(v)
                            fullWithdrawal = acc?.type == AccountType.WECHAT &&
                                amt != null && fee != null && amt + fee == acc.balanceCents
                        }
                    },
                    placeholder = "0.00",
                    keyboardType = KeyboardType.Decimal
                )
                val fromAcc = accounts.firstOrNull { it.id == fromId }
                if (fromAcc?.type == AccountType.WECHAT) {
                    if (fullWithdrawal) {
                        Text(
                            text = "检测到微信钱包金额全部转出，微信钱包余额将自动清零",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            lineHeight = 16.sp
                        )
                    } else {
                        Text(
                            text = "已按微信提现 0.1% 自动计算（最低 0.01 元，四舍五入到分），可手动修改",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                    }
                    val fee = parseYuanToCents(feeText) ?: 0L
                    val amt = parseYuanToCents(amountText) ?: 0L
                    if (amt > 0) {
                        if (fullWithdrawal) {
                            Text(
                                text = "微信钱包余额将清零",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = "微信钱包将合计扣除 ¥${yuanText(amt + fee)}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else {
                    Text(
                        text = "银行卡 / 现金转账无手续费",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "转出账户",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (fromId == null) {
                        Text(
                            text = "请选择（银行卡 / 微信钱包 / 现金）",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    var hasCandidate = false
                    accounts.forEach { account ->
                        if (account.id != toId) {
                            hasCandidate = true
                            TransferAccountChip(
                                account = account,
                                selected = account.id == fromId,
                                onClick = {
                                    fromId = account.id
                                    if (toId == account.id) toId = null
                                    updateFee(parseYuanToCents(amountText))
                                }
                            )
                        }
                    }
                    if (!hasCandidate) {
                        Text(
                            text = "没有其他账户可选，请先回首页添加",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (accounts.none { it.type == AccountType.CASH }) {
                        TransferAccountChip(
                            account = Account(
                                id = -1,
                                name = "＋ 现金",
                                type = AccountType.CASH,
                                balanceCents = 0,
                                orderIndex = 0
                            ),
                            selected = false,
                            onClick = { showAddAccount = true }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (toId == null) "转入账户" else "转入账户（已自动选择）",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (toId == null) {
                        Text(
                            text = "请选择（银行卡 / 微信钱包 / 现金）",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    accounts.forEach { account ->
                        if (account.id != fromId) {
                            TransferAccountChip(
                                account = account,
                                selected = account.id == toId,
                                onClick = {
                                    toId = account.id
                                    if (fromId == account.id) fromId = null
                                }
                            )
                        }
                    }
                    if (accounts.none { it.type == AccountType.CASH }) {
                        TransferAccountChip(
                            account = Account(
                                id = -1,
                                name = "＋ 现金",
                                type = AccountType.CASH,
                                balanceCents = 0,
                                orderIndex = 0
                            ),
                            selected = false,
                            onClick = { showAddAccount = true }
                        )
                    }
                }
            }

            if (error != null) {
                Text(text = error.orEmpty(), fontSize = 12.sp, color = Color(0xFFFF4D4F))
            }

            AccentButton(
                text = "保存转账",
                enabled = canSave,
                onClick = {
                    val from = fromId
                    val to = toId
                    val cents = amountCents
                    val fee = parseYuanToCents(feeText)
                    val fromAcc = accounts.firstOrNull { it.id == from }
                    if (from == null || to == null || cents == null || from == to) {
                        error = "请选择两个不同的账户并填写金额"
                        return@AccentButton
                    }
                    if (fee == null || fee < 0) {
                        error = "手续费格式不正确"
                        return@AccentButton
                    }
                    val clearOut = fromAcc?.type == AccountType.WECHAT && fullWithdrawal
                    saving = true
                    AppState.insertTransfer(
                        fromId = from,
                        toId = to,
                        amountCents = cents,
                        feeCents = fee,
                        timestamp = System.currentTimeMillis(),
                        source = "transfer-manual",
                        clearOut = clearOut
                    ) { onSaved() }
                }
            )
            Spacer(Modifier.height(28.dp))
        }
    }

    if (showAddAccount) {
        AccountEditorDialog(
            account = null,
            initialType = AccountType.CASH,
            onSave = { name, type, cents ->
                AppState.upsertAccount(null, name, type, cents) {
                    val added = AppState.accounts.value.firstOrNull {
                        it.name == name && it.type == type
                    }
                    fromId = added?.id
                    showAddAccount = false
                }
            },
            onDismiss = { showAddAccount = false }
        )
    }
}

@Composable
private fun TransferAccountChip(
    account: Account,
    selected: Boolean,
    onClick: () -> Unit
) {
    val dark = LocalDarkTheme.current
    val background: Brush = if (selected) {
        Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)
        )
    } else {
        val tint = if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.6f)
        Brush.linearGradient(listOf(tint, tint))
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .border(
                width = 1.dp,
                color = if (selected) Color.Transparent
                else if (dark) Color.White.copy(alpha = 0.10f) else Color.White,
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
