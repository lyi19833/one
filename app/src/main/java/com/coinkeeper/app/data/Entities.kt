package com.coinkeeper.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "managed_apps")
data class ManagedApp(
    @PrimaryKey val packageName: String,
    val appName: String,
    val exchangeRate: Int = 33000,
    val filterKeywords: String = "金币|红包|到账提醒|现金|宝箱|领钱|提现",
    val blockOthers: Boolean = true,
    val withdrawThreshold: Double = 15.0,
    val welfareTabText: String = "领现金",
    val accentColorHex: String = "#0D9488",
    val iconCategory: String = "COIN"
)

@Entity(tableName = "daily_tasks")
data class DailyTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val taskName: String,
    val type: String, // "CHECKIN" or "DURATION"
    val targetMinutes: Int = 0
)

@Entity(tableName = "task_logs")
data class TaskLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val taskId: Long,
    val completed: Boolean = false,
    val actualMinutes: Int = 0,
    val completedAt: Long = 0L
)

@Entity(tableName = "archived_notifications")
data class ArchivedNotification(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val notifKey: String = "",
    val packageName: String,
    val appName: String,
    val channelId: String = "",
    val title: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "keyword_rules")
data class KeywordRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val channelId: String = "",
    val keyword: String,
    val actionType: String = "KEEP_IN_SYSTEM",
    val hitCount: Int = 1,
    val isBlocked: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mute_icon_rules")
data class MuteIconRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val activityName: String = "",
    val viewIdResName: String = "",
    val contentDesc: String = "",
    val xRatio: Float = 0f,
    val yRatio: Float = 0f,
    val learnCount: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "balance_snapshots")
data class BalanceSnapshot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val packageName: String,
    val appName: String,
    val coins: Int,
    val cash: Double,
    val totalRmb: Double,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "withdraw_records")
data class WithdrawRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val packageName: String,
    val appName: String,
    val amount: Double,
    val timestamp: Long = System.currentTimeMillis()
)
