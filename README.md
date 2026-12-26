# SENTRY AI

On-device vision and scene-analysis assistant for Android (min SDK 26).

**Status: Phase 1 builds. Phases 2 and 3 are written and await a build.** See `docs/CHECKLIST.md`.

## Build the APK

**GitHub Actions (no computer needed).** Push this folder to a GitHub repository. The
"Android build" workflow runs the unit tests and builds a debug APK. Download it from
the run's Artifacts section, unzip it, and install the APK on your phone.

**Android Studio.** Use a version that supports Android Gradle plugin 9.4, open this
folder, let it sync, then run the `app` configuration.

**Command line.** With JDK 17 or newer and the Android SDK configured:

    bash ./gradlew testDebugUnitTest assembleDebug

The APK is written to `app/build/outputs/apk/debug/`.

The detection model is not included yet. It is added in Phase 4, so the dashboard
currently reports it as not installed.
