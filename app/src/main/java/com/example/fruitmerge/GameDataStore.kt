package com.example.fruitmerge

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "game_prefs")

class GameDataStore(private val context: Context) {
    private val gson = Gson()
    private val SAVE_KEY = stringPreferencesKey("last_game_save")

    suspend fun saveGame(saveData: GameSaveData) {
        context.dataStore.edit { preferences ->
            preferences[SAVE_KEY] = gson.toJson(saveData)
        }
    }

    fun getSavedGame(): Flow<GameSaveData?> {
        return context.dataStore.data.map { preferences ->
            val json = preferences[SAVE_KEY]
            if (json != null) {
                gson.fromJson(json, GameSaveData::class.java)
            } else null
        }
    }

    suspend fun clearSave() {
        context.dataStore.edit { it.remove(SAVE_KEY) }
    }
}
