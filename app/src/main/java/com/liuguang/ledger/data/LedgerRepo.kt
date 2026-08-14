package com.liuguang.ledger.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import org.json.JSONArray
import org.json.JSONObject

class LedgerRepo(context: Context) {
    private val db = LedgerDb(context)

    fun getAccounts(): List<Account> =
        db.readableDatabase.rawQuery("SELECT * FROM accounts ORDER BY order_index, id", null).use { c ->
            buildList { while (c.moveToNext()) add(mapAccount(c)) }
        }

    fun getAccount(id: Long): Account? =
        db.readableDatabase.rawQuery("SELECT * FROM accounts WHERE id = ?", arrayOf(id.toString())).use { c ->
            if (c.moveToFirst()) mapAccount(c) else null
        }

    fun upsertAccount(id: Long?, name: String, type: AccountType, balanceCents: Long) {
        val values = ContentValues().apply {
            put("name", name)
            put("type", type.name)
            put("balance_cents", balanceCents)
        }
        val w = db.writableDatabase
        if (id == null) {
            w.rawQuery("SELECT COALESCE(MAX(order_index), 0) FROM accounts", null).use { c ->
                c.moveToFirst()
                values.put("order_index", c.getInt(0) + 1)
            }
            w.insert("accounts", null, values)
        } else {
            w.update("accounts", values, "id = ?", arrayOf(id.toString()))
        }
    }

    fun deleteAccount(id: Long) {
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            w.execSQL("UPDATE transactions SET account_id = NULL WHERE account_id = ?", arrayOf(id))
            w.delete("accounts", "id = ?", arrayOf(id.toString()))
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }

    fun getAllCategories(): List<Category> =
        db.readableDatabase.rawQuery("SELECT * FROM categories ORDER BY builtin DESC, id", null).use { c ->
            buildList { while (c.moveToNext()) add(mapCategory(c)) }
        }

    fun addCategory(name: String, emoji: String, type: TxType) {
        db.writableDatabase.insert(
            "categories", null,
            ContentValues().apply {
                put("name", name)
                put("emoji", emoji)
                put("type", type.name)
                put("builtin", 0)
            }
        )
    }

    fun getTransactions(limit: Int): List<Transaction> =
        db.readableDatabase.rawQuery(
            "SELECT * FROM transactions ORDER BY timestamp DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            buildList { while (c.moveToNext()) add(mapTransaction(c)) }
        }

    fun getTransactionsBetween(from: Long, to: Long): List<Transaction> =
        db.readableDatabase.rawQuery(
            "SELECT * FROM transactions WHERE timestamp >= ? AND timestamp < ? ORDER BY timestamp DESC",
            arrayOf(from.toString(), to.toString())
        ).use { c ->
            buildList { while (c.moveToNext()) add(mapTransaction(c)) }
        }

    fun getTransaction(id: Long): Transaction? =
        db.readableDatabase.rawQuery(
            "SELECT * FROM transactions WHERE id = ?",
            arrayOf(id.toString())
        ).use { c ->
            if (c.moveToFirst()) mapTransaction(c) else null
        }

