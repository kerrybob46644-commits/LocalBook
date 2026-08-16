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
        "支付成功", "成功支付", "支付已成功", "付款成功", "成功付款", "支付完成", "已支付", "支付¥", "支付￥",
        "收付款", "扣款成功", "已扣款",
        "支付凭证", "已付款", "付款金额", "付款¥", "付款￥", "付款",
        "转账成功", "转账收款", "转入", "转出",
        "收款成功", "收款到账", "收款", "到账",
        "退款成功", "已退款", "退款", "退回",
        "还款成功", "还款", "充值成功", "充值", "缴费成功", "缴费", "续费成功", "续费",
        "快捷支付", "自动扣款", "免密支付", "消费", "交易成功", "交易提醒", "支付提醒", "支出", "收入"
    )

    private val bankKeywords = listOf(
        "扣款", "消费", "支出", "收入", "动账", "账户变动", "余额变动", "资金变动",
        "交易成功", "交易提醒", "转账成功", "转入", "转出", "汇入", "汇款",
        "消费人民币", "支出人民币", "人民币支出", "人民币消费", "入账", "到账",
        "快捷支付", "银联支付", "网上支付", "手机支付", "扫码支付", "免密支付", "自动扣款", "代扣",
        "取现", "取款", "支取", "提现", "存入", "存现",
        "退款", "退回", "返还", "退还",
        "还款", "缴费", "充值", "续费",
        "工资", "代发", "利息", "结息",
        "ATM", "POS"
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
            Regex("(?:支付|付款|消费|支出|扣款|转账|退款|提现|取现|存入|还款|交易金额|金额)\\s*(?:人民币)?\\s*[:：]?\\s*(\\d{1,9}(?:\\.\\d{1,2})?)\\s*元"),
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
        text.contains("外卖") || text.contains("美团") || text.contains("饿了么") ||
            text.contains("餐饮") || text.contains("餐厅") || text.contains("奶茶") ||
            text.contains("咖啡") || text.contains("麦当劳") || text.contains("肯德基") || text.contains("瑞幸") -> "餐饮外卖"
        text.contains("滴滴") || text.contains("打车") || text.contains("出行") ||
            text.contains("地铁") || text.contains("公交") || text.contains("羊城通") ||
            text.contains("乘车") || text.contains("通勤") ||
            text.contains("高铁") || text.contains("火车") || text.contains("机票") || text.contains("航空") ||
            text.contains("加油") || text.contains("停车") || text.contains("ETC") ||
            text.contains("网约车") || text.contains("单车") -> "交通出行"
        text.contains("游戏") || text.contains("点券") || text.contains("充值") -> "游戏娱乐"
        text.contains("超市") || text.contains("便利店") || text.contains("商场") ||
            text.contains("购物") || text.contains("京东") || text.contains("淘宝") || text.contains("拼多多") -> "日用百货"
        text.contains("服饰") || text.contains("服装") || text.contains("衣服") || text.contains("鞋帽") -> "服饰鞋包"
        text.contains("医院") || text.contains("药店") || text.contains("医保") || text.contains("药品") -> "医疗健康"
        text.contains("学费") || text.contains("教育") || text.contains("课程") || text.contains("书店") -> "学习教育"
        text.contains("工资") || text.contains("代发") || text.contains("奖金") -> "工资收入"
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
        if (listOf("取现", "取款", "支取", "提现", "ATM", "POS").any { joined.contains(it) }) {
            val incoming = listOf("到账", "入账", "收到", "转入", "汇入").any { joined.contains(it) }
            return if (incoming) Direction.INCOME else Direction.EXPENSE
        }
        val incomeKeywords = listOf(
            "入账", "到账", "转入", "汇入", "存入", "存现", "收款", "收到", "到款",
            "收入", "退款", "退回", "返还", "退还", "利息", "结息", "工资", "代发", "报销"
        )
        val expenseKeywords = listOf(
            "扣款", "消费", "支出", "支付", "付款", "转出", "快捷支付",
            "还款", "充值", "缴费", "续费", "自动扣款", "免密支付"
        )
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
