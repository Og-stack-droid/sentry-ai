package com.sentryai.app.domain.teach

import com.sentryai.app.domain.detection.BoundingBox
import com.sentryai.app.domain.detection.Detection
import org.junit.Assert.assertEquals
import org.junit.Test

class TeachingTest {
    private val box = BoundingBox(0.1f, 0.1f, 0.5f, 0.5f)
    private val samples = listOf(TaughtSample("shoe", floatArrayOf(1f, 0f)))

    private fun run(relabeler: Relabeler, label: String, vector: FloatArray, time: Long) =
        relabeler.apply(listOf(Detection(label, 0.4f, box)), samples, 0.7f, time) { vector }.single()

    @Test
    fun renamesOnlyCloseMatches() {
        assertEquals("shoe", run(Relabeler(), "cat", floatArrayOf(1f, 0.1f), 0).label)
        assertEquals("cat", run(Relabeler(), "cat", floatArrayOf(0f, 1f), 0).label)
    }

    @Test
    fun neverRenamesPeople() {
        assertEquals("person", run(Relabeler(), "person", floatArrayOf(1f, 0f), 0).label)
    }

    @Test
    fun reusesResultForAStillBoxThenChecksAgain() {
        val relabeler = Relabeler()
        run(relabeler, "cat", floatArrayOf(1f, 0f), 0)
        assertEquals("shoe", run(relabeler, "cat", floatArrayOf(0f, 1f), 500).label)
        assertEquals("cat", run(relabeler, "cat", floatArrayOf(0f, 1f), 1_500).label)
    }

    @Test
    fun cleansNames() {
        assertEquals("my red shoe", cleanName("  My  RED shoe! "))
    }
}
