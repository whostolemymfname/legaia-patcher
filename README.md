# Mistfall Preview for Legend of Legaia

[Download Mistfall Preview](https://github.com/whostolemymfname/legaia-patcher/raw/refs/heads/companion-preview/dist/Mistfall.apk) · [Thor setup and test guide](COMPANION.md) · [Stable v0.3](https://github.com/whostolemymfname/legaia-patcher/tree/main)

**0.4 preview 1** installs separately. Open **Party → Try sample** to explore the lower screen. Swipe between Party, Arts and Visuals. Try graphics presets from 2× to 5×. The experimental live link targets the current Android RetroArch nightly and SwanStation. Read the [local connection instructions](COMPANION.md#test-the-live-connection) before enabling Network Commands.

For **SCUS-94254, USA** on DuckStation, use saved-party mode with a copy of a memory card, the Arts guide or the patch editor. Keep the preview disconnected from your stable Cheats folder while testing. Your CHD stays in your emulator.

Mistfall takes the optional settings and mod management idea from [Memoria](https://github.com/Albeoris/Memoria). It generates GameShark codes that DuckStation applies at runtime. The Android app can write the active profile straight to a linked DuckStation Beta Cheats folder. Manual export remains available.

## Downloads

| Edition | Open the standalone app |
| --- | --- |
| **Thor app** | [Download Mistfall.apk](https://github.com/whostolemymfname/legaia-patcher/raw/refs/heads/companion-preview/dist/Mistfall.apk) · Separate Android preview with live link |
| **Thor browser** | [Download Mistfall-Thor.html](https://github.com/whostolemymfname/legaia-patcher/raw/refs/heads/companion-preview/dist/Mistfall-Thor.html) · Quick lower-screen Arts view |
| **Solo** | [Download the single-screen edition](https://github.com/whostolemymfname/legaia-patcher/raw/refs/heads/companion-preview/dist/Mistfall-Solo.html) · Compact controls, quick return to settings and a favorites filter |

All three export the same codes for identical choices. The APK includes the Thor editor. The live reader uses a local connection on the same device. The browser editions support the save reader, Arts and graphics export. Links open in an external browser. The two HTML files work independently in a modern browser.

## Install the Thor app

1. On your Thor, sign in to GitHub in your browser and tap **Download Mistfall.apk** above. If GitHub opens a preview, choose **Download raw file**.
2. Open the APK from Downloads. If Android asks, allow installs from that browser or file manager, tap **Install**, then turn that allowance back off. You can now open **Mistfall Preview** from your apps or drag its icon to the home screen.
3. Already using v0.1? Your existing DuckStation codes keep working. To bring over your editor settings, tap **Updates → Back up** in the old browser file. Open the app, tap **Updates → Restore**, and choose that JSON file. Review the prompt before replacing your settings.
4. To use both screens, place Mistfall on the lower screen using the Thor's app controls, then tap **Lower screen**. DuckStation stays separate on the top screen.

**App updates** are manual. In the preview use **Patches → Updates → Get latest Preview APK**, open the new APK and tap **Update**. Leave the existing installation in place to keep your presets and favorites. The button always opens the latest build on GitHub. Check **Version history** to see what's changed. Mistfall never stores a GitHub password.

## Link DuckStation Beta on the Thor

This is the first device-test release of folder linking. Use the [official Android beta](https://downloads.duckstation.org/android-testing/) with configurable folder locations. If your build lacks **Folders → Cheats**, use the manual steps below.

1. Check **SCUS-94254** in DuckStation. Save at a regular save point, close the game and back up DuckStation with **Transfer Data**. Folder changes in the beta are experimental.
2. In DuckStation’s main **Settings → Folders → Cheats → Choose New Location**, create a local folder like **Documents / Legaia Cheats**. Use **Copy Files** if prompted to preserve the originals. This folder serves all your games. Leave Patches, saves and game folders alone.
3. In the Mistfall app, open **Patches → Link DuckStation Beta → Choose Cheats folder**. Grant access to the same folder. Linking by itself writes nothing. Mistfall cannot tell whether DuckStation is looking in the folder you picked.
4. Choose **Restored → Apply & launch**. Mistfall writes one file, reads it back and opens DuckStation. Select Legaia yourself. For a dual-screen setup, use **Manage → Apply only** if you prefer to open DuckStation on the other screen.
5. In Legaia’s **Cheats**, disable old Mistfall imports and overlapping entries. Enable cheats and select **Mistfall → Active profile** once. Fully shut down the game and boot from your CHD. Load a normal memory-card save. Avoid resume states.

For later changes, close the game, change your choices and tap **Apply & launch**. The entry keeps the same name across profiles. Check that it remains ticked on your build. If the entry is missing, verify both folder choices, the serial, and that the running game was fully closed. Try manual export only with the linked entry disabled.

**To turn it off**, tap **Manage → Turn off Mistfall** and cold boot. This clears the codes in `SCUS-94254-Mistfall.cht`, leaving only a comment. Original or Reset changes the editor until you confirm Turn off. Disable any older imports separately. Switching folders or tapping **Unlink** leaves existing codes in place. Saved progress and balances already written to a memory card remain unchanged.

**File protection** is limited to the linked file. Mistfall leaves the standard `SCUS-94254.cht` alone. It refuses to overwrite an unfamiliar or externally edited file. If you get that warning, preserve a private backup of the named file outside the Cheats folder before moving it out of the way. Avoid editing that file in another app while applying changes.

## Manual export on the Thor or in a browser

1. Verify the serial in DuckStation. Back up your memory card. Use a separate save slot for testing.
2. Launch Mistfall. Try **Restored** first. This leaves encounter pacing, AP and balances alone.
3. Tap **Save .cht**, pick Downloads and tap Save. Use **Review** or **Export** if linked to preview codes or select individual entries. Combinations with extra options, custom codes or experimental Spirit settings always go through review. In the browser editions use **Review & export → Download .cht**. You can also use [the ready-made Restored file](dist/Mistfall-Restored.cht).
4. In DuckStation, open the game’s **Cheats** or **Patch Codes** menu. Look for **Import** under the menu or **Add**. Import the file, then enable cheats and tick the two Mistfall entries. Names and available imports vary across Android builds.
5. If your version takes text, choose **Text** in the export window or open [the fallback text](dist/Mistfall-Restored.txt). Paste the entire block, including each # heading, into **Import Codes**. You can also export a single entry. If neither format imports, record your app version and the exact error.
6. Shut the game down fully and boot the CHD. Load a regular in-game save. Avoid automatic resume and old save states when testing or switching profiles.

Only import one format for a given set. Disable older versions and any overlapping database cheats first. Hardcore achievements may prevent these codes from running.

## Updating browser editions or switching devices

1. Tap **Updates → Back up** in your current editor. This downloads your current selection, imported mods, named profiles and starred Arts as one JSON file. Keep it private.
2. Choose **Get latest Thor** or **Get latest Solo**. This opens the corresponding stable file on GitHub in your browser. A private repository requires GitHub sign-in. See [the version history](CHANGELOG.md) to compare releases. The app does not poll for updates or store GitHub credentials.
3. Open the newly downloaded HTML, tap **Updates → Restore** and select your backup. Review the prompt before replacing settings. Only restore backups you trust. If a file manager previews the file as text, use Open with and select a browser.
4. Your existing DuckStation entries stay in place. If you change a setting or a release updates a code, disable the old entries and import the new export.

## Patches

| Setting | Choices and behavior |
| --- | --- |
| Battle EXP | Original, Restored, Boosted or Reduced. The base pool pays roughly 75%, 100%, 125% or 50% before party distribution. |
| Battle gold | Restored removes the second US reduction. This roughly doubles a normal payout. |
| Random encounters | Fewer divides the step rate by four. More multiplies it by four. Off skips random rolls. Scripted battles use a different path. |
| Spirit AP | Experimental. Set the base gain to 16, 48, 64 or 100. Retail is 32. Requires DuckStation A0 comparisons for the battle overlay. |
| Save anywhere | Select + Cross. Use only in ordinary walkable areas. Saving inside an event can trap a save. |
| Gold, casino coins and fishing points | Set a fixed amount while enabled. Turn off after it takes effect. Fixed gold conflicts with changing battle gold. |

**Original** clears the choices in the editor. Confirm **Turn off Mistfall** to clear the managed file. To undo a manual import, disable it in DuckStation and cold boot. EXP, balances and progress already saved on a memory card persist. Restore the backup if needed.

The example battle uses 1,200 base EXP, three eligible characters and 400 gold before the last US cut. It illustrates the settings, without reading your save.

## Profiles and custom mods

- **Profiles** stores named sets in the current app or browser when local storage is available. Export a JSON copy to transfer or preserve them. Importing a single profile replaces the current set and leaves custom mods disabled for review.
- **Mods** accepts named, plain-text GameShark entries in the simple EndFrame subset. Use a bracketed name or a # title, then one code per line. Supported writes are 30, 80 and 90. Supported single-line comparisons are E0, D0 and A0. Multi-line extensions, button macros and assembly are outside this importer.
- Only use codes you trust for this serial. Mistfall checks the format, alignment, memory bounds and overlapping writes between selected entries. It cannot check game logic or see the emulator’s active cheats.
- A preset turns imported mods off without deleting them. Android automatically remembers current choices. In the browser save a profile or export before closing the file.

## Second screen

Open **Arts guide** on the lower screen and tap **Focus** or use **Lower screen** from Patches. Select Vahn, Noa or Gala, then tap the first directions of a move. Star favorites to move them to the top. The guide includes 60 inputs across normal, Hyper, Super and Miracle Arts. Some moves have unlock requirements. You control app placement through the Thor. For live stats, see the [RetroArch preview guide](COMPANION.md).

## Development

See [Android build and signing](android/README.md) for the APK. Version and update branch live in `version.json`. For a release, update the version and changelog, then commit the regenerated files under `dist` together with the source. To regenerate the two standalone HTML files, run the tests and rebuild both starter files from the project root, use Python 3.9+ and Node 18+.

```sh
python3 build.py
node test.cjs
node card-test.cjs
node interaction-test.cjs
node starters.cjs
```

- `engine.js` holds the settings, guarded writes, parser, conflict checks and generators.
- `index.html`, `style.css`, `app.js`, `landscape.js` and `guide-data.js` form the UI. Open the bundled file in `dist`, since the source template still has placeholders.
- `test.cjs` checks all 20,480 combinations of built-in settings, including conflicts, two export formats, synthetic memory checks and profile validation.
- `interaction-test.cjs` exercises the bundled UI handlers with test doubles. See [device checks](TESTING.md) for what still needs hands-on verification.

## Sources

- [DuckStation format](https://github.com/duckstation/chtdb/blob/master/cheat-format.md), [US Legaia entries](https://github.com/duckstation/chtdb/blob/master/cheats/SCUS-94254.cht), [import implementation](https://github.com/stenzek/duckstation/blob/master/src/core/cheats.cpp) and [Android import walkthrough for older builds](https://silentsblog.com/setup-instructions/ps1/).
- [CrazyMLC and community contributors](https://www.reddit.com/r/LegendofLegaia/comments/16ltv76/) for US reward locations and adjustments.
- [AndrewAltimit and contributors](https://github.com/AndrewAltimit/legend-of-legaia-re) for the [battle formulas](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle-formulas.md), [encounter setting](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/formats/encounter.md), [Spirit AP sites](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/crates/patcher/src/spirit_ap.rs) and [Arts data](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/data/gamedata/arts.toml). The project provides these under [the Unlicense](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/LICENSE).

Independent community project. No ROM, game assets, BIOS, emulator or third-party engine is distributed.
