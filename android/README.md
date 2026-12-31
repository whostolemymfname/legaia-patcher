# Building Mistfall

The APK embeds the UI generated at `android/build/ui/Mistfall.html` and runs a single ARM64 SwanStation instance on a serial worker thread. Android owns display surfaces, streaming PCM audio, the controller, storage and the companion window. JNI connects those to the libretro callbacks in [player.cpp](native/player.cpp). Both screens share the same local WebView, which moves to the companion window during dual play. The WebView blocks network loads. Native HTTPS handles optional RetroAchievements and user-requested updates. The app declares `INTERNET` and `REQUEST_INSTALL_PACKAGES`. Approved external links open in the browser.

## Build

Use JDK 17 or 21, Android SDK platform 34 with Build Tools 34.0.0, NDK r27d (27.3.13750724), CMake 3.x, a build tool such as Make or Ninja, Python 3.12+ and Node 18+. Set `ANDROID_HOME` and, for a nonstandard NDK path, `ANDROID_NDK_HOME`. From the repository root run the following with your own PKCS12 keystore and password file outside this tree. The key alias is `mistfall`.

```sh
python3 android/build_apk.py --local --keystore /private/test.p12 --password-file /private/test.pass
```

The local package goes to `android/build/local.apk`. Use a separate test device if your signing certificate differs. Uninstalling an existing package erases its private files. Export your card first. The release build omits `--local`, verifies the pinned signing identity and outputs `dist/Mistfall.apk`. Check an existing release with `python3 android/build_apk.py --verify`. The verifier needs Python and the SDK build tools.

## Companion tests

The Alpha 15 build runs `ArtPowerTest` for the optional live strike weights. Run `node combat-test.cjs` at the repository root for direction costs, shared inputs, AP, all 15 Super endings and goal order. After `python3 build.py`, `node interaction-test.cjs` exercises the preview, alternate routes, live input highlighting and low AP in the bundled UI.

