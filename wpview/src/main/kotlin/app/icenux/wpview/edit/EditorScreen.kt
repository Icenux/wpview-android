package app.icenux.wpview.edit

import app.icenux.wpview.ui.touchTarget
import androidx.compose.foundation.selection.toggleable
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.icenux.wpview.contract.AdjustName
import app.icenux.wpview.contract.CropAspect
import app.icenux.wpview.contract.EditPatch
import app.icenux.wpview.contract.EditedImage
import app.icenux.wpview.contract.FilterName
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.i18n.texts
import app.icenux.wpview.icons.Lucide
import app.icenux.wpview.ui.Accent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Test tag of the editor's root. */
internal const val EDITOR_TAG = "wpview-editor"

/** Test tag of the editor's photo. */
internal const val EDITOR_IMAGE_TAG = "wpview-editor-image"

/** Whether the editor's photo shows the original now (F-68); for tests. */
internal val ShowsOriginal = SemanticsPropertyKey<Boolean>("ShowsOriginal")
private var SemanticsPropertyReceiver.showsOriginal by ShowsOriginal

/**
 * The tools stand beside the photo from this size on, when the editor is also clearly wider than
 * tall; in any other shape the photo is larger with the tools below it.
 */
private val WideMinWidth = 840.dp
private val WideMinHeight = 480.dp
private const val WIDE_MIN_RATIO = 1.3f
private val SidePanelWidth = 400.dp

/** Filter thumbnails: one row under the photo, or three to a row of the side panel. */
private val ThumbnailSize = 72.dp
private val WideThumbnailSize = 116.dp

/** How far from the photo a stroke may start; a touch farther away (a thumb holding a tablet) draws nothing. */
private val DrawReach = 24.dp

private val SessionSaver = Saver<EditorSession, SavedEditor>(save = { it.save() }, restore = { EditorSession(it) })

/** The photo being edited: its source (kept for saving) and the preview the edits are shown on. */
private class Loaded(val source: EditSource, val preview: Bitmap)

/**
 * The editor (F-60 to F-71): a full screen over the viewer, always dark, opened on Filters. The
 * edits are shown on a preview of at most 2048 px; Save renders them in full resolution through
 * [render] and hands exactly one [EditPatch.Editor] to [onSave] (F-70, S-44), then closes. Close,
 * system back and Esc ask "Discard the changes?" when there are unsaved edits (F-69, S-46). The
 * unfinished edit survives a configuration change (Review Focus 3). In a wide window the tools are
 * in a panel beside the photo, otherwise below it.
 *
 * @param itemKey The edited item; a new key is a new editing session.
 * @param loadSource Gets the photo as the viewer shows it.
 * @param render Renders an edit of a source to the result file; `null` = failed.
 */
