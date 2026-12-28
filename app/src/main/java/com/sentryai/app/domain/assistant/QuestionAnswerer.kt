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
    /** Seen in the last minute of scanning, by type. */
    val around: Map<String, Int> = emptyMap(),
    val timeOf: (Long) -> String = { it.toString() },
)

data class Answer(
    val text: String,
    val label: String? = null,
    /** The caller should reply with the weather instead of [text]. */
    val wantsWeather: Boolean = false,
)

/**
 * Understands everyday questions with fixed rules and answers only from what was detected.
 * No generative model is involved, so it cannot make things up.
 */
class QuestionAnswerer {

    fun answer(question: String, context: AssistantContext): Answer {
        val q = question.lowercase().replace(Regex("[^a-z ]"), " ").replace(Regex(" +"), " ").trim()
            .split(" ").joinToString(" ") { correct(it, context.taughtNames) }
        val labels = findLabels(q, context.taughtNames)
        val label = labels.firstOrNull() ?: context.lastLabel.takeIf { q.has("it", "them", "they") }

        smallTalk(q)?.let { return Answer(it, context.lastLabel) }
        if (q.has("weather", "temperature", "rain", "raining")) {
            return Answer("", context.lastLabel, wantsWeather = true)
        }
        if (q.has("yesterday")) return Answer(yesterday(context), context.lastLabel)
        if (q.has("last") && q.has("see", "saw", "seen") && label != null) {
            return Answer(lastSeen(label, context), label)
        }
        if (q.has("summary", "summarize", "summarise", "today")) return Answer(today(context), context.lastLabel)
        if (q.has("changed", "change", "different")) return Answer(changes(context), context.lastLabel)
        if (q.has("earlier", "history", "happened", "recorded") || q.startsWith("what left")) {
            return Answer(history(context), context.lastLabel)
        }
        if (q.startsWith("where") && label != null) return Answer(find(label, context), label)
        if (context.observedAt == null) {
            return Answer("I haven't seen anything yet. Open the Scanner and point the camera around.", label)
        }

        val side = side(q)
        val text = when {
            q.has("around", "room", "surroundings") -> around(context)
            side != null -> onSide(side, context)
            q.has("colour", "color") && label != null -> colour(label, context)
            q.has("biggest", "largest", "closest", "nearest") -> biggest(context)
            q.startsWith("how many") -> count(labels.ifEmpty { listOfNotNull(label) }, q, context)
            labels.size > 1 -> labels.joinToString(" ") { presence(it, context) }
            label != null -> presence(label, context)
            q.startsWith("can you see") || q.startsWith("is there") || q.startsWith("are there") ||
                q.startsWith("where") -> UNKNOWN
            q.has("what", "describe", "visible", "objects", "see", "scene", "look") -> describe(context)
            else -> HELP
        }
        return Answer(text, label)
    }

    /** Fixes a single slip, such as "laptpo", in longer words that name an object. */
    private fun correct(word: String, taught: List<String>): String {
        if (word.length < 6) return word
        val known = LABELS + taught + SYNONYMS.map { it.first }
        if (word in known || word.removeSuffix("s") in known) return word
        return known.singleOrNull { oneSlip(word, it) } ?: word
    }

    /** True if one added, missing, wrong or swapped letter separates the words. */
    private fun oneSlip(a: String, b: String): Boolean {
        if (a == b || kotlin.math.abs(a.length - b.length) > 1) return false
        val start = a.commonPrefixWith(b).length
        val x = a.substring(start)
        val y = b.substring(start)
        return x.drop(1) == y.drop(1) || x.drop(1) == y || x == y.drop(1) ||
            (x.length > 1 && y.length > 1 && x[0] == y[1] && x[1] == y[0] && x.drop(2) == y.drop(2))
    }

    private fun lastSeen(label: String, context: AssistantContext): String {
        if (context.observedAt != null && context.objects.any { it.label == label }) {
            return "${asOf(context)} the $label was in view."
        }
        val last = context.events.firstOrNull { it.label == label }
            ?: return "I have no record of ${amount(label, 1)}."
        return "Last record of the $label: ${context.timeOf(last.timeMs)}, ${last.message}."
    }

    private fun yesterday(context: AssistantContext): String {
        val start = context.todayStartMs - 86_400_000L
        val events = context.events.filter { it.timeMs >= start && it.timeMs < context.todayStartMs }
        if (events.isEmpty()) return "Nothing was recorded yesterday."
        return "Yesterday: ${events.size} events. The latest was: ${events.first().message}."
    }

    private fun smallTalk(q: String): String? = when {
        q in listOf("hi", "hello", "hey", "good morning", "good afternoon", "good evening") ->
            "Hello. Ask me what I can see, where something is, or what happened today."
        q.has("thanks", "thank") -> "You're welcome."
        q == "help" || q == "what can you do" || q == "who are you" -> HELP
        else -> null
    }

    private fun String.has(vararg words: String) = split(" ").any { it in words }

    private fun side(q: String): Side? = when {
        q.has("left") -> Side.LEFT
        q.has("right") -> Side.RIGHT
        q.has("center", "centre", "middle", "front", "ahead") -> Side.CENTER
        else -> null
    }

    /** Every object type named in the question, in the order asked. */
    private fun findLabels(q: String, taught: List<String>): List<String> {
        var text = " $q "
        val names = (taught + LABELS).flatMap {
            listOf(it to it, SceneAnalyzer.plural(it, 2) to it)
        } + SYNONYMS
        val found = mutableListOf<Pair<Int, String>>()
        // Longest first, so "hot dog" wins over "dog".
        for ((word, label) in names.sortedByDescending { it.first.length }) {
            val at = text.indexOf(" $word ")
            if (at >= 0) {
                found += at to label
                text = text.replaceRange(at + 1, at + 1 + word.length, "#".repeat(word.length))
            }
        }
        return found.sortedBy { it.first }.map { it.second }.distinct()
    }

