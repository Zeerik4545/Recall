package dev.tuner.history

import android.app.Notification
import android.app.Person
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dev.tuner.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Saves each notification as it arrives. Chat apps get one entry per message, so a message the
 * sender deletes later is still here.
 */
class HistoryListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var db: HistoryDb
    private var lastPrune = 0L

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        db = HistoryDb.get(this)
    }

    override fun onListenerConnected() {
        _connected.value = true
        prune()
    }

    override fun onListenerDisconnected() {
        _connected.value = false
    }

    override fun onDestroy() {
        _connected.value = false
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val settings = Prefs.settings.value
        if (!settings.historySaving || !settings.savesFrom(sbn.packageName)) return
        val n = sbn.notification
        // Media players, downloads, navigation and "app is running" notices aren't worth keeping.
        if (n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE or Notification.FLAG_GROUP_SUMMARY) != 0) return
        if (n.category == Notification.CATEGORY_PROGRESS || n.category == Notification.CATEGORY_TRANSPORT) return

        if (settings.historySkipSilent && isSilent(sbn)) return

        val entries = read(sbn.packageName, n)
        if (entries.isEmpty()) return
        scope.launch {
            db.add(entries)
            prune()
        }
    }

    private fun isSilent(sbn: StatusBarNotification): Boolean {
        val ranking = Ranking()
        if (!currentRanking.getRanking(sbn.key, ranking)) return false
        return ranking.importance <= android.app.NotificationManager.IMPORTANCE_LOW
    }

    private fun prune() {
        val now = System.currentTimeMillis()
        if (now - lastPrune < 6 * 3_600_000L) return
        lastPrune = now
        scope.launch { db.prune(Prefs.settings.value.historyDays) }
    }

    @Suppress("DEPRECATION")
    private fun read(pkg: String, n: Notification): List<Entry> {
        val x = n.extras
        val rawTitle = x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            ?: x.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()
            ?: x.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: ""
        val title = cleanTitle(rawTitle)

        val messages = x.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (!messages.isNullOrEmpty()) {
            val group = x.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION)
            return messages.mapNotNull { (it as? Bundle)?.let { b -> message(pkg, title, group, b) } }
        }

        val text = (x.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: x.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return emptyList()
        val time = n.`when`.takeIf { it > 0 } ?: System.currentTimeMillis()
        return listOf(Entry(0, pkg, title.trim(), text.trim(), time))
    }

    @Suppress("DEPRECATION")
    private fun message(pkg: String, title: String, group: Boolean, b: Bundle): Entry? {
        val text = b.getCharSequence("text")?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return null
        val time = b.getLong("time").takeIf { it > 0 } ?: System.currentTimeMillis()
        val sender = (b.getParcelable<Parcelable>("sender_person") as? Person)?.name?.toString()
            ?: b.getCharSequence("sender")?.toString()
        // In a group chat, say who wrote it; in a one-to-one chat the title already does.
        val body = if (group && !sender.isNullOrBlank()) "$sender: $text" else text
        val heading = title.ifBlank { sender.orEmpty() }
        return Entry(0, pkg, heading, body, time)
    }

    companion object {
        private val countSuffix = Regex("""\s*[(（]\d+\s+(new\s+)?messages?[)）]\s*$""", RegexOption.IGNORE_CASE)

        /** WhatsApp and others append "(3 messages)" to chat names; drop it so a chat keeps one name. */
        fun cleanTitle(title: String) = title.replace(countSuffix, "").trim()

        private val _connected = MutableStateFlow(false)
        val connected: StateFlow<Boolean> = _connected.asStateFlow()
    }
}
