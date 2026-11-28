package com.coinkeeper.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.coinkeeper.app.CoinKeeperApp
import com.coinkeeper.app.data.ArchivedNotification
import com.coinkeeper.app.data.PrefsManager
import com.coinkeeper.app.network.DeepSeekClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CoinNotificationService : NotificationListenerService() {
    private val scope = CoroutineScope(Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (pkg == packageName) return

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val fullText = "$title $text"

        scope.launch {
            val dao = CoinKeeperApp.instance.database.appDao()
            val managed = dao.getAllManagedAppsSync().find { it.packageName == pkg } ?: return@launch
            val samples = dao.getRecentSamplesSync()

            // 第一层：优先精确匹配用户手动标记过的历史样本
            val exactSample = samples.find {
                it.packageName == pkg && (it.title == title && it.content == text)
            }
            var isUseful: Boolean? = exactSample?.isUseful

            // 第二层：如果没标过，检查白名单关键词正则
            if (isUseful == null) {
                val regex = runCatching { Regex(managed.filterKeywords) }.getOrNull()
                if (regex?.containsMatchIn(fullText) == true) {
                    isUseful = true
                }
            }

            // 第三层：如果仍未命中，且用户开启了 AI 自学习并有历史样本，调用 DeepSeek 语义判断
            if (isUseful == null) {
                val prefs = PrefsManager(this@CoinNotificationService)
                if (prefs.aiFilterEnabled && prefs.apiKey.isNotBlank() && samples.isNotEmpty()) {
                    isUseful = DeepSeekClient.classifyNotificationWithSamples(
                        appName = managed.appName,
                        title = title,
                        content = text,
                        samples = samples,
                        apiKey = prefs.apiKey,
                        baseUrl = prefs.apiBaseUrl,
                        textModel = prefs.textModelName
                    )
                }
            }

            if (isUseful == true) {
                CoinRewardPool.add(
                    RewardNotification(
                        key = sbn.key,
                        packageName = pkg,
                        appName = managed.appName,
                        title = title,
                        content = text,
                        timestamp = sbn.postTime,
                        pendingIntent = notification.contentIntent
                    )
                )
            } else if (managed.blockOthers) {
                cancelNotification(sbn.key)
                dao.insertArchivedNotification(
                    ArchivedNotification(
                        packageName = pkg,
                        appName = managed.appName,
                        title = title,
                        content = text,
                        timestamp = sbn.postTime
                    )
                )
            }
        }
    }
}
