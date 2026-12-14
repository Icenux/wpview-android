package app.icenux.wpview.video

import app.icenux.wpview.ui.MinTouchTarget
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.i18n.texts
import app.icenux.wpview.icons.Lucide
import app.icenux.wpview.ui.Accent
import app.icenux.wpview.ui.AnchoredPanel
import app.icenux.wpview.ui.ChromeContent
import app.icenux.wpview.ui.ChromeIconButton
import app.icenux.wpview.ui.panelColors
import kotlin.math.roundToInt

/** Test tag of the row of player options. */
internal const val VIDEO_OPTIONS_TAG = "wpview-video-options"

/** Test tag of the seek bar. */
internal const val SEEK_BAR_TAG = "wpview-seek-bar"

/** Under this height (a phone on its side) the centre controls move up, off the bottom controls. */
internal val LowScreenHeight = 520.dp

private val ControlBackground = Color.Black.copy(alpha = 0.45f)
private val LowScreenTopPadding = 64.dp
private const val PERCENT = 100

/**
 * Centre controls (F-80, F-81): back by a step, play / pause, forward by a step. On a low screen
 * (height under 520 dp) they sit at the top instead of the middle (`ux.md`, Video).
 */
@Composable
internal fun VideoCenterControls(controller: VideoController, stepSeconds: Int, modifier: Modifier = Modifier) {
    val step = seekStep(stepSeconds)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val low = maxHeight < LowScreenHeight
        Row(
            modifier = if (low) {
                Modifier.align(Alignment.TopCenter).padding(top = LowScreenTopPadding)
            } else {
                Modifier.align(Alignment.Center)
            },
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundControl(Lucide.Rewind, texts.format(Text.VideoBack, "n" to step)) {
                controller.step(forward = false, stepSeconds = step)
            }
            val playing = controller.status.playing
            RoundControl(
                icon = if (playing) Lucide.Pause else Lucide.Play,
                label = texts[if (playing) Text.VideoPause else Text.VideoPlay],
                large = true,
                onClick = controller::togglePlay,
            )
            RoundControl(Lucide.FastForward, texts.format(Text.VideoForward, "n" to step)) {
                controller.step(forward = true, stepSeconds = step)
            }
        }
    }
}

@Composable
private fun RoundControl(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, large: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(if (large) 72.dp else 56.dp).clip(CircleShape).background(ControlBackground),
        contentAlignment = Alignment.Center,
    ) {
        ChromeIconButton(icon = icon, label = label, onClick = onClick)
    }
}

/**
 * The player's options and the seek bar above the bottom bar (`ux.md`, Video).
 *
 * @param onSaveFrame `null` = no capability `videoFrame` or no `onVideoFrame` (F-84).
 * @param onPictureInPicture `null` = picture-in-picture is not offered (F-89).
 */
@Composable
internal fun VideoBottomControls(
    controller: VideoController,
    onSaveFrame: (() -> Unit)?,
    onPictureInPicture: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        VideoOptions(controller, onSaveFrame, onPictureInPicture)
        SeekBar(
            positionMs = controller.positionMs,
            durationMs = controller.status.durationMs,
            onSeek = controller::seekTo,
        )
    }
}

/**
 * Row of options in the order of `ux.md`: speed with its menu (F-82), repeat (F-83), save the
 * frame (F-84), rotate the picture (F-85), lock the orientation (F-86), picture-in-picture
 * (F-89). The toggles are highlighted when on.
 */
@Composable
private fun VideoOptions(controller: VideoController, onSaveFrame: (() -> Unit)?, onPictureInPicture: (() -> Unit)?) {
    val status = controller.status
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).testTag(VIDEO_OPTIONS_TAG),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpeedButton(status.speed, controller::setSpeed)
        ChromeIconButton(
            icon = Lucide.Repeat,
            label = texts[Text.VideoRepeat],
            onClick = controller::toggleRepeat,
            selected = status.repeat,
        )
        if (onSaveFrame != null) {
            ChromeIconButton(icon = Lucide.Camera, label = texts[Text.VideoSaveFrame], onClick = onSaveFrame)
        }
        ChromeIconButton(icon = Lucide.RotateCw, label = texts[Text.VideoRotate], onClick = controller::rotate)
        ChromeIconButton(
            icon = if (controller.locked) Lucide.Lock else Lucide.LockOpen,
            label = texts[Text.VideoLockOrientation],
            onClick = controller::toggleLock,
            selected = controller.locked,
        )
        if (onPictureInPicture != null) {
            ChromeIconButton(icon = Lucide.PictureInPicture2, label = texts[Text.VideoPip], onClick = onPictureInPicture)
        }
    }
}

