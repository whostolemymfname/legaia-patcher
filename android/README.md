# Mistfall for Android

The APK packages the Thor edition with a small Java Activity and the system WebView. The launch icon is rendered from `icon.svg` at 192 × 192. Android 8 or newer and a current Android System WebView are required. The app requests no permissions. Android supplies the document picker and clipboard. The external browser handles links to GitHub and the reference on Reddit.

Mistfall uses the same offline editor and patch engine as the browser. A stable local origin holds active choices, profiles and favorites in app storage. To move settings between installations, use **Updates → Back up** before clearing data or uninstalling. The app doesn't move other apps between screens or edit DuckStation's private data.

## Build from the repository root

Install JDK 17, Android SDK platform 34, Build Tools 34.0.0, Python 3.9+ and Node 18+. Set `ANDROID_HOME` to the SDK directory. The script uses javac, D8, aapt, zipalign and apksigner from the installed toolchain. There is no Gradle or network step.

For a release, keep the original PKCS12 keystore and its single-line password file outside the repository. The key alias is `mistfall`. Use the same package name, increase `android:versionCode` and update both `android:versionName` in the manifest and `version` in the root version file. Keep the signing files private. There is no key in the repository.

```sh
python3 android/build_apk.py --keystore /private/signing.p12 --password-file /private/signing.pass
python3 android/build_apk.py --verify
```

The builder runs the existing tests, stages only the Thor bundle and launcher resources, then checks the APK metadata, file list, alignment and signature before replacing the release. The release signing certificate fingerprint is pinned in the builder. Test on the device with [the checklist](../TESTING.md) before publishing.

To try a separate locally signed build, supply a test keystore with the same alias and add `--local`. The result is `android/build/local.apk`. A different signing key cannot update the existing installation. Use a separate test device or emulator.

## First APK build

The original build environment lacked a full Android SDK. Version 0.2.0 used compile-only Android API signatures, javac targeting Java 8, Android DX, aapt with framework resource IDs from [AOSP](https://github.com/aosp-mirror/platform_frameworks_base/blob/main/core/res/res/values/public-final.xml), zipalign and apksigner. Only app classes were packaged. The verification routine ran on that signed APK. The standard SDK build path above is for subsequent builds and has not yet been exercised end to end. JVM and JavaScript simulations do not replace a physical installation test.
