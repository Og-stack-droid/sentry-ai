package com.sentryai.app.domain.events

/**
 * Watches portable items by type. "Left behind": a person was there, has gone, and the item
 * stays. "Missing": an item that had been in view is no longer seen. Not thread safe.
 */
class ItemWatcher(
    private val settleMs: Long = 10_000,
    private val goneMs: Long = 5_000,
) {
    private class Item(val firstSeenMs: Long, var lastSeenMs: Long) {
        var reportedLeft = false
    }

    private val items = mutableMapOf<String, Item>()
    private var personSeenMs: Long? = null

    fun update(labels: Set<String>, elapsedMs: Long, wallClockMs: Long): List<SceneEvent> {
        val events = mutableListOf<SceneEvent>()
        if ("person" in labels) {
            personSeenMs = elapsedMs
            items.values.forEach { it.reportedLeft = false }
        }
        for (label in ITEMS) {
            val item = items[label]
            if (label in labels) {
                if (item == null) items[label] = Item(elapsedMs, elapsedMs) else item.lastSeenMs = elapsedMs
            } else if (item != null && elapsedMs - item.lastSeenMs >= goneMs) {
                if (item.lastSeenMs - item.firstSeenMs >= settleMs) {
                    events += SceneEvent(EventType.MISSING, "$label is no longer in view", wallClockMs, label)
                }
                items.remove(label)
            }
        }
        val person = personSeenMs ?: return events
        if (elapsedMs - person >= settleMs) {
            items.forEach { (label, item) ->
                // Only items that were there while the person was.
                if (!item.reportedLeft && item.firstSeenMs <= person && item.lastSeenMs == elapsedMs) {
                    item.reportedLeft = true
                    events += SceneEvent(EventType.LEFT_BEHIND, "$label was left behind", wallClockMs, label)
                }
            }
        }
        return events
    }

    fun reset() {
        items.clear()
        personSeenMs = null
    }

    private companion object {
        val ITEMS = listOf("backpack", "handbag", "suitcase", "laptop", "cell phone")
    }
}
