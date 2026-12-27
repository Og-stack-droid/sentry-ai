package com.sentryai.app.domain.assistant

import com.sentryai.app.domain.detection.BoundingBox
import com.sentryai.app.domain.history.SceneSnapshot
import com.sentryai.app.domain.tracking.TrackedObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionAnswererTest {
    private fun thing(id: Int, label: String, x: Float) =
        TrackedObject(id, label, 0.9f, BoundingBox(x, 0.2f, x + 0.2f, 0.6f))

    private val context = AssistantContext(
        observedAt = "10:00",
        objects = listOf(thing(1, "person", 0f), thing(2, "person", 0.4f), thing(3, "laptop", 0.75f)),
        scenes = listOf(
            SceneSnapshot(2, 2, "", listOf("person", "person", "laptop")),
            SceneSnapshot(1, 1, "", listOf("person", "cup")),
        ),
        events = emptyList(),
    )

    private fun ask(q: String, c: AssistantContext = context) = QuestionAnswerer().answer(q, c)

    @Test
    fun countsPeopleAndSeveralThings() {
        assertEquals("As of 10:00, I count 2 people.", ask("How many people are in the scene?").text)
        assertEquals("As of 10:00, I count 2 people and 1 laptop.", ask("how many people and laptops").text)
    }

    @Test
    fun findsObjectsAndSides() {
        assertEquals("As of 10:00, yes, I see a laptop on the right.", ask("Can you see a laptop?").text)
        assertEquals("As of 10:00, on the left I see: person.", ask("Which objects are on the left side?").text)
        assertTrue(ask("Where is my computer?").text.contains("Turn right"))
    }

    @Test
    fun describesInEverydayWords() {
        assertTrue(ask("Describe what you see").text.startsWith("As of 10:00, I can see two people and a laptop."))
        val room = ask("What is around me?", context.copy(around = mapOf("chair" to 3, "apple" to 1)))
        assertEquals("In the last minute of scanning I saw three chairs and an apple.", room.text)
    }

    @Test
    fun followUpUsesLastObject() {
        val answer = ask("where is it", context.copy(lastLabel = "laptop"))
        assertTrue(answer.text.contains("on the right"))
    }

    @Test
    fun describesChanges() {
        val text = ask("What changed since the previous observation?").text
        assertTrue(text.contains("1 more person"))
        assertTrue(text.contains("1 more laptop"))
        assertTrue(text.contains("1 fewer cup"))
    }

    @Test
    fun handlesSmallTalkAndWeather() {
        assertTrue(ask("Hello!").text.startsWith("Hello"))
        assertTrue(ask("What's the weather like?").wantsWeather)
    }

    @Test
    fun admitsWhatItCannotDetect() {
        assertTrue(ask("Can you see a shoe?").text.startsWith("I can't recognise that"))
    }

    @Test
    fun saysWhenNothingWasObserved() {
        val text = ask("What is visible?", context.copy(observedAt = null)).text
        assertTrue(text.startsWith("I haven't seen"))
    }
}
