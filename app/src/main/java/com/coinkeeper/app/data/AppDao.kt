package com.coinkeeper.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // Managed Apps
    @Query("SELECT * FROM managed_apps")
    fun getAllManagedApps(): Flow<List<ManagedApp>>

    @Query("SELECT * FROM managed_apps")
    suspend fun getAllManagedAppsSync(): List<ManagedApp>

    @Query("SELECT * FROM managed_apps WHERE packageName = :pkg LIMIT 1")
    suspend fun getManagedAppByPkg(pkg: String): ManagedApp?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApp(app: ManagedApp)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApps(apps: List<ManagedApp>)

    @Delete
    suspend fun deleteApp(app: ManagedApp)

    // Daily Tasks
    @Query("SELECT * FROM daily_tasks")
    fun getAllTasks(): Flow<List<DailyTask>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: DailyTask)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<DailyTask>)

    @Update
    suspend fun updateTask(task: DailyTask)

    @Query("DELETE FROM daily_tasks WHERE packageName = :pkg")
    suspend fun deleteTasksByPackage(pkg: String)

    // Task Logs
    @Query("SELECT * FROM task_logs WHERE date = :date")
    fun getTaskLogsByDate(date: String): Flow<List<TaskLog>>

    @Query("SELECT * FROM task_logs WHERE date = :date AND taskId = :taskId LIMIT 1")
    suspend fun getTaskLog(date: String, taskId: Long): TaskLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaskLog(log: TaskLog)

    // Archived Notifications (Today Only)
    @Query("SELECT * FROM archived_notifications WHERE timestamp >= :startOfDay ORDER BY timestamp DESC LIMIT 200")
    fun getTodayArchivedNotifications(startOfDay: Long): Flow<List<ArchivedNotification>>

    @Insert
    suspend fun insertArchivedNotification(item: ArchivedNotification)

    @Delete
    suspend fun deleteArchivedNotification(item: ArchivedNotification)

    @Query("DELETE FROM archived_notifications WHERE timestamp < :startOfDay")
    suspend fun pruneOldArchivedNotifications(startOfDay: Long)

    // Keyword Learning Rules (3-Hit Promotion)
    @Query("SELECT * FROM keyword_rules ORDER BY hitCount DESC, updatedAt DESC")
    fun getAllKeywordRules(): Flow<List<KeywordRule>>

    @Query("SELECT * FROM keyword_rules WHERE packageName = :pkg")
    suspend fun getRulesForPackageSync(pkg: String): List<KeywordRule>

    @Query("SELECT * FROM keyword_rules WHERE packageName = :pkg AND keyword = :keyword LIMIT 1")
    suspend fun findRuleSync(pkg: String, keyword: String): KeywordRule?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKeywordRule(rule: KeywordRule)

    @Delete
    suspend fun deleteKeywordRule(rule: KeywordRule)

    // Ad Mute Icon Rules
    @Query("SELECT * FROM mute_icon_rules ORDER BY learnCount DESC, updatedAt DESC")
    fun getAllMuteIconRules(): Flow<List<MuteIconRule>>

    @Query("SELECT * FROM mute_icon_rules WHERE packageName = :pkg ORDER BY learnCount DESC")
    suspend fun getMuteRulesForPackageSync(pkg: String): List<MuteIconRule>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMuteIconRule(rule: MuteIconRule)

    @Delete
    suspend fun deleteMuteIconRule(rule: MuteIconRule)

    // Balance Snapshots
    @Query("SELECT * FROM balance_snapshots ORDER BY timestamp DESC")
    fun getAllSnapshots(): Flow<List<BalanceSnapshot>>

    @Query("SELECT * FROM balance_snapshots WHERE packageName = :pkg AND date = :date LIMIT 1")
    suspend fun getSnapshotForAppOnDate(pkg: String, date: String): BalanceSnapshot?

    @Insert
    suspend fun insertSnapshot(snapshot: BalanceSnapshot)

    // Withdraw Records
    @Query("SELECT * FROM withdraw_records ORDER BY timestamp DESC")
    fun getAllWithdrawRecords(): Flow<List<WithdrawRecord>>

    @Insert
    suspend fun insertWithdrawRecord(record: WithdrawRecord)
}
