package io.github.fuzzylogic112.clearpop.data

import android.content.Context
import io.github.fuzzylogic112.clearpop.core.backup.BackupParseResult
import io.github.fuzzylogic112.clearpop.core.backup.LiTiaotiaoImportResult
import io.github.fuzzylogic112.clearpop.core.backup.LiTiaotiaoRuleImporter
import io.github.fuzzylogic112.clearpop.core.backup.RuleJsonCodec
import io.github.fuzzylogic112.clearpop.core.model.BuiltinStrategy
import io.github.fuzzylogic112.clearpop.core.model.CustomRule
import io.github.fuzzylogic112.clearpop.core.model.EngineSettings
import io.github.fuzzylogic112.clearpop.core.model.HitLogEntry
import io.github.fuzzylogic112.clearpop.core.model.ThemePresetId
import java.util.Calendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class ClearPopRepository(context: Context) {
    private val db = ClearPopDatabase.getInstance(context)
    private val ruleDao = db.customRuleDao()
    private val hitLogDao = db.hitLogDao()
    private val settingsRepo = SettingsRepository(context)

    val settingsFlow: Flow<EngineSettings> = settingsRepo.settingsFlow

    val customRulesFlow: Flow<List<CustomRule>> = ruleDao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    val recentLogsFlow: Flow<List<HitLogEntry>> = hitLogDao.observeRecent(200).map { entities ->
        entities.map { it.toDomain() }
    }

    val totalHitCountFlow: Flow<Int> = hitLogDao.observeTotalCount()

    fun observeTodayHitCount(): Flow<Int> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return hitLogDao.observeCountSince(cal.timeInMillis)
    }

    suspend fun saveCustomRule(rule: CustomRule) {
        ruleDao.upsert(CustomRuleEntity.fromDomain(rule))
    }

    suspend fun setCustomRuleEnabled(id: String, enabled: Boolean) {
        ruleDao.setEnabled(id, enabled)
    }

    suspend fun deleteCustomRule(id: String) {
        ruleDao.deleteById(id)
    }

    suspend fun recordHit(entry: HitLogEntry) {
        hitLogDao.insert(HitLogEntity.fromDomain(entry))
        hitLogDao.trimOldLogs()
    }

    suspend fun clearLogs() {
        hitLogDao.clearAll()
    }

    suspend fun setMasterEnabled(enabled: Boolean) = settingsRepo.setMasterEnabled(enabled)
    suspend fun setPausedUntil(untilMs: Long) = settingsRepo.setPausedUntil(untilMs)
    suspend fun setBuiltinStrategyEnabled(strategy: BuiltinStrategy, enabled: Boolean) =
        settingsRepo.setBuiltinStrategyEnabled(strategy, enabled)
    suspend fun addWhitelistedPackage(pkg: String) = settingsRepo.addWhitelistedPackage(pkg)
    suspend fun removeWhitelistedPackage(pkg: String) = settingsRepo.removeWhitelistedPackage(pkg)
    suspend fun setCooldownMs(cooldownMs: Long) = settingsRepo.setCooldownMs(cooldownMs)
    suspend fun setFloatingPickerEnabled(enabled: Boolean) =
        settingsRepo.setFloatingPickerEnabled(enabled)
    suspend fun setShowSkipToast(enabled: Boolean) =
        settingsRepo.setShowSkipToast(enabled)
    suspend fun setThemePreset(preset: ThemePresetId) = settingsRepo.setThemePreset(preset)

    suspend fun importLiTiaotiaoJson(rawText: String, defaultPackageName: String = "*"): LiTiaotiaoImportResult {
        val result = LiTiaotiaoRuleImporter.importFromJson(rawText, defaultPackageName)
        if (result is LiTiaotiaoImportResult.Success) {
            val existing = customRulesFlow.first()
            val merged = RuleJsonCodec.mergeRules(existing, result.rules)
            ruleDao.upsertAll(merged.map { CustomRuleEntity.fromDomain(it) })
        }
        return result
    }

    suspend fun exportBackupJson(): String {
        val rules = customRulesFlow.first()
        val settings = settingsFlow.first()
        return RuleJsonCodec.exportToJson(rules, settings.whitelistedPackages)
    }

    suspend fun importBackupJson(rawText: String, replaceExisting: Boolean): BackupParseResult {
        val result = RuleJsonCodec.parseAndValidate(rawText)
        if (result is BackupParseResult.Valid) {
            val payload = result.payload
            if (replaceExisting) {
                ruleDao.deleteAll()
                ruleDao.upsertAll(payload.customRules.map { CustomRuleEntity.fromDomain(it) })
                settingsRepo.replaceWhitelistedPackages(payload.whitelistedPackages.toSet())
            } else {
                val existing = customRulesFlow.first()
                val merged = RuleJsonCodec.mergeRules(existing, payload.customRules)
                ruleDao.upsertAll(merged.map { CustomRuleEntity.fromDomain(it) })
                val currentWl = settingsFlow.first().whitelistedPackages
                settingsRepo.replaceWhitelistedPackages(currentWl + payload.whitelistedPackages)
            }
        }
        return result
    }
}
