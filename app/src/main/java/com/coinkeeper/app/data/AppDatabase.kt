package com.coinkeeper.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ManagedApp::class,
        DailyTask::class,
        TaskLog::class,
        ArchivedNotification::class,
        KeywordRule::class,
        MuteIconRule::class,
        BalanceSnapshot::class,
        WithdrawRecord::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "coinkeeper.db"
                )
                    .fallbackToDestructiveMigration()
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                seedInitialData(getDatabase(context).appDao())
                            }
                        }
                    }).build()
                INSTANCE = instance
                instance
            }
        }

        private suspend fun seedInitialData(dao: AppDao) {
            val defaultApps = listOf(
                ManagedApp("com.dragon.read", "番茄免费小说", 33000, welfareTabText = "福利", accentColorHex = "#F97316", iconCategory = "BOOK"),
                ManagedApp("com.xs.fm", "番茄畅听", 33000, welfareTabText = "领现金", accentColorHex = "#EA580C", iconCategory = "AUDIO"),
                ManagedApp("com.ss.android.ugc.aweme.lite", "抖音极速版", 10000, welfareTabText = "来赚钱", accentColorHex = "#0F172A", iconCategory = "VIDEO"),
                ManagedApp("com.kuaishou.nebula", "快手极速版", 10000, welfareTabText = "去赚钱", accentColorHex = "#F59E0B", iconCategory = "VIDEO"),
                ManagedApp("com.luna.music", "汽水音乐", 33000, welfareTabText = "福利", accentColorHex = "#0D9488", iconCategory = "MUSIC"),
                ManagedApp("com.ss.android.article.lite", "今日头条极速版", 33000, welfareTabText = "任务", accentColorHex = "#EF4444", iconCategory = "NEWS"),
                ManagedApp("com.cat.readall", "悟空浏览器", 33000, welfareTabText = "我的金币", accentColorHex = "#3B82F6", iconCategory = "BROWSER"),
                ManagedApp("com.phoenix.read", "红果免费短剧", 33000, welfareTabText = "福利", accentColorHex = "#E11D48", iconCategory = "VIDEO")
            )
            dao.insertApps(defaultApps)

            val defaultTasks = listOf(
                DailyTask(packageName = "com.dragon.read", taskName = "番茄免费小说", type = "CHECKIN"),
                DailyTask(packageName = "com.xs.fm", taskName = "番茄畅听", type = "CHECKIN"),
                DailyTask(packageName = "com.ss.android.ugc.aweme.lite", taskName = "抖音极速版", type = "CHECKIN"),
                DailyTask(packageName = "com.kuaishou.nebula", taskName = "快手极速版", type = "CHECKIN"),
                DailyTask(packageName = "com.luna.music", taskName = "汽水音乐", type = "CHECKIN"),
                DailyTask(packageName = "com.ss.android.article.lite", taskName = "今日头条极速版", type = "CHECKIN"),
                DailyTask(packageName = "com.cat.readall", taskName = "悟空浏览器", type = "CHECKIN"),
                DailyTask(packageName = "com.phoenix.read", taskName = "红果免费短剧", type = "DURATION", targetMinutes = 50)
            )
            dao.insertTasks(defaultTasks)
        }
    }
}
