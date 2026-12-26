package com.regain.clone.data.prefs

import android.content.Context
import androidx.core.content.edit
import com.regain.clone.data.model.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _settings = MutableStateFlow(loadInitial())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val current: AppSettings
        get() = _settings.value

    private fun loadInitial(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching { json.decodeFromString<AppSettings>(raw) }
            .getOrDefault(AppSettings())
    }

    private val lock = Any()

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = synchronized(lock) {
            val updated = transform(_settings.value)
            _settings.value = updated
            save(updated)
            updated
        }
        _settings.value = next
    }

    fun replace(next: AppSettings) {
        synchronized(lock) {
            _settings.value = next
            save(next)
        }
    }

    private fun save(value: AppSettings) {
        prefs.edit { putString(KEY_SETTINGS, json.encodeToString(value)) }
    }

    companion object {
        private const val PREFS_NAME = "regain_prefs"
        private const val KEY_SETTINGS = "app_settings_v1"
    }
}
