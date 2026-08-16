package com.liuguang.ledger.ui.screens

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.liuguang.ledger.LedgerApp
import com.liuguang.ledger.R
import com.liuguang.ledger.data.AppState
import com.liuguang.ledger.data.Prefs
import com.liuguang.ledger.ui.AccentButton
import com.liuguang.ledger.ui.GlassCard
import com.liuguang.ledger.ui.GlassChip
import com.liuguang.ledger.ui.FrostedTopBand
import com.liuguang.ledger.ui.LocalBackdrop
import com.liuguang.ledger.ui.TopBarHeight
import com.liuguang.ledger.ui.components.AppPickerDialog
import com.liuguang.ledger.ui.components.GlassTextField
import com.liuguang.ledger.ui.theme.ExpenseRed
import com.liuguang.ledger.ui.theme.IncomeGreen
import com.liuguang.ledger.util.isNotificationAccessEnabled
import com.liuguang.ledger.util.isSensitiveNotificationAllowed
import com.liuguang.ledger.util.openAppDetails
import com.liuguang.ledger.util.openBatterySettings
import com.liuguang.ledger.util.openNotificationAccessSettings
import com.liuguang.ledger.util.openOverlaySettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onThemeChange: (String) -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var monitored by remember { mutableStateOf(Prefs.monitoredPackages(context)) }
    var showAppPicker by remember { mutableStateOf(false) }
    var testMode by remember { mutableStateOf(Prefs.testMode(context)) }
    var theme by remember { mutableStateOf(Prefs.themeMode(context)) }
    var balanceHidden by remember { mutableStateOf(AppState.balanceHidden.value) }
    var balanceSize by remember { mutableStateOf(AppState.balanceTextSizeIndex.value) }
    var balanceLabel by remember { mutableStateOf(AppState.balanceLabel.value) }
    var liquidGlass by remember { mutableStateOf(AppState.liquidGlass.value) }
    val listState = rememberLazyListState()
    val backdrop = LocalBackdrop.current
    LaunchedEffect(listState, backdrop) {
        if (backdrop == null) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { backdrop.notifyContentChanged() }
    }

    val listenerOn = isNotificationAccessEnabled(context)
    val overlayOn = Settings.canDrawOverlays(context)
    val notifGranted = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    val sensitiveOn = isSensitiveNotificationAllowed(context)

    val jsonExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(AppState.exportJson().toByteArray(Charsets.UTF_8))
                        }
                    }.isSuccess
                }
                Toast.makeText(context, if (ok) "备份已导出" else "导出失败", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val csvExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(AppState.exportCsv().toByteArray(Charsets.UTF_8))
                        }
                    }.isSuccess
                }
                Toast.makeText(context, if (ok) "明细已导出" else "导出失败", Toast.LENGTH_SHORT).show()
            }
        }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        item {
            GlassCard {
                Text(
                    text = "首页显示",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "余额显示",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassChip(
                        text = "隐藏模式",
                        selected = balanceHidden,
                        onClick = {
                            balanceHidden = true
                            Prefs.setBalanceHidden(context, true)
                            AppState.balanceHidden.value = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                    GlassChip(
                        text = "直接显示",
                        selected = !balanceHidden,
                        onClick = {
                            balanceHidden = false
                            Prefs.setBalanceHidden(context, false)
                            AppState.balanceHidden.value = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "总余额字号",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "小",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = balanceSize.toFloat(),
                        onValueChange = { v ->
                            val index = v.roundToInt()
                            balanceSize = index
                            Prefs.setBalanceTextSizeIndex(context, index)
                            AppState.balanceTextSizeIndex.value = index
                        },
                        valueRange = 0f..4f,
                        steps = 3,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    )
                    Text(
                        text = "大",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "余额称呼",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                val presets = listOf("总余额", "现金资产", "小金库", "流动资产")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.chunked(2).forEach { rowPresets ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (preset in rowPresets) {
                                GlassChip(
                                    text = preset,
                                    selected = balanceLabel == preset,
                                    onClick = {
                                        balanceLabel = preset
                                        Prefs.setBalanceLabel(context, preset)
                                        AppState.balanceLabel.value = preset
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                GlassTextField(
                    value = if (balanceLabel in presets) "" else balanceLabel,
                    onValueChange = { v ->
                        val final = if (v.isNotBlank()) v else "总余额"
                        balanceLabel = final
                        Prefs.setBalanceLabel(context, final)
                        AppState.balanceLabel.value = final
                    },
                    placeholder = "自定义称呼（清空恢复“总余额”）",
                    fontSize = 14
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "隐藏模式下，进入首页默认显示 ****，点眼睛图标可临时查看余额。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            }
        }

        item {
            GlassCard {
                Text(
                    text = "权限",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                PermissionRow(
                    title = "通知使用权",
                    enabled = listenerOn,
                    onOpen = { openNotificationAccessSettings(context) }
                )
                PermissionRow(
                    title = "悬浮窗",
                    enabled = overlayOn,
                    onOpen = { openOverlaySettings(context) }
                )
                if (Build.VERSION.SDK_INT >= 33) {
                    PermissionRow(
                        title = "通知权限",
                        enabled = notifGranted,
                        onOpen = onRequestNotificationPermission
                    )
                }
                if (Build.VERSION.SDK_INT >= 35) {
                    PermissionRow(
                        title = "敏感通知权限",
                        enabled = sensitiveOn,
                        onOpen = { openAppDetails(context) }
                    )
                    if (!sensitiveOn) {
                        Text(
                            text = "未开启时，银行/支付 App 的“敏感通知”不会投递给本应用（通知栏仍会显示，但无法自动记账）。\n请把“通知使用权”关闭再重新打开；若仍无效，Android 15 可再用电脑执行：\nadb shell pm grant com.liuguang.ledger android.permission.RECEIVE_SENSITIVE_NOTIFICATIONS",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                        )
                    }
                }
                PermissionRow(
                    title = "后台运行与省电",
                    enabled = null,
                    onOpen = { openBatterySettings(context) }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "提示：ColorOS 里请再到“应用信息”允许自启动并关闭省电限制，才能稳定收到付款提醒。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
                Text(
                    text = "打开应用信息",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable { openAppDetails(context) }
                        .padding(top = 6.dp)
                )
            }
        }

        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "支付应用监控",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { showAppPicker = true }) {
                        Text("＋ 添加", fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(4.dp))
                val sorted = monitored.sortedBy { it }
                sorted.forEach { pkg ->
                    MonitorRow(
                        packageName = pkg,
                        checked = true,
                        onToggle = { enabled ->
                            Prefs.setMonitored(context, pkg, enabled)
                            monitored = Prefs.monitoredPackages(context)
                        }
                    )
                }
                if (sorted.isEmpty()) {
                    Text(
                        text = "还没有监控任何应用，点“＋ 添加”。",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "以上应用发出“支付成功”类通知时，会弹出记账提醒。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            }
        }

        item {
            GlassCard {
                Text(
                    text = "数据备份",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(15.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .clickable {
                                val name = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                                jsonExporter.launch("本地记账备份-$name.json")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("导出备份 JSON", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(15.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .clickable {
                                val name = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                                csvExporter.launch("本地记账明细-$name.csv")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("导出明细 CSV", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "数据只保存在本机，导出后可用任何文本工具查看。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            GlassCard {
                Text(
                    text = "外观",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeChip("跟随系统", "follow", theme) {
                        theme = it
                        Prefs.setThemeMode(context, it)
                        onThemeChange(it)
                    }
                    ThemeChip("浅色", "light", theme) {
                        theme = it
                        Prefs.setThemeMode(context, it)
                        onThemeChange(it)
                    }
                    ThemeChip("深色", "dark", theme) {
                        theme = it
                        Prefs.setThemeMode(context, it)
                        onThemeChange(it)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "简易毛玻璃效果",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "开启后顶部栏和底部栏显示毛玻璃模糊效果，关闭后为纯色。",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                    }
                    Switch(
                        checked = liquidGlass,
                        onCheckedChange = {
                            liquidGlass = it
                            Prefs.setLiquidGlass(context, it)
                            AppState.liquidGlass.value = it
                        }
                    )
                }
            }
        }

        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "开发者选项",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "模拟支付推送，用于测试弹窗",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = testMode,
                        onCheckedChange = {
                            testMode = it
                            Prefs.setTestMode(context, it)
                        }
                    )
                }
                if (testMode) {
                    Spacer(Modifier.height(12.dp))
                    AccentButton(
                        text = "发送一条测试支付通知",
                        onClick = {
                            if (Build.VERSION.SDK_INT >= 33 && !notifGranted) {
                                Toast.makeText(context, "请先开启通知权限", Toast.LENGTH_SHORT).show()
                                onRequestNotificationPermission()
                            } else {
                                val notification = Notification.Builder(context, LedgerApp.CHANNEL_PAYMENT)
                                    .setSmallIcon(R.drawable.ic_stat_reminder)
                                    .setContentTitle("微信支付")
                                    .setContentText("你已成功支付23.50元")
                                    .setSubText("测试推送 · 来自本地记账")
                                    .setAutoCancel(true)
                                    .build()
                                NotificationManagerCompat.from(context).notify("test-payment", 999, notification)
                                Toast.makeText(context, "已发送，留意屏幕顶部弹窗", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    AccentButton(
                        text = "发送模拟转账通知（两笔）",
                        onClick = {
                            if (Build.VERSION.SDK_INT >= 33 && !notifGranted) {
                                Toast.makeText(context, "请先开启通知权限", Toast.LENGTH_SHORT).show()
                                onRequestNotificationPermission()
                            } else {
                                val outNotification = Notification.Builder(context, LedgerApp.CHANNEL_PAYMENT)
                                    .setSmallIcon(R.drawable.ic_stat_reminder)
                                    .setContentTitle("招商银行")
                                    .setContentText("您尾号8888的账户已扣款人民币100.00元")
                                    .setAutoCancel(true)
                                    .build()
                                val inNotification = Notification.Builder(context, LedgerApp.CHANNEL_PAYMENT)
                                    .setSmallIcon(R.drawable.ic_stat_reminder)
                                    .setContentTitle("中国银行")
                                    .setContentText("您尾号9999的账户已到账人民币100.00元")
                                    .setAutoCancel(true)
                                    .build()
                                NotificationManagerCompat.from(context)
                                    .notify("test-transfer-out", 997, outNotification)
                                Handler(Looper.getMainLooper()).postDelayed({
                                    NotificationManagerCompat.from(context)
                                        .notify("test-transfer-in", 998, inNotification)
                                }, 600)
                                Toast.makeText(context, "已发送两笔模拟转账通知", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    AccentButton(
                        text = "发送模拟入账通知（单笔）",
                        onClick = {
                            if (Build.VERSION.SDK_INT >= 33 && !notifGranted) {
                                Toast.makeText(context, "请先开启通知权限", Toast.LENGTH_SHORT).show()
                                onRequestNotificationPermission()
                            } else {
                                val notification = Notification.Builder(context, LedgerApp.CHANNEL_PAYMENT)
                                    .setSmallIcon(R.drawable.ic_stat_reminder)
                                    .setContentTitle("中国银行")
                                    .setContentText("您尾号9999的账户已到账人民币100.00元")
                                    .setAutoCancel(true)
                                    .build()
                                NotificationManagerCompat.from(context)
                                    .notify("test-transfer-in", 998, notification)
                                Toast.makeText(context, "已发送单笔入账通知", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    AccentButton(
                        text = "发送模拟动账通知（无方向金额）",
                        onClick = {
                            if (Build.VERSION.SDK_INT >= 33 && !notifGranted) {
                                Toast.makeText(context, "请先开启通知权限", Toast.LENGTH_SHORT).show()
                                onRequestNotificationPermission()
                            } else {
                                val notification = Notification.Builder(context, LedgerApp.CHANNEL_PAYMENT)
                                    .setSmallIcon(R.drawable.ic_stat_reminder)
                                    .setContentTitle("中国银行")
                                    .setContentText("您有一笔借记卡动账提醒")
                                    .setAutoCancel(true)
                                    .build()
                                NotificationManagerCompat.from(context)
                                    .notify("test-transfer-unknown", 996, notification)
                                Toast.makeText(context, "已发送模拟动账通知", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }

        item {
            GlassCard {
                Text(
                    text = "关于",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "本地记账 · LocalBook · v" +
                        (runCatching {
                            context.packageManager.getPackageInfo(context.packageName, 0).versionName
                        }.getOrNull() ?: ""),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "你的账目数据仅保存在本机，不会上传。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "界面风格参考开源的 Salt UI / Salt Player（Moriafly）。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "账户图标来自 Lawnicons 开源项目（Apache License 2.0）。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        }

    }

    if (showAppPicker) {
        AppPickerDialog(
            monitored = monitored,
            onAdd = { pkg ->
                Prefs.setMonitored(context, pkg, true)
                monitored = Prefs.monitoredPackages(context)
            },
            onDismiss = { showAppPicker = false }
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    enabled: Boolean?,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(
                text = when (enabled) {
                    true -> "已开启"
                    false -> "未开启，付款后将无法提醒"
                    null -> "建议开启，防止系统杀掉后台"
                },
                fontSize = 11.sp,
                color = when (enabled) {
                    true -> IncomeGreen
                    false -> ExpenseRed
                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        if (enabled == true) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "已开启",
                tint = IncomeGreen,
                modifier = Modifier.padding(end = 4.dp)
            )
        } else {
            TextButton(onClick = onOpen) {
                Text(if (enabled == null) "去设置" else "去开启", fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun MonitorRow(
    packageName: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val label = remember(packageName) {
        runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }.getOrElse { packageName }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1)
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@Composable
private fun RowScope.ThemeChip(
    label: String,
    value: String,
    current: String,
    onSelect: (String) -> Unit
) {
    GlassChip(
        text = label,
        selected = current == value,
        onClick = { onSelect(value) },
        modifier = Modifier.weight(1f)
    )
}
