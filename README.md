# SENTRY AI

On-device vision and scene-analysis assistant for Android (min SDK 26).

**Status: Phases 4 and 5 are written and await a build and device test.** See `docs/CHECKLIST.md`.

## Build the APK

**GitHub Actions (no computer needed).** Push this folder to a GitHub repository. The
"Android build" workflow runs the unit tests and builds a debug APK. Download it from
the run's Artifacts section, unzip it, and install the APK on your phone.

**Android Studio.** Use a version that supports Android Gradle plugin 9.4, open this
folder, let it sync, then run the `app` configuration.

**Command line.** With JDK 17 or newer and the Android SDK configured:

    bash ./gradlew testDebugUnitTest assembleDebug

The APK is written to `app/build/outputs/apk/debug/`.

The build downloads the EfficientDet-Lite0 int8 model and verifies its checksum.

## Privacy

MediaPipe's privacy notice says its Tasks APIs send usage metrics to Google. This app
removes the INTERNET permission, so Android blocks those requests, and CI checks this.
