# wpview-android

Touch-first photo and video viewer and editor for Android, built with Jetpack Compose.
It is the native sibling of [wpview](https://github.com/Icenux/wpview) (`icenux-wpview` on npm):
both look and behave the same, so people moving between the web and their phone see one viewer.

Like wpview, it is a standalone UI component with no networking and no permission logic.
It emits intents (`onRate`, `onEdit`, `onDelete`, …) and the host app owns the policy.

> **Status:** in development. There is no release yet.

## License

[PolyForm Noncommercial 1.0.0](./LICENSE): free for noncommercial use.
Unlike wpview (MIT), commercial use is not allowed.
