package com.liuguang.ledger.data

enum class AccountType(val label: String, val emoji: String) {
    BANK("银行卡", "💳"),
    WECHAT("微信钱包", "💚"),
    CASH("现金", "💵"),
    ALIPAY("支付宝钱包", "💙"),
    QQ("QQ钱包", "🐧"),
    DIGITAL_YUAN("数字人民币钱包", "🪙");

    companion object {
        fun from(raw: String?): AccountType = entries.firstOrNull { it.name == raw } ?: BANK
    }
}

enum class TxType(val label: String) {
    EXPENSE("支出"),
    INCOME("收入"),
    TRANSFER("转账");

    companion object {
        fun from(raw: String?): TxType = entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

data class Account(
    val id: Long,
    val name: String,
    val type: AccountType,
    val balanceCents: Long,
    val orderIndex: Int
)

data class Category(
    val id: Long,
    val name: String,
    val emoji: String,
    val type: TxType,
    val builtin: Boolean
)

data class Transaction(
    val id: Long,
    val type: TxType,
    val amountCents: Long,
    val accountId: Long?,
    val accountName: String,
    val category: String,
    val categoryEmoji: String,
    val note: String,
    val timestamp: Long,
    val source: String,
    val toAccountId: Long? = null,
    val toAccountName: String = "",
    val feeCents: Long = 0,
    val clearOut: Boolean = false,
    val fromBalanceBefore: Long? = null
)

data class CategoryStat(
    val name: String,
    val emoji: String,
    val totalCents: Long
)

data class TransferItem(
    val fromName: String,
    val toName: String,
    val amountCents: Long,
    val timestamp: Long
)

data class PeriodStats(
    val expenseTotal: Long = 0,
    val incomeTotal: Long = 0,
    val transferTotal: Long = 0,
    val transferCount: Int = 0,
    val transfers: List<TransferItem> = emptyList(),
    val expenseCategories: List<CategoryStat> = emptyList(),
    val incomeCategories: List<CategoryStat> = emptyList()
)
