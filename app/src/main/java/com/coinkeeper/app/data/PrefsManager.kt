package com.coinkeeper.app.data

import android.content.Context

class PrefsManager(context: Context) {
    private val prefs = context.getSharedPreferences("coinkeeper_prefs", Context.MODE_PRIVATE)

    var apiKey: String
        get() = prefs.getString("deepseek_api_key", "") ?: ""
        set(value) = prefs.edit().putString("deepseek_api_key", value.trim()).apply()

    var apiBaseUrl: String
        get() = prefs.getString("deepseek_base_url", "https://api.deepseek.com/chat/completions")
            ?: "https://api.deepseek.com/chat/completions"
        set(value) = prefs.edit().putString("deepseek_base_url", value.trim()).apply()

    var visionModelName: String
        get() = prefs.getString("deepseek_model", "deepseek-flash") ?: "deepseek-flash"
        set(value) = prefs.edit().putString("deepseek_model", value.trim()).apply()

    var floatingEnabled: Boolean
        get() = prefs.getBoolean("floating_enabled", true)
        set(value) = prefs.edit().putBoolean("floating_enabled", value).apply()

    var onlyShowOnWelfarePage: Boolean
        get() = prefs.getBoolean("only_welfare_page", true)
        set(value) = prefs.edit().putBoolean("only_welfare_page", value).apply()

    var autoCaptureOnceDaily: Boolean
        get() = prefs.getBoolean("auto_capture_once_daily", false)
        set(value) = prefs.edit().putBoolean("auto_capture_once_daily", value).apply()

    var fullTakeoverEnabled: Boolean
        get() = prefs.getBoolean("full_takeover_enabled", true)
        set(value) = prefs.edit().putBoolean("full_takeover_enabled", value).apply()

    var autoClickTabEnabled: Boolean
        get() = prefs.getBoolean("auto_click_tab_enabled", false)
        set(value) = prefs.edit().putBoolean("auto_click_tab_enabled", value).apply()

    var adAutoMuteEnabled: Boolean
        get() = prefs.getBoolean("ad_auto_mute_enabled", true)
        set(value) = prefs.edit().putBoolean("ad_auto_mute_enabled", value).apply()

    var adLearnMuteIconEnabled: Boolean
        get() = prefs.getBoolean("ad_learn_mute_icon_enabled", true)
        set(value) = prefs.edit().putBoolean("ad_learn_mute_icon_enabled", value).apply()

    var protectedPackagesCsv: String
        get() = prefs.getString(
            "protected_packages_csv",
            "com.tencent.mm,com.android.mms,com.android.incallui,com.android.dialer,com.android.deskclock,com.miui.clock,com.coloros.alarmclock"
        ) ?: ""
        set(value) = prefs.edit().putString("protected_packages_csv", value.trim()).apply()

    fun getProtectedPackageSet(): Set<String> {
        return protectedPackagesCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }
}
