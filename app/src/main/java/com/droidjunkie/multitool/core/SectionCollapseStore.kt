package com.droidjunkie.multitool.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sectionCollapseDataStore by preferencesDataStore(name = "amt_section_collapse")

/**
 * Persists expand/collapse states for collapsible tool hub sections and per-session UI dismissals.
 */
object SectionCollapseStore {
    const val SEC_PRIVACY_MEDIA = "daily_privacy_media"
    const val SEC_VAULT_CAPTURE = "daily_vault_capture"
    const val SEC_POCKET_FIELD = "daily_pocket_field"
    const val SEC_WIRELESS_ADB = "sys_wireless_adb"
    const val SEC_HARDWARE_RADIO = "sys_hardware_radio"
    const val SEC_ROOT_KERNEL = "sys_root_kernel"

    private val KEY_BATTERY_BAR_DISMISSED = longPreferencesKey("battery_bar_dismissed_session")

    fun observeSectionExpanded(
        context: Context,
        sectionId: String,
        defaultExpanded: Boolean = true
    ): Flow<Boolean> {
        val key = booleanPreferencesKey("sec_$sectionId")
        return context.applicationContext.sectionCollapseDataStore.data.map { prefs ->
            prefs[key] ?: defaultExpanded
        }
    }

    suspend fun setSectionExpanded(context: Context, sectionId: String, expanded: Boolean) {
        val key = booleanPreferencesKey("sec_$sectionId")
        context.applicationContext.sectionCollapseDataStore.edit { prefs ->
            prefs[key] = expanded
        }
    }

    fun observeBatteryBarDismissedSession(context: Context): Flow<Long> =
        context.applicationContext.sectionCollapseDataStore.data.map { prefs ->
            prefs[KEY_BATTERY_BAR_DISMISSED] ?: 0L
        }

    suspend fun dismissBatteryBarForSession(context: Context, sessionToken: Long) {
        context.applicationContext.sectionCollapseDataStore.edit { prefs ->
            prefs[KEY_BATTERY_BAR_DISMISSED] = sessionToken
        }
    }
}
