package com.liuguang.ledger.notify

import com.liuguang.ledger.util.parseYuanToCents

object PaymentDetector {
    enum class Direction { EXPENSE, INCOME }

    private val knownApps = mapOf(
        "com.tencent.mm" to "微信支付",
        "com.eg.android.AlipayGphone" to "支付宝",
        "com.tencent.mobileqq" to "QQ",
        "cn.gov.pbc.dcep" to "数字人民币",
        "cmb.pb" to "招商银行",
        "com.chinamworld.bocmbci" to "中国银行",
        "com.unionpay" to "云闪付",
        "com.ss.android.ugc.aweme" to "抖音",
        "com.ss.android.ugc.aweme.lite" to "抖音极速版"
    )

    fun appLabel(packageName: String): String = knownApps[packageName] ?: packageName

    private val payAppKeywords = listOf(
        "支付成功", "成功支付", "付款成功", "成功付款", "支付完成", "已支付", "支付¥", "支付￥",
        "收付款", "扣款成功",
        "支付凭证", "已付款", "付款金额", "付款¥", "付款￥"
    )

    private val bankKeywords = listOf(
        "扣款", "消费", "支出", "动账", "交易成功", "交易提醒", "转账成功",
        "消费人民币", "支出人民币", "人民币支出", "人民币消费", "入账", "到账"
    )

    private val paymentApps = setOf(
        "com.tencent.mm",
        "com.eg.android.AlipayGphone",
        "com.tencent.mobileqq",
        "cn.gov.pbc.dcep"
    )

    fun isBankApp(packageName: String): Boolean = packageName !in paymentApps

    private fun redPacketContext(joined: String): Boolean =
        joined.contains("红包") && (
            joined.contains("收到") || joined.contains("领取") || joined.contains("到账") ||
                joined.contains("发送") || joined.contains("发出") || joined.contains("已发") ||
                joined.contains("支付") || joined.contains("扣款")
            )

    fun isPayment(packageName: String, title: String, text: String): Boolean {
        val joined = "$title $text"
        val keywords = if (packageName in paymentApps) payAppKeywords else payAppKeywords + bankKeywords
        return keywords.any { joined.contains(it) } || redPacketContext(joined)
    }

    fun extractAmount(title: String, text: String): Long? {
        val joined = "$title $text".replace(" ", "")
        val patterns = listOf(
            Regex("[¥￥]\\s*(\\d{1,9}(?:\\.\\d{1,2})?)"),
            Regex("(?:支付|付款|消费|支出|扣款|转账|交易金额|金额)\\s*(?:人民币)?\\s*[:：]?\\s*(\\d{1,9}(?:\\.\\d{1,2})?)\\s*元"),
            Regex("人民币\\s*[:：]?\\s*(\\d{1,9}(?:\\.\\d{1,2})?)\\s*(?:元)?"),
            Regex("(?:收到|收款|入账|到账|转入|汇入|到款)[^0-9]{0,8}?(\\d{1,9}(?:\\.\\d{1,2})?)\\s*(?:元)?"),
            Regex("(?<!尾号)(\\d{1,9}(?:\\.\\d{1,2})?)\\s*元")
        )
        for (pattern in patterns) {
            val match = pattern.find(joined) ?: continue
            val cents = parseYuanToCents(match.groupValues[1])
            if (cents != null) return cents
        }
        return null
    }

    fun guessCategory(text: String): String? = when {
        text.contains("外卖") || text.contains("美团") || text.contains("饿了么") -> "餐饮外卖"
        text.contains("滴滴") || text.contains("打车") || text.contains("出行") ||
            text.contains("地铁") || text.contains("公交") || text.contains("羊城通") ||
            text.contains("乘车") || text.contains("通勤") -> "交通出行"
        text.contains("游戏") || text.contains("充值") -> "游戏娱乐"
        text.contains("超市") || text.contains("便利店") -> "日用百货"
        else -> null
    }

    fun direction(title: String, text: String): Direction? {
        val joined = "$title $text"
        if (joined.contains("红包")) {
            val redIncome = listOf("收到", "领取", "到账", "收款").any { joined.contains(it) }
            val redExpense = listOf("发送", "发出", "已发", "支付", "扣款", "付款").any { joined.contains(it) }
            if (redIncome && !redExpense) return Direction.INCOME
            if (redExpense) return Direction.EXPENSE
        }
        val incomeKeywords = listOf("入账", "到账", "转入", "汇入", "存入", "收款", "收到", "到款")
        val expenseKeywords = listOf("扣款", "消费", "支出", "支付", "付款", "转出", "快捷支付")
        val isIncome = incomeKeywords.any { joined.contains(it) }
        val isExpense = expenseKeywords.any { joined.contains(it) }
        return when {
            isIncome && !isExpense -> Direction.INCOME
            isExpense -> Direction.EXPENSE
            else -> null
        }
    }

    private val recent = LinkedHashMap<String, Long>()

    @Synchronized
    fun isDuplicate(packageName: String, text: String): Boolean {
        val now = System.currentTimeMillis()
        val iterator = recent.entries.iterator()
        while (iterator.hasNext()) {
            if (now - iterator.next().value > 6000) iterator.remove()
        }
        val key = "$packageName|${text.hashCode()}"
        if (recent.containsKey(key)) return true
        recent[key] = now
        while (recent.size > 64) {
            recent.keys.firstOrNull()?.let { recent.remove(it) }
        }
        return false
    }
}
