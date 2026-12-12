package com.homeworkoutcoach.app.build

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process

/** Time on screen in the picked apps, read from Android's usage stats (Usage access). Nothing leaves the phone. */
object ScrollMeter {
    fun hasAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Milliseconds [packages] were in front between [from] and [to]; 0 without Usage access. */
    fun millis(context: Context, packages: Set<String>, from: Long, to: Long): Long {
        if (packages.isEmpty() || !hasAccess(context)) return 0
        val usm = context.getSystemService(UsageStatsManager::class.java)
        val events = runCatching { usm.queryEvents(from, to) }.getOrNull() ?: return 0
        return sum(
            sequence {
                val e = UsageEvents.Event()
                while (events.hasNextEvent()) {
                    events.getNextEvent(e)
                    if (e.packageName in packages) yield(Triple(e.packageName, e.eventType, e.timeStamp))
                }
            },
            from, to,
        )
    }

    // Event types: 1 resumed (moved to front), 2 paused (moved back), 23 stopped.
    private const val RESUMED = 1
    private const val PAUSED = 2
    private const val STOPPED = 23

    /**
     * Adds up time in front from (package, type, time) events in order. An app already in front at [from] (its first event
     * is a pause) counts from [from]; one still in front at [to] counts until [to].
     */
    internal fun sum(events: Sequence<Triple<String, Int, Long>>, from: Long, to: Long): Long {
        val since = mutableMapOf<String, Long?>()
        var total = 0L
        for ((pkg, type, at) in events) {
            when (type) {
                RESUMED -> if (since[pkg] == null) since[pkg] = at
                PAUSED, STOPPED -> {
                    val start = if (pkg in since) since[pkg] else from
                    if (start != null) total += (at - start).coerceAtLeast(0)
                    since[pkg] = null
                }
            }
        }
        since.values.filterNotNull().forEach { total += (to - it).coerceAtLeast(0) }
        return total
    }
}
