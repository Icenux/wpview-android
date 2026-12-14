package app.icenux.wpview.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.SlideshowContent
import app.icenux.wpview.contract.SlideshowTransition
import app.icenux.wpview.contract.Theme
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.i18n.Texts
import app.icenux.wpview.i18n.texts
import app.icenux.wpview.icons.Lucide
import java.text.NumberFormat
import kotlin.math.roundToInt

/** Test tag of the settings panel. */
internal const val SETTINGS_PANEL_TAG = "wpview-settings"

private const val SECOND_MS = 1_000
private const val MAX_SLIDE_SECONDS = 60
private const val ZOOM_STEP = 0.5f
private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 6f

/** Seek steps the spec allows (`api.md`); any other value counts as 10 s (R-19). */
private val SeekSteps = listOf(5, 10, 15, 30)
private const val DEFAULT_SEEK_STEP = 10

private val Scrim = Color.Black.copy(alpha = 0.5f)
private val PanelShape = RoundedCornerShape(20.dp)
private val ChipShape = RoundedCornerShape(50)

/**
 * The settings panel (F-95, `ux.md`): sections Slideshow, Video and Display in the order of the
 * spec. Every change goes to [onChange] at once; the language is not here (F-97). A tap beside
 * the panel or its close button calls [onClose].
 */
@Composable
internal fun SettingsPanel(settings: Settings, onChange: (Settings) -> Unit, onClose: () -> Unit) {
    val colors = panelColors
    val t = texts
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Scrim)
            // A tap beside the panel closes it; no semantics, the close button is the accessible way.
            .pointerInput(onClose) { detectTapGestures { onClose() } }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .padding(16.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .heightIn(max = maxHeight * 0.9f)
                .clip(PanelShape)
                .background(colors.background)
                .border(1.dp, colors.outline, PanelShape)
                // Taps inside the panel stay there.
                .pointerInput(Unit) { detectTapGestures {} }
                .testTag(SETTINGS_PANEL_TAG),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                    t[Text.SettingsTitle],
                    style = TextStyle(color = colors.content, fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                PanelIconButton(Lucide.X, t[Text.SettingsClose], onClose)
            }
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SlideshowSection(settings, onChange, t)
                VideoSection(settings, onChange, t)
                DisplaySection(settings, onChange, t)
            }
        }
    }
}

@Composable
private fun SlideshowSection(settings: Settings, onChange: (Settings) -> Unit, t: Texts) {
    SectionTitle(t[Text.SettingsSlideshow])
    val seconds = settings.slideshowMs / SECOND_MS
    StepperRow(
        label = t[Text.SettingsInterval],
        value = t.format(Text.SettingsSeconds, "n" to number(t, settings.slideshowMs / SECOND_MS.toFloat())),
        less = t[Text.SettingsShorter],
        more = t[Text.SettingsLonger],
        onLess = if (seconds > 1) ({ onChange(settings.copy(slideshowMs = (seconds - 1) * SECOND_MS)) }) else null,
        onMore = if (seconds < MAX_SLIDE_SECONDS) ({ onChange(settings.copy(slideshowMs = (seconds + 1) * SECOND_MS)) }) else null,
    )
    ChoiceRow(
        label = t[Text.SettingsTransition],
        options = listOf(
            SlideshowTransition.None to Text.TransitionNone,
            SlideshowTransition.Fade to Text.TransitionFade,
            SlideshowTransition.Slide to Text.TransitionSlide,
            SlideshowTransition.Zoom to Text.TransitionZoom,
            SlideshowTransition.Flip to Text.TransitionFlip,
            SlideshowTransition.Blur to Text.TransitionBlur,
        ).map { (value, text) -> value to t[text] },
        selected = settings.slideshowTransition,
    ) { onChange(settings.copy(slideshowTransition = it)) }
    SwitchRow(t[Text.SettingsLoop], settings.slideshowLoop) { onChange(settings.copy(slideshowLoop = it)) }
    SwitchRow(t[Text.SettingsShuffle], settings.slideshowShuffle) { onChange(settings.copy(slideshowShuffle = it)) }
    ChoiceRow(
        label = t[Text.SettingsContent],
        options = listOf(
            SlideshowContent.All to t[Text.ContentAll],
            SlideshowContent.Photos to t[Text.ContentPhotos],
            SlideshowContent.Videos to t[Text.ContentVideos],
        ),
        selected = settings.slideshowContent,
    ) { onChange(settings.copy(slideshowContent = it)) }
    SwitchRow(t[Text.SettingsAutoplaySlideshow], settings.autoplaySlideshow) {
        onChange(settings.copy(autoplaySlideshow = it))
    }
}

