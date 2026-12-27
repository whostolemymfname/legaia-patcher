# Mistfall Play · AYN Thor

[Download Mistfall.apk](https://github.com/whostolemymfname/legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) · [Changes](CHANGELOG.md) · [Device checks](TESTING.md)

This is **0.5.0-alpha.3** for ARM64 Android. It installs beside Mistfall and Mistfall Preview. Keep your working setup and a separate copy of your save while testing. Mistfall Play includes SwanStation, the PS1 emulator, and OpenBIOS. Supply your own US Legend of Legaia disc image. No separate emulator, network commands, folder link or cheat import is needed.

**Updating from alpha 1 or 2** — Export your card, then install this APK over Mistfall Play. Keep the existing installation and its storage. You should be able to go straight to Play.

## First launch

1. Sign in to GitHub in the Thor browser if prompted. Download and open the APK. If the browser shows a file page, tap **Download raw file**. Install **Mistfall Play**.
2. Open the app on the **top screen**. Tap **Choose CHD** and select your US **SCUS-94254** game. Leave enough internal space for another copy of the CHD plus room for saves. Android may take a minute to copy the disc. You only choose it once.
3. To continue a DuckStation game, use **Import card** before making a new save here. Choose a copy of a 128 KiB raw PS1 memory card with a US Legaia save, usually `.mcd`. Skip this step for a fresh game. Save states cannot transfer.
4. Start with **Original**, **3× Balanced** and **Dual screen**. Tap **Play**. Choose New Game or Load in the game itself. The app checks the disc identifier before connecting the card and patches. A successful file copy alone does not verify a disc.
5. On the next launch, just tap **Play**. To use patches, pick a preset in **Patches**, tap **Back to Play**, then **Play**. Review the list and choose **Play patched** or **Play original**. The latter skips those changes for one session.

## Controls and screens

Look for the gold Mistfall lettering over the green orb. The launcher and editor use the illustrated cover. During play the lake returns, and portraits on Party and Arts follow the active roster. The flame marks Vahn, the wind marks Noa and the lightning bolt marks Gala.

- Use the D-pad or left stick, Start, Select and the shoulder buttons. Android A, B, X and Y map to Cross, Circle, Square and Triangle. Button labels can differ with the Thor's controller layout. Turn on the touch pad in Settings if needed.
- On a usable second display, **Party** and **Arts** appear below the game. Tap a hero's Arts to see AP costs. Swipe between the two views. **Pause** stops the game. **Single** brings the companion back to the game display.
- The top-screen Menu/Pause button starts hidden. Turn on **Floating button** in Settings to restore it. On one screen, swipe horizontally across the game or use Android Back to pause and view Party. Swipe right on Party or tap **Back to game** to resume. You can select **Settings → Single screen** before launching.
- Click the right stick (**R3**) or tap **≫** on the companion to toggle fast-forward. Tap **≫ Normal** or click R3 again to stop. **Settings** saves the target (1.5×, 2× by default, 3× or 4×), R3 shortcut and floating button. Sound mutes during fast-forward. The actual speed depends on the scene and device. Switching away from the app or starting another session resets playback to normal.
- If the lower panel is unavailable, use the single-screen controls. Open Mistfall from the top screen with the lower screen turned on before starting a dual session. Other connected displays may affect which display Android exposes.
- **Waiting for your party** is expected during boot, menus, transitions and unsupported scenes. Compare the first field and battle readings against the game. The numbers need verification on retail hardware. See [companion details](COMPANION.md).

## Graphics and troubleshooting

| Mode | Rendering | When to use it |
| --- | --- | --- |
| Balanced | 3× GPU with PGXP | Default. Sharper 3D with reduced geometry wobble. |
| Performance | 2× GPU without PGXP | Try if speed drops below 100% or sound crackles. |
| Clarity | 5× GPU with PGXP | Try after a smooth battle and town at 3×. |
| Compatibility | 1× software | First fallback for a graphics glitch or black screen. |

Choose a preset before launch. With a GPU preset running, tap **Settings → 3D resolution** on the companion for 1×, 2×, 3× or 5×, or **Texture filter** for Sharp or Smooth. A graphics change resumes play if paused and lasts until you quit. The preset determines PGXP for the session. Live 1× keeps GPU rendering. To use the software renderer, launch with Compatibility.

**To check 3×**, stand still in Rim Elm or watch a battle. Switch between 1× and 3× and compare the edges of 3D models. The companion reports the active renderer and frame size before the image is fitted to the display. Settings also shows the base dimensions and PGXP. For example, 320 × 224 becomes 960 × 672 at 3×. A software fallback means the chosen GPU mode did not take effect.

24-bit movies display at native detail. Title artwork and other flat textures can still look pixelated. Resolution scaling changes the 3D raster size and leaves the game's frame cap alone.

For a boot problem, try **Original** and **1× Compatibility** first. If OpenBIOS struggles, use **Settings → Add BIOS** with your own 512 KiB US PlayStation BIOS dump. Keep that file private. If the serial fails, check the disc region and CHD. The importer accepts v5 CD CHDs with 2448-byte units. Renaming another format is insufficient.

## Saves and updates

Finish saving at a normal save point. Wait until the game has finished writing before pausing or closing. Choose **Quit → Quit game**, then **Settings → Export card** to keep a portable backup. This exports the whole card, including any other games on it. Store it privately with a new filename. Mistfall keeps its own card and never syncs it back to DuckStation automatically. Card import is disabled once a local card exists.

**Uninstalling or clearing storage removes the imported disc, personal BIOS, card and settings.** Keep the original files. Use **Settings → Updates → Get latest Mistfall Play** and install over this package. Android handles installation. The JSON backup under Updates contains editor choices, mods, profiles and favorite Arts only. Export your card separately.

## Source and credits

The [Android source and build guide](android/README.md) and [patch references](README.md#sources) are in this branch. The build uses [SwanStation at da9ec3d](https://github.com/libretro/swanstation/tree/da9ec3dfb4a286a55344b85914b94a56d5b501dd) under [GPLv3](https://github.com/libretro/swanstation/blob/da9ec3dfb4a286a55344b85914b94a56d5b501dd/LICENSE), [PCSX-Redux OpenBIOS](https://github.com/libretro/swanstation/blob/da9ec3dfb4a286a55344b85914b94a56d5b501dd/dep/openbios/LICENSE.txt) under MIT and the libretro API. [Build changes](android/native/prepare_core.py) expose the running disc identifier and renderer state, preserve the image during resolution changes and rename the library. [Notices](android/native/ThirdParty.txt) are also packaged in the APK. No retail disc, commercial BIOS or user saves are included.
