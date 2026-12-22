package io.github.fuzzylogic112.clearpop.core.engine

/**
 * Prevents runaway repeated clicks by combining per-rule cooldowns and a sliding
 * per-window burst limit.
 */
class CooldownTracker(
    private val burstWindowMs: Long = 4_000L,
) {
    private val lastRuleTriggerMs = HashMap<String, Long>()
    private val windowBurstTimestamps = HashMap<String, ArrayDeque<Long>>()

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

    @Synchronized
    fun recordTriggered(
        packageName: String,
        activityClassName: String?,
        ruleId: String,
        nowMs: Long,
    ) {
        val ruleKey = "$packageName::$ruleId"
        lastRuleTriggerMs[ruleKey] = nowMs

        val winKey = "$packageName::${activityClassName.orEmpty()}"
        val queue = windowBurstTimestamps.getOrPut(winKey) { ArrayDeque() }
        pruneOld(queue, nowMs)
        queue.addLast(nowMs)
    }

    @Synchronized
    fun clear() {
        lastRuleTriggerMs.clear()
        windowBurstTimestamps.clear()
    }

    private fun pruneOld(queue: ArrayDeque<Long>, nowMs: Long) {
        while (queue.isNotEmpty() && nowMs - queue.first() >= burstWindowMs) {
            queue.removeFirst()
        }
    }
}
