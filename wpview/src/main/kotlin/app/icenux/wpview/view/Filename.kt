package app.icenux.wpview.view

import app.icenux.wpview.contract.ViewerItem
import java.net.URLDecoder

/**
 * File name with extension for the top bar (F-06): `filename` → `meta["filename"]` → the last
 * segment of `fullSrc` without query and fragment. Inline data has no name.
 */
internal fun displayFilename(item: ViewerItem): String {
    item.filename?.takeIf { it.isNotEmpty() }?.let { return it }
    (item.meta["filename"] as? String)?.takeIf { it.isNotEmpty() }?.let { return it }
    val src = item.fullSrc
    if (src.startsWith("data:") || src.startsWith("blob:")) return ""
    val last = src.substringBefore('?').substringBefore('#').substringAfterLast('/')
    // Like decodeURIComponent: `+` stays a plus.
    return runCatching { URLDecoder.decode(last.replace("+", "%2B"), "UTF-8") }.getOrDefault(last)
}
