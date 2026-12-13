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
}

/** Texts in the viewer's language; the host's overrides win over the resources. */
internal class Texts(private val resources: Resources, private val overrides: Map<String, String>) {
    operator fun get(text: Text): String = overrides[text.key] ?: resources.getString(text.res)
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
