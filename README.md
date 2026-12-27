# Mistfall for Legend of Legaia

[Download the Android APK](https://github.com/whostolemymfname/legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) · [First launch](PLAY.md) · [Testing](TESTING.md) · [Build](android/README.md) · [Artist brief](ARTWORK.md)

Open one app on the Thor's top screen. Choose your own US **SCUS-94254** CHD once, optionally import a copy of a DuckStation memory card, then tap **Play**. SwanStation runs inside Mistfall. The companion follows the game on the lower screen, with a swipe menu on one screen.

**0.5.0-alpha.8.2** installs as **Mistfall**. The Android build targets ARM64. Its default is 3× Balanced with original game rules. Back up your card before testing. Use **Settings → Aspect ratio** for original 4:3, experimental 16:9 or Fill. The same panel lets you change 3D resolution and filtering during a game. Tap the number beside **≫** for live speeds through 10×. Click the left stick (**L3**) to toggle the last fast speed. Use **Settings → Controller mapping** to change the shortcut and game buttons before or during play. The floating Menu/Pause button starts hidden. [Tests and Thor checklist](TESTING.md).

Fast Boot skips the BIOS intro by default. For a sharper image, try **Visuals → 5× Clarity**, **Sharp** textures and **Crisp** output. The companion reports the active resolution. Settings now persist between launches. The optional [RetroAchievements integration](PLAY.md#retroachievements) uses Android Internet permission. Local play works offline.

**Alpha 8.2** shows the device battery beside Party and Arts during play. A gold bolt means the device is charging. No new permissions are needed.

This release also fixes the first PNG in [HD report ZIPs](PLAY.md#export-one-hd-report). Revisit your [Rim Elm test scene](PLAY.md#rim-elm-pilot), then choose **Settings → HD textures → Export HD report** during play. One ZIP contains original and 2× previews for every saved gallery page, selection and pack details, renderer measurements and per-page match counts. The app only writes the file where you choose.

Graphics options include live **Original 1× / Enhanced** comparison, optional Edge AA, JINC2, adjustable PGXP geometry and movie color smoothing. The APK also supports [HD texture packs and local scanning](PLAY.md#hd-textures). No Legaia texture pack is bundled. For a first test, enable **Visuals → HD textures → Scan on next Play**. Start the game and load a save in Rim Elm. Open **Settings → HD textures → Stop scan**. Choose **Export CSV**, or **Export activity** if the game drew graphics without uploading new texture IDs.

The [new artwork](ARTWORK.md) includes a skippable Mistfall crest, a battle scene for Play and the Genesis Tree on the companion. Open **Settings → Sample party** for a preview without loading a disc. Tap **Play** in the sample toolbar to leave the preview.

## Updating Mistfall

One Android app supports both display setups. The globe with gold lettering opens **Mistfall**. Use **Update** on the home screen to install over Mistfall Play without clearing its card or gallery. The [archived Alpha 8 editions](archive/README.md) preserve the last standalone HTML files and Mistfall Play APK. Older [DuckStation](https://github.com/whostolemymfname/legaia-patcher/tree/main) and [companion preview](https://github.com/whostolemymfname/legaia-patcher/tree/companion-preview) branches have separate histories.

## Patches

| Setting | Choices and behavior |
| --- | --- |
| Battle EXP | Original, Restored, Boosted or Reduced. The base pool pays roughly 75%, 100%, 125% or 50% before party distribution. |
| Battle gold | Restored removes the second US reduction. This roughly doubles a normal payout. |
| Random encounters | Fewer divides the step rate by four. More multiplies it by four. Off skips random rolls. Scripted battles use a different path. |
| Spirit AP | Experimental. Set the base gain to 16, 48, 64 or 100. Retail is 32. Uses A0 comparisons for the battle overlay. |
| Save anywhere | Select + Cross. Use only in ordinary walkable areas. Saving inside an event can trap a save. |
| Gold, casino coins and fishing points | Set a fixed amount while enabled. Turn off after it takes effect. Fixed gold conflicts with changing battle gold. |

**Original** clears the selection. Choosing **Play original** from the confirmation skips patches for one session. Progress and rewards already recorded in a save remain on the card.

The example battle uses 1,200 base EXP, three eligible characters and 400 gold before the last US cut. It illustrates the settings, without reading your save.

## Profiles and custom mods

- **Profiles** stores named sets in the app when local storage is available. Export a JSON copy to transfer or preserve them. Importing a single profile replaces the current set and leaves custom mods disabled for review.
- **Mods** accepts named, plain-text GameShark entries in the simple EndFrame subset. Use a bracketed name or a # title, then one code per line. Supported writes are 30, 80 and 90. Supported single-line comparisons are E0, D0 and A0. Multi-line extensions, button macros and assembly are outside this importer.
- Only use codes you trust for this serial. Mistfall checks the format, alignment, memory bounds and overlapping writes between selected entries. It cannot check game logic or see the emulator’s active cheats.
- A preset turns imported mods off without deleting them. Mistfall automatically remembers your choices.

## Companion

[Party and Arts](COMPANION.md) use read-only snapshots from the embedded core. The guide includes 60 inputs across normal, Hyper, Super and Miracle Arts. Moves may have unlock requirements.

## Development

See [Android build and signing](android/README.md) for the APK. Version and update branch live in `version.json`. For a release, update the version and code in both the Android manifest and `version.json`, update the changelog, then build the signed APK. Commit the resulting `version.json` and `dist/Mistfall.apk` with the source in one change so the download matches the published checksum. To bundle the internal WebView, run the tests and rebuild the starter files from the project root, use Python 3.9+ and Node 18+.

```sh
python3 build.py
node test.cjs
node card-test.cjs
node interaction-test.cjs
node starters.cjs
```

- `engine.js` holds the settings, guarded writes, parser, conflict checks and generators.
- `index.html`, `style.css`, `app.js`, `landscape.js` and `guide-data.js` form the UI. The generated `android/build/ui/Mistfall.html` goes inside the APK.
- `test.cjs` checks all 20,480 combinations of built-in settings, including conflicts, two export formats, synthetic memory checks and profile validation.
- `interaction-test.cjs` exercises the bundled UI handlers with test doubles. See [device checks](TESTING.md) for what still needs hands-on verification.

## Sources

- [DuckStation format](https://github.com/duckstation/chtdb/blob/master/cheat-format.md), [US Legaia entries](https://github.com/duckstation/chtdb/blob/master/cheats/SCUS-94254.cht), [import implementation](https://github.com/stenzek/duckstation/blob/master/src/core/cheats.cpp) and [Android import walkthrough for older builds](https://silentsblog.com/setup-instructions/ps1/).
- [CrazyMLC and community contributors](https://www.reddit.com/r/LegendofLegaia/comments/16ltv76/) for US reward locations and adjustments.
- [AndrewAltimit and contributors](https://github.com/AndrewAltimit/legend-of-legaia-re) for the [battle formulas](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle-formulas.md), [encounter setting](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/formats/encounter.md), [Spirit AP sites](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/crates/patcher/src/spirit_ap.rs) and [Arts data](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/data/gamedata/arts.toml). The project provides these under [the Unlicense](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/LICENSE).

Independent community project. See [emulator source, licensing and credits](PLAY.md#source-and-credits).
