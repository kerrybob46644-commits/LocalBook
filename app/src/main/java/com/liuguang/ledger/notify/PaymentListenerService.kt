package com.liuguang.ledger.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import android.widget.Toast
import com.liuguang.ledger.LedgerApp
import com.liuguang.ledger.MainActivity
import com.liuguang.ledger.R
import com.liuguang.ledger.data.Account
import com.liuguang.ledger.data.AppState
import com.liuguang.ledger.data.Prefs
import com.liuguang.ledger.data.TxType
import com.liuguang.ledger.util.yuanText
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class PaymentListenerService : NotificationListenerService() {

    companion object {
        private const val SINGLE_DELAY_MS = 5_000L
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingShows = ConcurrentHashMap<TransferDetector.Event, Runnable>()
    private val pendingNotifIds = ConcurrentHashMap<TransferDetector.Event, Int>()
    private val notificationIds = AtomicInteger(1000)

    override fun onCreate() {
        super.onCreate()
        AppState.init(this)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        AppState.refreshPermissions(this)
        Log.i("Liuguang", "listener connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        AppState.refreshPermissions(this)
        Log.i("Liuguang", "listener disconnected")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        sbn ?: return
        Log.i("Liuguang", "onNotificationPosted pkg=${sbn.packageName} tag=${sbn.tag} id=${sbn.id}")
        try {
            handle(sbn)
        } catch (t: Throwable) {
            Log.w("Liuguang", "handle failed", t)
        }
    }

    private fun handle(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val pkg = sbn.packageName
        val isSelf = pkg == packageName
        val testTransferOut = isSelf && sbn.tag == "test-transfer-out"
        val testTransferIn = isSelf && sbn.tag == "test-transfer-in"
        val testTransferUnknown = isSelf && sbn.tag == "test-transfer-unknown"
        if (isSelf) {
            if (!Prefs.testMode(this)) return
            if (sbn.tag != "test-payment" && !testTransferOut && !testTransferIn && !testTransferUnknown) return
        } else {
            if (!Prefs.monitoredPackages(this).contains(pkg)) return
        }

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString(" ").orEmpty()
        val body = "$text $subText $bigText $lines"

        Log.i("Liuguang", "notif pkg=$pkg title=${title.take(60)} text=${body.take(140)}")
        if (!PaymentDetector.isPayment(pkg, title, body)) return

        val amount = PaymentDetector.extractAmount(title, body)
        val effectivePkg = when {
            testTransferOut -> "cmb.pb"
            testTransferIn -> "com.chinamworld.bocmbci"
            testTransferUnknown -> "com.chinamworld.bocmbci"
            else -> pkg
        }
        val label = when {
            testTransferOut -> "招商银行"
            testTransferIn -> "中国银行"
            testTransferUnknown -> "中国银行"
            isSelf -> "测试支付"
            else -> PaymentDetector.appLabel(pkg)
        }
        val category = PaymentDetector.guessCategory("$title $body")
        val direction = when {
            testTransferOut -> PaymentDetector.Direction.EXPENSE
            testTransferIn -> PaymentDetector.Direction.INCOME
            !isSelf -> PaymentDetector.direction(title, body)
            else -> null
        }
        Log.i("Liuguang", "payment detected: label=$label amount=$amount category=$category direction=$direction")

        if ((!isSelf || testTransferUnknown) && PaymentDetector.isBankApp(effectivePkg) && direction == null) {
            val accountsNow = AppState.accounts.value.ifEmpty {
                AppState.repo?.getAccounts() ?: emptyList()
            }
            val account = findAccountForPackage(accountsNow, effectivePkg)
            if (account != null) {
                showUnknownGuess(account, label, amount)
                return
            }
        }

        val mergeEligible = (testTransferOut || testTransferIn || !isSelf) &&
            direction != null && amount != null && PaymentDetector.isBankApp(effectivePkg)
        if (mergeEligible) {
            val event = TransferDetector.Event(
                System.currentTimeMillis(), effectivePkg, label, direction!!, amount!!
            )
            val pair = TransferDetector.instance.evaluate(event)
            if (pair != null) {
                if (!pair.from.acted) {
                    handleTransferPair(pair)
                } else {
                    // 第一笔已经被用户处理过，当前这笔按单笔收入提醒
                    scheduleBankEvent(event, label, amount, category, title, text, direction)
                }
                return
            }
            scheduleBankEvent(event, label, amount, category, title, text, direction)
            return
        }

        showSingle(label, amount, category, title, text, direction, null)
    }

    private fun scheduleBankEvent(
        event: TransferDetector.Event,
        label: String,
        amount: Long?,
        category: String?,
        title: String,
        text: String,
        direction: PaymentDetector.Direction
    ) {
        val runnable = Runnable {
            pendingShows.remove(event)
            if (!event.acted) {
                val accounts = AppState.accounts.value.ifEmpty {
                    AppState.repo?.getAccounts() ?: emptyList()
                }
                val account = findAccountForPackage(accounts, event.pkg)
                if (direction == PaymentDetector.Direction.INCOME && account != null) {
                    showIncomeGuess(event, account, label, amount, category, title, text)
                } else {
                    showSingle(label, amount, category, title, text, direction, event)
                }
            } else {
                pendingNotifIds.remove(event)?.let {
                    getSystemService(NotificationManager::class.java).cancel(it)
                }
            }
        }
        pendingShows[event] = runnable
        mainHandler.postDelayed(runnable, SINGLE_DELAY_MS)
    }

    private fun showIncomeGuess(
        event: TransferDetector.Event,
        account: Account,
        label: String,
        amount: Long?,
        category: String?,
        title: String,
        text: String
    ) {
        val notifId = notificationIds.incrementAndGet()
        val shown = OverlayController.showIncomeGuess(
            context = this,
            appLabel = account.name,
            amountCents = amount,
            onTransfer = {
                TransferDetector.instance.markActed(event)
                getSystemService(NotificationManager::class.java).cancel(notifId)
                openTransferScreen(account, amount ?: 0L)
            },
            onIncome = {
                TransferDetector.instance.markActed(event)
                getSystemService(NotificationManager::class.java).cancel(notifId)
                openRecordScreen(label, amount, category, title, text, TxType.INCOME, -1)
            },
            onIgnore = {
                getSystemService(NotificationManager::class.java).cancel(notifId)
            }
        )
        if (!shown) {
            showSingle(label, amount, category, title, text, PaymentDetector.Direction.INCOME, event)
            return
        }
        postFallbackNotification(notifId, label, amount, category, title, text, TxType.INCOME)
    }

    private fun showUnknownGuess(account: Account, label: String, amount: Long?) {
        val notifId = notificationIds.incrementAndGet()
        val shown = OverlayController.showUnknownGuess(
            context = this,
            appLabel = account.name,
            amountCents = amount,
            onTransfer = {
                getSystemService(NotificationManager::class.java).cancel(notifId)
                openTransferScreen(null, amount ?: 0L)
            },
            onExpense = {
                getSystemService(NotificationManager::class.java).cancel(notifId)
                openRecordScreen(label, amount, null, "", "", TxType.EXPENSE, -1)
            },
            onIncome = {
                getSystemService(NotificationManager::class.java).cancel(notifId)
                openRecordScreen(label, amount, null, "", "", TxType.INCOME, -1)
            },
            onIgnore = {
                getSystemService(NotificationManager::class.java).cancel(notifId)
            }
        )
        if (!shown) {
            showSingle(label, amount, null, "", "", null, null)
            return
        }
        postFallbackNotification(notifId, label, amount, null, "", "", null)
    }

    private fun openTransferScreen(toAccount: Account?, amount: Long) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_NAV, MainActivity.NAV_TRANSFER)
            putExtra(MainActivity.EXTRA_AMOUNT, amount)
            if (toAccount != null) {
                putExtra(MainActivity.EXTRA_TO_ID, toAccount.id)
            }
        }
        startActivity(intent)
    }

    private fun showSingle(
        label: String,
        amount: Long?,
        category: String?,
        title: String,
        text: String,
        direction: PaymentDetector.Direction?,
        event: TransferDetector.Event?
    ) {
        val type = direction?.let {
            if (it == PaymentDetector.Direction.INCOME) TxType.INCOME else TxType.EXPENSE
        }
        val notifId = notificationIds.incrementAndGet()
        event?.let { pendingNotifIds[it] = notifId }
        OverlayController.show(
            context = this,
            appLabel = label,
            amountCents = amount,
            onRecord = {
                event?.let { TransferDetector.instance.markActed(it) }
                openRecordScreen(label, amount, category, title, text, type, notifId)
            },
            onIgnore = { getSystemService(NotificationManager::class.java).cancel(notifId) }
        )
        postFallbackNotification(notifId, label, amount, category, title, text, type)
    }

    private fun handleTransferPair(pair: TransferDetector.Pair) {
        pendingShows.remove(pair.from)?.let { mainHandler.removeCallbacks(it) }
        pendingNotifIds.remove(pair.from)?.let {
            getSystemService(NotificationManager::class.java).cancel(it)
        }
        OverlayController.remove()

        val accounts = AppState.accounts.value.ifEmpty {
            AppState.repo?.getAccounts() ?: emptyList()
        }
        val fromAccount = findAccountForPackage(accounts, pair.from.pkg)
        val toAccount = findAccountForPackage(accounts, pair.to.pkg)

        if (fromAccount == null || toAccount == null || fromAccount.id == toAccount.id) {
            Log.i(
                "Liuguang",
                "transfer account match failed from=${pair.from.pkg}->$fromAccount " +
                    "to=${pair.to.pkg}->$toAccount accounts=${accounts.joinToString { it.name }}"
            )
            postSeparateNotifications(pair)
            return
        }

        val amount = pair.from.amountCents
        val shown = OverlayController.showTransfer(
            context = this,
            fromLabel = fromAccount.name,
            toLabel = toAccount.name,
            amountCents = amount,
            onMerge = { autoRecordTransfer(fromAccount, toAccount, amount, pair) },
            onSeparate = { postSeparateNotifications(pair) },
            onIgnore = {}
        )
        Log.i("Liuguang", "transfer overlay shown=$shown from=${fromAccount.name} to=${toAccount.name}")
        if (!shown) {
            postSeparateNotifications(pair)
        }
    }

    private fun autoRecordTransfer(
        fromAccount: Account,
        toAccount: Account,
        amount: Long,
        pair: TransferDetector.Pair
    ) {
        AppState.insertTransfer(
            fromId = fromAccount.id,
            toId = toAccount.id,
            amountCents = amount,
            feeCents = 0,
            timestamp = System.currentTimeMillis(),
            source = "transfer:${pair.from.pkg}->${pair.to.pkg}"
        ) {
            postTransferConfirmation(fromAccount.name, toAccount.name, amount)
        }
    }

    private fun postSeparateNotifications(pair: TransferDetector.Pair) {
        val outId = notificationIds.incrementAndGet()
        postFallbackNotification(outId, pair.from.label, pair.from.amountCents, null, "", "", TxType.EXPENSE, 30 * 60_000L)
        val inId = notificationIds.incrementAndGet()
        postFallbackNotification(inId, pair.to.label, pair.to.amountCents, null, "", "", TxType.INCOME, 30 * 60_000L)
        // 直接打开“转出”记账页，给用户立即可见的反馈
        openRecordScreen(pair.from.label, pair.from.amountCents, null, "", "", TxType.EXPENSE, -1)
        Toast.makeText(this, "请先记这笔转出，再点通知栏里的提醒记转入", Toast.LENGTH_LONG).show()
    }

    private fun postTransferConfirmation(fromName: String, toName: String, amount: Long) {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val id = notificationIds.incrementAndGet()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_NAV, MainActivity.NAV_HISTORY)
        }
        val pendingIntent = PendingIntent.getActivity(
            this, id, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val built = Notification.Builder(this, LedgerApp.CHANNEL_PAYMENT)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle("已自动记为资金调度")
            .setContentText("$fromName → $toName · ¥${yuanText(amount)}")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setTimeoutAfter(60_000)
            .build()
        getSystemService(NotificationManager::class.java).notify(id, built)
    }

    private fun openRecordScreen(
        label: String,
        amount: Long?,
        category: String?,
        title: String,
        text: String,
        type: TxType?,
        notifId: Int
    ) {
        if (notifId > 0) {
            getSystemService(NotificationManager::class.java).cancel(notifId)
        }
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_AMOUNT, amount ?: 0L)
            putExtra(MainActivity.EXTRA_SOURCE, label)
            putExtra(MainActivity.EXTRA_CATEGORY, category)
            putExtra(MainActivity.EXTRA_TEXT, "$title $text".trim())
            type?.let { putExtra(MainActivity.EXTRA_TYPE, it.name) }
        }
        startActivity(intent)
    }

    private fun postFallbackNotification(
        notifId: Int,
        label: String,
        amount: Long?,
        category: String?,
        title: String,
        text: String,
        type: TxType?,
        timeoutMs: Long = 60_000L
    ) {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_AMOUNT, amount ?: 0L)
            putExtra(MainActivity.EXTRA_SOURCE, label)
            putExtra(MainActivity.EXTRA_CATEGORY, category)
            putExtra(MainActivity.EXTRA_TEXT, "$title $text".trim())
            type?.let { putExtra(MainActivity.EXTRA_TYPE, it.name) }
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            notifId,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val built = Notification.Builder(this, LedgerApp.CHANNEL_PAYMENT)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle("检测到一笔付款")
            .setContentText(
                amount?.let { "$label · ¥${yuanText(it)}，点击记账" } ?: "$label 有一笔付款，点击记账"
            )
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setTimeoutAfter(timeoutMs)
            .build()
        getSystemService(NotificationManager::class.java).notify(notifId, built)
    }

    private fun findAccountForPackage(accounts: List<Account>, pkg: String): Account? {
        val key = when {
            pkg == "cmb.pb" -> "招商"
            pkg.contains("chinamworld") || pkg.contains("bocmb") -> "中国银行"
            pkg.contains("unionpay") -> "云闪付"
            else -> null
        }
        return accounts.firstOrNull { key != null && it.name.contains(key) }
    }
}
