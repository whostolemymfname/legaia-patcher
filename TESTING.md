# Mistfall Play 0.5.0-alpha.1

## First test on the Thor

Use your own US SCUS-94254 CHD and keep the original card. Start with a fresh game or an expendable copy. [Installation guide](PLAY.md).

1. **Boot.** With both screens active, open Mistfall Play on the upper display. Choose CHD. Cancel once and retry. Confirm the title and the default 3× Balanced, Original and Dual screen settings. Tap Play. Check for the title screen, music, working D-pad and Cross. For a black screen try 1× Compatibility and your own US BIOS.
2. **Two displays.** The game should stay on top. Touch Party and Arts below and verify the controller still reaches the game. Pause, resume, cover the lower panel and return. If the lower panel never appears, try Menu on the game and report the Thor firmware and display mode.
3. **Live data.** Load a regular save or reach the field. Compare party level, HP, MP and gold. In battle check AP, foe damage and party order. Tap a hero for Arts. Compare AP after Spirit. Check that the party returns after the fight. Menus or unmapped modes can show a waiting screen.
4. **Save round trip.** Make a normal save into a spare slot. Wait for the save to finish. Quit, export the card under a new filename and close the app. Relaunch and verify you can load it. Compare the original DuckStation card against your backup. Avoid overwriting your original files.
5. **Patch toggle.** On a copy of one save, compare the same battle with Original, Restored via Play patched, and Restored via Play original. Restored should raise EXP roughly a third and double battle gold. Check that the original run returns to baseline. Do not save over the baseline.
6. **Single display.** Choose Single from the companion or launch with Single screen. Swipe on the game to pause. Swipe right on Party to resume. Check the touch controls and Quit confirmation. Repeat after a sleep and wake cycle.
7. **Performance.** Compare one town and one battle at 1×, 2×, 3× and 5×. Note the actual renderer, speed percentage, audio breakup and visual glitches. Avoid treating a 100% reading as a higher game frame cap.

## Verified outside the Thor

- JavaScript suites covered 20,480 built-in combinations, 7,680 blocked combinations, 60 Arts, card parsing, profiles, original and patched launches, single-screen gestures, controls and export logic. Desktop Chromium used a simulated Android interface at 12 viewport sizes.
- Java tests used synthetic party data, invalid pointers, gamepad and touch state, card backups and change detection, and CHD, card and BIOS header checks. See [test sources](android/tests).
- The Linux test below used the pinned SwanStation core with OpenBIOS, the production C++ host, Mesa offscreen GLES surfaces and an original test CHD. All four modes reached the program marker at frame 556, emitted audio samples, handled a surface change and passed a conditional patch and reset. The Android JNI disc check intentionally rejects this synthetic serial. This test runs beneath the JNI layer.
- Both Android ARM64 libraries were built with the NDK. The signed APK passed v2 and v3 signature checks, DEX checksum, alignment, release certificate, metadata and asset verification. The app has no manifest permissions.
- Still unverified are installation on Android, real Thor display routing, game compatibility, actual performance, live readings, retail patch results, physical controls and save round trips.

## Repeat the desktop boot probe

Use Linux with g++, CMake 3.x, Mesa EGL/GLES development packages, Python 3.12 with pycdlib and chdman. Run from the project root. The test builds a small original PS1 program and disposable disc. No game or firmware dump is needed.

```sh
source_dir=$(python3 android/native/prepare_core.py android/build/desktop)
cmake -S "$source_dir" -B android/build/linux -DCMAKE_BUILD_TYPE=RelWithDebInfo -DGIT_HASH=da9ec3df -DGIT_VERSION=da9ec3df
cmake --build android/build/linux --target swanstation_libretro --parallel 4
bash android/tests/boot/run.sh "$source_dir" "$PWD/android/build/linux"
```

The core may log that there is no disk control interface. This host supports one disc. The probe verifies the disc identifier, code execution, nonblank frames, audio, scaled GPU targets, GL errors and patch writes.
