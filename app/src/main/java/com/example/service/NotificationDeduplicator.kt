package com.example.service

import java.util.LinkedHashMap

/**
 * Prevents duplicate or burst notification lighting triggers within a configurable time window.
 * Thread-safe and bounded in memory.
 */
class NotificationDeduplicator(
    private val windowMs: Long = 2_500L,
    private val maxEntries: Int = 128,
) {
    private val lock = Any()
    private val recentSignatures = object : LinkedHashMap<String, Long>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean {
            return size > maxEntries
        }
    }

    private val recentKeys = object : LinkedHashMap<String, Long>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean {
            return size > maxEntries
        }
    }

    fun shouldProcess(
        notificationKey: String,
        packageName: String,
        title: String,
        text: String,
        onlyAlertOnce: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = synchronized(lock) {
        pruneExpired(nowMs)
        val keyLastSeen = recentKeys[notificationKey]
        if (onlyAlertOnce && keyLastSeen != null && (nowMs - keyLastSeen) < windowMs * 4L) {
            false
        } else {
            val contentHash = (title.trim() + "|" + text.trim()).hashCode()
            val signature = "$notificationKey|$packageName|$contentHash"
            val lastSeen = recentSignatures[signature]
            if (lastSeen != null && (nowMs - lastSeen) < windowMs) {
                false
            } else {
                recentSignatures[signature] = nowMs
                recentKeys[notificationKey] = nowMs
                true
            }
        }
    }

    fun clear() = synchronized(lock) {
        recentSignatures.clear()
        recentKeys.clear()
    }

    fun size(): Int = synchronized(lock) {
        recentSignatures.size
    }

    private fun pruneExpired(nowMs: Long) {
        val iterator = recentSignatures.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if ((nowMs - entry.value) >= windowMs) {
                iterator.remove()
            }
        }
        val keyIterator = recentKeys.entries.iterator()
        while (keyIterator.hasNext()) {
            val entry = keyIterator.next()
            if ((nowMs - entry.value) >= windowMs * 4L) {
                keyIterator.remove()
            }
        }
    }
}
