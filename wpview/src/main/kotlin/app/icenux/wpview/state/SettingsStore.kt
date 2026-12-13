package app.icenux.wpview.state

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import app.icenux.wpview.contract.Settings

/** Name of the viewer's own preferences file. */
internal const val SETTINGS_PREFERENCES = "wpview"

/** Prefix of every stored key, the same as the web's `localStorage` keys (`api.md`). */
internal const val SETTINGS_PREFIX = "wpview:"

/**
 * Settings the viewer keeps itself when the host does not control them: one key per field
 * (`wpview:slideshowMs`, …), so a field added later or a broken value falls back to its own
 * default without losing the others.
 */
internal class SettingsStore(private val prefs: SharedPreferences) {
    fun load(): Settings {
        val defaults = Settings()
        return Settings(
            slideshowMs = int("slideshowMs", defaults.slideshowMs),
            slideshowTransition = enum("slideshowTransition", defaults.slideshowTransition),
            slideshowLoop = bool("slideshowLoop", defaults.slideshowLoop),
            slideshowShuffle = bool("slideshowShuffle", defaults.slideshowShuffle),
            slideshowContent = enum("slideshowContent", defaults.slideshowContent),
            autoplaySlideshow = bool("autoplaySlideshow", defaults.autoplaySlideshow),
            autoplayVideo = bool("autoplayVideo", defaults.autoplayVideo),
            doubleTapZoom = float("doubleTapZoom", defaults.doubleTapZoom),
            theme = enum("theme", defaults.theme),
            doubleTapSeek = bool("doubleTapSeek", defaults.doubleTapSeek),
            seekStepSeconds = int("seekStepSeconds", defaults.seekStepSeconds),
            brightnessGesture = bool("brightnessGesture", defaults.brightnessGesture),
            volumeGesture = bool("volumeGesture", defaults.volumeGesture),
            autoPictureInPicture = bool("autoPictureInPicture", defaults.autoPictureInPicture),
        )
    }

    fun save(settings: Settings) {
        prefs.edit {
            putInt(key("slideshowMs"), settings.slideshowMs)
            putString(key("slideshowTransition"), settings.slideshowTransition.name)
            putBoolean(key("slideshowLoop"), settings.slideshowLoop)
            putBoolean(key("slideshowShuffle"), settings.slideshowShuffle)
            putString(key("slideshowContent"), settings.slideshowContent.name)
            putBoolean(key("autoplaySlideshow"), settings.autoplaySlideshow)
            putBoolean(key("autoplayVideo"), settings.autoplayVideo)
            putFloat(key("doubleTapZoom"), settings.doubleTapZoom)
            putString(key("theme"), settings.theme.name)
            putBoolean(key("doubleTapSeek"), settings.doubleTapSeek)
            putInt(key("seekStepSeconds"), settings.seekStepSeconds)
            putBoolean(key("brightnessGesture"), settings.brightnessGesture)
            putBoolean(key("volumeGesture"), settings.volumeGesture)
            putBoolean(key("autoPictureInPicture"), settings.autoPictureInPicture)
        }
    }

    private fun key(name: String) = SETTINGS_PREFIX + name

    /** A stored value of another type (an older or foreign writer) counts as missing. */
    private inline fun <T> read(name: String, default: T, get: (String) -> T): T =
        if (!prefs.contains(key(name))) default else runCatching { get(key(name)) }.getOrDefault(default)

    private fun int(name: String, default: Int) = read(name, default) { prefs.getInt(it, default) }

    private fun float(name: String, default: Float) = read(name, default) { prefs.getFloat(it, default) }

    private fun bool(name: String, default: Boolean) = read(name, default) { prefs.getBoolean(it, default) }

    private inline fun <reified E : Enum<E>> enum(name: String, default: E): E = read(name, default) { k ->
        val stored = prefs.getString(k, null)
        enumValues<E>().firstOrNull { it.name == stored } ?: default
    }
}

/** A value with the way to change it, controlled by the host or kept by the viewer. */
internal class Controllable<T>(val value: T, val set: (T) -> Unit)

/**
 * The host controls the value when it gives both [prop] and [onChange]. Otherwise the viewer keeps
 * it, starting from [prop] (or [initial]) and following [prop] when the host changes it; changes
 * still reach [onChange] when there is one.
 */
@Composable
internal fun <T> rememberControllable(prop: T?, onChange: ((T) -> Unit)?, initial: () -> T): Controllable<T> {
    if (prop != null && onChange != null) return Controllable(prop, onChange)
    var local by remember(prop) { mutableStateOf(prop ?: initial()) }
    return Controllable(local) { next ->
        local = next
        onChange?.invoke(next)
    }
}

/**
 * Settings (`api.md`): with the pair `settings` + `onSettingsChange` they belong to the host and
 * nothing is stored. Without the pair the viewer keeps them under the `wpview:` keys of its own
 * preferences; `settings` alone is the starting value instead of the stored one.
 */
@Composable
internal fun rememberSettings(prop: Settings?, onChange: ((Settings) -> Unit)?): Controllable<Settings> {
    if (prop != null && onChange != null) return Controllable(prop, onChange)
    val context = LocalContext.current
    val store = remember(context) {
        SettingsStore(context.getSharedPreferences(SETTINGS_PREFERENCES, Context.MODE_PRIVATE))
    }
    val kept = rememberControllable(prop, onChange) { store.load() }
    return Controllable(kept.value) { next ->
        store.save(next)
        kept.set(next)
    }
}
