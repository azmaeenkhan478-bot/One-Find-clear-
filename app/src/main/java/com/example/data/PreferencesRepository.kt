package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.service.CleaningMode
import com.example.service.CleaningPromptPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "one_find_clear_prefs"
)

data class UserCleanerPreferences(
    val promptPreference: CleaningPromptPreference = CleaningPromptPreference.ASK_EVERY_TIME,
    val preferredMode: CleaningMode = CleaningMode.AUTOMATIC,
    val turboMode: Boolean = false,
    val proUnlocked: Boolean = true,
    val cleaningHistory: List<CleaningHistoryRecord> = emptyList()
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val PROMPT_PREF = stringPreferencesKey("cleaning_prompt_pref")
        val CLEANING_MODE = stringPreferencesKey("cleaning_mode")
        val TURBO_MODE = booleanPreferencesKey("turbo_mode")
        val PRO_UNLOCKED = booleanPreferencesKey("pro_unlocked")
        val HISTORY_JSON = stringPreferencesKey("cleaning_history_json")
    }

    val preferencesFlow: Flow<UserCleanerPreferences> = context.dataStore.data.map { prefs ->
        val promptPref = runCatching {
            CleaningPromptPreference.valueOf(
                prefs[Keys.PROMPT_PREF] ?: CleaningPromptPreference.ASK_EVERY_TIME.name
            )
        }.getOrDefault(CleaningPromptPreference.ASK_EVERY_TIME)

        val mode = runCatching {
            CleaningMode.valueOf(prefs[Keys.CLEANING_MODE] ?: CleaningMode.AUTOMATIC.name)
        }.getOrDefault(CleaningMode.AUTOMATIC)

        val turbo = prefs[Keys.TURBO_MODE] ?: false
        val pro = prefs[Keys.PRO_UNLOCKED] ?: true
        val history = parseHistory(prefs[Keys.HISTORY_JSON].orEmpty())

        UserCleanerPreferences(
            promptPreference = promptPref,
            preferredMode = mode,
            turboMode = turbo,
            proUnlocked = pro,
            cleaningHistory = history
        )
    }

    suspend fun updateCleaningPreferences(
        promptPreference: CleaningPromptPreference,
        mode: CleaningMode,
        turboMode: Boolean
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PROMPT_PREF] = promptPreference.name
            prefs[Keys.CLEANING_MODE] = mode.name
            prefs[Keys.TURBO_MODE] = turboMode
        }
    }

    suspend fun setProUnlocked(unlocked: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PRO_UNLOCKED] = unlocked
        }
    }

    suspend fun recordCleaningSession(
        bytesFreed: Long,
        itemsCount: Int,
        label: String
    ) {
        context.dataStore.edit { prefs ->
            val current = parseHistory(prefs[Keys.HISTORY_JSON].orEmpty()).toMutableList()
            current.add(
                0,
                CleaningHistoryRecord(
                    timestampMillis = System.currentTimeMillis(),
                    bytesFreed = bytesFreed.coerceAtLeast(0L),
                    itemsCount = itemsCount.coerceAtLeast(0),
                    label = label
                )
            )
            // Keep up to 60 most recent sessions
            val trimmed = current.take(60)
            prefs[Keys.HISTORY_JSON] = serializeHistory(trimmed)
        }
    }

    fun buildWeeklyBars(history: List<CleaningHistoryRecord>): List<DailyCleaningBar> {
        val dayFormat = SimpleDateFormat("EEE", Locale.US)
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        val bars = mutableListOf<DailyCleaningBar>()
        for (offset in 6 downTo 0) {
            val dayStart = Calendar.getInstance().apply {
                timeInMillis = cal.timeInMillis
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            val dayEndMillis = dayStart.timeInMillis + 24L * 60L * 60L * 1000L
            val totalForDay = history
                .filter { it.timestampMillis in dayStart.timeInMillis until dayEndMillis }
                .sumOf { it.bytesFreed }

            bars += DailyCleaningBar(
                dayLabel = dayFormat.format(dayStart.time),
                bytesFreed = totalForDay
            )
        }
        return bars
    }

    private fun parseHistory(jsonStr: String): List<CleaningHistoryRecord> {
        if (jsonStr.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(jsonStr)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                CleaningHistoryRecord(
                    timestampMillis = obj.optLong("ts", 0L),
                    bytesFreed = obj.optLong("bytes", 0L),
                    itemsCount = obj.optInt("items", 0),
                    label = obj.optString("label", "Cleanup")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeHistory(records: List<CleaningHistoryRecord>): String {
        val arr = JSONArray()
        records.forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("ts", rec.timestampMillis)
                    put("bytes", rec.bytesFreed)
                    put("items", rec.itemsCount)
                    put("label", rec.label)
                }
            )
        }
        return arr.toString()
    }
}
