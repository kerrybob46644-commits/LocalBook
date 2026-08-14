package com.liuguang.ledger.notify

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.liuguang.ledger.util.yuanText

object OverlayController {
    private var currentView: View? = null
    private var currentWm: WindowManager? = null
    private var currentLifecycle: OverlayLifecycleOwner? = null
    private val handler = Handler(Looper.getMainLooper())
    private val dismissRunnable = Runnable { remove() }

    fun show(
        context: Context,
        appLabel: String,
        amountCents: Long?,
        onRecord: () -> Unit,
        onIgnore: () -> Unit = {}
    ): Boolean = addWindow(context, 45_000) {
        val dark = isSystemInDarkTheme()
        OverlayTheme(dark) {
            ReminderCard(
                appLabel = appLabel,
                amountCents = amountCents,
                dark = dark,
                onRecord = {
                    remove()
                    onRecord()
                },
                onClose = {
                    remove()
                    onIgnore()
                }
            )
        }
    }

    fun showTransfer(
        context: Context,
        fromLabel: String,
        toLabel: String,
        amountCents: Long,
        onMerge: () -> Unit,
        onSeparate: () -> Unit,
        onIgnore: () -> Unit = {}
    ): Boolean = addWindow(context, 45_000) {
        val dark = isSystemInDarkTheme()
        OverlayTheme(dark) {
            TransferCard(
                fromLabel = fromLabel,
                toLabel = toLabel,
                amountCents = amountCents,
                dark = dark,
                onMerge = {
                    remove()
                    onMerge()
                },
                onSeparate = {
                    remove()
                    onSeparate()
                },
                onClose = {
                    remove()
                    onIgnore()
                }
            )
        }
    }

    fun showIncomeGuess(
        context: Context,
        appLabel: String,
        amountCents: Long?,
        onTransfer: () -> Unit,
        onIncome: () -> Unit,
        onIgnore: () -> Unit = {}
    ): Boolean = addWindow(context, 45_000) {
        val dark = isSystemInDarkTheme()
        OverlayTheme(dark) {
            IncomeGuessCard(
                appLabel = appLabel,
                amountCents = amountCents,
                dark = dark,
                onTransfer = {
                    remove()
                    onTransfer()
                },
                onIncome = {
                    remove()
                    onIncome()
                },
                onClose = {
                    remove()
                    onIgnore()
                }
            )
        }
    }

    fun showUnknownGuess(
        context: Context,
        appLabel: String,
        amountCents: Long?,
        onTransfer: () -> Unit,
        onExpense: () -> Unit,
        onIncome: () -> Unit,
        onIgnore: () -> Unit = {}
    ): Boolean = addWindow(context, 45_000) {
        val dark = isSystemInDarkTheme()
        OverlayTheme(dark) {
            UnknownGuessCard(
                appLabel = appLabel,
                amountCents = amountCents,
                dark = dark,
                onTransfer = {
                    remove()
                    onTransfer()
                },
                onExpense = {
                    remove()
                    onExpense()
                },
                onIncome = {
                    remove()
                    onIncome()
                },
                onClose = {
                    remove()
                    onIgnore()
                }
            )
        }
    }

    private fun addWindow(
        context: Context,
        timeoutMs: Long,
        content: @Composable () -> Unit
    ): Boolean {
        remove()
        val ctx = context.applicationContext
        if (!Settings.canDrawOverlays(ctx)) {
            Log.i("Liuguang", "OverlayController: canDrawOverlays=false")
            return false
        }
        return try {
            val lifecycleOwner = OverlayLifecycleOwner().apply { resume() }
            val savedStateOwner = OverlaySavedStateOwner().apply { resume() }
            val composeView = ComposeView(ctx)
            composeView.setViewTreeLifecycleOwner(lifecycleOwner)
            composeView.setViewTreeSavedStateRegistryOwner(savedStateOwner)
            composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            composeView.setContent { content() }
            val dm = ctx.resources.displayMetrics
            val margin = (22 * dm.density).toInt()
            val width = dm.widthPixels - margin * 2
            val statusBarHeight = ctx.resources.getIdentifier("status_bar_height", "dimen", "android").let {
                if (it > 0) ctx.resources.getDimensionPixelSize(it) else (24 * dm.density).toInt()
            }
            val params = WindowManager.LayoutParams(
                width,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = statusBarHeight + (14 * dm.density).toInt()
            }
            val wm = ctx.getSystemService(WindowManager::class.java)
            wm.addView(composeView, params)
            Log.i("Liuguang", "OverlayController: window added")
            currentView = composeView
            currentWm = wm
            currentLifecycle = lifecycleOwner
            handler.postDelayed(dismissRunnable, timeoutMs)
            true
        } catch (t: Throwable) {
            Log.w("Liuguang", "OverlayController: addView failed", t)
            false
        }
    }

    fun remove() {
        handler.removeCallbacks(dismissRunnable)
        try {
            currentWm?.removeViewImmediate(currentView)
        } catch (t: Throwable) {
            // 视图可能已被系统移除
        }
        currentView = null
        currentWm = null
        currentLifecycle?.destroy()
        currentLifecycle = null
    }
}

@Composable
private fun OverlayTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
            content()
        }
    }
}

