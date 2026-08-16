package com.liuguang.ledger

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuguang.ledger.data.AppState
import com.liuguang.ledger.data.Prefs
import com.liuguang.ledger.data.TxType
import com.liuguang.ledger.R
import com.liuguang.ledger.notify.OverlayController
import com.liuguang.ledger.ui.FrostedTopBand
import com.liuguang.ledger.ui.GlassChip
import com.liuguang.ledger.ui.LiquidGlassBar
import com.liuguang.ledger.ui.LiquidBackground
import com.liuguang.ledger.ui.components.RecordTypeChooserDialog
import com.liuguang.ledger.ui.screens.HistoryScreen
import com.liuguang.ledger.ui.screens.HomeScreen
import com.liuguang.ledger.ui.screens.RecordScreen
import com.liuguang.ledger.ui.screens.SettingsScreen
import com.liuguang.ledger.ui.screens.StatsScreen
import com.liuguang.ledger.ui.screens.TransferRecordScreen
import com.liuguang.ledger.ui.theme.LiuguangTheme
import com.liuguang.ledger.ui.theme.LocalDarkTheme
import com.liuguang.ledger.util.monthLabel

sealed class Nav {
    data object Home : Nav()
    data class Record(val editId: Long?, val prefill: Prefill?) : Nav()
    data class Transfer(
        val fromAccountId: Long? = null,
        val toAccountId: Long? = null,
        val amountCents: Long = 0L
    ) : Nav()
    data object History : Nav()
    data object Stats : Nav()
    data object Settings : Nav()
}

data class Prefill(
    val amountCents: Long? = null,
    val accountId: Long? = null,
    val source: String? = null,
    val category: String? = null,
    val text: String? = null,
    val type: TxType? = null
)

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_AMOUNT = "extra_amount_cents"
        const val EXTRA_SOURCE = "extra_source"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_TEXT = "extra_text"
        const val EXTRA_TYPE = "extra_type"
        const val EXTRA_NAV = "extra_nav"
        const val NAV_HISTORY = "history"
        const val NAV_TRANSFER = "transfer"
        const val EXTRA_FROM_ID = "extra_from_id"
        const val EXTRA_TO_ID = "extra_to_id"
    }

    private val backStack = mutableStateListOf<Nav>(Nav.Home)
    private val themeMode = mutableStateOf("follow")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        themeMode.value = Prefs.themeMode(this)
        enableEdgeToEdge()
        AppState.init(this)
        handleIntent(intent)
        requestNotificationPermissionIfNeeded()

        setContent {
            val dark = when (themeMode.value) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            CompositionLocalProvider(LocalDarkTheme provides dark) {
                LiuguangTheme(darkTheme = dark) {
                    var showChooser by remember { mutableStateOf(false) }
                    var homeEditing by remember { mutableStateOf(false) }
                    val onSelect: (Nav) -> Unit = { target ->
                        backStack.clear()
                        backStack.add(target)
                    }
                    LiquidBackground(
                        content = {
                            AppRoot(
                                backStack = backStack,
                                onPush = { backStack.add(it) },
                                onPop = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) },
                                showChooser = showChooser,
                                onShowChooser = { showChooser = true },
                                onDismissChooser = { showChooser = false },
                                homeEditing = homeEditing,
                                onHomeEditingChange = { homeEditing = it },
                                onThemeChange = { themeMode.value = it },
                                onRequestNotificationPermission = { requestNotificationPermissionIfNeeded() }
                            )
                        },
                        overlay = {
                            AppChrome(
                                current = backStack.lastOrNull() ?: Nav.Home,
                                homeEditing = homeEditing,
                                onHomeEditingChange = { homeEditing = it },
                                onSelect = onSelect,
                                onShowChooser = { showChooser = true }
                            )
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        AppState.refreshPermissions(this)
    }

    private fun handleIntent(intent: Intent?) {
        val hasPrefill = intent?.hasExtra(EXTRA_SOURCE) == true ||
            (intent?.getLongExtra(EXTRA_AMOUNT, 0L) ?: 0L) > 0 ||
            intent?.hasExtra(EXTRA_NAV) == true
        if (!hasPrefill) return
        OverlayController.remove()
        if (intent?.hasExtra(EXTRA_NAV) == true) {
            backStack.clear()
            if (intent.getStringExtra(EXTRA_NAV) == NAV_TRANSFER) {
                backStack.add(Nav.Home)
                backStack.add(
                    Nav.Transfer(
                        fromAccountId = intent.getLongExtra(EXTRA_FROM_ID, 0L).takeIf { it > 0 },
                        toAccountId = intent.getLongExtra(EXTRA_TO_ID, 0L).takeIf { it > 0 },
                        amountCents = intent.getLongExtra(EXTRA_AMOUNT, 0L)
                    )
                )
            } else {
                backStack.add(Nav.History)
            }
            intent?.removeExtra(EXTRA_NAV)
            intent?.removeExtra(EXTRA_FROM_ID)
            intent?.removeExtra(EXTRA_TO_ID)
            return
        }
        val prefill = Prefill(
            amountCents = intent?.getLongExtra(EXTRA_AMOUNT, 0L)?.takeIf { it > 0 },
            source = intent?.getStringExtra(EXTRA_SOURCE),
            category = intent?.getStringExtra(EXTRA_CATEGORY),
            text = intent?.getStringExtra(EXTRA_TEXT),
            type = intent?.getStringExtra(EXTRA_TYPE)?.let { TxType.from(it) }
        )
        backStack.clear()
        backStack.add(Nav.Home)
        backStack.add(Nav.Record(null, prefill))
        intent?.removeExtra(EXTRA_AMOUNT)
        intent?.removeExtra(EXTRA_SOURCE)
        intent?.removeExtra(EXTRA_CATEGORY)
        intent?.removeExtra(EXTRA_TEXT)
        intent?.removeExtra(EXTRA_TYPE)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }
    }
}

