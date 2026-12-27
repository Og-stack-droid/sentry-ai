package com.sentryai.app.features.scanner

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sentryai.app.domain.detection.BoundingBox
import com.sentryai.app.domain.events.ZonePreset
import com.sentryai.app.domain.tracking.TrackedObject
import kotlin.math.roundToInt

/** Draws over a FIT_CENTER preview, using the same scaling as the preview. */
@Composable
fun DetectionOverlay(
    objects: List<TrackedObject>,
    zone: ZonePreset,
    imageWidth: Int,
    imageHeight: Int,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val accent = MaterialTheme.colorScheme.primary
    val zoneColor = MaterialTheme.colorScheme.secondary

    Canvas(modifier) {
        val scale = minOf(size.width / imageWidth, size.height / imageHeight)
        val shownWidth = imageWidth * scale
        val shownHeight = imageHeight * scale
        val originX = (size.width - shownWidth) / 2f
        val originY = (size.height - shownHeight) / 2f

        fun topLeft(box: BoundingBox) =
            Offset(originX + box.left * shownWidth, originY + box.top * shownHeight)

        fun boxSize(box: BoundingBox) =
            Size((box.right - box.left) * shownWidth, (box.bottom - box.top) * shownHeight)

        zone.box?.let {
            drawRect(zoneColor, topLeft(it), boxSize(it), style = Stroke(width = 1.dp.toPx()))
        }

        objects.forEach { item ->
            val corner = topLeft(item.box)
            drawRect(accent, corner, boxSize(item.box), style = Stroke(width = 2.dp.toPx()))

            val label = measurer.measure(
                "${item.color?.let { "$it " }.orEmpty()}${item.label} ${(item.score * 100).roundToInt()}% #${item.id}",
                TextStyle(color = Color.Black, fontSize = 12.sp),
            )
            val labelSize = Size(label.size.width.toFloat(), label.size.height.toFloat())
            val at = Offset(
                corner.x.coerceIn(0f, (size.width - labelSize.width).coerceAtLeast(0f)),
                (corner.y - labelSize.height).coerceAtLeast(0f),
            )
            drawRect(accent, at, labelSize)
            drawText(label, topLeft = at)
        }
    }
}