    private fun asOf(context: AssistantContext) = "As of ${context.observedAt},"

    /** "two chairs, a laptop and an apple" */
    private fun spoken(counts: Map<String, Int>): String {
        val parts = counts.entries.map { (label, n) -> amount(label, n) }
        return if (parts.size < 2) parts.joinToString() else {
            parts.dropLast(1).joinToString(", ") + " and " + parts.last()
        }
    }

    private fun amount(label: String, n: Int): String {
        if (n == 1) return (if (label.first() in "aeiou") "an " else "a ") + label
        return "${NUMBERS.getOrNull(n) ?: n} ${SceneAnalyzer.plural(label, n)}"
    }

    private fun counts(objects: List<TrackedObject>) = objects.groupingBy { it.label }.eachCount()

    private fun describe(context: AssistantContext): String {
        if (context.objects.isEmpty()) return "${asOf(context)} I don't see any objects I recognise."
        val places = context.objects.groupBy { SceneAnalyzer.sideOf(it.box) }
            .entries.sortedBy { it.key }
            .joinToString(" ") { (side, list) ->
                SceneAnalyzer.phrase(side).replaceFirstChar { it.uppercase() } +
                    ": " + spoken(counts(list)) + "."
            }
        return "${asOf(context)} I can see ${spoken(counts(context.objects))}. $places"
    }

    private fun around(context: AssistantContext) =
        if (context.around.isEmpty()) {
            "I didn't recognise anything in the last minute of scanning. Pan the camera slowly."
        } else {
            "In the last minute of scanning I saw ${spoken(context.around)}."
        }

    private fun onSide(side: Side, context: AssistantContext): String {
        val matches = context.objects.filter { SceneAnalyzer.sideOf(it.box) == side }
        val where = SceneAnalyzer.phrase(side)
        if (matches.isEmpty()) return "${asOf(context)} I see nothing $where."
        val names = matches.joinToString(", ") { listOfNotNull(it.color, it.label).joinToString(" ") }
        return "${asOf(context)} $where I see: $names."
    }

    private fun colour(label: String, context: AssistantContext): String {
        val colours = context.objects.filter { it.label == label }.mapNotNull { it.color }.distinct()
        return if (colours.isEmpty()) {
            "I don't have a colour for a $label right now."
        } else {
            "${asOf(context)} the $label looks ${colours.joinToString(" and ")}."
        }
    }

    /** Size on screen is all the camera knows. It is not a distance. */
    private fun biggest(context: AssistantContext): String {
        val item = context.objects.maxByOrNull { it.box.area }
            ?: return "${asOf(context)} I don't see any objects I recognise."
        return "${asOf(context)} the ${item.label} takes up the most space in view. " +
            "That can mean it is closest, but I can't measure distance."
    }

    private fun count(labels: List<String>, q: String, context: AssistantContext): String {
        if (labels.isEmpty()) {
            return if (q.has("objects", "things")) {
                "${asOf(context)} I count ${context.objects.size} objects."
            } else {
                UNKNOWN
            }
        }
        val seen = counts(context.objects)
        val parts = labels.joinToString(" and ") {
            val n = seen[it] ?: 0
            "$n ${SceneAnalyzer.plural(it, n)}"
        }
        return "${asOf(context)} I count $parts."
    }

    private fun presence(label: String, context: AssistantContext): String {
        val matches = context.objects.filter { it.label == label }
        if (matches.isEmpty()) return "${asOf(context)} I don't see ${amount(label, 1)}."
        val places = matches.map { SceneAnalyzer.phrase(SceneAnalyzer.sideOf(it.box)) }.distinct()
        return "${asOf(context)} yes, I see ${amount(label, matches.size)} ${places.joinToString(" and ")}."
    }

    private fun find(label: String, context: AssistantContext): String {
        val now = context.objects.firstOrNull { it.label == label }
        if (context.observedAt != null && now != null) {
            val side = SceneAnalyzer.sideOf(now.box)
            val direction = when (side) {
                Side.LEFT -> "Turn left."
                Side.RIGHT -> "Turn right."
                Side.CENTER -> "It is straight ahead."
            }
            val name = listOfNotNull(now.color, label).joinToString(" ")
            return "${asOf(context)} the $name was ${SceneAnalyzer.phrase(side)}. $direction"
        }
        val last = context.events.firstOrNull { it.label == label }
        return if (last == null) {
            "I have no record of ${amount(label, 1)}."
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
        if (context.scenes.size < 2) return "I need two saved observations before I can compare them."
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
            "Nothing changed between the last two saved observations."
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
            "Describe what you see",
            "What is around me?",
            "Where is my phone?",
            "How many people are there?",
            "What changed?",
            "Summarize today",
            "What's the weather?",
        )

        private const val HELP =
            "I can describe the view or the room, count things, find an object, tell you its " +
                "colour, compare with before, summarize today and check the weather."
        private const val UNKNOWN =
            "I can't recognise that yet. I know 80 everyday object types, and you can teach me " +
                "more with Teach on the Scanner."

        private val NUMBERS = listOf(
            "no", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        )

        private val SYNONYMS = listOf(
            "phone" to "cell phone", "phones" to "cell phone", "sofa" to "couch",
            "table" to "dining table", "tables" to "dining table", "television" to "tv",
            "bike" to "bicycle", "persons" to "person", "plant" to "potted plant",
            "bag" to "handbag", "fridge" to "refrigerator", "computer" to "laptop",
        )

        /** The object types of the COCO dataset used to train EfficientDet. */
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
