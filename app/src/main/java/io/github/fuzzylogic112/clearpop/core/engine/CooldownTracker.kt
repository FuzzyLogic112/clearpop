package io.github.fuzzylogic112.clearpop.core.engine

/**
 * Prevents runaway repeated clicks and screen flickering by combining:
 * 1. Per-session target-fingerprint circuit breaker (at most 1 initial click + 1 optional
 *    gesture escalation if the exact same button is still on screen; afterwards locked
 *    for the session so ClearPop never spams an un-dismissable control).
 * 2. Per-rule cooldown and sliding per-window burst cap.
 * 3. Automatic session reset when the foreground package changes (user leaves & re-opens app).
 */
class CooldownTracker(
    private val burstWindowMs: Long = 6_000L,
    private val targetRetryMinIntervalMs: Long = 450L,
    private val targetRetryMaxWindowMs: Long = 2_800L,
    private val targetLockDurationMs: Long = 20_000L,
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
    private val lastRuleTriggerMs = HashMap<String, Long>()
    private val windowBurstTimestamps = HashMap<String, ArrayDeque<Long>>()
    private val sessionTargetAttempts = HashMap<String, TargetAttempt>()

    /**
     * Call whenever the foreground package changes so returning to an app starts a clean session
     * and stale package entries never accumulate in memory.
     */
    @Synchronized
    fun onForegroundPackageChanged(packageName: String) {
        if (packageName.isBlank()) return
        if (activePackage != packageName) {
            val keepPrefix = "$packageName::"
            sessionTargetAttempts.keys.removeAll { !it.startsWith(keepPrefix) }
            lastRuleTriggerMs.keys.removeAll { !it.startsWith(keepPrefix) }
            windowBurstTimestamps.keys.removeAll { !it.startsWith(keepPrefix) }
            activePackage = packageName
        }
    }

    @Synchronized
    fun canTrigger(
        packageName: String,
        activityClassName: String?,
        ruleId: String,
        cooldownMs: Long,
        maxClicksPerWindow: Int,
        nowMs: Long,
    ): Boolean {
        val ruleKey = "$packageName::$ruleId"
        val lastMs = lastRuleTriggerMs[ruleKey]
        if (lastMs != null && nowMs - lastMs < cooldownMs.coerceAtLeast(0L)) {
            return false
        }

        val winKey = "$packageName::${activityClassName.orEmpty()}"
        val queue = windowBurstTimestamps[winKey]
        if (queue != null) {
            pruneOld(queue, nowMs)
            if (queue.size >= maxClicksPerWindow.coerceAtLeast(1)) {
                return false
            }
        }
        return true
    }

    /**
     * Target-aware gate that allows:
     * - First clean attempt (when rule cooldown & burst cap allow)
     * - At most ONE gesture-escalation retry if an ACTION_CLICK did not dismiss the same button
     *   after [targetRetryMinIntervalMs] (within [targetRetryMaxWindowMs])
     * - Blocks all further clicks on that exact same target until [targetLockDurationMs] elapses
     *   or the user leaves the app.
     */
    @Synchronized
    fun evaluateTargetGate(
        packageName: String,
        activityClassName: String?,
        ruleId: String,
        targetFingerprint: String,
        cooldownMs: Long,
        maxClicksPerWindow: Int,
        nowMs: Long,
    ): TargetGate {
        val targetKey = "$packageName::${activityClassName.orEmpty()}::$ruleId::$targetFingerprint"
        val existing = sessionTargetAttempts[targetKey]

        if (existing != null) {
            val sinceLast = nowMs - existing.lastAttemptMs
            val sinceFirst = nowMs - existing.firstAttemptMs

            // Expired lock -> treat as fresh target
            if (sinceLast >= targetLockDurationMs) {
                sessionTargetAttempts.remove(targetKey)
            } else {
                // Allow a single clean gesture escalation if the first click was ACTION_CLICK
                // and the same button is still visibly lingering on screen.
                val canEscalate = existing.attempts == 1 &&
                    !existing.usedGestureAlready &&
                    sinceLast >= targetRetryMinIntervalMs &&
                    sinceFirst <= targetRetryMaxWindowMs
                return if (canEscalate) TargetGate.ALLOW_RETRY_GESTURE else TargetGate.BLOCKED
            }
        }

        return if (canTrigger(packageName, activityClassName, ruleId, cooldownMs, maxClicksPerWindow, nowMs)) {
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
    ) {
        val ruleKey = "$packageName::$ruleId"
        lastRuleTriggerMs[ruleKey] = nowMs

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
        lastRuleTriggerMs.clear()
        windowBurstTimestamps.clear()
        sessionTargetAttempts.clear()
    }

    private fun pruneOld(queue: ArrayDeque<Long>, nowMs: Long) {
        while (queue.isNotEmpty() && nowMs - queue.first() >= burstWindowMs) {
            queue.removeFirst()
        }
    }
}
