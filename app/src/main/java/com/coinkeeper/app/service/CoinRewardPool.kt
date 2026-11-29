package com.coinkeeper.app.service

import android.app.PendingIntent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

data class RewardNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val channelId: String,
    val title: String,
    val content: String,
    val timestamp: Long,
    val pendingIntent: PendingIntent?
)

object CoinRewardPool {
    private val _rewards = MutableStateFlow<List<RewardNotification>>(emptyList())
    val rewards: StateFlow<List<RewardNotification>> = _rewards.asStateFlow()

    private val archivedIntentCache = ConcurrentHashMap<String, PendingIntent>()

    fun cacheArchivedIntent(key: String, intent: PendingIntent?) {
        if (key.isNotBlank() && intent != null) {
            archivedIntentCache[key] = intent
        }
    }

    fun getArchivedIntent(key: String): PendingIntent? = archivedIntentCache[key]

    fun add(item: RewardNotification) {
        val startOfDay = getStartOfTodayMillis()
        val current = _rewards.value.filter { it.timestamp >= startOfDay && it.key != item.key }
        _rewards.value = listOf(item) + current
    }

    fun remove(key: String) {
        _rewards.value = _rewards.value.filterNot { it.key == key }
    }

    fun pruneOld() {
        val startOfDay = getStartOfTodayMillis()
        _rewards.value = _rewards.value.filter { it.timestamp >= startOfDay }
    }

    fun getStartOfTodayMillis(): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
