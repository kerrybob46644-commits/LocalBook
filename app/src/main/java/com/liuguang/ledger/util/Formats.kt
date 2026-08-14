package com.liuguang.ledger.util

import com.liuguang.ledger.data.TxType
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val symbols = DecimalFormatSymbols(Locale.US)
private val moneyFmt = DecimalFormat("#,##0.00", symbols)

fun yuanText(cents: Long): String = moneyFmt.format(BigDecimal.valueOf(cents, 2))

fun plainYuanText(cents: Long): String = BigDecimal.valueOf(cents, 2).toPlainString()

fun signedYuanText(cents: Long, type: TxType): String =
    (if (type == TxType.EXPENSE) "-" else "+") + yuanText(cents)

fun parseYuanToCents(input: String): Long? {
    val s = input.trim().replace(",", "").replace("，", "").replace("¥", "").replace("￥", "")
    if (s.isEmpty() || s == ".") return null
    if (!Regex("^\\d{1,9}(\\.\\d{0,2})?$").matches(s)) return null
    return try {
        BigDecimal(s).movePointRight(2).setScale(0, RoundingMode.DOWN).longValueExact()
    } catch (e: ArithmeticException) {
        null
    }
}

private fun sameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

fun formatDayHeader(ts: Long): String {
    val target = Calendar.getInstance().apply { timeInMillis = ts }
    val today = Calendar.getInstance()
    val yesterday = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    val weekday = SimpleDateFormat("EEEE", Locale.CHINA).format(Date(ts))
    val date = SimpleDateFormat("M月d日", Locale.CHINA).format(Date(ts))
    return when {
        sameDay(target, today) -> "今天 · $weekday"
        sameDay(target, yesterday) -> "昨天 · $weekday"
        else -> "$date · $weekday"
    }
}

fun formatTime(ts: Long): String = SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(ts))

fun formatDateTime(ts: Long): String = SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA).format(Date(ts))

fun formatDate(ts: Long): String = SimpleDateFormat("yyyy年M月d日", Locale.CHINA).format(Date(ts))

fun monthLabel(ts: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("yyyy年M月", Locale.CHINA).format(Date(ts))

fun isSameMonth(ts: Long, now: Long): Boolean {
    val a = Calendar.getInstance().apply { timeInMillis = ts }
    val b = Calendar.getInstance().apply { timeInMillis = now }
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.MONTH) == b.get(Calendar.MONTH)
}
