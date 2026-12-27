# Building Mistfall Play

The APK embeds the Thor UI and runs a single ARM64 SwanStation instance on a serial worker thread. Android owns display surfaces, streaming PCM audio, the controller, storage and the companion window. JNI connects those to the libretro callbacks in [player.cpp](native/player.cpp). Both screens share the same local WebView, which moves to the companion window during dual play. There is no Internet permission. External GitHub links open in the browser.

## Build

Use JDK 17, Android SDK platform 34 with Build Tools 34.0.0, NDK r27d (27.3.13750724), CMake 3.x, a build tool such as Make or Ninja, Python 3.12+ and Node 18+. Set `ANDROID_HOME` and, for a nonstandard NDK path, `ANDROID_NDK_HOME`. From the repository root run the following with your own PKCS12 keystore and password file outside this tree. The key alias is `mistfall`.

```sh
python3 android/build_apk.py --local --keystore /private/test.p12 --password-file /private/test.pass
```

The local package goes to `android/build/local.apk`. Use a separate test device if your signing certificate differs. Uninstalling an existing package erases its private files. Export your card first. The release build omits `--local`, verifies the pinned signing identity and outputs `dist/Mistfall.apk`. Check an existing release with `python3 android/build_apk.py --verify`. The verifier needs the SDK build tools only.

## Core and source

[prepare_core.py](native/prepare_core.py) downloads [this archive](https://codeload.github.com/libretro/swanstation/tar.gz/da9ec3dfb4a286a55344b85914b94a56d5b501dd) automatically and verifies its SHA-256. To build offline, place that archive at `android/build/swan/swan.tar.gz` first. The unpacked tree is regenerated from the archive each time. [Read-only hooks](native/core_report.inc) expose the active disc code and renderer state. The build also sets the output filename and updates OpenGL VRAM readback to use the still-bound texture's scale while switching resolution. The OpenGL display patch clears unused borders to opaque black. The host uses libretro variable updates on the emulation thread. During fast-forward, [Playback](src/com/mistfall/legaia/Playback.java) paces every emulated frame, with fewer display swaps and muted audio. [build.py](native/build.py) compiles the core and JNI host, strips symbols and stages licenses. The app includes OpenBIOS from the pinned core. See [notices](native/ThirdParty.txt), [upstream source and dependencies](https://github.com/libretro/swanstation/tree/da9ec3dfb4a286a55344b85914b94a56d5b501dd) and the [source changes](native/prepare_core.py).

[PlayerScreen](src/com/mistfall/legaia/PlayerScreen.java) reapplies immersive mode on window focus and restores the regular layout on exit. [The native renderer](native/video.cpp) fits the frame to the current EGL surface, tracks the visible output dimensions after each successful swap and samples nearest pixels when enlarging the active region. Mode 0 fits 4:3. Mode 1 fits 16:9 and enables SwanStation’s widescreen projection. Mode 2 stretches a 4:3 source to fill the surface. None of the modes changes the internal GPU scale.

Do not add game images, user cards, commercial firmware, passwords or signing keys to the repository. Keep corresponding source, notices and build instructions available to recipients of these binaries. The stable editor's legacy helpers have no registered DuckStation folder or network bridge in this package.

## Alpha build record

The checked-in alpha used the native build helper, Android API 34, Java 8 bytecode, DX, aapt, zipalign and apksigner. The full SDK path in the script uses D8 and has not been exercised end to end in this environment. Signature, metadata, embedded UI, DEX, ARM64 library identities and file integrity were checked on the actual APK. See the [test record](../TESTING.md).
