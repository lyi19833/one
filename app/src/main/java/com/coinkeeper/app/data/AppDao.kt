package com.coinkeeper.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    @Query("SELECT * FROM managed_apps")
    fun getAllManagedApps(): Flow<List<ManagedApp>>

    @Query("SELECT * FROM managed_apps")
    suspend fun getAllManagedAppsSync(): List<ManagedApp>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApps(apps: List<ManagedApp>)

    @Update
    suspend fun updateApp(app: ManagedApp)

    @Query("SELECT * FROM daily_tasks")
    fun getAllTasks(): Flow<List<DailyTask>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: DailyTask)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<DailyTask>)

    @Query("SELECT * FROM task_logs WHERE date = :date")
    fun getTaskLogsByDate(date: String): Flow<List<TaskLog>>

    @Query("SELECT * FROM task_logs WHERE date = :date AND taskId = :taskId LIMIT 1")
    suspend fun getTaskLog(date: String, taskId: Long): TaskLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaskLog(log: TaskLog)

    @Query("SELECT * FROM archived_notifications ORDER BY timestamp DESC LIMIT 200")
    fun getArchivedNotifications(): Flow<List<ArchivedNotification>>

    @Insert
    suspend fun insertArchivedNotification(item: ArchivedNotification)

    @Delete
    suspend fun deleteArchivedNotification(item: ArchivedNotification)

    @Query("SELECT * FROM notification_samples ORDER BY timestamp DESC LIMIT 30")
    suspend fun getRecentSamplesSync(): List<NotificationSample>

    @Query("SELECT COUNT(*) FROM notification_samples")
    fun getSampleCount(): Flow<Int>

    @Insert
    suspend fun insertSample(sample: NotificationSample)

    @Query("SELECT * FROM balance_snapshots ORDER BY timestamp DESC")
    fun getAllSnapshots(): Flow<List<BalanceSnapshot>>

    @Insert
    suspend fun insertSnapshot(snapshot: BalanceSnapshot)
}
