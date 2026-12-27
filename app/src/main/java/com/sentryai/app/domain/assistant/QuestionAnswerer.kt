package com.sentryai.app.domain.assistant

import com.sentryai.app.domain.events.EventType
import com.sentryai.app.domain.history.SceneSnapshot
import com.sentryai.app.domain.history.StoredEvent
import com.sentryai.app.domain.scene.SceneAnalyzer
import com.sentryai.app.domain.scene.Side
import com.sentryai.app.domain.tracking.TrackedObject

data class AssistantContext(
    /** Null if the camera has not analyzed anything since the app opened. */
    val observedAt: String?,
    val objects: List<TrackedObject>,
    /** Newest first. */
    val scenes: List<SceneSnapshot>,
    /** Newest first. */
    val events: List<StoredEvent>,
    /** The object type last asked about, for follow-ups such as "where is it?". */
    val lastLabel: String? = null,
    val taughtNames: List<String> = emptyList(),
    val todayStartMs: Long = 0,
)

data class Answer(val text: String, val label: String? = null)

/** Answers from stored detections with fixed rules. No generative model is involved. */
class QuestionAnswerer {

    fun answer(question: String, context: AssistantContext): Answer {
        val q = question.lowercase().replace(Regex("[^a-z ]"), " ").replace(Regex(" +"), " ").trim()
        val label = findLabel(q, context.taughtNames)
        val follow = label ?: context.lastLabel.takeIf { q.has("it", "them", "they") }

        return when {
            q.isEmpty() -> Answer(HELP)
            q.has("summary", "summarize", "summarise", "today") -> Answer(today(context), context.lastLabel)
            q.startsWith("where") && follow != null -> Answer(find(follow, context), follow)
            q.has("changed", "change", "different") -> Answer(changes(context), context.lastLabel)
            q.has("earlier", "history", "happened", "recorded") || q.startsWith("what left") ->
                Answer(history(context), context.lastLabel)
            context.observedAt == null ->
                Answer("I have not observed anything yet. Open Scanner and point the camera.", label)
            side(q) != null -> Answer(onSide(side(q)!!, context), label)
            q.startsWith("how many") -> Answer(count(follow, q, context), follow)
            follow != null -> Answer(presence(follow, context), follow)
            q.startsWith("can you see") || q.startsWith("is there") || q.startsWith("are there") ||
                q.startsWith("where") -> Answer(UNKNOWN)
            q.has("what", "describe", "visible", "objects", "see", "scene") ->
                Answer(seen(context, describe(context.objects)))
            else -> Answer(HELP)
        }
    }

    private fun String.has(vararg words: String) = split(" ").any { it in words }

    private fun side(q: String): Side? = when {
        q.has("left") -> Side.LEFT
        q.has("right") -> Side.RIGHT
        q.has("center", "centre", "middle") -> Side.CENTER
        else -> null
    }

    private fun findLabel(q: String, taught: List<String>): String? {
        val padded = " $q "
        val names = (taught + LABELS).flatMap { listOf(it to it, SceneAnalyzer.plural(it, 2) to it) } + SYNONYMS
        // Longest first, so "hot dog" wins over "dog".
        return names.sortedByDescending { it.first.length }
            .firstOrNull { " ${it.first} " in padded }?.second
    }

    private fun seen(context: AssistantContext, text: String) = "At ${context.observedAt}: $text"

    private fun describe(objects: List<TrackedObject>): String {
        if (objects.isEmpty()) return "no objects were detected."
        val parts = objects.groupingBy { it.label }.eachCount()
            .map { "${it.value} ${SceneAnalyzer.plural(it.key, it.value)}" }
        return "I detected " + parts.joinToString(", ") + "."
    }

    private fun onSide(side: Side, context: AssistantContext): String {
        val matches = context.objects.filter { SceneAnalyzer.sideOf(it.box) == side }
        val where = SceneAnalyzer.phrase(side)
        return if (matches.isEmpty()) {
            seen(context, "nothing was detected $where of the image.")
        } else {
            seen(context, "$where: " + matches.joinToString(", ") { listOfNotNull(it.color, it.label).joinToString(" ") } + ".")
        }
    }

    private fun count(label: String?, q: String, context: AssistantContext): String {
        if (label == null) {
            return if (q.has("objects", "things")) {
                seen(context, "${context.objects.size} objects were detected.")
            } else {
                UNKNOWN
            }
        }
        val number = context.objects.count { it.label == label }
        return seen(context, "$number ${SceneAnalyzer.plural(label, number)} detected.")
    }

