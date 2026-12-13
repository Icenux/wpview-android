package app.icenux.wpview.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.i18n.texts
import app.icenux.wpview.icons.Lucide

/** Nothing to show (F-13): icon `image` and `viewer.empty`. */
@Composable
internal fun EmptyState(modifier: Modifier = Modifier) {
    CenteredMessage(Lucide.Image, texts[Text.Empty], modifier)
}

/** An item that cannot be loaded: icon `image-off` and `viewer.photoError`. */
@Composable
internal fun PhotoError(modifier: Modifier = Modifier) {
    CenteredMessage(Lucide.ImageOff, texts[Text.PhotoError], modifier)
}

/** A video that cannot be played: icon `video-off` and `video.error`. */
@Composable
internal fun VideoError(modifier: Modifier = Modifier) {
    CenteredMessage(Lucide.VideoOff, texts[Text.VideoError], modifier)
}

@Composable
private fun CenteredMessage(icon: ImageVector, text: String, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            imageVector = icon,
            contentDescription = null,
            colorFilter = ColorFilter.tint(ChromeContent.copy(alpha = 0.7f)),
            modifier = Modifier.size(48.dp),
        )
        BasicText(
            text = text,
            style = TextStyle(color = ChromeContent.copy(alpha = 0.85f), fontSize = 15.sp, textAlign = TextAlign.Center),
        )
    }
}
