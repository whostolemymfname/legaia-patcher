# Mistfall Play 0.5.0-alpha.5

## Check the update on the Thor

1. Export a backup of the card, then install over the existing Mistfall Play. Confirm the CHD and card are still available.
2. Start Balanced in Rim Elm. Under **Settings → Aspect ratio**, switch from 4:3 to 16:9. On a full 1080p display the picture should widen from 1440 × 1080 to 1920 × 1080. Compare a battle and a menu. Check Fill, then choose your preferred mode and verify it survives Quit and Play.
3. Switch **3D resolution** between 1× and 3×. Walk a few steps after each change, then compare model edges. Verify that the internal size changes while the screen size holds steady. Try 2× and 5× and both filters. Check for lost textures. Movies can stay at native detail. Relaunch and confirm Balanced returns.
4. Tap and hold Play, Settings and Party. Only the pressed control should light up. Check both game edges during play, after touching the companion, and after returning from another app. Android bars revealed by an edge swipe should disappear again.
5. Tap the number beside **≫**, step through 2×, 4×, 6×, 8× and 10×, then choose 1×. Verify sound returns. Try 1.5× and 3× too. Check the measured percentage and R3 toggle. Disable R3 and confirm the touch toggle still works. Switch apps during fast-forward and check playback returns to normal. Repeat in single-screen mode.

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

- Cold-start the app. Tap to skip the orb and gold lettering. Check the battle scene behind Play, the four shortcuts, and the wide cover in Patches. Switch back to Play and confirm the splash stays dismissed. Launch the game. The upper display should remain clear of artwork.
- Confirm the Genesis Tree appears behind Party and faintly behind Arts. All three heroes are part of the painting. Only Vahn should have a card and Arts selector at the start. Check the three badges in Settings → Sample party. Tap the Arts star twice and confirm that the empty outline and gold favorite are easy to tell apart.
- Recheck the pause and fast-forward icons on the lower display. During a battle, check both enemy gauges remain readable. On a single screen swipe to open the companion and check that Back to game resumes play.

## Verified outside the Thor

- Chromium with a simulated Android bridge passed 252 UI checks across 14 states and 18 viewport sizes, including the speed picker, live settings and one-person party. Ten simulated touch holds across two sizes showed feedback inside each pressed control with no visible change beyond its edges.
- Additional browser checks covered skipping the opening without starting a game, navigation without replaying it, reduced motion, both offline editions and the sample party. The shortest portrait views require vertical scrolling. All nine supplied WebPs occur once per offline HTML file.
- The alpha 5 APK contains byte-for-byte matches for alpha 4’s DEX, both ARM64 libraries and third-party notices. The Java and native results below carry forward from that build.
- JavaScript suites covered 20,480 built-in combinations, 7,680 blocked combinations, 60 Arts, card parsing, profiles, original and patched launches, single-screen gestures, controls and export logic.
- Java tests covered fast-forward pacing and presentation through 10×, a seeded opening, new party members, guest seats, invalid pointers, gamepad and touch state, card backups and change detection, and CHD, card and BIOS header checks. See [test sources](android/tests).
- The alpha 4 Linux test below used the pinned SwanStation core with OpenBIOS, the production C++ host, Mesa offscreen GLES surfaces and an original test CHD. All four modes reached the program marker at frame 556, emitted audio samples, handled a surface change and passed a conditional patch and reset. A 320 × 224 test scene gave 640 × 448, 960 × 672 and 1600 × 1120 at 2×, 3× and 5×. The 24-bit view remained at 320 × 224. The probe also checked a live switch to 1× and back, bright and dark pixels, filter changes and running without presenting every frame. For all four presets the probe checked rendered pixels along the edges of four surfaces in 4:3, 16:9 and Fill, including a simulated 1920 × 1080 screen. On that surface, an original triangle redrawn at 3× had 528 distinct edge positions compared with 176 at 1×. The Android JNI disc check intentionally rejects this synthetic serial. This test runs beneath the JNI layer.
- Both Android ARM64 libraries were built with the NDK. The signed APK passed v2 and v3 signature checks, DEX checksum, alignment, release certificate, metadata and asset verification. The app has no manifest permissions.
- Alpha 3 reported 3× GPU in Rim Elm on the Thor. Alpha 5 still needs a physical device check for the new layouts, gray strip, touch feedback, widescreen compatibility, real-game scaling, fast-forward speeds, controls and saves.

## Repeat the desktop boot probe

Use Linux with g++, CMake 3.x, Mesa EGL/GLES development packages, Python 3.12 with pycdlib and chdman. Run from the project root. The test builds a small original PS1 program and disposable disc. No game or firmware dump is needed.

```sh
source_dir=$(python3 android/native/prepare_core.py android/build/desktop)
cmake -S "$source_dir" -B android/build/linux -DCMAKE_BUILD_TYPE=RelWithDebInfo -DGIT_HASH=da9ec3df -DGIT_VERSION=da9ec3df
cmake --build android/build/linux --target swanstation_libretro --parallel 4
bash android/tests/boot/run.sh "$source_dir" "$PWD/android/build/linux"
```

The core may log that there is no disk control interface. This host supports one disc. The probe verifies the disc identifier, code execution, nonblank frames, audio, scaled GPU targets, GL errors and patch writes.
