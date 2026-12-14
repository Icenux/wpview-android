package app.icenux.wpview.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.icenux.wpview.contract.EditPatch
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.i18n.texts
import app.icenux.wpview.icons.Lucide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Test tag of the quick crop. */
internal const val QUICK_CROP_TAG = "wpview-quick-crop"

/** Test tag of the quick crop's photo with the frame. */
internal const val QUICK_CROP_IMAGE_TAG = "wpview-quick-crop-image"

private val CropSaver = Saver<CropRect, List<Float>>(
    save = { listOf(it.left, it.top, it.right, it.bottom) },
    restore = { CropRect.of(it[0], it[1], it[2], it[3]) },
)

/**
 * The quick crop of the bottom bar (F-72, R-05): only a free crop frame over the photo with Save
 * and Cancel. Save hands the result to [onCrop] at once (S-42); Cancel, system back and Esc send
 * nothing.
 *
 * @param loadSource Gets the photo as the viewer shows it.
 * @param crop Renders the crop of the source; `null` = failed.
 */
@Composable
internal fun QuickCropScreen(
    itemKey: String,
    loadSource: suspend () -> EditSource?,
    crop: suspend (EditSource, CropRect) -> EditPatch.Crop?,
    onCrop: (EditPatch.Crop) -> Unit,
    onClose: () -> Unit,
) {
    val t = texts
    var rect by rememberSaveable(itemKey, stateSaver = CropSaver) { mutableStateOf(CropRect.FULL) }
    var source by remember(itemKey) { mutableStateOf<EditSource?>(null) }
    var preview by remember(itemKey) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val load by rememberUpdatedState(loadSource)
    LaunchedEffect(itemKey) {
        val loaded = withContext(Dispatchers.IO) {
            val loaded = load() ?: return@withContext null
            loadPreview(loaded)?.let { loaded to it } ?: null.also { loaded.discard() }
        }
        if (loaded != null) {
            source = loaded.first
            preview = loaded.second
        }
    }
    DisposableEffect(source) {
        val current = source
        onDispose { current?.discard() }
    }
    val save: () -> Unit = save@{
        val current = source ?: return@save
        if (busy) return@save
        busy = true
        val chosen = rect
        scope.launch {
            val patch = crop(current, chosen)
            busy = false
            if (patch != null) onCrop(patch)
            onClose()
        }
    }
    BackHandler(onBack = onClose)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try {
            focus.requestFocus()
        } catch (_: IllegalStateException) {
            // Not attached yet.
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag(QUICK_CROP_TAG)
            .focusRequester(focus)
            .onPreviewKeyEvent { event ->
                (event.type == KeyEventType.KeyDown && event.key == Key.Escape).also { if (it) onClose() }
            }
            .focusable()
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } },
    ) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp)) {
                val image = preview
                if (image != null) {
                    val bitmap = remember(image) { image.asImageBitmap() }
                    val size = IntSize(image.width, image.height)
                    val description = t[Text.EditorImageCrop]
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            .testTag(QUICK_CROP_IMAGE_TAG)
                            .semantics { contentDescription = description }
                            .cropGestures(size, rect, { null }, { rect = it }, {}),
                    ) {
                        val frame = fitRect(size, IntSize(this.size.width.toInt(), this.size.height.toInt()))
                        drawImage(
                            bitmap,
                            dstOffset = IntOffset(frame.left.toInt(), frame.top.toInt()),
                            dstSize = IntSize(frame.width.toInt(), frame.height.toInt()),
                        )
                        drawCropFrame(frame, rect, Color.Black.copy(alpha = SHADE_ALPHA), Color.White)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End),
            ) {
                TextButton(t[Text.CommonCancel], onClose, enabled = !busy)
                TextButton(t[Text.EditorSave], save, icon = Lucide.Check, primary = true, enabled = source != null && !busy)
            }
        }
    }
}
