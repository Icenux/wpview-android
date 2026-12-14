package app.icenux.wpview.contract

/**
 * Viewer settings. Passed together with `onSettingsChange` they are controlled by
 * the host; otherwise the viewer keeps them itself.
 *
 * @property slideshowMs Time per slide in milliseconds.
 * @property slideshowTransition Transition between slides.
 * @property slideshowLoop Start over after the last item of the window.
 * @property slideshowShuffle Random order within the window.
 * @property slideshowContent Which items the slideshow plays.
 * @property autoplaySlideshow Start the slideshow on open (needs capability `present`).
 * @property autoplayVideo Start videos on open.
 * @property doubleTapZoom Zoom factor of a double tap.
 * @property theme Theme of panels and menus.
 * @property doubleTapSeek Double tap on a video side seeks.
 * @property seekStepSeconds Seek step; one of 5, 10, 15, 30.
 * @property brightnessGesture Vertical drag on the left of a video changes brightness.
 * @property volumeGesture Vertical drag on the right of a video changes volume.
 * @property autoPictureInPicture Enter picture-in-picture when leaving a playing video.
 */
public data class Settings(
    val slideshowMs: Int = 4000,
    val slideshowTransition: SlideshowTransition = SlideshowTransition.Fade,
    val slideshowLoop: Boolean = false,
    val slideshowShuffle: Boolean = false,
    val slideshowContent: SlideshowContent = SlideshowContent.All,
    val autoplaySlideshow: Boolean = false,
    val autoplayVideo: Boolean = false,
    val doubleTapZoom: Float = 2f,
    val theme: Theme = Theme.System,
    val doubleTapSeek: Boolean = true,
    val seekStepSeconds: Int = 10,
    val brightnessGesture: Boolean = true,
    val volumeGesture: Boolean = true,
    val autoPictureInPicture: Boolean = true,
)

/** Transition between slideshow slides. */
public enum class SlideshowTransition { None, Fade, Slide, Zoom, Flip, Blur }

/** Which items the slideshow plays. */
public enum class SlideshowContent { All, Photos, Videos }

/** Theme of panels and menus; photos always sit on black. */
public enum class Theme { System, Light, Dark }
