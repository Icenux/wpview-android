# Changelog

All notable changes to this project are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added

- `onEditRequest` in `wpviewCallbacks`: a host with its own photo editor opens it from the Edit
  button instead of the built-in one. Without it nothing changes.

### Changed

- The photo editor uses wide windows (at least 840 × 480 dp and at least 1.3 times wider than
  tall): the photo on the left, the tools in a panel on the right with every option visible at once,
  also with a large font. Other windows keep the tools below the photo, and resizing the window
  keeps the unfinished edit.
- Drawing in the editor starts only on the photo or at most 24 dp from it, so a thumb holding the
  device beside the photo draws nothing.

## [0.0.1] - 2026-12-23

First version: a Jetpack Compose port of the wpview viewer with the same behaviour and texts.

### Added

- `wpview` composable with a controlled contract: `wpviewState`, `wpviewCallbacks`,
  `Capabilities`, `ItemState`, `Settings`, `EditPatch`; the host owns the state, the viewer shows
  changes optimistically and emits intents.
- Viewing: swipe between items, swipe down to close, swipe up for details, pinch and double-tap
  zoom (1–6×), a thumbnail → preview → original chain, preloading of neighbours, animated GIFs, an empty state,
  windowing with `onRequestMore`, immersive mode that gives the window back on close.
- Bottom bar: rating, favorite, color label, tags with a picker and chips, quick rotate, quick
  crop, editor, info, share, delete / restore; actions only with both capability and callback,
  read-only values without the capability; narrowing on small screens instead of a menu.
- Face boxes with `onFaceTap` and a controlled `showFaces`; a file-preparation progress line.
- Video in Media3 ExoPlayer: own controls, seek bar, seek step, double-tap seek, speed, repeat,
  brightness and volume gestures, rotate, orientation lock, saving a frame (`onVideoFrame`),
  picture-in-picture through `onPictureInPictureRequest`, a custom `mediaSourceFactory`.
- Slideshow with fade, slide, zoom, flip and blur transitions, loop, shuffle and content filter; a photobar of thumbnails;
  a settings panel kept by the host or in the viewer's own preferences.
- Keyboard shortcuts: arrows, Esc, 1–5, `f`, `i`; Ctrl+Z / Ctrl+Shift+Z in the editor.
- Photo editor: crop with aspect ratios, straighten, rotate, mirror, four filters, seven
  adjustments, freehand drawing with an eraser, undo / redo, hold to compare; JPEG output at
  quality 95 with EXIF copied, animated GIF output; large photos edited on a bounded preview.
- English and Czech texts, each replaceable through `strings` by its spec key.
- Accessibility: TalkBack labels and roles on every control, touch targets of at least 48 dp.
- A `:sample` app over generated mock media.