@Composable
internal fun EditorScreen(
    itemKey: String,
    loadSource: suspend () -> EditSource?,
    render: suspend (EditSource, EditState) -> EditedImage?,
    onSave: (EditPatch.Editor) -> Unit,
    onClose: () -> Unit,
) {
    val t = texts
    val session = rememberSaveable(itemKey, saver = SessionSaver) { EditorSession() }
    var confirmClose by rememberSaveable(itemKey) { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    var loaded by remember(itemKey) { mutableStateOf<Loaded?>(null) }
    var loadFailed by remember(itemKey) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val load by rememberUpdatedState(loadSource)
    LaunchedEffect(itemKey) {
        val result = withContext(Dispatchers.IO) {
            val source = load() ?: return@withContext null
            loadPreview(source)?.let { Loaded(source, it) } ?: null.also { source.discard() }
        }
        if (result == null) {
            loadFailed = true
        } else {
            session.imageRatio = result.preview.width.toFloat() / result.preview.height
            loaded = result
        }
    }
    DisposableEffect(loaded) {
        val current = loaded
        onDispose { current?.source?.discard() }
    }

    val edit = session.edit
    val canSave = loaded != null && !saving && !edit.isOriginal
    val close: () -> Unit = { if (edit.isOriginal || saving) onClose() else confirmClose = true }
    val save: () -> Unit = save@{
        val current = loaded ?: return@save
        if (!canSave) return@save
        val state = session.edit
        val steps = session.steps()
        saving = true
        saveFailed = false
        scope.launch {
            val image = withContext(Dispatchers.IO) { render(current.source, state) }
            saving = false
            if (image == null) {
                saveFailed = true
            } else {
                onSave(EditPatch.Editor(steps, image))
                onClose()
            }
        }
    }
    BackHandler { if (confirmClose) confirmClose = false else close() }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try {
            focus.requestFocus()
        } catch (_: IllegalStateException) {
            // Not attached yet.
        }
    }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(EditorColors.Background)
            .testTag(EDITOR_TAG)
            .focusRequester(focus)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val command = event.isCtrlPressed || event.isMetaPressed
                when {
                    event.key == Key.Escape -> {
                        if (confirmClose) confirmClose = false else close()
                        true
                    }
                    confirmClose || saving -> false
                    command && event.key == Key.Z && event.isShiftPressed -> true.also { session.redo() }
                    command && event.key == Key.Z -> true.also { session.undo() }
                    command && event.key == Key.Y -> true.also { session.redo() }
                    else -> false
                }
            }
            .focusable()
            // Touches never reach the viewer below.
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } },
    ) {
        val wide = maxWidth >= WideMinWidth && maxHeight >= WideMinHeight && maxWidth >= maxHeight * WIDE_MIN_RATIO
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorIconButton(Lucide.X, t[Text.EditorClose], close)
                BasicText(
                    t[Text.EditorTitle],
                    style = TextStyle(color = EditorColors.Content, fontSize = 20.sp, fontWeight = FontWeight.Medium),
                    modifier = Modifier.padding(start = 4.dp).weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                EditorIconButton(Lucide.Undo2, t[Text.EditorUndo], session::undo, enabled = session.history.canUndo && !saving)
                EditorIconButton(Lucide.Redo2, t[Text.EditorRedo], session::redo, enabled = session.history.canRedo && !saving)
                TextButton(t[Text.EditorSave], save, icon = Lucide.Check, primary = true, enabled = canSave, modifier = Modifier.padding(start = 4.dp))
            }
            if (saveFailed) {
                BasicText(
                    t[Text.EditorSaveFailed],
                    style = TextStyle(color = EditorColors.Danger, fontSize = 14.sp),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            // The photo keeps its place in the composition in both layouts, so a resized window
            // neither recomputes its preview nor ends a gesture on it.
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Box(Modifier.weight(1f).fillMaxHeight().padding(16.dp), contentAlignment = Alignment.Center) {
                    val current = loaded
                    when {
                        current != null -> EditedPreview(session, current.preview, saving)
                        loadFailed -> BasicText(t[Text.EditorLoadFailed], style = TextStyle(color = EditorColors.Muted, fontSize = 15.sp))
                    }
                    if (saving) {
                        BasicText(
                            t[Text.EditorSaving],
                            style = TextStyle(color = EditorColors.Content, fontSize = 15.sp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(EditorColors.Raised)
                                .padding(horizontal = 24.dp, vertical = 16.dp),
                        )
                    }
                }
                if (wide) {
                    Column(Modifier.width(SidePanelWidth).fillMaxHeight().background(EditorColors.Raised)) {
                        Tabs(session)
                        val scroll = key(session.tab) { rememberScrollState() }
                        Column(Modifier.weight(1f).verticalScroll(scroll).padding(top = 8.dp)) {
                            loaded?.let { ToolPanel(session, it.preview, saving, wrap = true) }
                        }
                    }
                }
            }
            if (!wide) {
                loaded?.let { ToolPanel(session, it.preview, saving, wrap = false) }
                Tabs(session)
            }
        }
        if (confirmClose) {
            EditorDialog(
                title = t[Text.EditorDiscardTitle],
                body = t[Text.EditorDiscardBody],
                confirm = t[Text.EditorDiscard],
                dismiss = t[Text.EditorKeepEditing],
                onConfirm = {
                    confirmClose = false
                    onClose()
                },
                onDismiss = { confirmClose = false },
            )
        }
    }
}

