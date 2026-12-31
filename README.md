# wpview-android

Touch-first photo and video viewer and editor for Android, built with Jetpack Compose.
It is the native sibling of [wpview](https://github.com/Icenux/wpview) (`icenux-wpview` on npm):
both look and behave the same, so people moving between the web and their phone see one viewer.

Like wpview, it is a standalone UI component with no networking and no permission logic.
It emits intents (`onRate`, `onEdit`, `onDelete`, …) and the host app owns the policy.

> **Status:** in development; the API may still change. See [CHANGELOG.md](./CHANGELOG.md).

## Features

- Photos with pinch and double-tap zoom, swipe between items, swipe down to close, swipe up for
  details, animated GIFs, a preview → original chain that loads the original only when you zoom in.
- Videos in Media3 ExoPlayer with the viewer's own controls: seek bar, ±seek step, double-tap seek,
  speed, repeat, brightness and volume gestures, rotate, orientation lock, saving a frame,
  picture-in-picture.
- A bottom bar with rating, favorite, color label, tags, quick rotate, quick crop, editor, info,
  share and delete (or restore in a trash view); face boxes; a file-preparation progress line.
- Slideshow with transitions, a photobar of thumbnails, a settings panel, keyboard shortcuts.
- A photo editor: crop with aspect ratios, straighten, rotate, mirror, filters, adjustments and
  freehand drawing, with undo/redo; JPEG and animated GIF. In a window of at least
  840 × 480 dp that is at least 1.3 times wider than tall, the tools are beside the photo, otherwise
  below it. An app with its own editor can open that one instead.
- English and Czech texts, every text replaceable; TalkBack labels and roles on every control.

## Installation

The library is built by [JitPack](https://jitpack.io) from the release tag. Add the repository to
the app's `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io") {
            content { includeGroup("com.github.Icenux") }
        }
    }
}
```

Then depend on it in the app module:

```kotlin
dependencies {
    implementation("com.github.Icenux:wpview-android:0.0.1")
}
```

Requirements: minSdk 33, Jetpack Compose, Coil 3 (the app passes its `ImageLoader`).
The library brings Media3 ExoPlayer for video.

## Usage

```kotlin
var index by rememberSaveable { mutableIntStateOf(0) }
var itemState by remember { mutableStateOf(emptyMap<String, ItemState>()) }

wpview(
    state = wpviewState(
        items = items,                // a window of your gallery, not necessarily all of it
        index = index,
        itemState = itemState,        // your current truth per item id
        capabilities = Capabilities(rate = true, favorite = true, share = true),
    ),
    callbacks = wpviewCallbacks(
        onIndexChange = { index = it },
        onClose = { finish() },
        onRate = { id, value -> itemState = itemState + (id to (itemState[id] ?: ItemState()).copy(rating = value)) },
        onFavorite = { id, next -> /* store it, then update itemState */ },
        onShare = { id -> /* share the file */ },
    ),
    imageLoader = imageLoader,
)
```

The host owns the state. The viewer never changes it: it shows a change at once (optimistically)
and proposes it through a callback; when the host's `itemState` for that item changes, the host's
value wins. An action is shown only when both its capability and its callback are given.

Items are `ViewerItem(id, type, filename, thumbSrc, fullSrc, previewSrc, width, height, meta)`.
Sources are anything your `ImageLoader` understands (URLs, file paths, `content://` URIs), so the
viewer shares your cache and authentication. With `previewSrc` the original loads only on zoom.

While it is shown, the viewer hides the system bars together with its own controls and gives the
window back as it was when it leaves the composition. Animated GIFs play when your `ImageLoader`
is passed in; the viewer adds the decoder and keeps your loader's fetchers and caches.

## API overview

All public types are in `app.icenux.wpview` (the `wpview` composable) and
`app.icenux.wpview.contract`. The binary API is tracked in [`wpview/api/wpview.api`](./wpview/api/wpview.api).

### `wpviewState`

| Property | Meaning |
| --- | --- |
| `items`, `index` | The window of items and the current position in it. |
| `itemState` | Per item id: `rating`, `tags`, `favorite`, `colorLabel`, `faces`, `progress`. |
| `capabilities` | What the viewer may show (see below). |
| `hasMore` | Whether `onRequestMore` makes sense before / after the window. |
| `availableTags` | Tags offered in the tag picker (`TagOption(id, label)`). |
| `settings` | Controlled settings, together with `onSettingsChange`; `null` = kept by the viewer. |
| `settingsOpen` | Controlled visibility of the settings panel, together with `onSettingsOpenChange`. |
| `showFaces` | Controlled visibility of face boxes, together with `onShowFacesChange`. |
| `locale`, `strings` | Language of the texts and overrides by spec key, e.g. `"viewer.action.close" to "Done"`. |

### `wpviewCallbacks`

`onIndexChange` is required; every other callback is optional and hides its action when `null`
(the Edit button needs the `edit` capability and either `onEdit` or `onEditRequest`).

