package app.icenux.wpview.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Icons from Lucide (https://lucide.dev, ISC license, see NOTICE), drawn as 24 × 24 outlines
 * with a 2 px stroke. Tint them with a color filter.
 */
internal object Lucide {
    /** `x` */
    val X: ImageVector by lazy { icon("x", "M18 6 6 18", "m6 6 12 12") }

    /** `gallery-horizontal` */
    val GalleryHorizontal: ImageVector by lazy {
        icon(
            "gallery-horizontal",
            "M2 3v18",
            "M8 3h8a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
            "M22 3v18",
        )
    }

    /** `play` */
    val Play: ImageVector by lazy { icon("play", "M6 3 20 12 6 21Z") }

    /** `image` */
    val Image: ImageVector by lazy {
        icon(
            "image",
            "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
            "M7 9a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
            "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21",
        )
    }

    /** `image-off` */
    val ImageOff: ImageVector by lazy {
        icon(
            "image-off",
            "M2 2 22 22",
            "M10.41 10.41a2 2 0 1 1-2.83-2.83",
            "M13.5 13.5 6 21",
            "M18 12 21 15",
            "M3.59 3.59A1.99 1.99 0 0 0 3 5v14a2 2 0 0 0 2 2h14c.55 0 1.052-.22 1.41-.59",
            "M21 15V5a2 2 0 0 0-2-2H9",
        )
    }

    /** `star` */
    val Star: ImageVector by lazy { icon("star", STAR) }

    /** `star`, filled. */
    val StarFilled: ImageVector by lazy { icon("star", STAR, fill = true) }

    /** `heart` */
    val Heart: ImageVector by lazy { icon("heart", HEART) }

    /** `heart`, filled. */
    val HeartFilled: ImageVector by lazy { icon("heart", HEART, fill = true) }

    /** `circle` */
    val Circle: ImageVector by lazy { icon("circle", CIRCLE) }

    /** `circle-off` */
    val CircleOff: ImageVector by lazy {
        icon("circle-off", "m2 2 20 20", "M8.35 2.69A10 10 0 0 1 21.3 15.65", "M19.08 19.08A10 10 0 1 1 4.92 4.92")
    }

    /** `tag` */
    val Tag: ImageVector by lazy {
        icon(
            "tag",
            "M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z",
            "M7 7.5a.5 .5 0 1 0 1 0a.5 .5 0 1 0-1 0",
        )
    }

    /** `rotate-ccw` */
    val RotateCcw: ImageVector by lazy {
        icon("rotate-ccw", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5")
    }

    /** `rotate-cw` */
    val RotateCw: ImageVector by lazy {
        icon("rotate-cw", "M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8", "M21 3v5h-5")
    }

    /** `crop` */
    val Crop: ImageVector by lazy { icon("crop", "M6 2v14a2 2 0 0 0 2 2h14", "M18 22V8a2 2 0 0 0-2-2H2") }

    /** `wand-sparkles` */
    val WandSparkles: ImageVector by lazy {
        icon(
            "wand-sparkles",
            "m21.64 3.64-1.28-1.28a1.21 1.21 0 0 0-1.72 0L2.36 18.64a1.21 1.21 0 0 0 0 1.72l1.28 1.28a1.2 1.2 0 0 0 1.72 0L21.64 5.36a1.2 1.2 0 0 0 0-1.72",
            "m14 7 3 3",
            "M5 6v4",
            "M19 14v4",
            "M10 2v2",
            "M7 8H3",
            "M21 16h-4",
            "M11 3H9",
        )
    }

    /** `info` */
    val Info: ImageVector by lazy { icon("info", CIRCLE, "M12 16v-4", "M12 8h.01") }

    /** `share-2` */
    val Share2: ImageVector by lazy {
        icon(
            "share-2",
            "M15 5a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
            "M3 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
            "M15 19a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
            "M8.59 13.51 15.42 17.49",
            "M15.41 6.51 8.59 10.49",
        )
    }

    /** `trash-2` */
    val Trash2: ImageVector by lazy {
        icon(
            "trash-2",
            "M10 11v6",
            "M14 11v6",
            "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6",
            "M3 6h18",
            "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2",
        )
    }

    /** `archive-restore` */
    val ArchiveRestore: ImageVector by lazy {
        icon(
            "archive-restore",
            "M12 13v8",
            "M20 8v11a2 2 0 0 1-2 2h-2",
            "M4 8v11a2 2 0 0 0 2 2h2",
            "m9 16 3-3 3 3",
            "M3 3h18a1 1 0 0 1 1 1v3a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z",
        )
    }

    /** `check` */
    val Check: ImageVector by lazy { icon("check", "M20 6 9 17l-5-5") }

    /**
     * `circle` filled with [fill] and outlined in [stroke]; drawn in its own colors, so do not
     * tint it.
     */
    fun circleFilled(fill: Color, stroke: Color): ImageVector =
        icon("circle", CIRCLE, fill = true, fillColor = fill, strokeColor = stroke)

    private const val STAR =
        "M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.12 2.12 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.12 2.12 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.12 2.12 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.12 2.12 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.12 2.12 0 0 0 1.597-1.16z"

    private const val HEART =
        "M2 9.5a5.5 5.5 0 0 1 9.591-3.676.56.56 0 0 0 .818 0A5.49 5.49 0 0 1 22 9.5c0 2.29-1.5 4-3 5.5l-5.492 5.313a2 2 0 0 1-3 .019L5 15c-1.5-1.5-3-3.2-3-5.5"

    private const val CIRCLE = "M2 12a10 10 0 1 0 20 0a10 10 0 1 0-20 0"

    private fun icon(name: String, vararg paths: String): ImageVector = icon(name, *paths, fill = false)

    /**
     * Builds an icon from Lucide path data. Black by default (tinted by the caller); [fill] also
     * fills the closed shapes.
     */
    private fun icon(
        name: String,
        vararg paths: String,
        fill: Boolean,
        fillColor: Color = Color.Black,
        strokeColor: Color = Color.Black,
    ): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
        for (path in paths) {
            builder.addPath(
                pathData = addPathNodes(path),
                fill = if (fill) SolidColor(fillColor) else null,
                stroke = SolidColor(strokeColor),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return builder.build()
    }
}
