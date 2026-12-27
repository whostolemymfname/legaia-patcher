# Mistfall Play · AYN Thor

[Download Mistfall.apk](https://github.com/whostolemymfname/legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) · [Changes](CHANGELOG.md) · [Device checks](TESTING.md)

This is **0.5.0-alpha.1** for ARM64 Android. It installs beside Mistfall and Mistfall Preview. Keep your working setup and a separate copy of your save while testing. Mistfall Play includes SwanStation, the PS1 emulator, and OpenBIOS. Supply your own US Legend of Legaia disc image. No separate emulator, network commands, folder link or cheat import is needed.

## First launch

1. Sign in to GitHub in the Thor browser if prompted. Download and open the APK. If the browser shows a file page, tap **Download raw file**. Install **Mistfall Play**.
2. Open the app on the **top screen**. Tap **Choose CHD** and select your US **SCUS-94254** game. Leave enough internal space for another copy of the CHD plus room for saves. Android may take a minute to copy the disc. You only choose it once.
3. To continue a DuckStation game, use **Import card** before making a new save here. Choose a copy of a 128 KiB raw PS1 memory card with a US Legaia save, usually `.mcd`. Skip this step for a fresh game. Save states cannot transfer.
4. Start with **Original**, **3× Balanced** and **Dual screen**. Tap **Play**. Choose New Game or Load in the game itself. The app checks the disc identifier before connecting the card and patches. A successful file copy alone does not verify a disc.
5. On the next launch, just tap **Play**. To use patches, pick a preset in **Patches**, tap **Back to Play**, then **Play**. Review the list and choose **Play patched** or **Play original**. The latter skips those changes for one session.

## Controls and screens

- Use the D-pad or left stick, Start, Select and the shoulder buttons. Android A, B, X and Y map to Cross, Circle, Square and Triangle. Button labels can differ with the Thor's controller layout. Turn on the touch pad in Settings if needed.
- On a usable second display, **Party** and **Arts** appear below the game. Tap a hero's Arts to see AP costs. Swipe between the two views. **Pause** stops the game. **Single** brings the companion back to the game display.
- On one screen, swipe horizontally on the game or tap **Menu** to pause and view Party. Swipe right on Party or tap **Back to game** to resume. You can select **Settings → Single screen** before launching.
- If the lower panel is unavailable, use the single-screen controls. Open Mistfall from the top screen with the lower screen turned on before starting a dual session. Other connected displays may affect which display Android exposes.
- **Waiting for your party** is expected during boot, menus, transitions and unsupported scenes. Compare the first field and battle readings against the game. The numbers need verification on retail hardware. See [companion details](COMPANION.md).

## Graphics and troubleshooting

| Mode | Rendering | When to use it |
| --- | --- | --- |
| Balanced | 3× GPU with PGXP | Default. Sharper 3D with reduced geometry wobble. |
| Performance | 2× GPU without PGXP | Try if speed drops below 100% or sound crackles. |
| Clarity | 5× GPU with PGXP | Try after a smooth battle and town at 3×. |
| Compatibility | 1× software | First fallback for a graphics glitch or black screen. |

Settings take effect at boot. These are internal resolution choices. They do not change the game's frame cap or replace textures. Check the live speed and renderer label. A fallback to software means the requested GPU mode did not take effect.

For a boot problem, try **Original** and **1× Compatibility** first. If OpenBIOS struggles, use **Settings → Add BIOS** with your own 512 KiB US PlayStation BIOS dump. Keep that file private. If the serial fails, check the disc region and CHD. The importer accepts v5 CD CHDs with 2448-byte units. Renaming another format is insufficient.

## Saves and updates

Finish saving at a normal save point. Wait until the game has finished writing before pausing or closing. Choose **Quit → Quit game**, then **Settings → Export card** to keep a portable backup. This exports the whole card, including any other games on it. Store it privately with a new filename. Mistfall keeps its own card and never syncs it back to DuckStation automatically. Card import is disabled once a local card exists.

**Uninstalling or clearing storage removes the imported disc, personal BIOS, card and settings.** Keep the original files. Use **Settings → Updates → Get latest Mistfall Play** and install over this package. Android handles installation. The JSON backup under Updates contains editor choices, mods, profiles and favorite Arts only. Export your card separately.

## Source and credits

The [Android source and build guide](android/README.md) and [patch references](README.md#sources) are in this branch. The build uses [SwanStation at da9ec3d](https://github.com/libretro/swanstation/tree/da9ec3dfb4a286a55344b85914b94a56d5b501dd) under [GPLv3](https://github.com/libretro/swanstation/blob/da9ec3dfb4a286a55344b85914b94a56d5b501dd/LICENSE), [PCSX-Redux OpenBIOS](https://github.com/libretro/swanstation/blob/da9ec3dfb4a286a55344b85914b94a56d5b501dd/dep/openbios/LICENSE.txt) under MIT and the libretro API. [Build changes](android/native/prepare_core.py) expose the running disc identifier and rename the library. [Notices](android/native/ThirdParty.txt) are also packaged in the APK. No retail disc, commercial BIOS or user saves are included.
