package io.github.fuzzylogic112.clearpop.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.fuzzylogic112.clearpop.core.model.CustomMatchMode
import io.github.fuzzylogic112.clearpop.core.model.CustomRule
import io.github.fuzzylogic112.clearpop.core.model.HitLogEntry
import io.github.fuzzylogic112.clearpop.core.model.MatchSource
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "custom_rules")
data class CustomRuleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val packageName: String,
    val activityKeyword: String?,
    val matchMode: String,
    val viewId: String?,
    val keyword: String?,
    val maxTextLength: Int,
    val requiredContextJoined: String,
    val xRatio: Float?,
    val yRatio: Float?,
    val conditionExpr: String? = null,
    val actionExpr: String? = null,
    val preferGesture: Boolean = false,
    val maxTriggersPerSession: Int = 2,
    val delayMs: Long,
    val cooldownMs: Long,
    val enabled: Boolean,
    val createdAtMs: Long,
) {
    fun toDomain(): CustomRule = CustomRule(
        id = id,
        name = name,
        packageName = packageName,
        activityKeyword = activityKeyword,
        matchMode = runCatching { CustomMatchMode.valueOf(matchMode) }.getOrDefault(CustomMatchMode.KEYWORD),
        viewId = viewId,
        keyword = keyword,
        maxTextLength = maxTextLength,
        requiredContextKeywords = requiredContextJoined
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() },
        xRatio = xRatio,
        yRatio = yRatio,
        conditionExpr = conditionExpr,
        actionExpr = actionExpr,
        preferGesture = preferGesture,
        maxTriggersPerSession = maxTriggersPerSession,
        delayMs = delayMs,
        cooldownMs = cooldownMs,
        enabled = enabled,
        createdAtMs = createdAtMs,
    )

    companion object {
        fun fromDomain(rule: CustomRule): CustomRuleEntity = CustomRuleEntity(
            id = rule.id,
            name = rule.name,
            packageName = rule.packageName,
            activityKeyword = rule.activityKeyword,
            matchMode = rule.matchMode.name,
            viewId = rule.viewId,
            keyword = rule.keyword,
            maxTextLength = rule.maxTextLength,
            requiredContextJoined = rule.requiredContextKeywords.joinToString("\n"),
            xRatio = rule.xRatio,
            yRatio = rule.yRatio,
            conditionExpr = rule.conditionExpr,
            actionExpr = rule.actionExpr,
            preferGesture = rule.preferGesture,
            maxTriggersPerSession = rule.maxTriggersPerSession,
            delayMs = rule.delayMs,
            cooldownMs = rule.cooldownMs,
            enabled = rule.enabled,
            createdAtMs = rule.createdAtMs,
        )
    }
}

@Entity(tableName = "hit_logs")
data class HitLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMs: Long,
    val packageName: String,
    val appLabel: String,
    val ruleId: String,
    val ruleName: String,
    val source: String,
    val matchedLabel: String,
    val actionType: String,
) {
    fun toDomain(): HitLogEntry = HitLogEntry(
        id = id,
        timestampMs = timestampMs,
        packageName = packageName,
        appLabel = appLabel,
        ruleId = ruleId,
        ruleName = ruleName,
        source = runCatching { MatchSource.valueOf(source) }.getOrDefault(MatchSource.BUILTIN),
        matchedLabel = matchedLabel,
        actionType = actionType,
    )

    companion object {
        fun fromDomain(entry: HitLogEntry): HitLogEntity = HitLogEntity(
            id = entry.id,
            timestampMs = entry.timestampMs,
            packageName = entry.packageName,
            appLabel = entry.appLabel,
            ruleId = entry.ruleId,
            ruleName = entry.ruleName,
            source = entry.source.name,
            matchedLabel = entry.matchedLabel,
            actionType = entry.actionType,
        )
    }
}

@Dao
interface CustomRuleDao {
    @Query("SELECT * FROM custom_rules ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<CustomRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: CustomRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<CustomRuleEntity>)

    @Query("UPDATE custom_rules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM custom_rules WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM custom_rules")
    suspend fun deleteAll()
}

@Dao
interface HitLogDao {
    @Query("SELECT * FROM hit_logs ORDER BY timestampMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 200): Flow<List<HitLogEntity>>

    @Query("SELECT COUNT(*) FROM hit_logs")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM hit_logs WHERE timestampMs >= :sinceMs")
    fun observeCountSince(sinceMs: Long): Flow<Int>

    @Insert
    suspend fun insert(entry: HitLogEntity)

    @Query("DELETE FROM hit_logs")
    suspend fun clearAll()

    @Query("DELETE FROM hit_logs WHERE id NOT IN (SELECT id FROM hit_logs ORDER BY timestampMs DESC LIMIT 500)")
    suspend fun trimOldLogs()
}

@Database(
    entities = [CustomRuleEntity::class, HitLogEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class ClearPopDatabase : RoomDatabase() {
    abstract fun customRuleDao(): CustomRuleDao
    abstract fun hitLogDao(): HitLogDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE custom_rules ADD COLUMN conditionExpr TEXT")
                db.execSQL("ALTER TABLE custom_rules ADD COLUMN actionExpr TEXT")
                db.execSQL("ALTER TABLE custom_rules ADD COLUMN preferGesture INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE custom_rules ADD COLUMN maxTriggersPerSession INTEGER NOT NULL DEFAULT 2")
            }
        }

        @Volatile
        private var instance: ClearPopDatabase? = null

        fun getInstance(context: Context): ClearPopDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ClearPopDatabase::class.java,
                    "clearpop.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