private class OverlaySavedStateOwner : SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry.createUnsafe(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    private val controller = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry

    fun resume() {
        controller.performRestore(android.os.Bundle())
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun destroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
}

private class OverlayLifecycleOwner : LifecycleOwner {
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry

    fun resume() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun destroy() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
}

@Composable
private fun ReminderCard(
    appLabel: String,
    amountCents: Long?,
    dark: Boolean,
    onRecord: () -> Unit,
    onClose: () -> Unit
) {
    GlassOverlayCard(dark) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GradientBadge("💸")
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "检测到一笔付款",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = amountCents?.let { "$appLabel · ¥${yuanText(it)}" } ?: "$appLabel 有一笔付款",
                    fontSize = 12.sp,
                    color = if (dark) Color(0xFF9AA5BC) else Color(0xFF5A6478)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OverlayButton(
                text = "忽略",
                weight = 1f,
                accent = false,
                dark = dark,
                onClick = onClose
            )
            OverlayButton(
                text = "记一笔",
                weight = 1.4f,
                accent = true,
                dark = dark,
                onClick = onRecord
            )
        }
    }
}

@Composable
private fun TransferCard(
    fromLabel: String,
    toLabel: String,
    amountCents: Long,
    dark: Boolean,
    onMerge: () -> Unit,
    onSeparate: () -> Unit,
    onClose: () -> Unit
) {
    GlassOverlayCard(dark) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GradientBadge("🔁")
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "检测到一笔转账",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$fromLabel → $toLabel · ¥${yuanText(amountCents)}",
                    fontSize = 12.sp,
                    color = if (dark) Color(0xFF9AA5BC) else Color(0xFF5A6478)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "这是你自己的资金调度吗？",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OverlayButton(
                text = "忽略",
                weight = 0.9f,
                accent = false,
                dark = dark,
                onClick = onClose
            )
            OverlayButton(
                text = "分别记两笔",
                weight = 1.25f,
                accent = false,
                dark = dark,
                onClick = onSeparate
            )
            OverlayButton(
                text = "资金调度",
                weight = 1.35f,
                accent = true,
                dark = dark,
                onClick = onMerge
            )
        }
    }
}

@Composable
private fun IncomeGuessCard(
    appLabel: String,
    amountCents: Long?,
    dark: Boolean,
    onTransfer: () -> Unit,
    onIncome: () -> Unit,
    onClose: () -> Unit
) {
    GlassOverlayCard(dark) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GradientBadge("💰")
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "检测到一笔入账",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = amountCents?.let { "$appLabel · ¥${yuanText(it)}" } ?: "$appLabel 有一笔入账",
                    fontSize = 12.sp,
                    color = if (dark) Color(0xFF9AA5BC) else Color(0xFF5A6478)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "这是你自己的资金调度吗？",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OverlayButton(
                text = "忽略",
                weight = 0.9f,
                accent = false,
                dark = dark,
                onClick = onClose
            )
            OverlayButton(
                text = "记收入",
                weight = 1.2f,
                accent = false,
                dark = dark,
                onClick = onIncome
            )
            OverlayButton(
                text = "资金调度",
                weight = 1.4f,
                accent = true,
                dark = dark,
                onClick = onTransfer
            )
        }
    }
}

@Composable
private fun UnknownGuessCard(
    appLabel: String,
    amountCents: Long?,
    dark: Boolean,
    onTransfer: () -> Unit,
    onExpense: () -> Unit,
    onIncome: () -> Unit,
    onClose: () -> Unit
) {
    GlassOverlayCard(dark) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GradientBadge("🏦")
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "检测到一笔动账",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = amountCents?.let { "$appLabel · ¥${yuanText(it)}" }
                        ?: "$appLabel · 金额与方向未识别",
                    fontSize = 12.sp,
                    color = if (dark) Color(0xFF9AA5BC) else Color(0xFF5A6478)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "这笔动账是什么？",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OverlayButton(
                text = "忽略",
                weight = 0.7f,
                accent = false,
                dark = dark,
                onClick = onClose
            )
            OverlayButton(
                text = "记支出",
                weight = 1f,
                accent = false,
                dark = dark,
                onClick = onExpense
            )
            OverlayButton(
                text = "记收入",
                weight = 1f,
                accent = false,
                dark = dark,
                onClick = onIncome
            )
            OverlayButton(
                text = "资金调度",
                weight = 1.25f,
                accent = true,
                dark = dark,
                onClick = onTransfer
            )
        }
    }
}

@Composable
private fun GlassOverlayCard(dark: Boolean, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (dark) Color(0xFF2A2A2A) else Color(0xFFFBFBFB))
            .border(
                width = 1.dp,
                color = if (dark) Color.White.copy(alpha = 0.12f) else Color(0x268C8C8C),
                shape = shape
            )
            .padding(18.dp)
    ) {
        Column {
            content()
        }
    }
}

@Composable
private fun GradientBadge(emoji: String) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Text(text = emoji, fontSize = 22.sp)
    }
}

@Composable
private fun RowScope.OverlayButton(
    text: String,
    weight: Float,
    accent: Boolean,
    dark: Boolean,
    onClick: () -> Unit
) {
    val background: Brush = if (accent) {
        Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)
        )
    } else {
        val tint = if (dark) Color.White.copy(alpha = 0.10f) else Color(0xFFECECEC)
        Brush.linearGradient(listOf(tint, tint))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(weight)
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (accent) Color.White else MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
