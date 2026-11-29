package com.coinkeeper.app.service

import android.app.Notification
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.coinkeeper.app.CoinKeeperApp
import com.coinkeeper.app.data.ArchivedNotification
import com.coinkeeper.app.data.PrefsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CoinNotificationService : NotificationListenerService() {
    private val scope = CoroutineScope(Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        val prefs = PrefsManager(this)
        if (prefs.fullTakeoverEnabled) {
            try {
                activeNotifications?.forEach { sbn ->
                    handleNotification(sbn)
                }
            } catch (_: Exception) {}
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        handleNotification(sbn)
    }

    private fun handleNotification(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui") return

        val notification = sbn.notification ?: return
        val flags = notification.flags
        if (sbn.isOngoing ||
            (flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0 ||
            (flags and Notification.FLAG_GROUP_SUMMARY) != 0
        ) {
            return
        }

        val prefs = PrefsManager(this)
        if (prefs.getProtectedPackageSet().contains(pkg)) return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification.channelId.orEmpty()
        } else ""
        val fullText = "$title $text"

        scope.launch {
            val dao = CoinKeeperApp.instance.database.appDao()
            val managed = dao.getManagedAppByPkg(pkg)
            val appName = managed?.appName ?: resolveAppLabel(pkg)

            if (!prefs.fullTakeoverEnabled && managed == null) return@launch

            val rules = dao.getRulesForPackageSync(pkg)
            val blockedRule = rules.firstOrNull { it.isBlocked && fullText.contains(it.keyword) }
            if (blockedRule != null) {
                archiveAndCancel(sbn, pkg, appName, channelId, title, text)
                return@launch
            }

            val promotedRule = rules.firstOrNull { rule ->
                !rule.isBlocked && rule.hitCount >= 3 && (
                    fullText.contains(rule.keyword) ||
                        (rule.channelId.isNotBlank() && rule.channelId == channelId && rule.keyword == "*")
                )
            }

            if (promotedRule != null) {
                if (promotedRule.actionType == "KEEP_IN_SYSTEM") {
                    return@launch
                } else {
                    CoinRewardPool.add(
                        RewardNotification(
                            key = sbn.key,
                            packageName = pkg,
                            appName = appName,
                            channelId = channelId,
                            title = title,
                            content = text,
                            timestamp = sbn.postTime,
                            pendingIntent = notification.contentIntent
                        )
                    )
                    cancelNotification(sbn.key)
                    return@launch
                }
            }

            if (managed != null) {
                val regex = runCatching { Regex(managed.filterKeywords) }.getOrNull()
                if (regex?.containsMatchIn(fullText) == true) {
                    CoinRewardPool.add(
                        RewardNotification(
                            key = sbn.key,
                            packageName = pkg,
                            appName = appName,
                            channelId = channelId,
                            title = title,
                            content = text,
                            timestamp = sbn.postTime,
                            pendingIntent = notification.contentIntent
                        )
                    )
                    cancelNotification(sbn.key)
                    return@launch
                }
            }

            archiveAndCancel(sbn, pkg, appName, channelId, title, text)
        }
    }

    private suspend fun archiveAndCancel(
        sbn: StatusBarNotification,
        pkg: String,
        appName: String,
        channelId: String,
        title: String,
        content: String
    ) {
        CoinRewardPool.cacheArchivedIntent(sbn.key, sbn.notification?.contentIntent)
        try {
            cancelNotification(sbn.key)
        } catch (_: Exception) {}
        val dao = CoinKeeperApp.instance.database.appDao()
        dao.insertArchivedNotification(
            ArchivedNotification(
                notifKey = sbn.key,
                packageName = pkg,
                appName = appName,
                channelId = channelId,
                title = title,
                content = content,
                timestamp = sbn.postTime
            )
        )
    }

    private fun resolveAppLabel(pkg: String): String {
        return try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            pkg.substringAfterLast('.')
        }
    }
}