    fun insertTransaction(
        type: TxType,
        amountCents: Long,
        accountId: Long,
        category: Category,
        note: String,
        timestamp: Long,
        source: String
    ) {
        val w = db.writableDatabase
        val accountName = getAccount(accountId)?.name ?: ""
        w.beginTransaction()
        try {
            applyBalance(w, accountId, if (type == TxType.EXPENSE) -amountCents else amountCents)
            w.insert(
                "transactions", null,
                ContentValues().apply {
                    put("type", type.name)
                    put("amount_cents", amountCents)
                    put("account_id", accountId)
                    put("account_name", accountName)
                    put("category", category.name)
                    put("category_emoji", category.emoji)
                    put("note", note)
                    put("timestamp", timestamp)
                    put("source", source)
                }
            )
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }

    fun insertTransfer(
        fromId: Long,
        toId: Long,
        amountCents: Long,
        feeCents: Long,
        timestamp: Long,
        source: String,
        clearOut: Boolean = false
    ) {
        val w = db.writableDatabase
        val fromName = getAccount(fromId)?.name ?: ""
        val toName = getAccount(toId)?.name ?: ""
        val fromBalanceBefore = getAccount(fromId)?.balanceCents ?: 0L
        w.beginTransaction()
        try {
            if (clearOut) {
                w.execSQL("UPDATE accounts SET balance_cents = 0 WHERE id = ?", arrayOf(fromId))
            } else {
                w.execSQL(
                    "UPDATE accounts SET balance_cents = balance_cents - ? WHERE id = ?",
                    arrayOf(amountCents + feeCents, fromId)
                )
            }
            w.execSQL(
                "UPDATE accounts SET balance_cents = balance_cents + ? WHERE id = ?",
                arrayOf(amountCents, toId)
            )
            w.insert(
                "transactions", null,
                ContentValues().apply {
                    put("type", TxType.TRANSFER.name)
                    put("amount_cents", amountCents)
                    put("account_id", fromId)
                    put("account_name", fromName)
                    put("to_account_id", toId)
                    put("to_account_name", toName)
                    put("fee_cents", feeCents)
                    put("clear_out", if (clearOut) 1 else 0)
                    put("from_balance_before", if (clearOut) fromBalanceBefore else null)
                    put("category", "资金调度")
                    put("category_emoji", "🔁")
                    put("note", "")
                    put("timestamp", timestamp)
                    put("source", source)
                }
            )
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }

    fun updateTransaction(
        id: Long,
        type: TxType,
        amountCents: Long,
        accountId: Long,
        category: Category,
        note: String,
        timestamp: Long
    ) {
        val old = getTransaction(id) ?: return
        if (old.type == TxType.TRANSFER) return
        val w = db.writableDatabase
        val accountName = getAccount(accountId)?.name ?: ""
        w.beginTransaction()
        try {
            if (old.accountId != null && old.accountId != accountId) {
                applyBalance(w, old.accountId, if (old.type == TxType.EXPENSE) old.amountCents else -old.amountCents)
            }
            val oldDelta = if (old.type == TxType.EXPENSE) -old.amountCents else old.amountCents
            val newDelta = if (type == TxType.EXPENSE) -amountCents else amountCents
            if (old.accountId == accountId) {
                applyBalance(w, accountId, newDelta - oldDelta)
            } else {
                applyBalance(w, accountId, newDelta)
            }
            w.update(
                "transactions",
                ContentValues().apply {
                    put("type", type.name)
                    put("amount_cents", amountCents)
                    put("account_id", accountId)
                    put("account_name", accountName)
                    put("category", category.name)
                    put("category_emoji", category.emoji)
                    put("note", note)
                    put("timestamp", timestamp)
                },
                "id = ?",
                arrayOf(id.toString())
            )
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }

    fun deleteTransaction(id: Long) {
        val old = getTransaction(id) ?: return
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            if (old.type == TxType.TRANSFER) {
                if (old.clearOut) {
                    old.accountId?.let {
                        w.execSQL(
                            "UPDATE accounts SET balance_cents = ? WHERE id = ?",
                            arrayOf(old.fromBalanceBefore ?: 0L, it)
                        )
                    }
                } else {
                    old.accountId?.let { applyBalance(w, it, old.amountCents + old.feeCents) }
                }
                old.toAccountId?.let { applyBalance(w, it, -old.amountCents) }
            } else if (old.accountId != null) {
                applyBalance(w, old.accountId, if (old.type == TxType.EXPENSE) old.amountCents else -old.amountCents)
            }
            w.delete("transactions", "id = ?", arrayOf(id.toString()))
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }

    private fun applyBalance(db: android.database.sqlite.SQLiteDatabase, accountId: Long, delta: Long) {
        db.execSQL("UPDATE accounts SET balance_cents = balance_cents + ? WHERE id = ?", arrayOf(delta, accountId))
    }

    fun exportJson(): String {
        val root = JSONObject()
        root.put("app", "本地记账 LocalBook")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put(
            "accounts",
            JSONArray().apply {
                getAccounts().forEach { a ->
                    put(
                        JSONObject().apply {
                            put("name", a.name)
                            put("type", a.type.name)
                            put("balanceCents", a.balanceCents)
                        }
                    )
                }
            }
        )
        root.put(
            "categories",
            JSONArray().apply {
                getAllCategories().forEach { c ->
                    put(
                        JSONObject().apply {
                            put("name", c.name)
                            put("emoji", c.emoji)
                            put("type", c.type.name)
                            put("builtin", c.builtin)
                        }
                    )
                }
            }
        )
        root.put(
            "transactions",
            JSONArray().apply {
                getTransactions(100000).forEach { t ->
                    put(
                        JSONObject().apply {
                            put("type", t.type.name)
                            put("amountCents", t.amountCents)
                            put("accountId", t.accountId ?: JSONObject.NULL)
                            put("accountName", t.accountName)
                            put("toAccountId", t.toAccountId ?: JSONObject.NULL)
                            put("toAccountName", t.toAccountName)
                            put("feeCents", t.feeCents)
                            put("category", t.category)
                            put("categoryEmoji", t.categoryEmoji)
                            put("note", t.note)
                            put("timestamp", t.timestamp)
                            put("source", t.source)
                        }
                    )
                }
            }
        )
        return root.toString(2)
    }

    fun exportCsv(): String {
        val sb = StringBuilder()
        sb.append("时间,类型,分类,账户,手续费(元),金额(元),备注,来源\n")
        getTransactions(100000).forEach { t ->
            val row = listOf(
                java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.CHINA).format(java.util.Date(t.timestamp)),
                t.type.label,
                t.category,
                if (t.type == TxType.TRANSFER) "${t.accountName} → ${t.toAccountName}" else t.accountName,
                com.liuguang.ledger.util.yuanText(t.feeCents),
                com.liuguang.ledger.util.yuanText(t.amountCents),
                t.note,
                t.source
            ).joinToString(",") { csvEscape(it) }
            sb.append(row).append('\n')
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            return '"' + value.replace("\"", "\"\"") + '"'
        }
        return value
    }

    private fun mapAccount(c: Cursor) = Account(
        id = c.getLong(c.getColumnIndexOrThrow("id")),
        name = c.getString(c.getColumnIndexOrThrow("name")),
        type = AccountType.from(c.getString(c.getColumnIndexOrThrow("type"))),
        balanceCents = c.getLong(c.getColumnIndexOrThrow("balance_cents")),
        orderIndex = c.getInt(c.getColumnIndexOrThrow("order_index"))
    )

    private fun mapCategory(c: Cursor) = Category(
        id = c.getLong(c.getColumnIndexOrThrow("id")),
        name = c.getString(c.getColumnIndexOrThrow("name")),
        emoji = c.getString(c.getColumnIndexOrThrow("emoji")),
        type = TxType.from(c.getString(c.getColumnIndexOrThrow("type"))),
        builtin = c.getInt(c.getColumnIndexOrThrow("builtin")) == 1
    )

    private fun mapTransaction(c: Cursor) = Transaction(
        id = c.getLong(c.getColumnIndexOrThrow("id")),
        type = TxType.from(c.getString(c.getColumnIndexOrThrow("type"))),
        amountCents = c.getLong(c.getColumnIndexOrThrow("amount_cents")),
        accountId = if (c.isNull(c.getColumnIndexOrThrow("account_id"))) null
        else c.getLong(c.getColumnIndexOrThrow("account_id")),
        accountName = c.getString(c.getColumnIndexOrThrow("account_name")),
        category = c.getString(c.getColumnIndexOrThrow("category")),
        categoryEmoji = c.getString(c.getColumnIndexOrThrow("category_emoji")),
        note = c.getString(c.getColumnIndexOrThrow("note")),
        timestamp = c.getLong(c.getColumnIndexOrThrow("timestamp")),
        source = c.getString(c.getColumnIndexOrThrow("source")),
        toAccountId = if (c.isNull(c.getColumnIndexOrThrow("to_account_id"))) null
        else c.getLong(c.getColumnIndexOrThrow("to_account_id")),
        toAccountName = c.getString(c.getColumnIndexOrThrow("to_account_name")),
        feeCents = c.getLong(c.getColumnIndexOrThrow("fee_cents")),
        clearOut = c.getInt(c.getColumnIndexOrThrow("clear_out")) == 1,
        fromBalanceBefore = if (c.isNull(c.getColumnIndexOrThrow("from_balance_before"))) null
        else c.getLong(c.getColumnIndexOrThrow("from_balance_before"))
    )
}
