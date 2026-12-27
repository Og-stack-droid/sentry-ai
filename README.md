# SENTRY AI

On-device vision and scene-analysis assistant for Android (min SDK 26).

**Status: version 0.10.0. Phases 8 to 10 (batch 1) await a build and device test.** See `docs/CHECKLIST.md`.

## Build the APK

**GitHub Actions.** Push to GitHub. The "Android build" workflow runs the unit tests and
builds a release APK (artifact `sentry-ai-release-apk`).

**Command line.** With JDK 17 or newer and the Android SDK:

    bash ./gradlew testDebugUnitTest assembleRelease

The build downloads two models and verifies their checksums: EfficientDet-Lite0 int8
(detection) and MobileNet V3 Small (matching taught objects).

### Signing (optional)

Without a key the APK is signed with a temporary debug key, so each new GitHub build needs
the old app uninstalled first. To keep one key, create it once and store it safely:

    keytool -genkeypair -keystore release.jks -alias sentry -keyalg RSA -keysize 2048 -validity 10000
    base64 -w0 release.jks

Add repository secrets `SENTRY_KEYSTORE_BASE64` (the second command's output) and
`SENTRY_KEYSTORE_PASSWORD`. Never commit the key.

## Teach your own objects

On the Scanner, tap **Teach an object**, pick its box and type its name. Save 3 to 5 angles.
This does not retrain the detector: the app compares each box with the saved views. It only
works for things the detector draws a box around. Accuracy has not been measured.

## Privacy

Detection, teaching and history stay on the phone. The app has the INTERNET permission for
the weather card: when tapped, it sends the position, rounded to about 1 km, to Open-Meteo
(free for non-commercial use, data CC BY 4.0). The phone's geocoder may also receive it.
MediaPipe's privacy notice says its Tasks APIs send usage metrics to Google; with network
access granted, this app no longer blocks that.
