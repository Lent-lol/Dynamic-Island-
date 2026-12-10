package com.akira.island.service

import android.app.Notification
import android.app.NotificationManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Какие уведомления сейчас висят, чтобы показывать их значки в острове — вместо значков в строке состояния.
 * Берём то, что система показала бы там: не постоянные, не звонки и плеер, не итоговые карточки групп
 * и не тихие (важность ниже обычной). Одно приложение — один значок, свежие первыми.
 */
object ActiveNotificationIcons {
    class Entry(val key: String, val pkg: String, val icon: ImageBitmap?, val time: Long)

    private val lock = Any()
    private val byKey = LinkedHashMap<String, Entry>()
    private val iconCache = HashMap<String, ImageBitmap>()
    private val flow = MutableStateFlow<List<Entry>>(emptyList())

    val entries: StateFlow<List<Entry>> = flow

    fun onPosted(listener: NotificationListenerService, sbn: StatusBarNotification) {
        synchronized(lock) {
            if (accepts(listener, sbn)) byKey[sbn.key] = entryOf(listener, sbn) else byKey.remove(sbn.key)
            publish()
        }
    }

    fun onRemoved(key: String) {
        synchronized(lock) {
            if (byKey.remove(key) != null) publish()
        }
    }

    /** Служба уведомлений подключилась: собираем всё, что уже висит. */
    fun rescan(listener: NotificationListenerService) {
        val active = runCatching { listener.activeNotifications }.getOrNull() ?: return
        synchronized(lock) {
            byKey.clear()
            active.forEach { sbn -> if (accepts(listener, sbn)) byKey[sbn.key] = entryOf(listener, sbn) }
            publish()
        }
    }

    fun clear() {
        synchronized(lock) {
            byKey.clear()
            publish()
        }
    }

    private fun publish() {
        flow.value = byKey.values.sortedByDescending { it.time }.distinctBy { it.pkg }
    }

    private fun entryOf(listener: NotificationListenerService, sbn: StatusBarNotification) =
        Entry(sbn.key, sbn.packageName, loadIcon(listener, sbn), sbn.postTime)

    private fun accepts(listener: NotificationListenerService, sbn: StatusBarNotification): Boolean {
        if (sbn.packageName == listener.packageName) return false
        val n = sbn.notification ?: return false
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return false
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return false
        if (n.category == Notification.CATEGORY_TRANSPORT ||
            n.category == Notification.CATEGORY_CALL ||
            n.category == Notification.CATEGORY_PROGRESS
        ) return false
        val importance = runCatching {
            val ranking = NotificationListenerService.Ranking()
            if (listener.currentRanking.getRanking(sbn.key, ranking)) ranking.importance
            else NotificationManager.IMPORTANCE_DEFAULT
        }.getOrDefault(NotificationManager.IMPORTANCE_DEFAULT)
        return importance >= NotificationManager.IMPORTANCE_DEFAULT
    }

    /** Маленький значок уведомления — одноцветный силуэт; перекрашивается в белый при рисовании. */
    private fun loadIcon(listener: NotificationListenerService, sbn: StatusBarNotification): ImageBitmap? {
        iconCache[sbn.packageName]?.let { return it }
        val bitmap = runCatching {
            sbn.notification.smallIcon?.loadDrawable(listener)?.toBitmap(48, 48)?.asImageBitmap()
        }.getOrNull()
        if (bitmap != null) iconCache[sbn.packageName] = bitmap
        return bitmap
    }
}