From the repository root, run `node companion-test.cjs` to exercise the platform-independent model and `node android/tests/companion-integration.cjs` to pass synthetic US field and battle data from the Java reader through that same model. The latter also needs `java` and `javac` on PATH. Neither requires an Android SDK or a game. The signed build runs both tests plus `LiveLinkProbe` and UI interaction checks. See the [snapshot contract](../COMPANION.md#portable-companion).

The build also runs `BattleLogTest` and `BattleRecorderTest`. They cover synthetic game memory, marks, rolling limits, failed image requests, late callbacks and ZIP output. Recording runs on the emulation worker between frames. The optional Android image source uses PixelCopy on the game surface only, with a two-second timeout. JPEG compression and ZIP writing run off the emulation thread. See [battle report fields and the offline checker](../COMPANION.md#comparing-the-dashboard-with-the-game).

The build runs `node combat-test.cjs` for the portable planner, `node ledger-test.cjs` for combat and reward tracking, `node bestiary-test.cjs` for saved aggregates, plus the JVM monster-slot and portrait lifetime tests. The portrait session waits 45 emulated frames before sampling every two frames. After the search finishes, returning to the same solo actor requires 15 frames of confirmation. Each draw request still checks the wide camera and actor identity. The loop search uses at most 120 requests per lineup. [IdleLoop](src/com/mistfall/legaia/IdleLoop.java) compares 16 × 16 block summaries and projected spans to score the cut and the rest of each candidate. Only consecutive forward sequences of 30–90 steps are eligible. The capture budget is 1,800,000 base64 characters. The selected strip, counting every hold, must fit 900,000. Strict cuts take priority. A fallback may relax the seam checks but still rejects cuts with a combined pose difference over 50% or a scale change over 20%, including interior steps.

On a visible Thor dashboard, live capture runs independently of loop selection. The core sends up to three real poses per packet with projected spans, emulator frame numbers, lineup ID, actor and model slot. On a missed capture it releases any one or two pending poses immediately. PlayerScreen permits at most two outstanding WebView evaluations. The dashboard buffers up to nine poses, checks ownership and draws in capture order. It targets two frames of lead at 30 Hz. Packet timing can vary by 8 ms before the clock adjusts. Each arrival can move the next deadline up to 2 ms earlier or 4 ms later to restore the buffer. Once a pose interval has elapsed, a callback within 6 ms of its deadline can draw on that refresh. During recording only, a rolling silhouette comparison measures movement on the rendered 128 px tile. A late packet can reset the clock without skipping its first frames. Catch-up skips require a backlog larger than one three-pose packet and at least 50 ms of lateness. Run `node live-portrait-test.cjs` for deterministic 60 Hz and 120 Hz playback, delivery jitter, stalls, camera changes and timing checks. It falls back to the saved strip or still when the camera changes or 400 ms pass without a valid packet. The saved loop can finish calibrating behind the live view. The live and loop PGXP counts have different denominators. See [the report fields](../COMPANION.md#comparing-the-dashboard-with-the-game).

The live pose check reuses three packed alpha masks and searches only pixels that changed. It checks nearby pixels in distance order, then computes a full distance field if a search goes beyond 12 px or uses up its work allowance. Both paths give the same distance. Only captures two emulator frames apart can be neighbors. A change of at least 12 tile pixels in the outline, 15% in projected span or 10% in required framing triggers a check against the next decoded pose. Both neighbors must agree within 5 pixels on the outline, 5% on the span and 6% on the framing. A hold requires the same type of change on both sides. Missing data passes through without waiting. Holds reuse the last tile for a single draw and leave the framing unchanged. The separate recorder measures the visible output.

The portrait hook peeks at the full GPU FIFO word and uses the same PGXP XY lookup as the hardware renderer. A missing depth value can still yield precise XY. The hook removes the framebuffer offset, falls back on integer coordinates for unavailable or implausible results and preserves fractions through rasterization. Each JNI array holds 128 × 128 ARGB pixels, then the longest projected side in 1/256-pixel units and two flag bits for PGXP and observed subpixel use.

[The dashboard](../dashboard.js) undoes the per-image zoom and fits a single frame around every silhouette relative to its alpha-weighted center. It measures the source and final tile pixels in small batches and reuses the output across views. See [portrait measurements](../COMPANION.md#portrait-lock-measurements). A completed loop goes to the WebView on the next 250 ms dashboard update. Only a visible companion and one eligible enemy allow extra captures during the wide Begin / Run prompt (US flow 0x1e). The active seat is ignored during this group prompt. Exercise the native polygon pass separately with a C compiler from the repository root.

```sh
cc -std=c11 -Wall -Wextra -Werror android/tests/portrait-test.c -o /tmp/mistfall-portrait
/tmp/mistfall-portrait
```

To exercise the actual PGXP lookup on a Linux host after preparing the pinned core, run this from the repository root.

```sh
src=$(echo android/build/swan/swanstation-*/src)
cc -std=gnu11 -O2 -ffunction-sections -fdata-sections -I"$src" -I"$src/core" \
  -I"$src/../dep/libretro-common/include" android/tests/portrait-pgxp-test.c \
  "$src/core/pgxp.c" -lm -Wl,--gc-sections -o /tmp/mistfall-pgxp
/tmp/mistfall-pgxp
```

These tests use synthetic memory and graphics commands. See [the device checklist](../TESTING.md) to compare the results against a real battle.

## Publishing updates

Match `version` and `versionCode` in the manifest and `version.json`. Increment the code for every release. The signed build computes `sha256` from the final APK. Publish the manifest, source, `version.json` and APK in the same commit on `thor-native`. The verifier checks the digest and rebuilds the internal UI to compare with the APK. Keep `com.mistfall.legaia.play` and the release signer stable for in-place updates. Legacy standalone bundles are frozen in [the archive](../archive/README.md). Local test builds leave release metadata alone.

[PlayUpdate](src/com/mistfall/legaia/PlayUpdate.java) checks the fixed GitHub endpoint after an explicit request. A download stays in private cache. [PlayUpdateFile](src/com/mistfall/legaia/PlayUpdateFile.java) enforces the size limit, digest, package ID, strictly increasing code, version label and pinned release signer. The installer session verifies bytes again before commit and uses an explicit private status receiver. Android asks for user confirmation. There is no background poll.

## Core and source

[prepare_core.py](native/prepare_core.py) downloads [this archive](https://codeload.github.com/libretro/swanstation/tar.gz/da9ec3dfb4a286a55344b85914b94a56d5b501dd) automatically and verifies its SHA-256. To build offline, place that archive at `android/build/swan/swan.tar.gz` first. The unpacked tree is regenerated from the archive each time. [Read-only hooks](native/core_report.inc) expose the active disc code and renderer state. The build also sets the output filename and updates OpenGL VRAM readback to use the still-bound texture's scale while switching resolution. The OpenGL display patch clears unused borders to opaque black. The host uses libretro variable updates on the emulation thread. During fast-forward, [Playback](src/com/mistfall/legaia/Playback.java) paces every emulated frame, with fewer display swaps and muted audio. [build.py](native/build.py) compiles the core and JNI host, strips symbols and stages licenses. The app includes OpenBIOS from the pinned core. See [notices](native/ThirdParty.txt), [upstream source and dependencies](https://github.com/libretro/swanstation/tree/da9ec3dfb4a286a55344b85914b94a56d5b501dd) and the [source changes](native/prepare_core.py).

[achievements.py](native/achievements.py) verifies and builds [this rcheevos archive](https://codeload.github.com/RetroAchievements/rcheevos/tar.gz/1433173220a7eaede6a9ed7a18e94117be1821e0) into libmistfall.so. For offline builds also cache it at `android/build/swan/ra.tar.gz`. [The client](native/achievements.cpp) uses a private CHD reader, bounds reads to the 2 MiB PS1 RAM and checks game 11299 and the console before evaluating a frame. [Retro](src/com/mistfall/legaia/Retro.java) skips identification and frame processing on patched launches. HTTP runs outside the single emulation worker, and completions return to it. The native Android sign-in dialog keeps secrets out of JavaScript. Update the client version in Retro.java alongside the manifest when releasing.

[PlayerScreen](src/com/mistfall/legaia/PlayerScreen.java) reapplies immersive mode on window focus and restores the regular layout on exit. [The native renderer](native/video.cpp) fits the frame to the current EGL surface, tracks the visible output dimensions after each successful swap and uses nearest sampling for Crisp and linear sampling for Auto when neither axis needs enlargement. Mode 0 fits 4:3. Mode 1 fits 16:9 and enables SwanStation’s widescreen projection. Mode 2 stretches a 4:3 source to fill the surface. None of the modes changes the internal GPU scale.

### Rendering and texture packs

Smart uses a single GLES 3 pass. The shader integrates pixel coverage independently per axis with two subintervals on shrinking axes. Reductions over 2:1 use a bounded approximation. Samples clamp to the active source rectangle. Optional sharpening limits output to the local color range. Run `bash android/tests/boot/smart.sh /path/to/prepared/swanstation` on Linux with Mesa EGL/GLES headers and libraries for the synthetic test.

[AdaptiveScale](src/com/mistfall/legaia/AdaptiveScale.java) observes normal speed at one-second intervals. It skips two readings after interruptions, reduces resolution after three consecutive readings below 95%, and requires 15 consecutive readings at 99% or better for recovery. A step up blocks another increase for 60 readings. The native guard rejects changes during 24-bit video, software rendering or a scale mismatch.

`VisualOptions` carries an immutable snapshot across the UI and emulation threads. The temporary 1× comparison applies resolution, filtering and other changes together before the next core frame. The status readout reports the renderer’s values. Optional Edge AA performs one GLES 3 pass in place of a blit. The pinned core skips VRAM replacements with multisampling, so the host keeps its MSAA setting at one sample. A long stall resets the frame deadline without changing emulated time or skipping game logic.

[TexturePacks](src/com/mistfall/legaia/TexturePacks.java) stages, validates and re-encodes PNGs in private storage before swapping the `system/swanstation/textures/SCUS-94254` directory. The picker accepts a single matching PNG or a standard ZIP up to 256 MiB. Limits include 4,096 entries, 2,048 matching images, 512 MiB expanded data, 16 MiB per source PNG, sides up to 4,096 pixels and 128 Mi pixels in total. Nested folders are flattened. The importer rejects duplicate IDs and unsafe paths.

[The scanner](native/mistfall_textures.inc) observes PS1 GPU upload commands before renderer selection and mask checks. It uses the core's VRAM write hash, counts textured primitives by page and bit depth, and tracks VRAM copies and 24-bit movie transfers separately. Switching resolution does not create a scan entry. The emulator worker owns a 2,048-entry table. Only the OpenGL replacement path records successful matches, including when scanning is off. A one-shot request can arm scanning before the first game frame. Texture and activity reports use separate atomic files in private storage and Android’s document picker for export. See the [device workflow](../PLAY.md#hd-textures) and [desktop tests](../TESTING.md).

### Indexed pages

[The indexed tracker](native/mistfall_indexed.inc) keeps its upload mirror ready on GPU launches, including when starting on Original. Page lookup runs during capture or when a replacement source is enabled. A private upload mirror records PS1 words, known coverage and palette rows. It conservatively invalidates unsupported writes. A domain-separated page ID includes packed data, coverage, bit depth and palette. A 256 × 256 page may contain multiple objects. Recent palette draws are eligible for capture for 90 emulated frames. Only a user request persists up to 48 decoded pages to the [gallery](src/com/mistfall/legaia/TextureGallery.java). It creates 512 × 512 Scale2x PNGs for up to 16 selected IDs.

[GL hooks](native/patch_indexed_gl.py) switch batches when the indexed replacement changes. [GPU copies](native/gl_indexed.inc) have a 96 MiB on-demand cache. At 1024 × 1024, this allows all 24 known Rim Elm pages to stay resident. The decoder can separately retain 96 MiB of pixel data. The shader samples the full-color page with fractional UVs and preserves original PS1 transparency and mask behavior. Transparent PNG pixels retain the original sample. Use the filename copied from a gallery preview for a custom square PNG up to 2048 × 2048. CSV filenames still describe raw uploads. Render-to-texture effects, partially changing pages and wrapped or masked writes may have missing or unstable matches. This is a pilot for testing on the device.

The pinned rcheevos build skips an outstanding mastery notification if the game has already unloaded. The offline test ends a session immediately after its final unlock response.

Do not add game images, user cards, commercial firmware, passwords or signing keys to the repository. Keep corresponding source, notices and build instructions available to recipients of these binaries.

## Alpha build record

The checked-in alpha used the native build helper, Android API 34, JDK 21 targeting Java 8, D8, aapt, zipalign and apksigner. The build enables parameter names to avoid a D8 8.2.2 failure reading unnamed parameters from JDK 21. Signature, metadata, embedded UI, DEX, ARM64 library identities and file integrity were checked on the actual APK. See the [test record](../TESTING.md).

### Automatic HD

The [native tracker](native/mistfall_indexed.inc) checks installed replacements first. Opaque polygon draws using the same indexed page and palette on at least four distinct frames can qualify. A gap of more than 15 frames restarts the stability check. The tracker keeps up to 8,192 distinct automatic IDs per launch. It excludes movie mode, sprites and semitransparent primitives from automatic draws. Active counts refer to indexed GPU batches from the last 90 emulated frames.

[AutoSession](src/com/mistfall/legaia/AutoSession.java) requests at most one candidate at a time, at least 125 ms apart in ordinary play and 450 ms during fast-forward. Only the emulator thread calls the renderer. A low-priority worker checks the disk cache and calls [AutoEnhance](src/com/mistfall/legaia/AutoEnhance.java) on misses. Exact Rim Elm IDs use the material renderer below. Other pages pass coverage, color and edge checks before interpolation. Dense 32 × 32 tiles with strong material evidence can receive extra detail. Changing modes discards outstanding display results. The texture command preserves the current adaptive scale.

[AutoLibrary](src/com/mistfall/legaia/AutoLibrary.java) keeps compressed 1024 × 1024 RGBA pages in app-private `auto-hd-v1` storage. It limits the library to 512 MiB or 4,096 entries and checks for 128 MiB of free space beyond a new write. A missing or corrupt entry can be regenerated. The automatic CPU cache holds up to 24 pages (96 MiB) in addition to any installed pack. The 96 MiB GPU budget is shared. Clearing the automatic library leaves manual files intact.

The [renderer probe](tests/boot/indexed.sh) exercises both indexed depths, live switching and cache limits. The build runs [enhancement](tests/AutoEnhanceTest.java), [library](tests/AutoLibraryTest.java) and [session](tests/AutoSessionTest.java) checks.

### Rim Elm detail materials

[RimElmPages](src/com/mistfall/legaia/RimElmPages.java) recognizes only 24 exact 4-bit page and palette IDs. [RimElm](src/com/mistfall/legaia/RimElm.java) uses an original generated art atlas stored as 1024 × 1024 unsigned 8-bit row-major Rec. 709 luma in `materials/rim-elm.luma`. Its 512-pixel quadrants are grass and gravel above oak and stone. The worker removes broad lighting, smooths local palette noise, interpolates edges and adds material detail while retaining the source alpha mask. It processes one page at a time. Previews and local installs use the same renderer. The APK includes the material samples and exact IDs. The gallery supplies the original pixels on the device.

### HD report

`session.video.smart` and `session.video.sharpen` describe the last frame presented. `session.timing` summarizes up to 300 normal-speed frame intervals in microseconds. Worker time includes audio and swap waits and excludes the pacing sleep. Slow intervals exceed 1.5 times the target. Pauses and fast-forward interrupt sampling. A graphics change resets the window.

`Export HD report` uses Android’s document picker. The WebView supplies a fixed set of settings and page labels. The emulator worker samples `videoInfo` and `pageMatches` together before the picker can suspend the display. `session.video` holds the measured output and cumulative counters. `session.recent` keeps up to ten video samples spaced at least 60 emulated frames apart. Home exports set `session` to null.

`session.video.automatic` includes discovery, generation, reuse, skips, recent automatic and pack usage, GPU batches and library totals. The ZIP excludes automatic library images.

`matches.json` tracks installed indexed replacements by ID for the current launch, up to the 2,048-image pack limit. `matches` counts PS1 draw commands. `batches` counts OpenGL batches using that replacement and its shader. Commands can be grouped, repeated or obscured. `gallery.csv` records earlier capture activity. `installed.csv` includes every installed ID. These three counts can differ.

The file worker reads each saved page from the same open gallery snapshot and streams the original, 2× preview and any applicable regenerated 4× preview to a ZIP. It never copies imported artwork or raw game files. [TextureReportTest](tests/TextureReportTest.java) checks full and empty galleries, installation status, isolation, output failures and byte equality with previews. [Device steps](../PLAY.md#export-one-hd-report).
