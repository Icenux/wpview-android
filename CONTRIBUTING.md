# Contributing to wpview-android

Thanks for helping. This library mirrors the web [wpview](https://github.com/Icenux/wpview):
both must look and behave the same, so a change in behaviour usually needs a matching change there.

## Before you start

- Open an issue first for anything larger than a small fix, so the design can be agreed on.
- The library follows one rule: **wpview emits intent, the consumer owns policy.**
  It never deletes, uploads or saves on its own; it calls a callback and lets the app decide.

## Development

Requirements: JDK 21 and the Android SDK (the Gradle wrapper fetches everything else).

```sh
./gradlew :wpview:testDebugUnitTest   # unit and screenshot tests (Robolectric)
./gradlew lint                        # Android lint
./gradlew :wpview:apiCheck            # public API must match wpview/api/wpview.api
./gradlew assembleDebug               # library and sample app
```

If you change the public API on purpose, run `./gradlew :wpview:apiDump` and commit the updated
`wpview/api/wpview.api` together with the change.

Install the local checks once (secret scan and basic hygiene before every commit and push):

```sh
pre-commit install
```

## Pull requests

- One change per pull request; keep it small enough to review.
- Add or update tests for every change in behaviour; CI must be green before merge.
- Update `CHANGELOG.md` under *Unreleased* when users of the library would notice the change.
- Visible changes need screenshots in the pull request description.
- Never commit secrets, signing keys or `.env` files; the pre-commit hook and CI will stop them.

## License

By contributing you agree that your contribution is licensed under the project's
[PolyForm Noncommercial 1.0.0](LICENSE) license.
