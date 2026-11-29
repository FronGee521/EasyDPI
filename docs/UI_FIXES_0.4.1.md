# UI fixes — 0.4.1-dev

- Added the supplied white EasyDPI mark as the Android launcher icon. Adaptive icon resources and legacy density-specific launcher PNGs are included.
- Menu selection is held per screen, preventing data/settings recompositions from resetting the selected row to index zero.
- Added a visible Back row to About; About also displays app version and native component availability.

## Checks performed in this workspace

- Parsed every Android XML resource and the manifest successfully.
- Verified all `R.drawable.*` references in `EasyDpiApp.kt` resolve to packaged drawable resources.
- Verified launcher icon manifest references and adaptive/legacy icon assets exist.
- Verified the per-screen selection state and About back action are present.
- Python strategy-validation helper passes Python syntax compilation.

## Not verified

A Gradle/Android build and device/emulator smoke test were not possible here: this environment has no Gradle executable, Android SDK, or Android NDK. The source archive also contains no native ByeDPI/hev binaries under `app/src/main/jniLibs`. Therefore this is a source-level patched build candidate, not a compiled or device-tested APK. Build it with Android Studio/Gradle and the native components before distribution.
