package io.github.johankrs.kiri.core

import io.github.johankrs.kiri.core.backup.StoredValue

/**
 * A single reversible edit. Keep only changed settings in memory, including keys that did not
 * exist. A later edit of any of them invalidates the entire action. Unrelated settings survive.
 */
class RecentEdit private constructor(
    val previous: Map<String, StoredValue?>,
    private val expected: Map<String, StoredValue?>,
    val hidden: Boolean,
    val tvKey: String?,
) {
    fun canUndo(current: Map<String, StoredValue>): Boolean = expected.all { (key, value) -> current[key] == value }

    companion object {
        fun between(
            before: Map<String, StoredValue>,
            after: Map<String, StoredValue>,
            hidden: Boolean = false,
            tvKey: String? = null,
        ): RecentEdit? {
            val keys = (before.keys + after.keys).filter { before[it] != after[it] }
            if (keys.isEmpty()) return null
            return RecentEdit(keys.associateWith(before::get), keys.associateWith(after::get), hidden, tvKey)
        }
    }
}
