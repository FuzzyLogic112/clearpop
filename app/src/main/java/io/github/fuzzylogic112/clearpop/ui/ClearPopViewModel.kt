package io.github.fuzzylogic112.clearpop.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.fuzzylogic112.clearpop.ClearPopApp
import io.github.fuzzylogic112.clearpop.core.backup.BackupParseResult
import io.github.fuzzylogic112.clearpop.core.backup.LiTiaotiaoImportResult
import io.github.fuzzylogic112.clearpop.core.model.BuiltinStrategy
import io.github.fuzzylogic112.clearpop.core.model.CustomRule
import io.github.fuzzylogic112.clearpop.core.model.EngineSettings
import io.github.fuzzylogic112.clearpop.core.model.HitLogEntry
import io.github.fuzzylogic112.clearpop.core.model.ThemePresetId
import io.github.fuzzylogic112.clearpop.service.ClearPopAccessibilityService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ClearPopUiState(
    val settings: EngineSettings = EngineSettings(),
    val serviceConnected: Boolean = false,
    val customRules: List<CustomRule> = emptyList(),
    val recentLogs: List<HitLogEntry> = emptyList(),
    val todayHits: Int = 0,
    val totalHits: Int = 0,
)

class ClearPopViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as ClearPopApp).repository

    val uiState: StateFlow<ClearPopUiState> = combine(
        repo.settingsFlow,
        ClearPopAccessibilityService.isServiceConnected,
        repo.customRulesFlow,
        repo.recentLogsFlow,
        repo.observeTodayHitCount(),
        repo.totalHitCountFlow,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        ClearPopUiState(
            settings = values[0] as EngineSettings,
            serviceConnected = values[1] as Boolean,
            customRules = values[2] as List<CustomRule>,
            recentLogs = values[3] as List<HitLogEntry>,
            todayHits = values[4] as Int,
            totalHits = values[5] as Int,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ClearPopUiState(),
    )

    fun toggleMasterEnabled() {
        val current = uiState.value.settings
        val now = System.currentTimeMillis()
        val currentlyActive = current.masterEnabled && !current.isPausedAt(now)
        viewModelScope.launch {
            repo.setMasterEnabled(!currentlyActive)
        }
    }

    fun pauseForMinutes(minutes: Int) {
        val untilMs = System.currentTimeMillis() + minutes * 60_000L
        viewModelScope.launch {
            repo.setPausedUntil(untilMs)
        }
    }

    fun resumeImmediately() {
        viewModelScope.launch {
            repo.setMasterEnabled(true)
        }
    }

    fun setBuiltinEnabled(strategy: BuiltinStrategy, enabled: Boolean) {
        viewModelScope.launch {
            repo.setBuiltinStrategyEnabled(strategy, enabled)
        }
    }

    fun saveCustomRule(rule: CustomRule) {
        viewModelScope.launch {
            repo.saveCustomRule(rule)
        }
    }

    fun setCustomRuleEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repo.setCustomRuleEnabled(id, enabled)
        }
    }

    fun deleteCustomRule(id: String) {
        viewModelScope.launch {
            repo.deleteCustomRule(id)
        }
    }

    fun addWhitelistedPackage(packageName: String) {
        viewModelScope.launch {
            repo.addWhitelistedPackage(packageName)
        }
    }

    fun removeWhitelistedPackage(packageName: String) {
        viewModelScope.launch {
            repo.removeWhitelistedPackage(packageName)
        }
    }

    fun setFloatingPickerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repo.setFloatingPickerEnabled(enabled)
        }
    }

    fun setShowSkipToast(enabled: Boolean) {
        viewModelScope.launch {
            repo.setShowSkipToast(enabled)
        }
    }

    suspend fun importLiTiaotiaoJson(rawText: String, defaultPackageName: String = "*"): LiTiaotiaoImportResult =
        repo.importLiTiaotiaoJson(rawText, defaultPackageName)

    fun setThemePreset(preset: ThemePresetId) {
        viewModelScope.launch {
            repo.setThemePreset(preset)
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repo.clearLogs()
        }
    }

    suspend fun exportBackupJson(): String = repo.exportBackupJson()

    suspend fun importBackupJson(rawText: String, replaceExisting: Boolean): BackupParseResult =
        repo.importBackupJson(rawText, replaceExisting)
}
