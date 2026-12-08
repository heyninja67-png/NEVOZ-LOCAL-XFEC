# NEVOZ Flutter UI

This directory contains the Dart + Flutter presentation layer for the NEVOZ Android app.

The existing Android/Rust engine remains responsible for PRoot Linux sessions, QEMU Windows, storage, keyboard integration, and system installation. Flutter is embedded as an Android AAR (add-to-app), not as a WebView.

## Build

The GitHub Actions workflow:

1. Copies the repository's visual assets into `assets/`.
2. Converts the Mint Edition SVG artwork to PNG.
3. Runs `flutter pub get`, `flutter analyze`, and `flutter test`.
4. Runs `flutter build aar`.
5. Adds the generated Flutter Maven repository to the xbuild Gradle build.

The Android host communicates with Dart over `com.nevoz.app/nevoz_platform`. Keep runtime operations in the native host; do not launch PRoot or QEMU directly from Dart.

Mint Edition is a Debian 13 ARM64 XFCE environment with a Mint-inspired visual configuration. It is not represented as an official Linux Mint ARM64 distribution.
