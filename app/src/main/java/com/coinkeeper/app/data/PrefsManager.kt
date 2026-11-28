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

    var textModelName: String
        get() = prefs.getString("deepseek_text_model", "deepseek-chat") ?: "deepseek-chat"
        set(value) = prefs.edit().putString("deepseek_text_model", value.trim()).apply()

    var floatingEnabled: Boolean
        get() = prefs.getBoolean("floating_enabled", true)
        set(value) = prefs.edit().putBoolean("floating_enabled", value).apply()

    var onlyShowOnWelfarePage: Boolean
        get() = prefs.getBoolean("only_welfare_page", true)
        set(value) = prefs.edit().putBoolean("only_welfare_page", value).apply()

    var aiFilterEnabled: Boolean
        get() = prefs.getBoolean("ai_filter_enabled", true)
        set(value) = prefs.edit().putBoolean("ai_filter_enabled", value).apply()

    var autoClickTabEnabled: Boolean
        get() = prefs.getBoolean("auto_click_tab_enabled", false)
        set(value) = prefs.edit().putBoolean("auto_click_tab_enabled", value).apply()
}
