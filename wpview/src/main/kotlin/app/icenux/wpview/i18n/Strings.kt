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
    PhotoBarItem("viewer.photobar.item", R.string.wpview_viewer_photobar_item),
    SettingsTitle("settings.title", R.string.wpview_settings_title),
    SettingsClose("settings.close", R.string.wpview_settings_close),
    SettingsSlideshow("settings.slideshow", R.string.wpview_settings_slideshow),
    SettingsInterval("settings.interval", R.string.wpview_settings_interval),
    SettingsShorter("settings.shorter", R.string.wpview_settings_shorter),
    SettingsLonger("settings.longer", R.string.wpview_settings_longer),
    SettingsSeconds("settings.seconds", R.string.wpview_settings_seconds),
    SettingsTransition("settings.transition", R.string.wpview_settings_transition),
    TransitionNone("settings.transition.none", R.string.wpview_settings_transition_none),
    TransitionFade("settings.transition.fade", R.string.wpview_settings_transition_fade),
    TransitionSlide("settings.transition.slide", R.string.wpview_settings_transition_slide),
    TransitionZoom("settings.transition.zoom", R.string.wpview_settings_transition_zoom),
    TransitionFlip("settings.transition.flip", R.string.wpview_settings_transition_flip),
    TransitionBlur("settings.transition.blur", R.string.wpview_settings_transition_blur),
    SettingsLoop("settings.loop", R.string.wpview_settings_loop),
    SettingsShuffle("settings.shuffle", R.string.wpview_settings_shuffle),
    SettingsContent("settings.content", R.string.wpview_settings_content),
    ContentAll("settings.content.all", R.string.wpview_settings_content_all),
    ContentPhotos("settings.content.photos", R.string.wpview_settings_content_photos),
    ContentVideos("settings.content.videos", R.string.wpview_settings_content_videos),
    SettingsAutoplaySlideshow("settings.autoplaySlideshow", R.string.wpview_settings_autoplaySlideshow),
    SettingsVideo("settings.video", R.string.wpview_settings_video),
    SettingsAutoplayVideo("settings.autoplayVideo", R.string.wpview_settings_autoplayVideo),
    SettingsDoubleTapSeek("settings.doubleTapSeek", R.string.wpview_settings_doubleTapSeek),
    SettingsSeekStep("settings.seekStep", R.string.wpview_settings_seekStep),
    SettingsBrightnessGesture("settings.brightnessGesture", R.string.wpview_settings_brightnessGesture),
    SettingsVolumeGesture("settings.volumeGesture", R.string.wpview_settings_volumeGesture),
    SettingsAutoPip("settings.autoPictureInPicture", R.string.wpview_settings_autoPictureInPicture),
    SettingsDisplay("settings.display", R.string.wpview_settings_display),
    SettingsDoubleTapZoom("settings.doubleTapZoom", R.string.wpview_settings_doubleTapZoom),
    SettingsSmaller("settings.smaller", R.string.wpview_settings_smaller),
    SettingsLarger("settings.larger", R.string.wpview_settings_larger),
    SettingsZoomFactor("settings.zoomFactor", R.string.wpview_settings_zoomFactor),
    SettingsTheme("settings.theme", R.string.wpview_settings_theme),
    ThemeSystem("settings.theme.system", R.string.wpview_settings_theme_system),
    ThemeLight("settings.theme.light", R.string.wpview_settings_theme_light),
    ThemeDark("settings.theme.dark", R.string.wpview_settings_theme_dark),
    EditorTitle("editor.title", R.string.wpview_editor_title),
    EditorClose("editor.close", R.string.wpview_editor_close),
    EditorSave("editor.save", R.string.wpview_editor_save),
    EditorSaving("editor.saving", R.string.wpview_editor_saving),
    EditorDiscardTitle("editor.discardTitle", R.string.wpview_editor_discardTitle),
    EditorDiscardBody("editor.discardBody", R.string.wpview_editor_discardBody),
    EditorDiscard("editor.discard", R.string.wpview_editor_discard),
    EditorKeepEditing("editor.keepEditing", R.string.wpview_editor_keepEditing),
    EditorUndo("editor.undo", R.string.wpview_editor_undo),
    EditorRedo("editor.redo", R.string.wpview_editor_redo),
    EditorTabCrop("editor.tab.crop", R.string.wpview_editor_tab_crop),
    EditorTabFilters("editor.tab.filters", R.string.wpview_editor_tab_filters),
    EditorTabAdjust("editor.tab.adjust", R.string.wpview_editor_tab_adjust),
    EditorTabDraw("editor.tab.draw", R.string.wpview_editor_tab_draw),
    EditorStraighten("editor.straighten", R.string.wpview_editor_straighten),
    EditorAspectFree("editor.aspect.free", R.string.wpview_editor_aspect_free),
    EditorAspectSquare("editor.aspect.square", R.string.wpview_editor_aspect_square),
    EditorAspectFourThree("editor.aspect.fourThree", R.string.wpview_editor_aspect_fourThree),
    EditorAspectSixteenNine("editor.aspect.sixteenNine", R.string.wpview_editor_aspect_sixteenNine),
    EditorAspectOriginal("editor.aspect.original", R.string.wpview_editor_aspect_original),
    EditorRotate("editor.rotate", R.string.wpview_editor_rotate),
    EditorMirror("editor.mirror", R.string.wpview_editor_mirror),
    EditorReset("editor.reset", R.string.wpview_editor_reset),
    EditorStrength("editor.strength", R.string.wpview_editor_strength),
    EditorFilterOriginal("editor.filter.original", R.string.wpview_editor_filter_original),
    EditorFilterWarm("editor.filter.warm", R.string.wpview_editor_filter_warm),
    EditorFilterCool("editor.filter.cool", R.string.wpview_editor_filter_cool),
    EditorFilterCinema("editor.filter.cinema", R.string.wpview_editor_filter_cinema),
    EditorFilterBw("editor.filter.bw", R.string.wpview_editor_filter_bw),
    EditorBrightness("editor.adjust.brightness", R.string.wpview_editor_adjust_brightness),
    EditorContrast("editor.adjust.contrast", R.string.wpview_editor_adjust_contrast),
    EditorSaturation("editor.adjust.saturation", R.string.wpview_editor_adjust_saturation),
    EditorWarmth("editor.adjust.warmth", R.string.wpview_editor_adjust_warmth),
    EditorShadows("editor.adjust.shadows", R.string.wpview_editor_adjust_shadows),
    EditorHighlights("editor.adjust.highlights", R.string.wpview_editor_adjust_highlights),
    EditorSharpness("editor.adjust.sharpness", R.string.wpview_editor_adjust_sharpness),
    EditorBrushColor("editor.brush.color", R.string.wpview_editor_brush_color),
    EditorBrushThin("editor.brush.thin", R.string.wpview_editor_brush_thin),
    EditorBrushMedium("editor.brush.medium", R.string.wpview_editor_brush_medium),
    EditorBrushThick("editor.brush.thick", R.string.wpview_editor_brush_thick),
    EditorEraser("editor.eraser", R.string.wpview_editor_eraser),
    EditorImage("editor.image", R.string.wpview_editor_image),
    EditorImageCrop("editor.image.crop", R.string.wpview_editor_image_crop),
    EditorImageDraw("editor.image.draw", R.string.wpview_editor_image_draw),
    EditorLoadFailed("editor.loadFailed", R.string.wpview_editor_loadFailed),
    EditorSaveFailed("editor.saveFailed", R.string.wpview_editor_saveFailed),
    CommonCancel("common.cancel", R.string.wpview_common_cancel),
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
