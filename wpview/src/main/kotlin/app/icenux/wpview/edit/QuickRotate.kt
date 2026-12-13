package app.icenux.wpview.edit

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import app.icenux.wpview.contract.EditPatch
import app.icenux.wpview.contract.EditedImage
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.io.cacheDir
import app.icenux.wpview.view.displayFilename
import coil3.ImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * A quick edit shown in place of the host's image until the host gives the item a new `fullSrc`
 * (web: the edit overlay). [file] is the viewer's own copy; the host's result file is the host's.
 */
internal data class ShownEdit(val file: File, val fullSrc: String)

/**
 * Edited images shown over the host's items (S-41): after a quick turn or crop the viewer shows
 * its result at once, and the next turn starts from what is shown, not from the host's stale
 * original. An entry goes away when the host's `fullSrc` of the item changes.
 */
@Stable
internal class EditOverlay(initial: Map<String, ShownEdit> = emptyMap()) {
    private val entries = mutableStateMapOf<String, ShownEdit>().apply { putAll(initial) }

    operator fun get(id: String): ShownEdit? = entries[id]

    val isEmpty: Boolean get() = entries.isEmpty()

    /** [item] as it is shown: the edited copy instead of its sources while there is one. */
    fun shown(item: ViewerItem): ViewerItem {
        val entry = entries[item.id] ?: return item
        val path = entry.file.path
        // The name stays the original's; the size is the edit's, read from the file.
        return item.copy(filename = displayFilename(item), thumbSrc = path, previewSrc = null, fullSrc = path, width = null, height = null)
    }

    fun set(id: String, entry: ShownEdit) {
        entries.put(id, entry)?.takeIf { it.file != entry.file }?.file?.delete()
    }

    /** Drops entries whose item has a new `fullSrc` from the host (or is gone). */
    fun reconcile(items: List<ViewerItem>) {
        val sources = items.associate { it.id to it.fullSrc }
        for ((id, entry) in entries.toList()) {
            if (sources[id] != entry.fullSrc) {
                entries.remove(id)
                entry.file.delete()
            }
        }
    }

    fun clear() {
        entries.values.forEach { it.file.delete() }
        entries.clear()
    }

    fun snapshot(): Map<String, ShownEdit> = entries.toMap()

    companion object {
        /** Saved as id, file, fullSrc triples, so the shown edits survive a configuration change. */
        val Saver = Saver<EditOverlay, ArrayList<String>>(
            save = { overlay -> overlay.snapshot().flatMapTo(ArrayList()) { (id, e) -> listOf(id, e.file.path, e.fullSrc) } },
            restore = { list ->
                EditOverlay(list.chunked(3).filter { File(it[1]).isFile }.associate { it[0] to ShownEdit(File(it[1]), it[2]) })
            },
        )
    }
}

/** The overlay of the viewer; its own files are deleted when the viewer leaves for good. */
@Composable
internal fun rememberEditOverlay(items: List<ViewerItem>): EditOverlay {
    val overlay = rememberSaveable(saver = EditOverlay.Saver) { EditOverlay() }
    LaunchedEffect(items) { overlay.reconcile(items) }
    return overlay
}

/**
 * Quick turn and crop (F-46, F-72, R-11) and the editor's file work, in full resolution through
 * the host's loader. Edits of the viewer run one after another, so a second turn starts from the
 * result of the first (S-41).
 */
internal class QuickEdits(
    private val context: Context,
    private val imageLoader: ImageLoader,
    private val overlay: EditOverlay,
) {
    private val lock = Mutex()
    private val work get() = cacheDir(context, EDIT_WORK_DIR)

    private fun target(item: ViewerItem) = RenderTarget(cacheDir(context, EDITS_DIR), displayFilename(item), renderBudget(context))

    /** The photo as it is shown now: the overlay's copy, else the host's original. */
    suspend fun source(item: ViewerItem): EditSource? = withContext(Dispatchers.IO) {
        val shown = overlay[item.id]?.file?.takeIf { it.isFile }
        if (shown != null) {
            // A copy, so the overlay may replace its file while this source is still in use.
            val copy = File.createTempFile("source", ".bin", work)
            try {
                shown.copyTo(copy, overwrite = true)
                EditSource.Bytes(copy, isGifFile(copy))
            } catch (_: IOException) {
                copy.delete()
                null
            }
        } else {
            fetchEditSource(context, imageLoader, item.fullSrc, work)
        }
    }

    /** Renders [state] of [source] into a result file for the host. */
    suspend fun render(item: ViewerItem, source: EditSource, state: EditState, gifOp: GifOp? = null): EditedImage? =
        withContext(Dispatchers.IO) { renderToFile(source, state, target(item), gifOp) }

    /** Quick turn by [deg] (90 = right, 270 = left) clockwise; `null` when it failed. */
    suspend fun rotate(item: ViewerItem, deg: Int): EditPatch.Rotate? = lock.withLock {
        val source = source(item) ?: return@withLock null
        try {
            val image = render(item, source, EditState(quarterTurns = deg / QUARTER % EditState.TURNS), GifOp.Rotate(deg))
                ?: return@withLock null
            show(item, image)
            EditPatch.Rotate(deg, image)
        } finally {
            source.discard()
        }
    }

    /** Quick crop of the shown photo; `rect` of the patch is in its pixels (`api.md`). */
    suspend fun crop(item: ViewerItem, source: EditSource, crop: CropRect): EditPatch.Crop? = lock.withLock {
        val rect = withContext(Dispatchers.IO) { cropPixels(crop, source) } ?: return@withLock null
        val image = render(item, source, EditState(crop = crop), GifOp.Crop(rect.left, rect.top, rect.width, rect.height))
            ?: return@withLock null
        show(item, image)
        EditPatch.Crop(rect, image)
    }

    /** Shows [image] over the item until the host catches up; the viewer keeps its own copy. */
    private suspend fun show(item: ViewerItem, image: EditedImage) {
        val extension = if (image.mimeType == GIF) ".gif" else ".jpg"
        val copy = withContext(Dispatchers.IO) {
            val file = File.createTempFile("shown", extension, work)
            try {
                image.file.copyTo(file, overwrite = true)
            } catch (_: IOException) {
                file.delete()
                null
            }
        } ?: return
        overlay.set(item.id, ShownEdit(copy, item.fullSrc))
    }

    private companion object {
        const val QUARTER = 90
    }
}

@Composable
internal fun rememberQuickEdits(imageLoader: ImageLoader, overlay: EditOverlay): QuickEdits {
    val context = LocalContext.current
    return remember(context, imageLoader, overlay) { QuickEdits(context.applicationContext, imageLoader, overlay) }
}

/** Deletes the overlay's own files when the viewer leaves the composition. */
@Composable
internal fun DiscardOverlayOnExit(overlay: EditOverlay, changingConfigurations: () -> Boolean) {
    DisposableEffect(overlay) {
        onDispose { if (!changingConfigurations()) overlay.clear() }
    }
}