@Composable
private fun AppRoot(
    backStack: SnapshotStateList<Nav>,
    onPush: (Nav) -> Unit,
    onPop: () -> Unit,
    showChooser: Boolean,
    onShowChooser: () -> Unit,
    onDismissChooser: () -> Unit,
    homeEditing: Boolean,
    onHomeEditingChange: (Boolean) -> Unit,
    onThemeChange: (String) -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val current = backStack.lastOrNull() ?: Nav.Home
    BackHandler(enabled = backStack.size > 1) { onPop() }

    Box(Modifier.fillMaxSize()) {
        when (current) {
            is Nav.Home -> HomeScreen(
                accounts = AppState.accounts.value,
                transactions = AppState.transactions.value,
                editing = homeEditing,
                onEditingChange = onHomeEditingChange,
                onNavigate = onPush
            )
            is Nav.History -> HistoryScreen(
                transactions = AppState.transactions.value,
                onOpenTx = { onPush(Nav.Record(it.id, null)) }
            )
            is Nav.Stats -> StatsScreen()
            is Nav.Settings -> SettingsScreen(
                onThemeChange = onThemeChange,
                onRequestNotificationPermission = onRequestNotificationPermission
            )
            is Nav.Record -> RecordScreen(
                record = current,
                accounts = AppState.accounts.value,
                categories = AppState.categories.value,
                onClose = onPop,
                onSaved = onPop
            )
            is Nav.Transfer -> TransferRecordScreen(
                record = current,
                accounts = AppState.accounts.value,
                onClose = onPop,
                onSaved = onPop
            )
        }

        if (showChooser) {
            RecordTypeChooserDialog(
                onExpense = {
                    onDismissChooser()
                    onPush(Nav.Record(null, Prefill(type = TxType.EXPENSE)))
                },
                onIncome = {
                    onDismissChooser()
                    onPush(Nav.Record(null, Prefill(type = TxType.INCOME)))
                },
                onTransfer = {
                    onDismissChooser()
                    onPush(Nav.Transfer())
                },
                onDismiss = onDismissChooser
            )
        }
    }
}

