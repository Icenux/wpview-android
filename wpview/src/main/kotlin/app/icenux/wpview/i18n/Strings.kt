package app.icenux.wpview.i18n

import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import app.icenux.wpview.R
import java.util.Locale

/** A viewer text: its spec key (for overrides in `WpViewState.strings`) and its resource. */
internal enum class Text(val key: String, @param:StringRes val res: Int) {
    Close("viewer.action.close", R.string.wpview_viewer_action_close),
    PhotoBar("viewer.action.photobar", R.string.wpview_viewer_action_photobar),
    Slideshow("viewer.action.slideshow", R.string.wpview_viewer_action_slideshow),
    Empty("viewer.empty", R.string.wpview_viewer_empty),
    PhotoError("viewer.photoError", R.string.wpview_viewer_photoError),
    Rate("viewer.action.rate", R.string.wpview_viewer_action_rate),
    Favorite("viewer.action.favorite", R.string.wpview_viewer_action_favorite),
    Unfavorite("viewer.action.unfavorite", R.string.wpview_viewer_action_unfavorite),
    ColorLabel("viewer.action.colorLabel", R.string.wpview_viewer_action_colorLabel),
    Tags("viewer.action.tags", R.string.wpview_viewer_action_tags),
    RotateLeft("viewer.action.rotateLeft", R.string.wpview_viewer_action_rotateLeft),
    RotateRight("viewer.action.rotateRight", R.string.wpview_viewer_action_rotateRight),
    Crop("viewer.action.crop", R.string.wpview_viewer_action_crop),
    Edit("viewer.action.edit", R.string.wpview_viewer_action_edit),
    Info("viewer.action.info", R.string.wpview_viewer_action_info),
    Share("viewer.action.share", R.string.wpview_viewer_action_share),
    Delete("viewer.action.delete", R.string.wpview_viewer_action_delete),
    Restore("viewer.action.restore", R.string.wpview_viewer_action_restore),
    RatingValue("viewer.rating.value", R.string.wpview_viewer_rating_value),
    LabelNone("viewer.colorLabel.none", R.string.wpview_viewer_colorLabel_none),
    LabelRed("viewer.colorLabel.red", R.string.wpview_viewer_colorLabel_red),
    LabelYellow("viewer.colorLabel.yellow", R.string.wpview_viewer_colorLabel_yellow),
    LabelGreen("viewer.colorLabel.green", R.string.wpview_viewer_colorLabel_green),
    LabelBlue("viewer.colorLabel.blue", R.string.wpview_viewer_colorLabel_blue),
    LabelPurple("viewer.colorLabel.purple", R.string.wpview_viewer_colorLabel_purple),
    RemoveTag("viewer.tags.remove", R.string.wpview_viewer_tags_remove),
    FacesHide("viewer.faces.hide", R.string.wpview_viewer_faces_hide),
    FacesNone("viewer.faces.none", R.string.wpview_viewer_faces_none),
    VideoPlay("video.play", R.string.wpview_video_play),
    VideoPause("video.pause", R.string.wpview_video_pause),
    VideoBack("video.back", R.string.wpview_video_back),
    VideoForward("video.forward", R.string.wpview_video_forward),
    VideoBrightness("video.brightness", R.string.wpview_video_brightness),
    VideoVolume("video.volume", R.string.wpview_video_volume),
    VideoError("video.error", R.string.wpview_video_error),
    VideoSpeed("video.speed", R.string.wpview_video_speed),
    VideoRepeat("video.repeat", R.string.wpview_video_repeat),
    VideoSaveFrame("video.saveFrame", R.string.wpview_video_saveFrame),
    VideoRotate("video.rotate", R.string.wpview_video_rotate),
    VideoLockOrientation("video.lockOrientation", R.string.wpview_video_lockOrientation),
    VideoPip("video.pip", R.string.wpview_video_pip),
    VideoPosition("video.position", R.string.wpview_video_position),
}

/** Texts in the viewer's language; the host's overrides win over the resources. */
internal class Texts(private val resources: Resources, private val overrides: Map<String, String>) {
    operator fun get(text: Text): String = overrides[text.key] ?: resources.getString(text.res)

    /** Language of the texts, for numbers in them (`1,5×` in Czech). */
    val locale: Locale get() = resources.configuration.locales[0]

    /** [text] with its `{name}` placeholders replaced, e.g. `format(Text.RatingValue, "n" to 3)`. */
    fun format(text: Text, vararg values: Pair<String, Any>): String =
        values.fold(get(text)) { acc, (name, value) -> acc.replace("{$name}", value.toString()) }
}

internal val LocalTexts = staticCompositionLocalOf<Texts> { error("No viewer texts provided") }

/** Current viewer texts. */
internal val texts: Texts
    @Composable @ReadOnlyComposable get() = LocalTexts.current

/**
 * Texts for [locale] (`null` = the app's configuration) with [overrides] by spec key.
 */
@Composable
internal fun rememberTexts(locale: Locale?, overrides: Map<String, String>): Texts {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val appResources = LocalResources.current
    val resources = remember(context, configuration, appResources, locale) {
        if (locale == null) {
            appResources
        } else {
            val localized = Configuration(configuration).apply { setLocale(locale) }
            context.createConfigurationContext(localized).resources
        }
    }
    return remember(resources, overrides) { Texts(resources, overrides) }
}