/** Deletes the viewer's copy of the photo, if it made one. */
internal fun EditSource.discard() {
    if (this is EditSource.Bytes) file.delete()
}

/**
 * The preview with the edits. Colors are applied while drawing, so dragging a slider is smooth;
 * the turned and mirrored form is redrawn only when the geometry changes.
 *
 * On the Crop tab the whole photo is shown with the crop frame; elsewhere only the crop, and
 * holding a finger on it shows the original (F-68) — not on Crop and Draw (S-47).
 */
@Composable
private fun EditedPreview(session: EditorSession, preview: Bitmap, saving: Boolean) {
    val t = texts
    val edit = session.edit
    val cropping = session.tab == EditorTab.Crop && !saving
    val drawing = session.tab == EditorTab.Draw && !saving
    var holding by remember { mutableStateOf(false) }
    // The original is shown only while held, and never on Crop and Draw.
    val showOriginal = holding && !cropping && !drawing
    val shaped = remember(preview, edit.quarterTurns, edit.flipped, edit.straighten) {
        if (edit.quarterTurns == 0 && !edit.flipped && edit.straighten == 0) {
            preview
        } else {
            renderEdited(preview, EditState(quarterTurns = edit.quarterTurns, flipped = edit.flipped, straighten = edit.straighten))
        }
    }
    val matrix = remember(edit.filter, edit.filterStrength, edit.adjustments) { ColorMath.matrixOf(edit) }
    // Shadows, highlights and sharpness are computed per pixel off the main thread; until then the
    // previous look stays, so the preview does not flicker while a slider is dragged.
    val tone = edit.adjustments
    var toned by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(shaped, tone.shadows, tone.highlights, tone.sharpness) {
        toned = if (ToneMath.isActive(tone)) {
            withContext(Dispatchers.Default) { tonedPreview(shaped, tone) { isActive } } ?: toned
        } else {
            null
        }
    }
    val current = toned?.takeIf { it.width == shaped.width && it.height == shaped.height } ?: shaped
    val shownBitmap = if (showOriginal) preview else current
    val shown = remember(shownBitmap) { shownBitmap.asImageBitmap() }
    val crop by rememberUpdatedState(edit.crop)
    val imageSize = IntSize(shaped.width, shaped.height)
    val description = t[
        when {
            cropping -> Text.EditorImageCrop
            drawing -> Text.EditorImageDraw
            else -> Text.EditorImage
        },
    ]
    val gestures = when {
        cropping -> Modifier.cropGestures(imageSize, edit.crop, session::cropRatio, session::dragCrop, session::dragFinished)
        drawing -> Modifier.pointerInput(imageSize, crop) {
            // A whole touch is one stroke: it starts with the finger down and ends with it up. Fingers
            // resting away from the photo do not matter, so this does not wait until all are up.
            awaitPointerEventScope {
                fun startsStroke(touch: Offset): Boolean =
                    crop.within(cropViewRect(imageSize, crop, size)).inflate(DrawReach.toPx()).contains(touch)

                fun pointAt(touch: Offset): StrokePoint {
                    val full = cropViewRect(imageSize, crop, size)
                    // Nothing is drawn outside the crop; the stroke keeps to its edge.
                    return StrokePoint(
                        ((touch.x - full.left) / full.width).coerceIn(crop.left, crop.right),
                        ((touch.y - full.top) / full.height).coerceIn(crop.top, crop.bottom),
                    )
                }
                while (true) {
                    val down = awaitPointerEvent().changes.firstOrNull { it.changedToDown() && startsStroke(it.position) } ?: continue
                    session.draw(pointAt(down.position), true)
                    down.consume()
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        session.draw(pointAt(change.position), false)
                        change.consume()
                    }
                    session.dragFinished()
                }
            }
        }
        else -> Modifier.pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    holding = true
                    tryAwaitRelease()
                    holding = false
                },
            )
        }
    }
    Canvas(
        Modifier
            .fillMaxSize()
            .testTag(EDITOR_IMAGE_TAG)
            .semantics {
                contentDescription = description
                showsOriginal = showOriginal
            }
            .then(gestures),
    ) {
        val canvas = IntSize(size.width.toInt(), size.height.toInt())
        val filter = ColorFilter.colorMatrix(ColorMatrix(matrix))
        if (cropping || showOriginal) {
            val frame = fitRect(IntSize(shown.width, shown.height), canvas)
            drawImage(
                image = shown,
                dstOffset = IntOffset(frame.left.toInt(), frame.top.toInt()),
                dstSize = IntSize(frame.width.toInt(), frame.height.toInt()),
                colorFilter = if (showOriginal) null else filter,
            )
            if (cropping) drawCropFrame(frame, edit.crop, EditorColors.Background.copy(alpha = SHADE_ALPHA), EditorColors.Content)
        } else {
            val part = edit.crop.toPixels(shown.width, shown.height)
            val frame = fitRect(IntSize(part.width, part.height), canvas)
            drawImage(
                image = shown,
                srcOffset = IntOffset(part.left, part.top),
                srcSize = IntSize(part.width, part.height),
                dstOffset = IntOffset(frame.left.toInt(), frame.top.toInt()),
                dstSize = IntSize(frame.width.toInt(), frame.height.toInt()),
                colorFilter = filter,
            )
        }
        if (!showOriginal) {
            // The drawing lies over the photo; on Crop all of it, elsewhere what stays in the crop.
            val shownSize = IntSize(shown.width, shown.height)
            val full = if (cropping) fitRect(shownSize, canvas) else cropViewRect(shownSize, edit.crop, canvas)
            val visible = if (cropping) full else edit.crop.within(full)
            val shorter = minOf(full.width, full.height)
            clipRect(visible.left, visible.top, visible.right, visible.bottom) {
                for (stroke in edit.strokes) {
                    val path = Path()
                    stroke.points.forEachIndexed { index, point ->
                        val x = full.left + point.x * full.width
                        val y = full.top + point.y * full.height
                        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    stroke.points.singleOrNull()?.let { path.lineTo(full.left + it.x * full.width, full.top + it.y * full.height) }
                    drawPath(path, Color(stroke.color), style = Stroke(stroke.width * shorter, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}

@Composable
private fun Tabs(session: EditorSession) {
    Row(Modifier.fillMaxWidth().background(EditorColors.Raised).padding(vertical = 4.dp)) {
        for (tab in EditorTab.entries) TabItem(tab, session, Modifier.weight(1f))
    }
}

/**
 * The tools of the chosen tab, laid out in the caller's column. With [wrap] (the side panel) rows
 * break into more lines, so nothing is cut or hidden there, not even with a large font.
 */
@Composable
private fun ToolPanel(session: EditorSession, preview: Bitmap, saving: Boolean, wrap: Boolean) {
    when (session.tab) {
        EditorTab.Crop -> CropPanel(session, saving, wrap)
        EditorTab.Filters -> FiltersPanel(session, preview, saving, wrap)
        EditorTab.Adjust -> AdjustPanel(session, saving, wrap)
        EditorTab.Draw -> DrawPanel(session, wrap)
    }
}

/** A row of tools that ends with one pushed to its right edge; with [wrap] what does not fit goes to the next line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolRow(wrap: Boolean, spacing: Dp, verticalAlignment: Alignment.Vertical, content: @Composable RowScope.() -> Unit) {
    val modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp)
    val arrangement = Arrangement.spacedBy(spacing)
    if (wrap) {
        FlowRow(
            modifier = modifier,
            horizontalArrangement = arrangement,
            verticalArrangement = arrangement,
            itemVerticalAlignment = verticalAlignment,
        ) { content() }
    } else {
        Row(modifier, horizontalArrangement = arrangement, verticalAlignment = verticalAlignment, content = content)
    }
}

/**
 * Options to pick from: one row scrolled sideways under the photo, or with [wrap] as many rows as
 * needed, so the side panel shows all of them at once.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(wrap: Boolean, spacing: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val arrangement = Arrangement.spacedBy(spacing)
    if (wrap) {
        FlowRow(
            modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = arrangement,
            verticalArrangement = arrangement,
        ) { content() }
    } else {
        Row(
            modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = arrangement,
        ) { content() }
    }
}

@Composable
private fun TabItem(tab: EditorTab, session: EditorSession, modifier: Modifier) {
    val t = texts
    val selected = session.tab == tab
    val (icon, label) = when (tab) {
        EditorTab.Crop -> Lucide.Crop to Text.EditorTabCrop
        EditorTab.Filters -> Lucide.WandSparkles to Text.EditorTabFilters
        EditorTab.Adjust -> Lucide.SlidersHorizontal to Text.EditorTabAdjust
        EditorTab.Draw -> Lucide.Pencil to Text.EditorTabDraw
    }
    val color = if (selected) EditorColors.Content else EditorColors.Muted
    Column(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) EditorColors.Well else EditorColors.Raised)
            .clickable(role = Role.Tab) { session.selectTab(tab) }
            .semantics(mergeDescendants = true) { this.selected = selected }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Image(icon, contentDescription = null, colorFilter = ColorFilter.tint(color), modifier = Modifier.size(22.dp))
        BasicText(texts[label], style = TextStyle(color = color, fontSize = 12.sp))
    }
}

private fun FilterName.text(): Text = when (this) {
    FilterName.Original -> Text.EditorFilterOriginal
    FilterName.Warm -> Text.EditorFilterWarm
    FilterName.Cool -> Text.EditorFilterCool
    FilterName.Cinema -> Text.EditorFilterCinema
    FilterName.Bw -> Text.EditorFilterBw
}

private fun AdjustName.text(): Text = when (this) {
    AdjustName.Brightness -> Text.EditorBrightness
    AdjustName.Contrast -> Text.EditorContrast
    AdjustName.Saturation -> Text.EditorSaturation
    AdjustName.Warmth -> Text.EditorWarmth
    AdjustName.Shadows -> Text.EditorShadows
    AdjustName.Highlights -> Text.EditorHighlights
    AdjustName.Sharpness -> Text.EditorSharpness
}

private fun CropAspect.text(): Text = when (this) {
    CropAspect.Free -> Text.EditorAspectFree
    CropAspect.Square -> Text.EditorAspectSquare
    CropAspect.FourThree -> Text.EditorAspectFourThree
    CropAspect.SixteenNine -> Text.EditorAspectSixteenNine
    CropAspect.Original -> Text.EditorAspectOriginal
}

/** Filters (F-64): thumbnails and the strength, which does nothing on Original. */
@Composable
private fun FiltersPanel(session: EditorSession, preview: Bitmap, saving: Boolean, wrap: Boolean) {
    val t = texts
    val edit = session.edit
    val thumbnail = remember(preview) { preview.asImageBitmap() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
        ValueSlider(
            label = t[Text.EditorStrength],
            value = if (edit.filter == FilterName.Original) 0 else edit.filterStrength,
            range = 0..EditState.FULL_STRENGTH,
            onDrag = session::dragFilterStrength,
            onFinished = session::dragFinished,
            enabled = edit.filter != FilterName.Original && !saving,
        )
        Choices(wrap, spacing = 8.dp) {
            for (filter in FilterName.entries) {
                FilterThumbnail(filter, thumbnail, edit.filter == filter, !saving, beside = wrap) { session.setFilter(filter) }
            }
        }
    }
}

/** @param beside Whether it is in the side panel: larger and with room for a name on two lines. */
@Composable
private fun FilterThumbnail(
    filter: FilterName,
    image: ImageBitmap,
    selected: Boolean,
    enabled: Boolean,
    beside: Boolean,
    onClick: () -> Unit,
) {
    val matrix = remember(filter) { ColorMath.filter(filter) }
    val shape = RoundedCornerShape(8.dp)
    val size = if (beside) WideThumbnailSize else ThumbnailSize
    val around = if (beside) EditorColors.Raised else EditorColors.Background
    Column(
        modifier = Modifier
            .width(size)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Image(
            bitmap = image,
            contentDescription = null,
            modifier = Modifier.size(size).clip(shape).border(2.dp, if (selected) Accent else around, shape),
            contentScale = ContentScale.Crop,
            colorFilter = ColorFilter.colorMatrix(ColorMatrix(matrix)),
        )
        BasicText(
            texts[filter.text()],
            style = TextStyle(
                color = if (selected) EditorColors.Content else EditorColors.Muted,
                fontSize = 12.sp,
                textAlign = if (beside) TextAlign.Center else TextAlign.Unspecified,
            ),
            maxLines = if (beside) 2 else 1,
        )
    }
}

/** Adjustments (F-65): one slider for the chosen pill. */
@Composable
private fun AdjustPanel(session: EditorSession, saving: Boolean, wrap: Boolean) {
    val t = texts
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
        ValueSlider(
            label = t[session.adjustment.text()],
            value = session.edit.adjustments.valueOf(session.adjustment),
            range = Adjustments.RANGE,
            onDrag = session::dragAdjustment,
            onFinished = session::dragFinished,
            enabled = !saving,
        )
        Choices(wrap, spacing = 6.dp) {
            for (adjustment in AdjustName.entries) {
                Pill(t[adjustment.text()], session.adjustment == adjustment, { session.selectAdjustment(adjustment) })
            }
        }
    }
}

/** Drawing (F-66): six colors, three thicknesses and the eraser. */
@Composable
private fun DrawPanel(session: EditorSession, wrap: Boolean) {
    val t = texts
    val brush = session.brush
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Brush.COLORS.forEachIndexed { index, color ->
            val selected = !brush.erasing && brush.color == color
            val label = t.format(Text.EditorBrushColor, "n" to index + 1)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.RadioButton) { session.selectBrushColor(color) }
                    .semantics {
                        contentDescription = label
                        this.selected = selected
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(color))
                        .border(2.dp, if (selected) Accent else EditorColors.Muted, CircleShape),
                )
            }
        }
    }
    ToolRow(wrap, spacing = 6.dp, verticalAlignment = Alignment.CenterVertically) {
        val widths = listOf(Text.EditorBrushThin, Text.EditorBrushMedium, Text.EditorBrushThick)
        Brush.WIDTHS.forEachIndexed { index, width ->
            Pill(t[widths[index]], !brush.erasing && brush.width == width, { session.selectBrushWidth(width) })
        }
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier
                .toggleable(value = brush.erasing, role = Role.Switch) { session.selectEraser(it) }
                .touchTarget()
                .clip(RoundedCornerShape(18.dp))
                .background(if (brush.erasing) Accent else EditorColors.Well)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Image(Lucide.Eraser, contentDescription = null, colorFilter = ColorFilter.tint(EditorColors.Content), modifier = Modifier.size(18.dp))
            BasicText(t[Text.EditorEraser], style = TextStyle(color = EditorColors.Content, fontSize = 14.sp))
        }
    }
}

