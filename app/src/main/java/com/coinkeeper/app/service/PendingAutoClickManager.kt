package com.coinkeeper.app.service

object PendingAutoClickManager {
    @Volatile var targetPackage: String? = null
    @Volatile var tabText: String? = null
    @Volatile var expireAt: Long = 0L

    fun schedule(pkg: String, tab: String) {
        if (tab.isBlank()) return
        targetPackage = pkg
        tabText = tab
        expireAt = System.currentTimeMillis() + 12_000L // 12秒内有效
    }

    fun consumeIfMatch(pkg: String): String? {
        if (pkg == targetPackage && System.currentTimeMillis() <= expireAt) {
            val text = tabText
            clear()
            return text
        }
        return null
    }

    fun clear() {
        targetPackage = null
        tabText = null
        expireAt = 0L
    }
}
