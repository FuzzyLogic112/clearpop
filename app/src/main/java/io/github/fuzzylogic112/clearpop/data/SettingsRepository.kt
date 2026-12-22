package io.github.fuzzylogic112.clearpop.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.fuzzylogic112.clearpop.core.model.BuiltinStrategy
import io.github.fuzzylogic112.clearpop.core.model.EngineSettings
import io.github.fuzzylogic112.clearpop.core.model.ThemePresetId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.clearPopDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "clearpop_settings",
)

class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.clearPopDataStore

    private object Keys {
        val MASTER_ENABLED = booleanPreferencesKey("master_enabled")
        val PAUSED_UNTIL_MS = longPreferencesKey("paused_until_ms")
        val ENABLED_BUILTINS = stringSetPreferencesKey("enabled_builtins")
        val WHITELISTED_PACKAGES = stringSetPreferencesKey("whitelisted_packages")
        val COOLDOWN_MS = longPreferencesKey("cooldown_ms")
        val MAX_CLICKS_PER_WINDOW = intPreferencesKey("max_clicks_per_window")
        val FLOATING_PICKER_ENABLED = booleanPreferencesKey("floating_picker_enabled")
        val SHOW_SKIP_TOAST = booleanPreferencesKey("show_skip_toast")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
    }

    val settingsFlow: Flow<EngineSettings> = dataStore.data.map { prefs ->
        val savedBuiltins = prefs[Keys.ENABLED_BUILTINS]
        val enabledBuiltins = if (savedBuiltins == null) {
            BuiltinStrategy.entries.toSet()
        } else {
            savedBuiltins.mapNotNull { name ->
                runCatching { BuiltinStrategy.valueOf(name) }.getOrNull()
            }.toSet()
        }

        val preset = prefs[Keys.THEME_PRESET]?.let { name ->
            runCatching { ThemePresetId.valueOf(name) }.getOrNull()
        } ?: ThemePresetId.APPLE_FROST

        EngineSettings(
            masterEnabled = prefs[Keys.MASTER_ENABLED] ?: true,
            pausedUntilMs = prefs[Keys.PAUSED_UNTIL_MS] ?: 0L,
            enabledBuiltins = enabledBuiltins,
            whitelistedPackages = prefs[Keys.WHITELISTED_PACKAGES] ?: emptySet(),
            cooldownMs = (prefs[Keys.COOLDOWN_MS] ?: 1200L).coerceIn(300L, 10_000L),
            maxClicksPerWindow = (prefs[Keys.MAX_CLICKS_PER_WINDOW] ?: 3).coerceIn(1, 10),
            floatingPickerEnabled = prefs[Keys.FLOATING_PICKER_ENABLED] ?: false,
            showSkipToast = prefs[Keys.SHOW_SKIP_TOAST] ?: false,
            themePreset = preset,
        )
    }

    suspend fun setMasterEnabled(enabled: Boolean) {
        dataStore.edit {
            it[Keys.MASTER_ENABLED] = enabled
            if (enabled) it[Keys.PAUSED_UNTIL_MS] = 0L
        }
    }

    suspend fun setPausedUntil(untilMs: Long) {
        dataStore.edit { it[Keys.PAUSED_UNTIL_MS] = untilMs.coerceAtLeast(0L) }
    }

    suspend fun setBuiltinStrategyEnabled(strategy: BuiltinStrategy, enabled: Boolean) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.ENABLED_BUILTINS]
                ?: BuiltinStrategy.entries.map { it.name }.toSet()
            prefs[Keys.ENABLED_BUILTINS] = if (enabled) {
                current + strategy.name
            } else {
                current - strategy.name
            }
        }
    }

    suspend fun addWhitelistedPackage(packageName: String) {
        val cleaned = packageName.trim()
        if (cleaned.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.WHITELISTED_PACKAGES] ?: emptySet()
            prefs[Keys.WHITELISTED_PACKAGES] = current + cleaned
        }
    }

    suspend fun removeWhitelistedPackage(packageName: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.WHITELISTED_PACKAGES] ?: emptySet()
            prefs[Keys.WHITELISTED_PACKAGES] = current - packageName
        }
    }

    suspend fun replaceWhitelistedPackages(packages: Set<String>) {
        dataStore.edit { prefs ->
            prefs[Keys.WHITELISTED_PACKAGES] = packages
        }
    }

    suspend fun setCooldownMs(cooldownMs: Long) {
        dataStore.edit { it[Keys.COOLDOWN_MS] = cooldownMs.coerceIn(300L, 10_000L) }
    }

    suspend fun setFloatingPickerEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.FLOATING_PICKER_ENABLED] = enabled }
    }

    suspend fun setShowSkipToast(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_SKIP_TOAST] = enabled }
    }

    suspend fun setThemePreset(preset: ThemePresetId) {
        dataStore.edit { it[Keys.THEME_PRESET] = preset.name }
    }
}
