# wpview-android

Touch-first photo and video viewer and editor for Android, built with Jetpack Compose.
It is the native sibling of [wpview](https://github.com/Icenux/wpview) (`icenux-wpview` on npm):
both look and behave the same, so people moving between the web and their phone see one viewer.

Like wpview, it is a standalone UI component with no networking and no permission logic.
It emits intents (`onRate`, `onEdit`, `onDelete`, …) and the host app owns the policy.

> **Status:** in development. There is no release yet.

## Installation

There is no published artifact yet. Until there is, use the sources as a
[composite build](https://docs.gradle.org/current/userguide/composite_builds.html).
Clone this repository next to your app and add to the app's `settings.gradle.kts`:

```kotlin
includeBuild("../wpview-android") {
    dependencySubstitution {
        substitute(module("com.github.Icenux:wpview-android")).using(project(":wpview"))
    }
}
```

Then depend on it in the app module:

```kotlin
dependencies {
    implementation("com.github.Icenux:wpview-android")
}
```

Requirements: minSdk 33, Jetpack Compose, Coil 3 (the app passes its `ImageLoader`).

## Usage

```kotlin
WpView(
    state = WpViewState(items = items, index = index, itemState = emptyMap()),
    callbacks = WpViewCallbacks(onIndexChange = { index = it }, onClose = { finish() }),
    imageLoader = imageLoader,
)
```

While it is shown, the viewer hides the system bars together with its own controls and gives the
window back as it was when it leaves the composition. Animated GIFs play when your `ImageLoader`
is passed in; the viewer adds the decoder and keeps your loader's fetchers and caches.

The settings panel (slideshow, video, display) opens when you set `settingsOpen`. Pass `settings`
together with `onSettingsChange` to keep the settings yourself; without that pair the viewer
stores them in its own `SharedPreferences` file `wpview` under `wpview:` keys. With a hardware
keyboard, ← / → move, Esc closes, 1–5 rate, `f` toggles the favorite and `i` opens the info.

The `:sample` module is a small app that shows the viewer over generated mock media: photos in both
orientations with thumbnail, preview and original, an animated GIF and a video, 30 items handed
to the viewer in windows of 10.

## License

[PolyForm Noncommercial 1.0.0](./LICENSE): free for noncommercial use.
Unlike wpview (MIT), commercial use is not allowed.