| Callback | When |
| --- | --- |
| `onIndexChange(index)` | Swipe, arrow key, photobar or slideshow proposes another item. |
| `onRequestMore(direction)` | The edge of the window was reached and `hasMore` says there is more. |
| `onClose()` | Close button, swipe down, back, or the last item disappeared. |
| `onRate`, `onFavorite`, `onColorLabel`, `onTagToggle` | The user changed the item's state. |
| `onEdit(id, patch)` | A quick rotate, a quick crop or the editor produced a new image. |
| `onEditRequest(id)` | Edit tapped, for an app with its own editor: the built-in one does not open. `null` = the built-in editor. |
| `onDelete`, `onRestore` | Delete (the host confirms) or restore in a trash view. |
| `onInfoOpen`, `onShare` | Info tapped (or the photo swiped up) or Share tapped; the host shows its own UI. |
| `onContextMenu(id, at)` | Long press or right click, with the position in screen px. |
| `onFaceTap(id, faceId, at)`, `onShowFacesChange` | A face box tapped; face boxes shown or hidden. |
| `onVideoFrame(id, image, positionMs)` | A video frame saved as JPEG. |
| `onPictureInPictureRequest(auto)` | The viewer asks the activity to enter picture-in-picture. |
| `onSettingsChange`, `onSettingsOpenChange` | The settings panel changed a value or closed. |

### `Capabilities`

All `false` by default: `rate`, `favorite`, `tag`, `rotate`, `crop`, `delete`, `info`, `share`,
`present` (slideshow), `colorLabel`, `edit` (the editor), `restore`, `faces` (tapping a face box;
boxes are drawn without it), `videoFrame`.

### `EditPatch`

Every edit comes as one `onEdit` with an `EditedImage(file, mimeType)` — a new file in the app's
cache directory that from then on belongs to the host. The image is authoritative; the rest
describes what happened:

- `EditPatch.Rotate(deg, image)` — quick rotate, 90 / 180 / 270 clockwise.
- `EditPatch.Crop(rect, image)` — quick crop, `rect` in pixels of the original.
- `EditPatch.Editor(steps, image)` — one result per editor session, `steps` (`Rotate`, `Flip`,
  `Straighten`, `Crop`, `Filter`, `Adjust`, `Draw`) in the order the user made them.

JPEG results are written at quality 95 with the original's dates, camera data and location copied
from its EXIF and a normal orientation; animated GIFs stay animated.
File names are derived from the item's file name and sanitized.

### `Settings`

Slideshow (`slideshowMs`, `slideshowTransition`, `slideshowLoop`, `slideshowShuffle`,
`slideshowContent`, `autoplaySlideshow`), video (`autoplayVideo`, `doubleTapSeek`,
`seekStepSeconds`, `brightnessGesture`, `volumeGesture`, `autoPictureInPicture`) and display
(`doubleTapZoom`, `theme`). Pass `settings` together with `onSettingsChange` to keep the settings
yourself; without that pair the viewer stores them in its own `SharedPreferences` file `wpview`
under `wpview:` keys. The settings panel opens when you set `settingsOpen`.

## Video

Videos (`type = MediaType.Video`, `fullSrc` = the video, `thumbSrc` = its poster) play in Media3
ExoPlayer. To load them through your own HTTP stack, authentication or `content://` handling, pass
a `MediaSource.Factory`:

```kotlin
wpview(state, callbacks, imageLoader, mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory))
```

### Picture-in-picture

The picture-in-picture button is shown only with `onPictureInPictureRequest`. Entering the mode is
up to your activity, which has to declare it in the manifest:

```xml
<activity
    android:name=".MainActivity"
    android:supportsPictureInPicture="true"
    android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize" />
```

```kotlin
onPictureInPictureRequest = { auto -> enterPictureInPictureMode(PictureInPictureParams.Builder().build()) }
```

`auto` is `false` after a tap on the button and `true` when the user leaves the app while a video
plays and `Settings.autoPictureInPicture` is on. The viewer sets the window's aspect ratio and its
play / pause action.

## Keyboard

With a hardware keyboard: ← / → move, Esc closes, 1–5 rate, `f` toggles the favorite, `i` opens
the info. In the editor Ctrl+Z / Ctrl+Shift+Z undo and redo.

## Accessibility

Every control has a TalkBack label and role (button, switch, checkbox, radio button, tab) and a
touch target of at least 48 dp. The one exception follows the shared spec: when the bottom bar
holds more actions than fit at full size, its buttons get narrower, never below 32 dp, and stay
48 dp tall.

## Sample

The `:sample` module is a small app that shows the viewer over generated mock media: photos in both
orientations with thumbnail, preview and original, an animated GIF and a video, 30 items handed
to the viewer in windows of 10.

## License

[PolyForm Noncommercial 1.0.0](./LICENSE): free for noncommercial use.
Commercial use is not allowed. Third-party notices (Lucide icons, ISC) are in
[NOTICE](./NOTICE).

## Internal documentation

Internal development documentation (plans, design, decisions) is not kept in this
repository. It is maintained on Forgejo, in the folder `wpview-android/`.
