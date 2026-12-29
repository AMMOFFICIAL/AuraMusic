package com.auramusic.app

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.auraDataStore by preferencesDataStore(name = "aura_settings")
object AuraPreferences {
    val DARK_MODE = booleanPreferencesKey("dark_mode")
    fun darkMode(context: Context): Flow<Boolean> = context.auraDataStore.data.map { it[DARK_MODE] ?: true }
    suspend fun setDarkMode(context: Context, enabled: Boolean) {
        context.auraDataStore.edit { it[DARK_MODE] = enabled }
    }
}
