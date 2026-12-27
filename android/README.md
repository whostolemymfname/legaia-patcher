# Mistfall for Android

The APK packages the Thor edition with a small Java Activity and the system WebView. The launch icon is rendered from `icon.svg` at 192 × 192. Android 8 or newer and a current Android System WebView are required. The preview package is com.mistfall.legaia.preview. Its only manifest permission is android.permission.INTERNET for the optional RetroArch loopback client. WebView network loads remain disabled. See [the preview guide](../COMPANION.md) for the local-only configuration. The separate card picker requests read access to a single document and only remembers it after validation. Android supplies the document picker, scoped grants and clipboard. The external browser handles links to GitHub and the reference on Reddit.

Mistfall uses the same offline editor and patch engine as the browser. A stable local origin holds active choices, profiles and favorites in app storage. To move settings between installations, use **Updates → Back up** before clearing data or uninstalling. The app doesn't move other apps between screens or edit DuckStation's private data.

## Folder integration

The app obtains persistent read/write access to the user-chosen Cheats folder through Android’s Storage Access Framework. The folder label and URI are stored in private preferences. The last verified file contents for each linked location are kept locally to detect outside edits across relinks. Unlink releases the grant. A JSON backup carries no folder access.

[DuckStation core](https://github.com/stenzek/duckstation/blob/master/src/core/cheats.cpp) searches for filenames beginning with the serial and ending in .cht. The Android app writes only `SCUS-94254-Mistfall.cht`. A fixed entry name lets DuckStation associate its enabled state with the same entry after the body changes. Mistfall never updates the emulator’s per-game INI. [Android folder labels](https://github.com/stenzek/duckstation/blob/master/src/core/android_strings.h) and [beta notes](https://downloads.duckstation.org/android-testing/) describe the experimental folder feature.

Writes run in sequence on a worker thread. A read-back checks the complete contents before launch. On an I/O error Mistfall attempts rollback or cleans up the file it just created. The provider does not guarantee atomic writes. If the app is interrupted or reports failed recovery, disable Active profile and inspect the file before playing. The single package visibility query resolves DuckStation’s launcher. No game path or launch parameters are sent.

## Build from the repository root

Install JDK 17, Android SDK platform 34, Build Tools 34.0.0, Python 3.9+ and Node 18+. Set `ANDROID_HOME` to the SDK directory. The script uses javac, D8, aapt, zipalign and apksigner from the installed toolchain. There is no Gradle or network step.

For a release, keep the original PKCS12 keystore and its single-line password file outside the repository. The key alias is `mistfall`. Use the same package name, increase `android:versionCode` and update both `android:versionName` in the manifest and `version` in the root version file. Keep the signing files private. There is no key in the repository.

```sh
python3 android/build_apk.py --keystore /private/signing.p12 --password-file /private/signing.pass
python3 android/build_apk.py --verify
```

The builder runs the existing tests, stages only the Thor bundle and launcher resources, then checks the APK metadata, file list, alignment and signature before replacing the release. The release signing certificate fingerprint is pinned in the builder. Test on the device with [the checklist](../TESTING.md) before publishing.

To try a separate locally signed build, supply a test keystore with the same alias and add `--local`. The result is `android/build/local.apk`. A different signing key cannot update the existing installation. Use a separate test device or emulator.

## APK build notes

The original build environment lacked a full Android SDK. Versions 0.2.0 and 0.3.0 used compile-only Android API signatures, javac targeting Java 8, Android DX, aapt with framework resource IDs from [AOSP](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/core/res/res/values/public-final.xml), zipalign and apksigner. Only app classes were packaged. The verification routine ran on both signed APKs. The standard SDK build path above has not yet been exercised end to end. JVM and JavaScript simulations do not replace a physical installation test.
