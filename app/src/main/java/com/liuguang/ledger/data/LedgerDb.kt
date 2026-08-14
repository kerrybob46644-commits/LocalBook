package com.liuguang.ledger.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class LedgerDb(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "liuguang.db", null, 5) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE accounts(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                type TEXT NOT NULL,
                balance_cents INTEGER NOT NULL DEFAULT 0,
                order_index INTEGER NOT NULL DEFAULT 0
            )"""
        )
        db.execSQL(
            """CREATE TABLE categories(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                emoji TEXT NOT NULL,
                type TEXT NOT NULL,
                builtin INTEGER NOT NULL DEFAULT 0
            )"""
        )
        db.execSQL(
            """CREATE TABLE transactions(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                type TEXT NOT NULL,
                amount_cents INTEGER NOT NULL,
                account_id INTEGER,
                account_name TEXT NOT NULL,
                to_account_id INTEGER,
                to_account_name TEXT NOT NULL DEFAULT '',
                fee_cents INTEGER NOT NULL DEFAULT 0,
                clear_out INTEGER NOT NULL DEFAULT 0,
                from_balance_before INTEGER,
                category TEXT NOT NULL,
                category_emoji TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                timestamp INTEGER NOT NULL,
                source TEXT NOT NULL DEFAULT 'manual'
            )"""
        )
        seed(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN to_account_id INTEGER")
            db.execSQL("ALTER TABLE transactions ADD COLUMN to_account_name TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN fee_cents INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN clear_out INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE transactions ADD COLUMN from_balance_before INTEGER")
        }
        if (oldVersion < 5) {
            db.execSQL("UPDATE transactions SET category = '资金调度' WHERE type = 'TRANSFER'")
        }
    }

    private fun seed(db: SQLiteDatabase) {
        db.insert(
            "accounts", null,
            ContentValues().apply {
                put("name", "微信钱包")
                put("type", AccountType.WECHAT.name)
                put("balance_cents", 0)
                put("order_index", 1)
            }
        )

        val builtins = listOf(
            listOf("餐饮外卖", "🍜", TxType.EXPENSE.name),
            listOf("日用百货", "🛒", TxType.EXPENSE.name),
            listOf("交通出行", "🚕", TxType.EXPENSE.name),
            listOf("游戏娱乐", "🎮", TxType.EXPENSE.name),
            listOf("数码购物", "📱", TxType.EXPENSE.name),
            listOf("服饰鞋包", "👗", TxType.EXPENSE.name),
            listOf("水电燃气", "💡", TxType.EXPENSE.name),
            listOf("话费网费", "📶", TxType.EXPENSE.name),
            listOf("医疗健康", "🏥", TxType.EXPENSE.name),
            listOf("学习教育", "📚", TxType.EXPENSE.name),
            listOf("人情往来", "🎁", TxType.EXPENSE.name),
            listOf("其他支出", "✨", TxType.EXPENSE.name),
            listOf("工资收入", "💰", TxType.INCOME.name),
            listOf("奖金红包", "🧧", TxType.INCOME.name),
            listOf("理财收益", "📈", TxType.INCOME.name),
            listOf("报销退款", "↩️", TxType.INCOME.name),
            listOf("其他收入", "✨", TxType.INCOME.name)
        )
        for (b in builtins) {
            db.insert(
                "categories", null,
                ContentValues().apply {
                    put("name", b[0])
                    put("emoji", b[1])
                    put("type", b[2])
                    put("builtin", 1)
                }
            )
        }
    }
}
