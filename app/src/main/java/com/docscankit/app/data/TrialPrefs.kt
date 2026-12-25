package com.docscankit.app.data

import android.content.Context

/**
 * 무료 내보내기 사용 횟수 및 평생 이용권 잠금 해제 상태를 기기 내에 저장한다.
 */
class TrialPrefs(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "docscankit_trial_prefs"
        private const val KEY_EXPORTS_USED = "exports_used"
        private const val KEY_LIFETIME_UNLOCKED = "lifetime_unlocked"
        private const val KEY_LAST_STAMP_NAME = "last_stamp_name"
        private const val KEY_LAST_RECIPIENT = "last_recipient"
        const val FREE_EXPORT_LIMIT = 1
    }

    fun getLastStampName(): String = prefs.getString(KEY_LAST_STAMP_NAME, "") ?: ""

    fun saveLastStampName(name: String) {
        prefs.edit().putString(KEY_LAST_STAMP_NAME, name.take(3)).apply()
    }

    fun getLastRecipient(): String = prefs.getString(KEY_LAST_RECIPIENT, "") ?: ""

    fun saveLastRecipient(recipient: String) {
        prefs.edit().putString(KEY_LAST_RECIPIENT, recipient.take(30)).apply()
    }

    fun getExportsUsed(): Int = prefs.getInt(KEY_EXPORTS_USED, 0)

    fun getFreeRemaining(): Int = (FREE_EXPORT_LIMIT - getExportsUsed()).coerceAtLeast(0)

    fun isLifetimeUnlocked(): Boolean = prefs.getBoolean(KEY_LIFETIME_UNLOCKED, false)

    fun canExport(): Boolean = isLifetimeUnlocked() || getFreeRemaining() > 0

    fun recordExportUsed() {
        if (!isLifetimeUnlocked()) {
            prefs.edit().putInt(KEY_EXPORTS_USED, getExportsUsed() + 1).apply()
        }
    }

    fun setLifetimeUnlocked(unlocked: Boolean) {
        prefs.edit().putBoolean(KEY_LIFETIME_UNLOCKED, unlocked).apply()
    }
}