/** The speed as text (`1×`) opening a menu of the offered speeds (F-82). */
@Composable
private fun SpeedButton(speed: Float, onSpeed: (Float) -> Unit) {
    val locale = texts.locale
    var open by remember { mutableStateOf(false) }
    val number = speedLabel(speed, locale).removeSuffix("×")
    val label = texts.format(Text.VideoSpeed, "n" to number)
    Box {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) { open = true }
                .semantics(mergeDescendants = true) { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = speedLabel(speed, locale),
                style = TextStyle(
                    color = if (speed == 1f) ChromeContent else Accent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
        if (open) {
            AnchoredPanel(onDismiss = { open = false }) {
                val colors = panelColors
                Column {
                    for (option in PLAYBACK_SPEEDS) {
                        val text = speedLabel(option, locale)
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 96.dp, minHeight = MinTouchTarget)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.RadioButton) {
                                    open = false
                                    onSpeed(option)
                                }
                                .semantics(mergeDescendants = true) { selected = option == speed }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            BasicText(
                                text = text,
                                style = TextStyle(
                                    color = if (option == speed) Accent else colors.content,
                                    fontSize = 15.sp,
                                    fontWeight = if (option == speed) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Seek bar with the time (F-80). While the finger is on it, it shows the place under the finger;
 * the player moves when the finger lifts. The bar takes the whole gesture, so a horizontal drag
 * on it never navigates to another item (S-57).
 */
@Composable
internal fun SeekBar(positionMs: Long, durationMs: Long, onSeek: (Long) -> Unit, modifier: Modifier = Modifier) {
    var dragFraction by remember { mutableFloatStateOf(-1f) }
    val duration by rememberUpdatedState(durationMs)
    val seek by rememberUpdatedState(onSeek)
    val fraction = when {
        dragFraction >= 0f -> dragFraction
        durationMs > 0 -> (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
        else -> 0f
    }
    val shown = if (dragFraction >= 0f) (dragFraction * durationMs).toLong() else positionMs
    val label = texts[Text.VideoPosition]
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(MinTouchTarget)
                .testTag(SEEK_BAR_TAG)
                .semantics {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                    if (durationMs > 0) {
                        setProgress { value ->
                            seek((value.coerceIn(0f, 1f) * durationMs).toLong())
                            true
                        }
                    }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        if (duration > 0) dragFraction = (down.position.x / width).coerceIn(0f, 1f)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            if (duration > 0) dragFraction = (change.position.x / width).coerceIn(0f, 1f)
                        }
                        if (duration > 0 && dragFraction >= 0f) seek((dragFraction * duration).toLong())
                        dragFraction = -1f
                    }
                }
                .drawBehind {
                    val track = 4.dp.toPx()
                    val y = size.height / 2
                    val radius = CornerRadius(track / 2)
                    drawRoundRect(
                        color = ChromeContent.copy(alpha = 0.3f),
                        topLeft = Offset(0f, y - track / 2),
                        size = Size(size.width, track),
                        cornerRadius = radius,
                    )
                    drawRoundRect(
                        color = Accent,
                        topLeft = Offset(0f, y - track / 2),
                        size = Size(size.width * fraction, track),
                        cornerRadius = radius,
                    )
                    drawCircle(color = ChromeContent, radius = 7.dp.toPx(), center = Offset(size.width * fraction, y))
                },
        )
        BasicText(
            text = "${formatTime(shown)} / ${formatTime(durationMs)}",
            style = TextStyle(color = ChromeContent, fontSize = 12.sp),
        )
    }
}

/** What a vertical drag changes and to how many percent (`video.brightness`, `video.volume`). */
@Composable
internal fun AdjustmentLabel(adjustment: Adjustment, level: Float, modifier: Modifier = Modifier) {
    val text = if (adjustment == Adjustment.Brightness) Text.VideoBrightness else Text.VideoVolume
    Row(
        modifier = modifier
            .padding(top = 96.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ControlBackground)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Image(
            imageVector = if (adjustment == Adjustment.Brightness) Lucide.Sun else Lucide.Volume2,
            contentDescription = null,
            colorFilter = ColorFilter.tint(ChromeContent),
            modifier = Modifier.size(20.dp),
        )
        BasicText(
            text = texts.format(text, "n" to (level * PERCENT).roundToInt()),
            style = TextStyle(color = ChromeContent, fontSize = 15.sp),
        )
    }
}
