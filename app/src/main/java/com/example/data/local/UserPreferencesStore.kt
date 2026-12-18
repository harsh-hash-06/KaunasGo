package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.MapLayerType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.kaunasDataStore: DataStore<Preferences> by preferencesDataStore(name = "kaunasgo_prefs")

data class UserPrefsSnapshot(
    val languageCode: String = "en",
    val defaultMapLayer: MapLayerType = MapLayerType.NORMAL,
    val pollsToday: Int = 0,
    val pollsDayKey: String = "",
    val lastSyncEpochSec: Long = 0L,
)

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val MAP_LAYER = stringPreferencesKey("default_map_layer")
        val POLLS_TODAY = intPreferencesKey("polls_today")
        val POLLS_DAY_KEY = stringPreferencesKey("polls_day_key")
        val LAST_SYNC_SEC = longPreferencesKey("last_sync_epoch_sec")
    }

    val prefsFlow: Flow<UserPrefsSnapshot> = context.kaunasDataStore.data.map { prefs ->
        val layerName = prefs[Keys.MAP_LAYER] ?: MapLayerType.NORMAL.name
        val layer = runCatching { MapLayerType.valueOf(layerName) }.getOrDefault(MapLayerType.NORMAL)
        val todayKey = currentDayKey()
        val storedDay = prefs[Keys.POLLS_DAY_KEY] ?: todayKey
        val polls = if (storedDay == todayKey) (prefs[Keys.POLLS_TODAY] ?: 0) else 0
        UserPrefsSnapshot(
            languageCode = prefs[Keys.LANGUAGE] ?: "en",
            defaultMapLayer = layer,
            pollsToday = polls,
            pollsDayKey = todayKey,
            lastSyncEpochSec = prefs[Keys.LAST_SYNC_SEC] ?: 0L,
        )
    }

    suspend fun setLanguage(code: String) {
        val normalized = if (code == "lt") "lt" else "en"
        context.kaunasDataStore.edit { it[Keys.LANGUAGE] = normalized }
    }

    suspend fun setDefaultMapLayer(layer: MapLayerType) {
        context.kaunasDataStore.edit { it[Keys.MAP_LAYER] = layer.name }
    }

    suspend fun recordPoll(countDelta: Int = 1, syncEpochSec: Long) {
        val todayKey = currentDayKey()
        context.kaunasDataStore.edit { prefs ->
            val currentDay = prefs[Keys.POLLS_DAY_KEY] ?: ""
            val base = if (currentDay == todayKey) (prefs[Keys.POLLS_TODAY] ?: 0) else 0
            prefs[Keys.POLLS_DAY_KEY] = todayKey
            prefs[Keys.POLLS_TODAY] = base + countDelta
            if (syncEpochSec > 0L) {
                prefs[Keys.LAST_SYNC_SEC] = syncEpochSec
            }
        }
    }

    suspend fun syncProxyStats(pollsToday: Int, syncEpochSec: Long) {
        val todayKey = currentDayKey()
        context.kaunasDataStore.edit { prefs ->
            prefs[Keys.POLLS_DAY_KEY] = todayKey
            prefs[Keys.POLLS_TODAY] = pollsToday
            if (syncEpochSec > 0L) {
                prefs[Keys.LAST_SYNC_SEC] = syncEpochSec
            }
        }
    }

    private fun currentDayKey(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
