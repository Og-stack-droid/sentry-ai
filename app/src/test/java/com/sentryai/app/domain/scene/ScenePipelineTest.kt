package com.sentryai.app.domain.scene

import com.sentryai.app.domain.detection.BoundingBox
import com.sentryai.app.domain.detection.Detection
import com.sentryai.app.domain.events.EventType
import com.sentryai.app.domain.events.ZonePreset
import com.sentryai.app.domain.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenePipelineTest {
    private val leftBox = BoundingBox(0.05f, 0.2f, 0.3f, 0.8f)
    private val rightBox = BoundingBox(0.7f, 0.2f, 0.95f, 0.8f)
    private fun person(box: BoundingBox = leftBox, score: Float = 0.9f) =
        Detection("person", score, box)

    private val pipeline = ScenePipeline()
    private fun frame(time: Long, vararg detections: Detection, settings: AppSettings = AppSettings()) =
        pipeline.process(detections.toList(), settings, time, time)

    @Test
    fun iouOfIdenticalAndSeparateBoxes() {
        assertEquals(1f, leftBox.iou(leftBox), 0.001f)
        assertEquals(0f, leftBox.iou(rightBox), 0f)
        val half = BoundingBox(0f, 0f, 1f, 0.5f)
        assertEquals(0.5f, half.iou(BoundingBox(0f, 0f, 1f, 1f)), 0.001f)
    }

    @Test
    fun objectCountsOnlyAfterSeveralFramesAndEntersOnce() {
        assertTrue(frame(0, person()).objects.isEmpty())
        assertTrue(frame(100, person()).objects.isEmpty())
        val third = frame(200, person())
        assertEquals(1, third.objects.size)
        assertEquals(1, third.newObjects)
        assertTrue(frame(300, person()).events.isEmpty())
    }

    @Test
    fun briefDisappearanceKeepsIdAndLongOneLeaves() {
        repeat(3) { frame(it * 100L, person()) }
        assertTrue(frame(600).events.isEmpty())
        val back = frame(700, person())
        assertEquals(1, back.objects.single().id)
        assertTrue(back.events.isEmpty())
        val gone = frame(3_000)
        assertEquals(listOf(EventType.LEFT), gone.events.map { it.type })
    }

    @Test
    fun lowScoresAreIgnored() {
        repeat(5) {
            assertTrue(frame(it * 100L, person(score = 0.3f)).objects.isEmpty())
        }
    }

    @Test
    fun zoneEntryAndExitAreReportedOnce() {
        val settings = AppSettings(zone = ZonePreset.LEFT)
        val moved = BoundingBox(0.35f, 0.2f, 0.7f, 0.8f)
        val start = BoundingBox(0.2f, 0.2f, 0.55f, 0.8f)
        val events = (listOf(start, start, start, start, moved, moved)).mapIndexed { i, box ->
            frame(i * 100L, person(box), settings = settings).events.map { it.type }
        }.flatten()
        assertEquals(1, events.count { it == EventType.ZONE_ENTERED })
        assertEquals(1, events.count { it == EventType.ZONE_LEFT })
    }

    @Test
    fun twoNewObjectsAreASignificantChange() {
        val both = arrayOf(person(leftBox), person(rightBox))
        frame(0, *both)
        frame(100, *both)
        val result = frame(200, *both)
        assertEquals(1, result.events.count { it.type == EventType.SCENE_CHANGED })
    }

    @Test
    fun descriptionUsesOnlyDetectedObjects() {
        val both = arrayOf(person(leftBox), Detection("laptop", 0.8f, rightBox))
        repeat(2) { frame(it * 100L, *both) }
        val description = frame(200, *both).description
        assertEquals("1 person and 1 laptop are visible.", description.summary)
        assertEquals(listOf("The person is left of the laptop."), description.relations)
    }

    @Test
    fun emptySceneAndPlurals() {
        assertEquals("No objects detected.", frame(0).description.summary)
        assertEquals("people", SceneAnalyzer.plural("person", 2))
        assertEquals("couches", SceneAnalyzer.plural("couch", 2))
    }
}
