# Mistfall Play 0.5.0-alpha.3

## Check the update on the Thor

1. Export a backup of the card. Install over alpha 1 or 2 and check that the existing CHD and card are still available.
2. Start New Game. Watch Party and Arts during the opening and the first walk in Rim Elm. Expect a wait before valid data, then Vahn alone. Compare both tabs after another hero joins and after loading a later save. Check a battle with a guest.
3. The upper display should be clear. Try the lower Pause button, a horizontal swipe on the upper display and Android Back. Turn on the floating button, reopen the game and switch it off again.
4. From Balanced, check the live renderer and size in **Settings**. Compare a stationary 3D scene at 1× and 3×. Try 2×, 5× and both texture filters. Check for a blank picture or lost textures. The 24-bit video indicator can show 1× regardless of the preset. Confirm a relaunch restores Balanced.
5. Click R3, look for faster action and muted sound, then tap **≫ Normal**. Check sound returns. Try all four targets, disable R3 and confirm the touch toggle still works. Switch apps while fast-forwarding and check playback returns to normal. Repeat on a single display.

## First test on the Thor

Use your own US SCUS-94254 CHD and keep the original card. Start with a fresh game or an expendable copy. [Installation guide](PLAY.md).

1. **Boot.** With both screens active, open Mistfall Play on the upper display. Choose CHD. Cancel once and retry. Confirm the title and the default 3× Balanced, Original and Dual screen settings. Tap Play. Check for the title screen, music, working D-pad and Cross. For a black screen try 1× Compatibility and your own US BIOS.
2. **Two displays.** The game should stay on top. Touch Party and Arts below and verify the controller still reaches the game. Pause, resume, cover the lower panel and return. If the lower panel never appears, swipe across the game and report the Thor firmware and display mode.
3. **Live data.** Load a regular save or reach the field. Compare party level, HP, MP and gold. In battle check AP, foe damage and party order. Tap a hero for Arts. Compare AP after Spirit. Check that the party returns after the fight. Menus or unmapped modes can show a waiting screen.
4. **Save round trip.** Make a normal save into a spare slot. Wait for the save to finish. Quit, export the card under a new filename and close the app. Relaunch and verify you can load it. Compare the original DuckStation card against your backup. Avoid overwriting your original files.
5. **Patch toggle.** On a copy of one save, compare the same battle with Original, Restored via Play patched, and Restored via Play original. Restored should raise EXP roughly a third and double battle gold. Check that the original run returns to baseline. Do not save over the baseline.
6. **Single display.** Choose Single from the companion or launch with Single screen. Swipe on the game to pause. Swipe right on Party to resume. Check the touch controls and Quit confirmation. Repeat after a sleep and wake cycle.
7. **Performance.** Compare one town and one battle at 1×, 2×, 3× and 5×. Note the actual renderer, speed percentage, audio breakup and visual glitches. Avoid treating a 100% reading as a higher game frame cap.

## Artwork checks

- Verify Android shows the green and gold logo and the launcher has the new illustrated banner. Start a game. The upper display should remain clear of artwork.
- Check that only Vahn appears on Party and Arts at the start. Check the three badges in Settings → Sample party. Tap the Arts star twice and confirm that the empty outline and gold favorite are easy to tell apart.
- Recheck the pause and fast-forward icons on the lower display. During a battle, check both enemy gauges remain readable. On a single screen swipe to open the companion and check that Back to game resumes play.

## Verified outside the Thor

- Alpha 3 passed 104 simulated Android UI checks in desktop Chromium. Thirteen states at eight sizes covered launch, controls, battle, Arts and a one-person party. The five original WebP files were embedded without re-encoding. The signed APK uses the same DEX and native executables as alpha 2.

- JavaScript suites covered 20,480 built-in combinations, 7,680 blocked combinations, 60 Arts, card parsing, profiles, original and patched launches, single-screen gestures, controls and export logic. Desktop Chromium used a simulated Android interface at 12 viewport sizes.
- Java tests covered fast-forward pacing and presentation, a seeded opening, new party members, guest seats, invalid pointers, gamepad and touch state, card backups and change detection, and CHD, card and BIOS header checks. See [test sources](android/tests).
- The Linux test below used the pinned SwanStation core with OpenBIOS, the production C++ host, Mesa offscreen GLES surfaces and an original test CHD. All four modes reached the program marker at frame 556, emitted audio samples, handled a surface change and passed a conditional patch and reset. A 320 × 224 test scene gave 640 × 448, 960 × 672 and 1600 × 1120 at 2×, 3× and 5×. The 24-bit view remained at 320 × 224. The probe also checked a live switch to 1× and back, bright and dark pixels, filter changes and running without presenting every frame. The Android JNI disc check intentionally rejects this synthetic serial. This test runs beneath the JNI layer.
- Both Android ARM64 libraries were built with the NDK. The signed APK passed v2 and v3 signature checks, DEX checksum, alignment, release certificate, metadata and asset verification. The app has no manifest permissions.
- Alpha 1 launched the game on a Thor. Alpha 3 still needs a device check for installation, both displays, real-game scaling and performance, party readings, patch results, controller shortcuts and saves.

## Repeat the desktop boot probe

Use Linux with g++, CMake 3.x, Mesa EGL/GLES development packages, Python 3.12 with pycdlib and chdman. Run from the project root. The test builds a small original PS1 program and disposable disc. No game or firmware dump is needed.

```sh
source_dir=$(python3 android/native/prepare_core.py android/build/desktop)
cmake -S "$source_dir" -B android/build/linux -DCMAKE_BUILD_TYPE=RelWithDebInfo -DGIT_HASH=da9ec3df -DGIT_VERSION=da9ec3df
cmake --build android/build/linux --target swanstation_libretro --parallel 4
bash android/tests/boot/run.sh "$source_dir" "$PWD/android/build/linux"
```

The core may log that there is no disk control interface. This host supports one disc. The probe verifies the disc identifier, code execution, nonblank frames, audio, scaled GPU targets, GL errors and patch writes.
