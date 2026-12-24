package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cabledger_prefs")

class AppPreferences(private val context: Context) {

    private object Keys {
        val HAS_SEEDED_DEMO = booleanPreferencesKey("has_seeded_demo")
        val LAST_BACKUP_ISO = stringPreferencesKey("last_backup_iso")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val CONNECTED_DRIVE_EMAIL = stringPreferencesKey("connected_drive_email")
        val LAST_BACKUP_LOCATION = stringPreferencesKey("last_backup_location")
    }

    val lastBackupIso: Flow<String?> = context.dataStore.data.map { it[Keys.LAST_BACKUP_ISO] }
    val lastBackupLocation: Flow<String?> = context.dataStore.data.map { it[Keys.LAST_BACKUP_LOCATION] }
    val autoBackupEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.AUTO_BACKUP_ENABLED] ?: false }
    val connectedDriveEmail: Flow<String?> = context.dataStore.data.map { it[Keys.CONNECTED_DRIVE_EMAIL] }

    suspend fun hasSeededDemo(): Boolean {
        return context.dataStore.data.first()[Keys.HAS_SEEDED_DEMO] ?: false
    }

    suspend fun setSeededDemo(value: Boolean) {
        context.dataStore.edit { it[Keys.HAS_SEEDED_DEMO] = value }
    }

    suspend fun setLastBackup(isoTimestamp: String, location: String) {
        context.dataStore.edit {
            it[Keys.LAST_BACKUP_ISO] = isoTimestamp
            it[Keys.LAST_BACKUP_LOCATION] = location
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_BACKUP_ENABLED] = enabled }
    }

    suspend fun setConnectedDriveEmail(email: String?) {
        context.dataStore.edit {
            if (email.isNullOrBlank()) {
                it.remove(Keys.CONNECTED_DRIVE_EMAIL)
            } else {
                it[Keys.CONNECTED_DRIVE_EMAIL] = email
            }
        }
    }
}
