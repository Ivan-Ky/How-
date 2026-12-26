package com.bmwmask.switcher.prefs

import android.content.Context
import com.bmwmask.switcher.syu.SyuConstants

enum class SwitchMode {
    ACTIVITY,
    SYU_APP_ID
}

/**
 * Хранит рабочий способ переключения на штатный интерфейс BMW M-ASK,
 * найденный на экране диагностики.
 */
class SwitcherPrefs(context: Context) {

    private val prefs = context.getSharedPreferences("bmw_mask_switcher_prefs", Context.MODE_PRIVATE)

    var switchMode: SwitchMode
        get() = runCatching {
            SwitchMode.valueOf(prefs.getString("switch_mode", SwitchMode.ACTIVITY.name)!!)
        }.getOrDefault(SwitchMode.ACTIVITY)
        set(value) = prefs.edit().putString("switch_mode", value.name).apply()

    var targetPackage: String
        get() = prefs.getString("target_package", "") ?: ""
        set(value) = prefs.edit().putString("target_package", value).apply()

    var targetActivity: String
        get() = prefs.getString("target_activity", "") ?: ""
        set(value) = prefs.edit().putString("target_activity", value).apply()

    var targetAppId: Int
        get() = prefs.getInt("target_app_id", SyuConstants.DEFAULT_TEST_APP_ID)
        set(value) = prefs.edit().putInt("target_app_id", value).apply()

    var cmdCAppId: Int
        get() = prefs.getInt("cmd_c_app_id", SyuConstants.DEFAULT_CMD_C_APP_ID)
        set(value) = prefs.edit().putInt("cmd_c_app_id", value).apply()

    fun hasSavedActivity(): Boolean = targetPackage.isNotBlank() && targetActivity.isNotBlank()
}
