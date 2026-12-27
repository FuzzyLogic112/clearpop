package io.github.fuzzylogic112.clearpop.core.engine

/**
 * Prevents runaway repeated clicks, screen flickering, and false hits by combining:
 * 1. True foreground-app session tracking (ignores transient systemui/IME/overlay noise so
 *    status-bar speed ticks like "0.07 KB/s" NEVER wipe active app locks!).
 * 2. App-launch elapsed time tracking (enables strict splash-window caps, e.g. 8s).
 * 3. Per-session target-fingerprint circuit breaker (at most 1 initial click + 1 optional
 *    gesture escalation if the exact same button lingers; then locked for the whole session).
 * 4. Per-session rule actionMaximum cap + per-rule cooldown + sliding per-window burst cap.
 */
class CooldownTracker(
    private val burstWindowMs: Long = 6_000L,
    private val targetRetryMinIntervalMs: Long = 450L,
    private val targetRetryMaxWindowMs: Long = 2_800L,
    private val targetLockDurationMs: Long = 60_000L,
) {
    enum class TargetGate {
        ALLOW_INITIAL,
        ALLOW_RETRY_GESTURE,
        BLOCKED,
    }

    private data class TargetAttempt(
        val attempts: Int,
        val firstAttemptMs: Long,
        val lastAttemptMs: Long,
        val usedGestureAlready: Boolean,
    )

    private var activePackage: String? = null
    private var sessionStartedAtMs: Long = -1L
    private val lastRuleTriggerMs = HashMap<String, Long>()
    private val sessionRuleTriggerCounts = HashMap<String, Int>()
    private val windowBurstTimestamps = HashMap<String, ArrayDeque<Long>>()
    private val sessionTargetAttempts = HashMap<String, TargetAttempt>()

    /**
     * Updates the true foreground application session.
     * Transient system overlays (status bar, systemui, IMEs, ClearPop itself) are strictly ignored
     * so they NEVER reset the user's current app session or wipe target circuit-breakers.
     */
    @Synchronized
    fun onForegroundPackageChanged(packageName: String, nowMs: Long = 0L) {
        if (packageName.isBlank()) return
        if (BuiltinRules.isTransientOverlayPackage(packageName)) return

        if (activePackage != packageName) {
            val keepPrefix = "$packageName::"
            sessionTargetAttempts.keys.removeAll { !it.startsWith(keepPrefix) }
            lastRuleTriggerMs.keys.removeAll { !it.startsWith(keepPrefix) }
            sessionRuleTriggerCounts.keys.removeAll { !it.startsWith(keepPrefix) }
            windowBurstTimestamps.keys.removeAll { !it.startsWith(keepPrefix) }
            activePackage = packageName
            sessionStartedAtMs = if (nowMs > 0L) nowMs else -1L
        }
    }

    /**
     * Returns elapsed milliseconds since the user entered [packageName] in the current session.
     * Initializes session start lazily on first evaluation if [onForegroundPackageChanged] had
     * not yet recorded a timestamp.
     */
    @Synchronized
    fun elapsedInCurrentSessionMs(packageName: String, nowMs: Long): Long {
        if (activePackage != packageName) {
            onForegroundPackageChanged(packageName, nowMs)
        } else if (sessionStartedAtMs < 0L) {
            sessionStartedAtMs = nowMs
        }
        return (nowMs - sessionStartedAtMs).coerceAtLeast(0L)
    }

    @Synchronized
    fun canTrigger(
        packageName: String,
        activityClassName: String?,
        ruleId: String,
        cooldownMs: Long,
        maxClicksPerWindow: Int,
        nowMs: Long,
        maxTriggersPerSession: Int = Int.MAX_VALUE,
    ): Boolean {
        val ruleKey = "$packageName::$ruleId"
        val sessionCount = sessionRuleTriggerCounts[ruleKey] ?: 0
        if (sessionCount >= maxTriggersPerSession.coerceAtLeast(1)) {
            return false
        }

        val lastMs = lastRuleTriggerMs[ruleKey]
        if (lastMs != null && nowMs - lastMs < cooldownMs.coerceAtLeast(0L)) {
            return false
        }

        return hasWindowCapacity(packageName, activityClassName, maxClicksPerWindow, nowMs)
    }

    private fun hasWindowCapacity(
        packageName: String,
        activityClassName: String?,
        maxClicksPerWindow: Int,
        nowMs: Long,
    ): Boolean {
        val queue = windowBurstTimestamps["$packageName::${activityClassName.orEmpty()}"] ?: return true
        pruneOld(queue, nowMs)
        return queue.size < maxClicksPerWindow.coerceAtLeast(1)
    }

    @Synchronized
    fun evaluateTargetGate(
        packageName: String,
        activityClassName: String?,
        ruleId: String,
        targetFingerprint: String,
        cooldownMs: Long,
        maxClicksPerWindow: Int,
        nowMs: Long,
        maxTriggersPerSession: Int = Int.MAX_VALUE,
    ): TargetGate {
        val targetKey = "$packageName::${activityClassName.orEmpty()}::$ruleId::$targetFingerprint"
        val existing = sessionTargetAttempts[targetKey]

        if (existing != null) {
            val sinceLast = nowMs - existing.lastAttemptMs
            val sinceFirst = nowMs - existing.firstAttemptMs

            if (sinceLast >= targetLockDurationMs) {
                sessionTargetAttempts.remove(targetKey)
            } else {
                val canEscalate = existing.attempts == 1 &&
                    !existing.usedGestureAlready &&
                    sinceLast >= targetRetryMinIntervalMs &&
                    sinceFirst <= targetRetryMaxWindowMs &&
                    hasWindowCapacity(packageName, activityClassName, maxClicksPerWindow, nowMs)
                return if (canEscalate) TargetGate.ALLOW_RETRY_GESTURE else TargetGate.BLOCKED
            }
        }

        return if (
            canTrigger(
                packageName = packageName,
                activityClassName = activityClassName,
                ruleId = ruleId,
                cooldownMs = cooldownMs,
                maxClicksPerWindow = maxClicksPerWindow,
                nowMs = nowMs,
                maxTriggersPerSession = maxTriggersPerSession,
            )
        ) {
            TargetGate.ALLOW_INITIAL
        } else {
            TargetGate.BLOCKED
        }
    }

    @Synchronized
    fun recordTriggered(
        packageName: String,
        activityClassName: String?,
        ruleId: String,
        nowMs: Long,
        targetFingerprint: String = "",
        usedGesture: Boolean = false,
        isRetryEscalation: Boolean = false,
    ) {
        if (activePackage == null && !BuiltinRules.isTransientOverlayPackage(packageName)) {
            activePackage = packageName
            sessionStartedAtMs = nowMs
        }

        val ruleKey = "$packageName::$ruleId"
        lastRuleTriggerMs[ruleKey] = nowMs
        if (!isRetryEscalation) {
            sessionRuleTriggerCounts[ruleKey] = (sessionRuleTriggerCounts[ruleKey] ?: 0) + 1
        }

        val winKey = "$packageName::${activityClassName.orEmpty()}"
        val queue = windowBurstTimestamps.getOrPut(winKey) { ArrayDeque() }
        pruneOld(queue, nowMs)
        queue.addLast(nowMs)

        if (targetFingerprint.isNotEmpty()) {
            val targetKey = "$packageName::${activityClassName.orEmpty()}::$ruleId::$targetFingerprint"
            val prev = sessionTargetAttempts[targetKey]
            sessionTargetAttempts[targetKey] = if (prev == null) {
                TargetAttempt(
                    attempts = 1,
                    firstAttemptMs = nowMs,
                    lastAttemptMs = nowMs,
                    usedGestureAlready = usedGesture,
                )
            } else {
                prev.copy(
                    attempts = prev.attempts + 1,
                    lastAttemptMs = nowMs,
                    usedGestureAlready = prev.usedGestureAlready || usedGesture,
                )
            }
        }
    }

    @Synchronized
    fun clear() {
        activePackage = null
        sessionStartedAtMs = -1L
        lastRuleTriggerMs.clear()
        sessionRuleTriggerCounts.clear()
        windowBurstTimestamps.clear()
        sessionTargetAttempts.clear()
    }

    private fun pruneOld(queue: ArrayDeque<Long>, nowMs: Long) {
        while (queue.isNotEmpty() && nowMs - queue.first() >= burstWindowMs) {
            queue.removeFirst()
        }
    }
}
