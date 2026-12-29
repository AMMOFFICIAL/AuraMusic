package com.auramusic.app

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey\nimport androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.auraDataStore by preferencesDataStore(name = "aura_settings")
object AuraPreferences {
    val DARK_MODE = booleanPreferencesKey("dark_mode")\n    val FAVORITES = stringSetPreferencesKey("favorite_track_ids")
    fun darkMode(context: Context): Flow<Boolean> = context.auraDataStore.data.map { it[DARK_MODE] ?: true }
    fun favorites(context: Context): Flow<Set<String>> = context.auraDataStore.data.map { it[FAVORITES] ?: emptySet() }\n    suspend fun setFavorite(context: Context, trackId: Long, favorite: Boolean) {\n        context.auraDataStore.edit { prefs ->\n            val ids = (prefs[FAVORITES] ?: emptySet()).toMutableSet()\n            if (favorite) ids.add(trackId.toString()) else ids.remove(trackId.toString())\n            prefs[FAVORITES] = ids\n        }\n    }\n    suspend fun setDarkMode(context: Context, enabled: Boolean) {
        context.auraDataStore.edit { it[DARK_MODE] = enabled }
    }
}
