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
    val welfareTabText: String = "领现金"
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
    val packageName: String,
    val appName: String,
    val title: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "notification_samples")
data class NotificationSample(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val title: String,
    val content: String,
    val isUseful: Boolean,
    val timestamp: Long = System.currentTimeMillis()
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
