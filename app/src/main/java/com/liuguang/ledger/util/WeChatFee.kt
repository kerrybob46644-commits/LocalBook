package com.liuguang.ledger.util

object WeChatFee {
    /**
     * 按 0.1% 计算提现手续费：四舍五入到分，最低 0.01 元。单位：分。
     */
    fun calculate(amountCents: Long): Long {
        if (amountCents <= 0) return 0
        val fee = (amountCents + 500L) / 1000L
        return maxOf(1L, fee)
    }
}
