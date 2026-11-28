package com.coinkeeper.app.service

import android.app.PendingIntent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RewardNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val content: String,
    val timestamp: Long,
    val pendingIntent: PendingIntent?
)

object CoinRewardPool {
    private val _rewards = MutableStateFlow<List<RewardNotification>>(emptyList())
    val rewards: StateFlow<List<RewardNotification>> = _rewards.asStateFlow()

    fun add(item: RewardNotification) {
        val current = _rewards.value.filterNot { it.key == item.key }
        _rewards.value = listOf(item) + current
    }

    fun remove(key: String) {
        _rewards.value = _rewards.value.filterNot { it.key == key }
    }
}