/**
 * Top bar, bottom bar and FAB. These live in LiquidBackground's overlay slot
 * so the backdrop layer does not record them; that way the live blur samples
 * the real page content scrolling beneath the bars, never the bars themselves.
 */
@Composable
private fun AppChrome(
    current: Nav,
    homeEditing: Boolean,
    onHomeEditingChange: (Boolean) -> Unit,
    onSelect: (Nav) -> Unit,
    onShowChooser: () -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        when (current) {
            is Nav.Home -> FrostedTopBand(modifier = Modifier.align(Alignment.TopCenter)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "本地记账",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = monthLabel(),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    GlassChip(
                        text = if (homeEditing) "完成" else "编辑",
                        selected = homeEditing,
                        onClick = { onHomeEditingChange(!homeEditing) }
                    )
                }
            }
            is Nav.History -> FrostedTopBand(modifier = Modifier.align(Alignment.TopCenter)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "明细",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = monthLabel(),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            is Nav.Stats -> FrostedTopBand(modifier = Modifier.align(Alignment.TopCenter)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "统计",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            is Nav.Settings -> FrostedTopBand(modifier = Modifier.align(Alignment.TopCenter)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "设置",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            else -> Unit
        }

        if (current !is Nav.Record && current !is Nav.Transfer) {
            BottomBar(
                current = current,
                onSelect = onSelect,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
            if (current is Nav.Home) {
                FloatingRecordButton(
                    onClick = onShowChooser,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 22.dp, bottom = 120.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomBar(
    current: Nav,
    onSelect: (Nav) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = LocalDarkTheme.current
    val pillShape = RoundedCornerShape(26.dp)
    val selectedIndex = when {
        current is Nav.Home -> 0
        current is Nav.History -> 1
        current is Nav.Stats -> 2
        else -> 3
    }
    BoxWithConstraints(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .navigationBarsPadding()
            .padding(bottom = 10.dp)
            .fillMaxWidth()
            .height(64.dp)
    ) {
        val itemWidth: Dp = (maxWidth - 20.dp) / 4
        val indicatorX by animateDpAsState(
            targetValue = itemWidth * selectedIndex,
            animationSpec = tween(durationMillis = 300, easing = EaseInOut),
            label = "tabIndicatorX"
        )
        LiquidGlassBar(
            shape = pillShape,
            modifier = Modifier
                .matchParentSize()
                .shadow(
                    elevation = 8.dp,
                    shape = pillShape,
                    clip = false,
                    ambientColor = Color.White.copy(alpha = if (dark) 0.30f else 0.35f),
                    spotColor = Color.White.copy(alpha = if (dark) 0.18f else 0.22f)
                )
                .shadow(
                    elevation = 24.dp,
                    shape = pillShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = if (dark) 0.65f else 0.16f),
                    spotColor = Color.Black.copy(alpha = if (dark) 0.65f else 0.18f)
                ),
            blurLevel = 11
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 10.dp)
            ) {
                // Sliding liquid-glass indicator: slow-fast-slow, no bounce.
                Box(
                    modifier = Modifier
                        .offset(x = indicatorX + 4.dp)
                        .width(itemWidth - 8.dp)
                        .padding(vertical = 8.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (dark) Color.White.copy(alpha = 0.18f)
                            else Color.White.copy(alpha = 0.55f)
                        )
                )
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BarItem("资产", Icons.Filled.Home, current is Nav.Home) { onSelect(Nav.Home) }
                    BarItem("明细", Icons.AutoMirrored.Filled.List, current is Nav.History) { onSelect(Nav.History) }
                    BarItem("统计", ImageVector.vectorResource(R.drawable.ic_chart), current is Nav.Stats) { onSelect(Nav.Stats) }
                    BarItem("设置", Icons.Filled.Settings, current is Nav.Settings) { onSelect(Nav.Settings) }
                }
            }
        }
    }
}

@Composable
private fun RowScope.BarItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
        animationSpec = tween(durationMillis = 180),
        label = "barItemTint"
    )
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = tint
        )
    }
}

@Composable
private fun FloatingRecordButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = "记一笔",
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )
    }
}
