# Mistfall for Legend of Legaia

An offline DuckStation patch manager and touch-friendly Arts guide for **SCUS-94254, USA**. Designed for the AYN Thor. Your existing CHD stays in DuckStation. Mistfall never needs a copy.

This first version takes the optional settings and mod management idea from [Memoria](https://github.com/Albeoris/Memoria). It generates GameShark codes that DuckStation applies at runtime. It does not replace the PS1 engine, modify the CHD, change graphics or install itself into the emulator.

## Downloads

| Edition | Open the standalone app |
| --- | --- |
| **Thor** | [Download Mistfall for the AYN Thor](https://github.com/whostolemymfname/legaia-patcher/blob/main/dist/Mistfall-Thor.html?raw=true) · Quick lower-screen Arts view |
| **Solo** | [Download the single-screen edition](https://github.com/whostolemymfname/legaia-patcher/blob/main/dist/Mistfall-Solo.html?raw=true) · Compact controls, quick return to settings and a favorites filter |

Both editions export identical codes for identical choices. Only one is needed. The HTML file is the complete editor. No server, APK or PC installer is required.

## First run on the Thor

1. Verify the serial in DuckStation. Back up your memory card. Use a separate save slot for testing.
2. Download [Mistfall-Thor.html](dist/Mistfall-Thor.html) using GitHub’s **Download raw file** button, then open it locally in a browser with JavaScript enabled. A GitHub code view or a file manager preview will not run it. You can also open the file on a PC and send only your exported codes to the Thor.
3. Try **Restored** first. This leaves encounter pacing, AP and balances alone. Choose **Review & export**, then **Download .cht**. You can skip the editor and use [the ready-made Restored file](dist/Mistfall-Restored.cht).
4. In DuckStation, open the game’s **Cheats** or **Patch Codes** menu. Look for **Import** under the menu or **Add**. Import the file, then enable cheats and tick the two Mistfall entries. Names and available imports vary across Android builds.
5. If your version takes text, choose **Text** in the export window or open [the fallback text](dist/Mistfall-Restored.txt). Paste the entire block, including each # heading, into **Import Codes**. You can also export a single entry. If neither format imports, record your app version and the exact error.
6. Shut the game down fully and boot the CHD. Load a regular in-game save. Avoid automatic resume and old save states when testing or switching profiles.

Only import one format for a given set. Disable older versions and any overlapping database cheats first. Hardcore achievements may prevent these codes from running.

## Updating or switching editions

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

**Original** clears the choices in the editor. It cannot disable anything already in DuckStation. To undo a patch, disable it there and cold boot. EXP, balances and progress already saved on a memory card persist. Restore the backup if needed.

The example battle uses 1,200 base EXP, three eligible characters and 400 gold before the last US cut. It illustrates the settings, without reading your save.

## Profiles and custom mods

- **Profiles** stores named sets in the current browser when local storage is available. Export a JSON copy to transfer or preserve them. Importing JSON replaces the current set and leaves custom mods disabled for review.
- **Mods** accepts named, plain-text GameShark entries in the simple EndFrame subset. Use a bracketed name or a # title, then one code per line. Supported writes are 30, 80 and 90. Supported single-line comparisons are E0, D0 and A0. Multi-line extensions, button macros and assembly are outside this importer.
- Only use codes you trust for this serial. Mistfall checks the format, alignment, memory bounds and overlapping writes between selected entries. It cannot check game logic or see the emulator’s active cheats.
- A preset turns imported mods off without deleting them. Main selection changes are temporary until you save or export.

## Second screen

Open **Arts guide** on the lower screen and tap **Focus** or use **Lower screen** from Patches. Select Vahn, Noa or Gala, then tap the first directions of a move. Star favorites to move them to the top. The guide includes 60 inputs across normal, Hyper, Super and Miracle Arts. Some moves have unlock requirements. You control app placement through the Thor. There is no live connection to the emulator.

## Development

The editor itself has no dependencies. Version and update branch live in `version.json`. For a release, update the version and changelog, then commit the regenerated files under `dist` together with the source. To regenerate the two standalone HTML files, run the tests and rebuild both starter files from the project root, use Python 3.9+ and Node 18+.

```sh
python3 build.py
node test.cjs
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
