package com.liuguang.ledger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuguang.ledger.data.AppState
import com.liuguang.ledger.data.Transaction
import com.liuguang.ledger.data.TxType
import com.liuguang.ledger.ui.FrostedTopBand
import com.liuguang.ledger.ui.GlassCard
import com.liuguang.ledger.ui.LocalBackdrop
import com.liuguang.ledger.ui.TopBarHeight
import com.liuguang.ledger.ui.components.TransferDetailDialog
import com.liuguang.ledger.ui.theme.ExpenseRed
import com.liuguang.ledger.ui.theme.IncomeGreen
import com.liuguang.ledger.util.formatDayHeader
import com.liuguang.ledger.util.monthLabel
import com.liuguang.ledger.util.yuanText
import java.util.Calendar

@Composable
fun HistoryScreen(
    transactions: List<Transaction>,
    onOpenTx: (Transaction) -> Unit
) {
    val (monthExpense, monthIncome) = AppState.monthTotals()
    val grouped = transactions.groupBy { startOfDay(it.timestamp) }
    var transferDetail by remember { mutableStateOf<Transaction?>(null) }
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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

            if (transactions.isEmpty()) {
                item {
                    GlassCard(corner = 22.dp) {
                        Text(
                            text = "这里还是空的",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "完成支付后点弹窗记一笔，或回首页点“记一笔”手动添加。",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                    }
                }
            } else {
                grouped.forEach { (dayStart, txs) ->
                    item(key = "header-$dayStart") {
                        Text(
                            text = formatDayHeader(dayStart),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(txs, key = { it.id }) { tx ->
                        TxRow(
                            tx = tx,
                            onClick = {
                                if (tx.type == TxType.TRANSFER) {
                                    transferDetail = tx
                                } else {
                                    onOpenTx(tx)
                                }
                            }
                        )
                    }
                }
            }
        }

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