    private fun presence(label: String, context: AssistantContext): String {
        val matches = context.objects.filter { it.label == label }
        if (matches.isEmpty()) return seen(context, "no $label was detected.")
        val places = matches.joinToString(", ") { SceneAnalyzer.phrase(SceneAnalyzer.sideOf(it.box)) }
        return seen(context, "${matches.size} ${SceneAnalyzer.plural(label, matches.size)} detected, $places.")
    }

    private fun find(label: String, context: AssistantContext): String {
        val now = context.objects.firstOrNull { it.label == label }
        if (context.observedAt != null && now != null) {
            val direction = when (SceneAnalyzer.sideOf(now.box)) {
                Side.LEFT -> "Turn left."
                Side.RIGHT -> "Turn right."
                Side.CENTER -> "It is straight ahead."
            }
            val colour = now.color?.let { "$it " }.orEmpty()
            return seen(context, "the $colour$label was ${SceneAnalyzer.phrase(SceneAnalyzer.sideOf(now.box))}. $direction")
        }
        val last = context.events.firstOrNull { it.label == label }
        return if (last == null) {
            "I have no record of a $label."
        } else {
            "It is not in the last view. Last record: ${last.message}."
        }
    }

    private fun today(context: AssistantContext): String {
        val today = context.events.filter { it.timeMs >= context.todayStartMs }
        if (today.isEmpty()) return "Nothing has been recorded today."
        val entered = today.filter { it.type == EventType.ENTERED }
            .mapNotNull { it.label }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .joinToString(", ") { "${it.value} ${SceneAnalyzer.plural(it.key, it.value)}" }
        val alerts = today.count { it.notified }
        return "Today: ${today.size} events and $alerts alerts." +
            if (entered.isEmpty()) "" else " Entered the view: $entered."
    }

    private fun changes(context: AssistantContext): String {
        if (context.scenes.size < 2) return "There are not yet two saved observations to compare."
        val now = context.scenes[0].labels.groupingBy { it }.eachCount()
        val before = context.scenes[1].labels.groupingBy { it }.eachCount()
        val differences = (now.keys + before.keys).mapNotNull { label ->
            val delta = (now[label] ?: 0) - (before[label] ?: 0)
            when {
                delta > 0 -> "$delta more ${SceneAnalyzer.plural(label, delta)}"
                delta < 0 -> "${-delta} fewer ${SceneAnalyzer.plural(label, -delta)}"
                else -> null
            }
        }
        return if (differences.isEmpty()) {
            "The last two saved observations contain the same objects."
        } else {
            "Since the previous saved observation: " + differences.joinToString(", ") + "."
        }
    }

    private fun history(context: AssistantContext): String =
        if (context.events.isEmpty()) {
            "No events are saved yet."
        } else {
            "Latest events:\n" + context.events.take(5).joinToString("\n") { it.message }
        }

    companion object {
        val SUGGESTIONS = listOf(
            "What objects are visible?",
            "How many people are there?",
            "Can you see a laptop?",
            "What changed?",
            "What is on the left?",
            "Where is my phone?",
            "Summarize today",
        )

        private const val HELP =
            "I answer with fixed rules about detected objects. Ask what is visible, how many " +
                "there are, where something is, or what changed."
        private const val UNKNOWN =
            "I cannot detect that. The model only knows 80 object types, such as person, " +
                "laptop, chair, bottle, book and cell phone."

        private val SYNONYMS = listOf(
            "phone" to "cell phone", "phones" to "cell phone", "sofa" to "couch",
            "table" to "dining table", "tables" to "dining table", "television" to "tv",
            "bike" to "bicycle", "persons" to "person", "plant" to "potted plant",
        )

        /** The object types of the COCO dataset used to train EfficientDet-Lite0. */
        private val LABELS = (
            "person,bicycle,car,motorcycle,airplane,bus,train,truck,boat,traffic light,fire hydrant," +
                "stop sign,parking meter,bench,bird,cat,dog,horse,sheep,cow,elephant,bear,zebra,giraffe," +
                "backpack,umbrella,handbag,tie,suitcase,frisbee,skis,snowboard,sports ball,kite," +
                "baseball bat,baseball glove,skateboard,surfboard,tennis racket,bottle,wine glass,cup," +
                "fork,knife,spoon,bowl,banana,apple,sandwich,orange,broccoli,carrot,hot dog,pizza," +
                "donut,cake,chair,couch,potted plant,bed,dining table,toilet,tv,laptop,mouse,remote," +
                "keyboard,cell phone,microwave,oven,toaster,sink,refrigerator,book,clock,vase," +
                "scissors,teddy bear,hair drier,toothbrush"
            ).split(",")
    }
}
