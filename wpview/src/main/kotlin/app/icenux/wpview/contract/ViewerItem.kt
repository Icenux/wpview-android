package app.icenux.wpview.contract

/** Kind of media an item holds. */
public enum class MediaType {
    /** A still or animated image. */
    Image,

    /** A video; [ViewerItem.fullSrc] is the video and [ViewerItem.thumbSrc] its poster. */
    Video,
}

/**
 * One item in the window of media shown by the viewer.
 *
 * @property id Stable identifier; all intents refer to it.
 * @property type Image or video.
 * @property filename File name with extension, shown in the top bar.
 * @property thumbSrc Thumbnail or video poster (URL, file path or `content://` URI).
 * @property fullSrc Original image or the video.
 * @property previewSrc Larger preview between [thumbSrc] and [fullSrc]; when set, [fullSrc] loads only on zoom.
 * @property width Original width in px, if known.
 * @property height Original height in px, if known.
 * @property meta Free-form host data; the viewer never shows it.
 */
public data class ViewerItem(
    val id: String,
    val type: MediaType = MediaType.Image,
    val filename: String? = null,
    val thumbSrc: String,
    val fullSrc: String,
    val previewSrc: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val meta: Map<String, Any?> = emptyMap(),
)
