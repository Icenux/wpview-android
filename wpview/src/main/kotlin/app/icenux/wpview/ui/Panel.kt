package app.icenux.wpview.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.icenux.wpview.contract.Theme

/** Colors of panels and menus; they follow `Settings.theme`, the photo stays on black. */
@Immutable
internal data class PanelColors(val background: Color, val content: Color, val muted: Color, val outline: Color)

private val LightPanel = PanelColors(
    background = Color(0xFFFFFFFF),
    content = Color(0xFF111111),
    muted = Color(0xFF6B7280),
    outline = Color(0x1F000000),
)

private val DarkPanel = PanelColors(
    background = Color(0xFF1F1F1F),
    content = Color(0xFFF5F5F5),
    muted = Color(0xFF9CA3AF),
    outline = Color(0x33FFFFFF),
)

/** Accent of selections and named faces. */
internal val Accent = Color(0xFF3B82F6)

/** Red of the favorite heart. */
internal val FavoriteRed = Color(0xFFEF4444)

internal val LocalPanelColors = staticCompositionLocalOf { DarkPanel }

internal val panelColors: PanelColors
    @Composable @ReadOnlyComposable get() = LocalPanelColors.current

/** Panel colors for [theme]; `System` follows the device. */
@Composable
internal fun panelColorsFor(theme: Theme): PanelColors = when (theme) {
    Theme.Light -> LightPanel
    Theme.Dark -> DarkPanel
    Theme.System -> if (isSystemInDarkTheme()) DarkPanel else LightPanel
}

/** Places a popup above its anchor, centred on it and kept inside the window. */
private object AboveAnchor : PopupPositionProvider {
    private const val GAP = 8

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchorBounds.center.x - popupContentSize.width / 2)
            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val y = (anchorBounds.top - GAP - popupContentSize.height).coerceAtLeast(0)
        return IntOffset(x, y)
    }
}

/**
 * A small menu above the button it belongs to (rating, color label, tags). Tapping outside or
 * system back closes it.
 */
@Composable
internal fun AnchoredPanel(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val colors = panelColors
    Popup(
        popupPositionProvider = AboveAnchor,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        val shape = RoundedCornerShape(16.dp)
        Box(
            Modifier
                .padding(8.dp)
                .shadow(8.dp, shape)
                .clip(shape)
                .background(colors.background)
                .border(1.dp, colors.outline, shape)
                .padding(8.dp),
        ) {
            content()
        }
    }
}
