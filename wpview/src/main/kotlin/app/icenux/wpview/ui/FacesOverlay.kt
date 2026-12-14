package app.icenux.wpview.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.icenux.wpview.contract.FaceBox
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.i18n.texts

/** Test tag of the face boxes over a photo. */
internal const val FACES_TAG = "wpview-faces"

private val LabelBackground = Color.Black.copy(alpha = 0.6f)

/** Where [face] lies on the screen when the photo occupies [bounds] (after zoom and pan). */
internal fun placeFace(face: FaceBox, bounds: Rect): Rect {
    val left = bounds.left + face.x * bounds.width
    val top = bounds.top + face.y * bounds.height
    return Rect(left, top, left + face.w * bounds.width, top + face.h * bounds.height)
}

/**
 * The face under [point]; a margin of [slop] counts as the face so a small one can be hit.
 * Overlapping faces: the smaller wins.
 */
internal fun List<FaceBox>.faceAt(point: Offset, bounds: Rect, slop: Float): FaceBox? {
    if (bounds.width <= 0f || bounds.height <= 0f) return null
    return map { it to placeFace(it, bounds) }
        .filter { (_, rect) -> rect.inflate(slop).contains(point) }
        .minByOrNull { (_, rect) -> rect.width * rect.height }
        ?.first
}

/**
 * Face boxes over a photo (F-50): a named face in the accent color with its name under the box,
 * an unknown one in white. [bounds] is read while drawing, so zoom and pan redraw only this.
 */
@Composable
internal fun FaceBoxes(faces: List<FaceBox>, bounds: () -> Rect, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = TextStyle(color = ChromeContent, fontSize = 13.sp)
    Canvas(modifier.fillMaxSize().testTag(FACES_TAG)) {
        val stroke = Stroke(width = 2.dp.toPx())
        val corner = CornerRadius(6.dp.toPx())
        val gap = 4.dp.toPx()
        val pad = 4.dp.toPx()
        val area = bounds()
        if (area.width <= 0f || area.height <= 0f) return@Canvas
        for (face in faces) {
            val rect = placeFace(face, area)
            val name = face.name
            drawRoundRect(
                color = if (name != null) Accent else Color.White,
                topLeft = rect.topLeft,
                size = rect.size,
                cornerRadius = corner,
                style = stroke,
            )
            if (name == null) continue
            val label = measurer.measure(
                text = name,
                style = style,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = (size.width - 2 * pad).toInt().coerceAtLeast(1)),
            )
            val width = label.size.width + 2 * pad
            val height = label.size.height + 2 * pad
            // The name sits under the face and never leaves the screen.
            val left = (rect.center.x - width / 2).coerceIn(0f, (size.width - width).coerceAtLeast(0f))
            val top = (rect.bottom + gap).coerceAtMost((size.height - height).coerceAtLeast(0f))
            drawRoundRect(LabelBackground, topLeft = Offset(left, top), size = Size(width, height), cornerRadius = corner)
            drawText(label, topLeft = Offset(left + pad, top + pad))
        }
    }
}

/**
 * The "Hide faces" pill under the top bar (`viewer.faces.hide`); with [noFaces] the line
 * `viewer.faces.none` below it.
 */
@Composable
internal fun FacesPill(noFaces: Boolean, onHide: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(top = 8.dp, start = 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onHide)
                .touchTarget()
                .clip(RoundedCornerShape(50))
                .background(Accent)
                .heightIn(min = 36.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(texts[Text.FacesHide], style = TextStyle(color = Color.White, fontSize = 14.sp))
        }
        if (noFaces) {
            BasicText(
                texts[Text.FacesNone],
                style = TextStyle(color = ChromeContent, fontSize = 13.sp, textAlign = TextAlign.Center),
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(LabelBackground).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}
