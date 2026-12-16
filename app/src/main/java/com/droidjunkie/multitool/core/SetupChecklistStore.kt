package com.droidjunkie.multitool.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.setupChecklistDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "amt_setup_checklist"
)

/**
 * DataStore-backed persistence for the dismissible First-Boot Quick Setup Checklist
 * (default false) and the global Inline Feature Explanations toggle (default true).
 */
object SetupChecklistStore {
    private val KEY_HAS_DISMISSED_SETUP_CHECKLIST = booleanPreferencesKey("has_dismissed_setup_checklist")
    private val KEY_SHOW_FEATURE_GUIDES = booleanPreferencesKey("show_feature_guides")

    fun observeDismissed(context: Context): Flow<Boolean> =
        context.applicationContext.setupChecklistDataStore.data.map { prefs ->
            prefs[KEY_HAS_DISMISSED_SETUP_CHECKLIST] ?: false
        }

    suspend fun setDismissed(context: Context, dismissed: Boolean) {
        context.applicationContext.setupChecklistDataStore.edit { prefs ->
            prefs[KEY_HAS_DISMISSED_SETUP_CHECKLIST] = dismissed
        }
    }

    fun observeShowFeatureGuides(context: Context): Flow<Boolean> =
        context.applicationContext.setupChecklistDataStore.data.map { prefs ->
            prefs[KEY_SHOW_FEATURE_GUIDES] ?: true
        }

    suspend fun setShowFeatureGuides(context: Context, show: Boolean) {
        context.applicationContext.setupChecklistDataStore.edit { prefs ->
            prefs[KEY_SHOW_FEATURE_GUIDES] = show
        }
    }
}
