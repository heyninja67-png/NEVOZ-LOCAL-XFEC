# NEVOZ Flutter UI foundation

First isolated Flutter UI module for the NEVOZ redesign.

- Original dark navy / blue / cyan visual direction.
- Landscape-first home composition.
- Reusable translucent glass surfaces and environment cards.
- No third-party runtime dependencies.

## Integration boundary

This module is not connected to the production Android launcher yet. The existing Java/Kotlin launcher, Linux NativeActivity, Rust engine, QEMU controller and VNC client remain unchanged. Platform-channel contracts and device-level validation are required before replacing production routes.

## Validate

Run from this directory with Flutter stable installed:

```sh
flutter pub get
dart format --output=none --set-exit-if-changed lib test
flutter analyze
flutter test
```
