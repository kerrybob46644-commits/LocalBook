package com.liuguang.ledger

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class LedgerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_PAYMENT,
                    getString(R.string.payment_channel),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = getString(R.string.payment_channel_desc)
                }
            )
        }
    }

    companion object {
        const val CHANNEL_PAYMENT = "payment_reminder"
    }
}
