# Mistfall Preview · AYN Thor

[Get Mistfall.apk](https://github.com/whostolemymfname/legaia-patcher/raw/refs/heads/companion-preview/dist/Mistfall.apk) while signed into GitHub. Install **Mistfall Preview** beside the stable app. The two apps have separate settings. The preview opens on **Party**. You can try it without changing your emulator, CHD, BIOS or saves.

## First minute

1. Put Mistfall Preview on the bottom screen. Tap **Try sample**. The banner should say **Sample battle**.
2. Tap **Noa → Arts**. The AP line counts moves within the sample budget. The game still decides which moves are unlocked and how many inputs fit.
3. Swipe left on the page, away from the buttons, for **Visuals**. Swipe again to return to **Party**. The tabs work on a single screen too. Android handles switching between the game and Mistfall.
4. **Patches** opens the existing DuckStation editor. For an easy trial, leave this preview unlinked from your stable Cheats folder. Use v0.3 for your existing DuckStation profile. The two apps have independent file verification histories.

## Which emulator does what?

| Goal | Use |
| --- | --- |
| Keep your current DuckStation setup | Open a copy of your memory card with **Link card** or use **Arts**. The cheats stay in DuckStation. |
| Test live party and enemy health | Run your USA CHD on the upper screen in a recent Android RetroArch nightly with **SwanStation**. Tap **Go live** below. |
| Adjust rendering load and upscaling | Start at **Visuals → Balanced**. Export game options for SwanStation or use the displayed values as a DuckStation setup guide. |

The preview does not include an emulator, game image, game assets or BIOS. DuckStation save states and cheat files do not follow you into RetroArch. Leave the original memory card alone. Try a fresh game first.

## Test the live connection

1. Get [RetroArch for Android 64-bit](https://buildbot.libretro.com/nightly/android/RetroArch_aarch64.apk) from [Libretro's nightly builds](https://buildbot.libretro.com/nightly/android/). In **Load Core → Download a Core**, select **Sony – PlayStation (SwanStation)**. Use your own matching PS1 BIOS in RetroArch's system directory.
2. Load your own USA **SCUS-94254** CHD. Include `Legaia` or `SCUS-94254` in the filename. The preview checks the reported system and title, then sanity-checks fields. This cannot prove disc identity. Confirm the serial yourself.
3. **Disconnect Wi-Fi and Ethernet for the first test.** In RetroArch, enable **Settings → Network → Network Commands** with port `55355`. If needed, enable advanced settings under User Interface. Save the configuration and restart RetroArch.
4. Load the game and walk into a field or town with a controllable party. Tap **Go live → Connect** in Mistfall. The title screen, menus and transitions may show a waiting message. Make sure the field level, HP, MP and gold agree. Enter a battle. Look for a change to **Battle status** and separate foe HP bars. After the battle, check the return to field stats.
5. If RetroArch pauses when you touch the second screen, check its **Pause Content When Not Active** setting. If you see **No reply**, verify the game is running, port 55355, and the Network Commands setting. **The core did not return game stats** can mean an older frontend lacks system RAM fallback. Test the current nightly. Avoid cycling DuckStation builds to troubleshoot this.
6. Tap **Disconnect** to stop reads. **Disable Network Commands, save the configuration and quit RetroArch before reconnecting to the network.** Disconnecting Mistfall alone does not close RetroArch's listener.

### Keeping the link local

RetroArch's command interface can accept changes from other devices on the same network if left unrestricted. For regular use with networking on, use a build that supports [binding the command listener to loopback](https://github.com/libretro/RetroArch/blob/master/command.c). With RetroArch closed and a backup of its configuration, set these entries in the active `retroarch.cfg`. Verify the startup log lists `127.0.0.1` for NetCMD. If you cannot verify the binding, stick to the offline test.

```ini
network_cmd_bind_address = "127.0.0.1"
network_cmd_port = "55355"
network_cmd_enable = "true"
```

Mistfall's Android Internet permission is required for local UDP. The client sends only `GET_STATUS` and `READ_CORE_MEMORY` to `127.0.0.1:55355` after Connect. No remote server, account, memory writes, or rooting is needed. The WebView cannot load network content. Stats update only while Party or Arts is visible. Multiple reads take place across frames, so a fast hit can briefly differ from the game. The preview discards samples across detected mode changes.

## Graphics and performance

| Preset | Internal scale | PGXP geometry and texture correction | When to try it |
| --- | --- | --- | --- |
| Performance | 2× | Off | Lower rendering cost or troubleshoot artifacts |
| Balanced | 3× | On | First Thor test |
| Clarity | 5× | On | More detailed edges if Balanced runs at full speed |

These are proposed settings. No preset guarantees higher frame rates. All use hardware Auto, the CPU recompiler, stock 100% CPU clock, true color, no MSAA and no widescreen hack. Upscaling improves polygon edges. It cannot reconstruct detail in original textures or video.

1. Start the game in SwanStation once. If you already use per-game options, back up that file. Close the game.
2. In Mistfall, choose **Visuals → Save preset**. Match the CHD's exact base name. For `Legend of Legaia (USA).chd` use `Legend of Legaia (USA).opt`.
3. In the Android picker, save into the **SwanStation** subfolder of RetroArch's configuration directory. Look up the directory under **Settings → Directory → Config**. You can also save to Downloads and move the file. A `(1)` suffix or an extra `.txt` extension prevents matching.
4. Reopen the game, verify the scale in **Quick Menu → Core Options** and compare the same battle and field. Check for uneven audio, slowdowns, broken effects and text alignment. Try Performance if needed. Undo by closing the game and removing the per-game file or restoring your backup.

## DuckStation memory card fallback

Save normally at a save point. Select a 128 KiB raw PS1 card (.mcd) in **Party → Link card**. Use an exported copy if Android hides the original. There is no need to move the memory-card folder. Only that selected document is requested for reading. A copied card reflects the time it was exported. The APK checks the linked document about every 12 seconds while Party is visible and live mode is off. **Unlink** releases the saved grant. Browser editions open a file once.

The default selects the valid US save with the most playtime. A PS1 directory lacks per-slot timestamps. You can choose another block in the list. Displayed names and locations fall back to plain labels when the encoding is unrecognized.

## Evidence and test limits

- [RetroArch commands](https://docs.libretro.com/development/retroarch/network-control-interface/), [SwanStation system RAM](https://github.com/libretro/swanstation/blob/main/src/libretro/libretro_host_interface.c), [rendering options](https://github.com/libretro/swanstation/blob/main/src/libretro/libretro_core_options.h) and [game option filenames](https://docs.libretro.com/guides/overrides/).
- Community documentation for [US memory layout](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/reference/memory-map.md), [mode and seat globals](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/reference/memory-map/gp-globals.md), [battle actors](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle.md), [Arts gauge](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/arts-command-gauge.md) and [card format](https://github.com/AndrewAltimit/legend-of-legaia-re/tree/main/crates/save/src/card).
- The Android APK was compiled against API 34 and verified for package, signer, resources and alignment. The UI was checked in desktop Chromium with a simulated Android bridge. Synthetic cards exercise the parser. A Linux RetroArch 1.22.2 nightly (29f3a84) served synthetic field and battle records through its actual command interface to the Java reader. The test core reports the expected core name and exposes mock RAM. It does not run a game. No real card, retail disc, running Android emulator session or physical Thor was available.
- Repeat the RetroArch smoke test using `android/tests/party_fixture.c` and the public libretro header. Build as a shared libretro core, create nonempty placeholder files `Legaia-Field.fixture`, `Legaia-Battle.fixture` and `Other.fixture`, then run each in desktop RetroArch configured for local-only commands. Compile `LiveLinkProbe.java` with `LiveParty.java` and run `com.mistfall.legaia.LiveLinkProbe` with the respective filename minus extension. The checks cover field stats, changed party order, battle-specific gauges, two enemy HP readings and rejection of unrelated content.
