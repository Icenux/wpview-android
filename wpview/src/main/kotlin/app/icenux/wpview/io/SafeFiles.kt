package app.icenux.wpview.io

import android.content.Context
import java.io.File

/** Longest base of a file name the viewer writes. */
private const val MAX_FILE_BASE = 80

private val UNSAFE_FILE_CHARS = Regex("[^A-Za-z0-9._-]")

/**
 * A safe base for a file named after host data (filename, end of a URL): only the last path
 * component, without its extension, characters outside `[A-Za-z0-9._-]` replaced by `_`, no
 * leading dots, at most 80 characters; [fallback] when nothing is left. Use it for every file the
 * viewer writes from an item's name (video frames, editor output).
 */
internal fun safeFileBase(name: String, fallback: String): String {
    val last = name.substringAfterLast('/').substringAfterLast('\\')
    val base = last.substringBeforeLast('.', last)
    return base.replace(UNSAFE_FILE_CHARS, "_").trimStart('.').take(MAX_FILE_BASE).ifEmpty { fallback }
}

/**
 * [name] inside [dir], or `null` when the result would lie anywhere else (a separator or `..`
 * that slipped through); the viewer then writes nothing.
 */
internal fun safeFile(dir: File, name: String): File? {
    val file = File(dir, name)
    val inside = dir.canonicalPath + File.separator
    return file.takeIf { it.canonicalPath.startsWith(inside) && it.canonicalFile.parentFile == dir.canonicalFile }
}

/**
 * A new file `<base><suffix>.<extension>` in [dir] that does not exist yet: `photo_edit.jpg`,
 * then `photo_edit-2.jpg` and so on, so an earlier result the host still holds is never
 * overwritten. [base] is made safe here; `null` when no safe file can be made.
 */
internal fun newSafeFile(dir: File, base: String, suffix: String, extension: String, fallback: String): File? {
    val safe = safeFileBase(base, fallback)
    dir.mkdirs()
    for (attempt in 1..MAX_ATTEMPTS) {
        val name = if (attempt == 1) "$safe$suffix.$extension" else "$safe$suffix-$attempt.$extension"
        val file = safeFile(dir, name) ?: return null
        if (file.createNewFile()) return file
    }
    return null
}

private const val MAX_ATTEMPTS = 1000

/** The viewer's own directory under the app's cache, e.g. `wpview-edits`. */
internal fun cacheDir(context: Context, name: String): File = File(context.cacheDir, name).apply { mkdirs() }
