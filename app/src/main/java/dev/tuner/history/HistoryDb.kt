package dev.tuner.history

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Entry(val id: Long, val pkg: String, val title: String, val text: String, val time: Long)

data class AppCount(val pkg: String, val count: Int)

/** Saved notifications. Everything stays in this file on the phone. */
class HistoryDb private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "history.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE entries (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                pkg TEXT NOT NULL, title TEXT NOT NULL, text TEXT NOT NULL, time INTEGER NOT NULL,
                UNIQUE (pkg, title, text, time) ON CONFLICT IGNORE)""",
        )
        db.execSQL("CREATE INDEX entries_time ON entries (time)")
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        if (old < 2) {
            // Version 1 kept WhatsApp's "(2 messages)" in chat names; tidy those up.
            db.rawQuery("SELECT DISTINCT title FROM entries WHERE title LIKE '%message%)'", null).use { c ->
                while (c.moveToNext()) {
                    val t = c.getString(0)
                    val clean = HistoryListener.cleanTitle(t)
                    if (clean != t) db.execSQL("UPDATE OR IGNORE entries SET title = ? WHERE title = ?", arrayOf(clean, t))
                }
            }
        }
    }

    /** Bumped on every change so open screens know to reload. */
    private val _changes = MutableStateFlow(0L)
    val changes: StateFlow<Long> = _changes.asStateFlow()

    fun add(entries: List<Entry>) {
        if (entries.isEmpty()) return
        var added = 0
        writableDatabase.run {
            beginTransaction()
            try {
                for (e in entries) {
                    val row = insert("entries", null, ContentValues().apply {
                        put("pkg", e.pkg); put("title", e.title); put("text", e.text); put("time", e.time)
                    })
                    if (row != -1L) added++
                }
                setTransactionSuccessful()
            } finally {
                endTransaction()
            }
        }
        if (added > 0) _changes.value++
    }

    fun query(search: String, pkg: String?, limit: Int = 600): List<Entry> {
        val where = buildList {
            if (pkg != null) add("pkg = ?")
            if (search.isNotBlank()) add("(title LIKE ? OR text LIKE ?)")
        }.joinToString(" AND ").ifEmpty { null }
        val like = "%${search.trim()}%"
        val args = buildList {
            if (pkg != null) add(pkg)
            if (search.isNotBlank()) { add(like); add(like) }
        }.toTypedArray()
        return readableDatabase.query("entries", null, where, args, null, null, "time DESC", "$limit").use { c ->
            buildList {
                while (c.moveToNext()) add(Entry(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4)))
            }
        }
    }

    fun apps(): List<AppCount> =
        readableDatabase.rawQuery("SELECT pkg, COUNT(*) FROM entries GROUP BY pkg ORDER BY MAX(time) DESC", null).use { c ->
            buildList { while (c.moveToNext()) add(AppCount(c.getString(0), c.getInt(1))) }
        }

    /** One conversation (or one app's notifications with the same title), oldest first. */
    fun thread(pkg: String, title: String): List<Entry> =
        readableDatabase.query("entries", null, "pkg = ? AND title = ?", arrayOf(pkg, title), null, null, "time ASC", "1000").use { c ->
            buildList { while (c.moveToNext()) add(Entry(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4))) }
        }

    fun deleteThread(pkg: String, title: String) {
        writableDatabase.delete("entries", "pkg = ? AND title = ?", arrayOf(pkg, title))
        _changes.value++
    }

    fun deleteAll(ids: List<Long>) {
        if (ids.isEmpty()) return
        writableDatabase.delete("entries", "id IN (${ids.joinToString(",")})", null)
        _changes.value++
    }

    fun countSince(time: Long): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM entries WHERE time >= ?", arrayOf("$time")).use { it.moveToFirst(); it.getInt(0) }

    fun countFor(pkg: String): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM entries WHERE pkg = ?", arrayOf(pkg)).use { it.moveToFirst(); it.getInt(0) }

    fun count(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM entries", null).use { it.moveToFirst(); it.getInt(0) }

    fun delete(id: Long) {
        writableDatabase.delete("entries", "id = ?", arrayOf("$id"))
        _changes.value++
    }

    fun clear(pkg: String? = null) {
        if (pkg == null) writableDatabase.delete("entries", null, null)
        else writableDatabase.delete("entries", "pkg = ?", arrayOf(pkg))
        _changes.value++
    }

    fun prune(days: Int) {
        val cutoff = System.currentTimeMillis() - days * 86_400_000L
        if (writableDatabase.delete("entries", "time < ?", arrayOf("$cutoff")) > 0) _changes.value++
    }

    companion object {
        @Volatile private var db: HistoryDb? = null
        fun get(context: Context) = db ?: synchronized(this) { db ?: HistoryDb(context).also { db = it } }
    }
}