/** Crop (F-61 to F-63): straighten, aspect ratios, rotate, mirror and reset all. */
@Composable
private fun CropPanel(session: EditorSession, saving: Boolean, wrap: Boolean) {
    val t = texts
    ValueSlider(
        label = t[Text.EditorStraighten],
        value = session.edit.straighten,
        range = EditState.STRAIGHTEN_RANGE,
        onDrag = session::dragStraighten,
        onFinished = session::dragFinished,
        enabled = !saving,
    )
    Choices(wrap, spacing = 6.dp, modifier = Modifier.padding(bottom = 4.dp)) {
        for (aspect in CropAspect.entries) {
            Pill(t[aspect.text()], session.aspect == aspect, { session.selectAspect(aspect) }, enabled = !saving)
        }
    }
    ToolRow(wrap, spacing = 8.dp, verticalAlignment = Alignment.Top) {
        TextButton(t[Text.EditorRotate], session::rotate, icon = Lucide.RotateCw, enabled = !saving)
        TextButton(t[Text.EditorMirror], session::mirror, icon = Lucide.FlipHorizontal2, enabled = !saving)
        Spacer(Modifier.weight(1f))
        TextButton(t[Text.EditorReset], session::reset, enabled = !saving && !session.edit.isOriginal)
    }
}
