package com.dragon.reminder.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dragon_settings")

data class AppSettings(
    val vibrate: Boolean = true,
    val boostVolume: Boolean = true,
    val defaultSnooze: Int = 5,
    val introShown: Boolean = false,
    val autoBackup: Boolean = true,
    val lastBackupAt: Long = 0L,
    val lastAutoBackupAt: Long = 0L,
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val VIBRATE = booleanPreferencesKey("vibrate")
        val BOOST = booleanPreferencesKey("boost_volume")
        val SNOOZE = intPreferencesKey("default_snooze")
        val INTRO = booleanPreferencesKey("intro_shown")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup")
        val LAST_BACKUP = longPreferencesKey("last_backup_at")
        val LAST_AUTO_BACKUP = longPreferencesKey("last_auto_backup_at")
    }

    val flow: Flow<AppSettings> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { p ->
            AppSettings(
                vibrate = p[Keys.VIBRATE] ?: true,
                boostVolume = p[Keys.BOOST] ?: true,
                defaultSnooze = p[Keys.SNOOZE] ?: 5,
                introShown = p[Keys.INTRO] ?: false,
                autoBackup = p[Keys.AUTO_BACKUP] ?: true,
                lastBackupAt = p[Keys.LAST_BACKUP] ?: 0L,
                lastAutoBackupAt = p[Keys.LAST_AUTO_BACKUP] ?: 0L,
            )
        }

    suspend fun current(): AppSettings = flow.first()

    suspend fun setVibrate(value: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATE] = value }
    }

    suspend fun setBoostVolume(value: Boolean) {
        context.dataStore.edit { it[Keys.BOOST] = value }
    }

    suspend fun setDefaultSnooze(value: Int) {
        context.dataStore.edit { it[Keys.SNOOZE] = value }
    }

    suspend fun setAutoBackup(value: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_BACKUP] = value }
    }

    suspend fun setLastBackupAt(value: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKUP] = value }
    }

    suspend fun setLastAutoBackupAt(value: Long) {
        context.dataStore.edit { it[Keys.LAST_AUTO_BACKUP] = value }
    }

    suspend fun setIntroShown() {
        context.dataStore.edit { it[Keys.INTRO] = true }
    }
}
