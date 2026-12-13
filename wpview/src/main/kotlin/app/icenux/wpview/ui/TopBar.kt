package app.icenux.wpview.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.i18n.texts
import app.icenux.wpview.icons.Lucide

/** Shade behind the chrome so white icons read on light photos. */
internal val ChromeScrim = Color.Black.copy(alpha = 0.6f)

/**
 * Top bar (`ux.md`, R-01, R-03): file name on the left; photobar, slideshow and close on the
 * right. Date and position are not shown (F-07).
 *
 * @param filename Name of the current item; empty = none.
 * @param showPhotoBar Whether the photobar toggle is offered (there is something to show).
 * @param onSlideshow Slideshow button; `null` = hidden (needs capability `present`).
 * @param onClose Close button; `null` = hidden (the host gave no `onClose`).
 */
@Composable
internal fun TopBar(
    filename: String,
    showPhotoBar: Boolean,
    photoBarOpen: Boolean,
    onPhotoBar: () -> Unit,
    onSlideshow: (() -> Unit)?,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(ChromeScrim, Color.Transparent)))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = filename,
            style = TextStyle(color = ChromeContent, fontSize = 16.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        if (showPhotoBar) {
            ChromeIconButton(
                icon = Lucide.GalleryHorizontal,
                label = texts[Text.PhotoBar],
                onClick = onPhotoBar,
                selected = photoBarOpen,
            )
        }
        if (onSlideshow != null) ChromeIconButton(Lucide.Play, texts[Text.Slideshow], onSlideshow)
        if (onClose != null) ChromeIconButton(Lucide.X, texts[Text.Close], onClose)
    }
}
