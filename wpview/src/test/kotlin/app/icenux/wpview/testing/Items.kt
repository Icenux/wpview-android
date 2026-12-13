package app.icenux.wpview.testing

import app.icenux.wpview.contract.MediaType
import app.icenux.wpview.contract.ViewerItem

/** Neutral test items `a.jpg`, `b.jpg`, … with distinct thumbnail and full sources. */
internal fun testItems(count: Int): List<ViewerItem> = List(count) { i ->
    val name = ('a' + i).toString()
    ViewerItem(id = name, filename = "$name.jpg", thumbSrc = "test://thumb/$name", fullSrc = "test://full/$name")
}

internal fun testVideo(name: String): ViewerItem = ViewerItem(
    id = name,
    type = MediaType.Video,
    filename = "$name.mp4",
    thumbSrc = "test://poster/$name",
    fullSrc = "test://video/$name",
)
