package com.cangjie.practice.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.execSQL

/**
 * 薄薄一層包住 androidx.sqlite，令 Android 同桌面行同一套查詢碼
 * （Android 用系統 SQLite，桌面用捆綁嗰個，見 platform）。
 *
 * 兩件事要留意：
 *  1. [SQLiteConnection] **唔係** thread-safe（以前個 SQLiteDatabase 係），
 *     而作答紀錄喺背景線寫、進度頁同時喺度讀，所以每個操作都攞住同一把鎖。
 *     Kotlin 個 synchronized 係可重入嘅，所以 [transaction] 入面再查嘢冇問題。
 *  2. 讀值嘅 index 由 0 起計，bind 由 1 起計 —— 同以前 Cursor 一樣，抄過嚟唔使改。
 */
class Db(private val conn: SQLiteConnection) {
    private val lock = Any()

    /** 一行結果。 */
    class Row(private val st: SQLiteStatement) {
        fun int(i: Int): Int = st.getLong(i).toInt()
        fun long(i: Int): Long = st.getLong(i)

        /** NULL 當空字串 —— 碼表入面啲釋義、讀音欄位可以係 NULL。 */
        fun str(i: Int): String = if (st.isNull(i)) "" else st.getText(i)
    }

    private fun SQLiteStatement.bindAll(args: Array<out Any?>) {
        args.forEachIndexed { i, a ->
            val n = i + 1
            when (a) {
                null -> bindNull(n)
                is Int -> bindLong(n, a.toLong())
                is Long -> bindLong(n, a)
                is Boolean -> bindLong(n, if (a) 1L else 0L)
                is String -> bindText(n, a)
                else -> bindText(n, a.toString())
            }
        }
    }

    fun <T> rows(sql: String, vararg args: Any?, map: (Row) -> T): List<T> = synchronized(lock) {
        conn.prepare(sql).use { st ->
            st.bindAll(args)
            val out = ArrayList<T>()
            val row = Row(st)
            while (st.step()) out.add(map(row))
            out
        }
    }

    fun <T> first(sql: String, vararg args: Any?, map: (Row) -> T): T? = synchronized(lock) {
        conn.prepare(sql).use { st ->
            st.bindAll(args)
            if (st.step()) map(Row(st)) else null
        }
    }

    fun int(sql: String, vararg args: Any?): Int = first(sql, *args) { it.int(0) } ?: 0

    fun exec(sql: String, vararg args: Any?): Unit = synchronized(lock) {
        conn.prepare(sql).use { st ->
            st.bindAll(args)
            st.step()
        }
    }

    fun <T> transaction(block: () -> T): T = synchronized(lock) {
        conn.execSQL("BEGIN")
        try {
            val r = block()
            conn.execSQL("COMMIT")
            r
        } catch (t: Throwable) {
            try {
                conn.execSQL("ROLLBACK")
            } catch (rollbackError: Throwable) {
                t.addSuppressed(rollbackError)
            }
            throw t
        }
    }
}
