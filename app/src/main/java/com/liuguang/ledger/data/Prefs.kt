package com.liuguang.ledger.data

import android.content.Context

object Prefs {
    private const val NAME = "liuguang"
    private const val KEY_MONITORED = "monitored_packages"
    private const val KEY_MONITORED_VERSION = "monitored_version"
    private const val MONITORED_VERSION = 2
    private const val KEY_TEST_MODE = "test_mode"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_BALANCE_HIDDEN = "balance_hidden"
    private const val KEY_BALANCE_TEXT_SIZE = "balance_text_size"
    private const val KEY_BALANCE_SIZE_INDEX = "balance_size_index"
    private const val KEY_BALANCE_LABEL = "balance_label"
    private const val KEY_LIQUID_GLASS = "liquid_glass"

    val DEFAULT_MONITORED = setOf(
        "com.tencent.mm",
        "com.eg.android.AlipayGphone",
        "com.tencent.mobileqq",
        "cn.gov.pbc.dcep",
        "cmb.pb",
        "com.chinamworld.bocmbci",
        "com.unionpay",
        "com.ss.android.ugc.aweme",
        "com.ss.android.ugc.aweme.lite"
    )

    private val V2_EXTRA = setOf("com.ss.android.ugc.aweme", "com.ss.android.ugc.aweme.lite")

    private fun sp(context: Context) = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun monitoredPackages(context: Context): Set<String> {
        val prefs = sp(context)
        val version = prefs.getInt(KEY_MONITORED_VERSION, 0)
        val stored = prefs.getStringSet(KEY_MONITORED, null)?.toSet()
        if (stored == null) {
            if (version == 0) {
                prefs.edit().putInt(KEY_MONITORED_VERSION, MONITORED_VERSION).apply()
            }
            return DEFAULT_MONITORED
        }
        if (version < MONITORED_VERSION) {
            val merged = stored.toMutableSet()
            if (version < 2) merged.addAll(V2_EXTRA)
            prefs.edit()
                .putStringSet(KEY_MONITORED, merged)
                .putInt(KEY_MONITORED_VERSION, MONITORED_VERSION)
                .apply()
            return merged
        }
        return stored
    }

    fun setMonitored(context: Context, packageName: String, enabled: Boolean) {
        val current = monitoredPackages(context).toMutableSet()
        if (enabled) current.add(packageName) else current.remove(packageName)
        sp(context).edit()
            .putStringSet(KEY_MONITORED, current)
            .putInt(KEY_MONITORED_VERSION, MONITORED_VERSION)
            .apply()
    }

    fun testMode(context: Context): Boolean = sp(context).getBoolean(KEY_TEST_MODE, false)

    fun setTestMode(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean(KEY_TEST_MODE, enabled).apply()
    }

    fun themeMode(context: Context): String = sp(context).getString(KEY_THEME, "follow") ?: "follow"

    fun setThemeMode(context: Context, mode: String) {
        sp(context).edit().putString(KEY_THEME, mode).apply()
    }

    fun balanceHidden(context: Context): Boolean = sp(context).getBoolean(KEY_BALANCE_HIDDEN, true)

    fun setBalanceHidden(context: Context, hidden: Boolean) {
        sp(context).edit().putBoolean(KEY_BALANCE_HIDDEN, hidden).apply()
    }

    fun balanceTextSizeIndex(context: Context): Int {
        val prefs = sp(context)
        if (prefs.contains(KEY_BALANCE_TEXT_SIZE)) {
            val old = prefs.getString(KEY_BALANCE_TEXT_SIZE, "small")
            val index = when (old) {
                "large" -> 4
                "medium" -> 2
                else -> 0
            }
            prefs.edit()
                .remove(KEY_BALANCE_TEXT_SIZE)
                .putInt(KEY_BALANCE_SIZE_INDEX, index)
                .apply()
            return index
        }
        return prefs.getInt(KEY_BALANCE_SIZE_INDEX, 0)
    }

    fun setBalanceTextSizeIndex(context: Context, index: Int) {
        sp(context).edit().putInt(KEY_BALANCE_SIZE_INDEX, index).apply()
    }

    fun balanceLabel(context: Context): String =
        sp(context).getString(KEY_BALANCE_LABEL, "总余额") ?: "总余额"

    fun setBalanceLabel(context: Context, label: String) {
        sp(context).edit().putString(KEY_BALANCE_LABEL, label).apply()
    }

    fun liquidGlass(context: Context): Boolean =
        sp(context).getBoolean(KEY_LIQUID_GLASS, false)

    fun setLiquidGlass(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean(KEY_LIQUID_GLASS, enabled).apply()
    }
}