@Composable
private fun VideoSection(settings: Settings, onChange: (Settings) -> Unit, t: Texts) {
    SectionTitle(t[Text.SettingsVideo])
    SwitchRow(t[Text.SettingsAutoplayVideo], settings.autoplayVideo) { onChange(settings.copy(autoplayVideo = it)) }
    SwitchRow(t[Text.SettingsDoubleTapSeek], settings.doubleTapSeek) { onChange(settings.copy(doubleTapSeek = it)) }
    ChoiceRow(
        label = t[Text.SettingsSeekStep],
        options = SeekSteps.map { it to t.format(Text.SettingsSeconds, "n" to it) },
        selected = settings.seekStepSeconds.takeIf { it in SeekSteps } ?: DEFAULT_SEEK_STEP,
    ) { onChange(settings.copy(seekStepSeconds = it)) }
    SwitchRow(t[Text.SettingsBrightnessGesture], settings.brightnessGesture) {
        onChange(settings.copy(brightnessGesture = it))
    }
    SwitchRow(t[Text.SettingsVolumeGesture], settings.volumeGesture) { onChange(settings.copy(volumeGesture = it)) }
    SwitchRow(t[Text.SettingsAutoPip], settings.autoPictureInPicture) {
        onChange(settings.copy(autoPictureInPicture = it))
    }
}

@Composable
private fun DisplaySection(settings: Settings, onChange: (Settings) -> Unit, t: Texts) {
    SectionTitle(t[Text.SettingsDisplay])
    val zoom = settings.doubleTapZoom
    StepperRow(
        label = t[Text.SettingsDoubleTapZoom],
        value = t.format(Text.SettingsZoomFactor, "n" to number(t, zoom)),
        less = t[Text.SettingsSmaller],
        more = t[Text.SettingsLarger],
        onLess = if (zoom - ZOOM_STEP >= MIN_ZOOM) ({ onChange(settings.copy(doubleTapZoom = halfSteps(zoom - ZOOM_STEP))) }) else null,
        onMore = if (zoom + ZOOM_STEP <= MAX_ZOOM) ({ onChange(settings.copy(doubleTapZoom = halfSteps(zoom + ZOOM_STEP))) }) else null,
    )
    ChoiceRow(
        label = t[Text.SettingsTheme],
        options = listOf(
            Theme.System to t[Text.ThemeSystem],
            Theme.Light to t[Text.ThemeLight],
            Theme.Dark to t[Text.ThemeDark],
        ),
        selected = settings.theme,
    ) { onChange(settings.copy(theme = it)) }
}

/** Rounds to the nearest half, so a host value like 2.3 steps to 2.5 / 2. */
private fun halfSteps(value: Float): Float = (value / ZOOM_STEP).roundToInt() * ZOOM_STEP

/** [value] in the language of the texts, without a needless `.0`. */
private fun number(t: Texts, value: Float): String =
    NumberFormat.getNumberInstance(t.locale).apply { maximumFractionDigits = 1 }.format(value)

@Composable
private fun SectionTitle(text: String) {
    BasicText(
        text,
        style = TextStyle(color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun RowLabel(text: String, modifier: Modifier = Modifier) {
    BasicText(text, style = TextStyle(color = panelColors.content, fontSize = 15.sp), modifier = modifier)
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = panelColors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowLabel(label, Modifier.weight(1f).padding(end = 12.dp))
        Box(
            Modifier
                .size(width = 40.dp, height = 24.dp)
                .clip(CircleShape)
                .background(if (checked) Accent else colors.outline)
                .padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(Modifier.size(18.dp).clip(CircleShape).background(Color.White))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceRow(label: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val colors = panelColors
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        RowLabel(label)
        // Each chip is a 48 dp target drawn 36 dp tall, so the rows need no extra spacing.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((value, text) in options) {
                val on = value == selected
                Box(
                    Modifier
                        .selectable(selected = on, role = Role.RadioButton) { onSelect(value) }
                        .touchTarget()
                        .heightIn(min = 36.dp)
                        .clip(ChipShape)
                        .background(if (on) Accent else Color.Transparent)
                        .border(1.dp, if (on) Accent else colors.outline, ChipShape)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(text, style = TextStyle(color = if (on) Color.White else colors.content, fontSize = 14.sp))
                }
            }
        }
    }
}

/** A value with buttons for less and more; a `null` action = at its limit. */
@Composable
private fun StepperRow(
    label: String,
    value: String,
    less: String,
    more: String,
    onLess: (() -> Unit)?,
    onMore: (() -> Unit)?,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        RowLabel(label, Modifier.weight(1f).padding(end = 12.dp))
        PanelIconButton(Lucide.Minus, less, onLess)
        BasicText(
            value,
            style = TextStyle(color = panelColors.content, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            modifier = Modifier.widthIn(min = 48.dp).padding(horizontal = 4.dp),
        )
        PanelIconButton(Lucide.Plus, more, onMore)
    }
}

/** A round icon button in a panel; `null` [onClick] = shown dimmed and does nothing. */
@Composable
private fun PanelIconButton(icon: ImageVector, label: String, onClick: (() -> Unit)?) {
    val colors = panelColors
    Box(
        Modifier
            .size(MinTouchTarget)
            .clip(CircleShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            icon,
            contentDescription = null,
            colorFilter = ColorFilter.tint(if (onClick != null) colors.content else colors.muted.copy(alpha = 0.5f)),
            modifier = Modifier.size(20.dp),
        )
    }
}
