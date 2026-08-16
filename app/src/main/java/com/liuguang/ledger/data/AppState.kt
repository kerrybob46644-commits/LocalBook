package com.liuguang.ledger.data

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import com.liuguang.ledger.util.isNotificationAccessEnabled
import com.liuguang.ledger.util.isSensitiveNotificationAllowed
import com.liuguang.ledger.util.isSameMonth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object AppState {
    @Volatile
    var repo: LedgerRepo? = null
        private set

    val accounts = mutableStateOf<List<Account>>(emptyList())
    val transactions = mutableStateOf<List<Transaction>>(emptyList())
    val categories = mutableStateOf<List<Category>>(emptyList())

    val balanceHidden = mutableStateOf(true)
    val balanceTextSizeIndex = mutableStateOf(0)
    val balanceLabel = mutableStateOf("总余额")
    val liquidGlass = mutableStateOf(false)

    val notificationAccessOn = mutableStateOf(false)
    val sensitiveNotificationOn = mutableStateOf(true)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun init(context: Context) {
        if (repo == null) {
            repo = LedgerRepo(context.applicationContext)
            refresh()
        }
        balanceHidden.value = Prefs.balanceHidden(context)
        balanceTextSizeIndex.value = Prefs.balanceTextSizeIndex(context)
        balanceLabel.value = Prefs.balanceLabel(context)
        liquidGlass.value = Prefs.liquidGlass(context)
        refreshPermissions(context)
    }

    fun refreshPermissions(context: Context) {
        notificationAccessOn.value = isNotificationAccessEnabled(context)
        sensitiveNotificationOn.value = isSensitiveNotificationAllowed(context)
    }

    fun refresh() {
        scope.launch { reload() }
    }

    suspend fun reload() {
        val r = repo ?: return
        val (a, t, c) = withContext(Dispatchers.IO) {
            Triple(r.getAccounts(), r.getTransactions(1000), r.getAllCategories())
        }
        accounts.value = a
        transactions.value = t
        categories.value = c
    }

    fun upsertAccount(
        id: Long?,
        name: String,
        type: AccountType,
        balanceCents: Long,
        done: () -> Unit = {}
    ) = scope.launch {
        withContext(Dispatchers.IO) { repo?.upsertAccount(id, name, type, balanceCents) }
        reload()
        done()
    }

    fun deleteAccount(id: Long, done: () -> Unit = {}) = scope.launch {
        withContext(Dispatchers.IO) { repo?.deleteAccount(id) }
        reload()
        done()
    }

    fun saveTransaction(
        type: TxType,
        amountCents: Long,
        accountId: Long,
        category: Category,
        note: String,
        timestamp: Long,
        source: String = "manual",
        done: () -> Unit = {}
    ) = scope.launch {
        withContext(Dispatchers.IO) {
            repo?.insertTransaction(type, amountCents, accountId, category, note, timestamp, source)
        }
        reload()
        done()
    }

    fun updateTransaction(
        id: Long,
        type: TxType,
        amountCents: Long,
        accountId: Long,
        category: Category,
        note: String,
        timestamp: Long,
        done: () -> Unit = {}
    ) = scope.launch {
        withContext(Dispatchers.IO) {
            repo?.updateTransaction(id, type, amountCents, accountId, category, note, timestamp)
        }
        reload()
        done()
    }

    fun deleteTransaction(id: Long, done: () -> Unit = {}) = scope.launch {
        withContext(Dispatchers.IO) { repo?.deleteTransaction(id) }
        reload()
        done()
    }

    fun insertTransfer(
        fromId: Long,
        toId: Long,
        amountCents: Long,
        feeCents: Long,
        timestamp: Long,
        source: String,
        clearOut: Boolean = false,
        done: () -> Unit = {}
    ) = scope.launch {
        withContext(Dispatchers.IO) {
            repo?.insertTransfer(fromId, toId, amountCents, feeCents, timestamp, source, clearOut)
        }
        reload()
        done()
    }

    fun addCategory(name: String, emoji: String, type: TxType, done: () -> Unit = {}) = scope.launch {
        withContext(Dispatchers.IO) { repo?.addCategory(name, emoji, type) }
        reload()
        done()
    }

    fun monthTotals(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
        var expense = 0L
        var income = 0L
        transactions.value.forEach {
            if (isSameMonth(it.timestamp, now)) {
                when (it.type) {
                    TxType.EXPENSE -> expense += it.amountCents
                    TxType.INCOME -> income += it.amountCents
                    TxType.TRANSFER -> Unit
                }
            }
        }
        return expense to income
    }

    suspend fun loadPeriodStats(from: Long, to: Long): PeriodStats {
        val txs = withContext(Dispatchers.IO) {
            repo?.getTransactionsBetween(from, to) ?: emptyList()
        }
        var expense = 0L
        var income = 0L
        var transfer = 0L
        var transferCount = 0
        val transfers = mutableListOf<TransferItem>()
        val expenseMap = linkedMapOf<String, Pair<String, Long>>()
        val incomeMap = linkedMapOf<String, Pair<String, Long>>()
        for (t in txs) {
            when (t.type) {
                TxType.EXPENSE -> {
                    expense += t.amountCents
                    val cur = expenseMap[t.category]
                    expenseMap[t.category] =
                        (cur?.first ?: t.categoryEmoji) to (cur?.second ?: 0L) + t.amountCents
                }
                TxType.INCOME -> {
                    income += t.amountCents
                    val cur = incomeMap[t.category]
                    incomeMap[t.category] =
                        (cur?.first ?: t.categoryEmoji) to (cur?.second ?: 0L) + t.amountCents
                }
                TxType.TRANSFER -> {
                    transfer += t.amountCents
                    transferCount++
                    transfers.add(
                        TransferItem(
                            fromName = t.accountName,
                            toName = t.toAccountName,
                            amountCents = t.amountCents,
                            timestamp = t.timestamp
                        )
                    )
                }
            }
        }
        return PeriodStats(
            expenseTotal = expense,
            incomeTotal = income,
            transferTotal = transfer,
            transferCount = transferCount,
            transfers = transfers,
            expenseCategories = expenseMap.map { (k, v) -> CategoryStat(k, v.first, v.second) }
                .sortedByDescending { it.totalCents },
            incomeCategories = incomeMap.map { (k, v) -> CategoryStat(k, v.first, v.second) }
                .sortedByDescending { it.totalCents }
        )
    }

    fun exportJson(): String = repo?.exportJson() ?: "{}"

    fun exportCsv(): String = repo?.exportCsv() ?: ""
}
