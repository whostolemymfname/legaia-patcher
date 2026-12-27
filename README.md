# Mistfall for Legend of Legaia

**Mistfall runs the US PlayStation release of Legend of Legaia on ARM64 Android with SwanStation built in.** One APK handles the game, patches and live companion. On the AYN Thor, play on the upper screen and check Party and Arts below. On a single screen, swipe across the game to open the companion.

[Download Mistfall.apk](https://github.com/whostolemymfname/mistfall-legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) · [Setup and controls](PLAY.md) · [Release notes](CHANGELOG.md) · [Build from source](android/README.md)

## Start playing

1. Install **Mistfall** and open it on the Thor’s top screen. Both [SwanStation](https://github.com/libretro/swanstation/tree/da9ec3dfb4a286a55344b85914b94a56d5b501dd) and OpenBIOS are included.
2. Tap **Choose CHD** and select your own **SCUS-94254 (USA)** disc image. Mistfall keeps a private copy. The game is not included.
3. To continue an existing save, use **Import card** before starting a new game. See [memory card setup](PLAY.md#first-launch).
4. Tap **Play** for the original rules at 3× Balanced. To change the rules, choose **Patches → Back to Play → Play**, then review the selection. Mistfall applies enabled patches at launch. Your original CHD stays intact.

**Updating after the repository rename?** Back up your card, quit the game and install [Mistfall.apk](https://github.com/whostolemymfname/mistfall-legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) over your current Mistfall player. Keep it installed to preserve saves and your texture gallery. Older updaters still request the old address. Starting with Alpha 10, use **Update → Download update → Install update** from home.

## Try Rim Elm 4× in Alpha 10

1. Open **Visuals → HD textures**. If **Rim Elm 4×** shows matches, tap **Compare** and drag across the image. Switch between a detail and the full texture page. If you have no matches, [capture a scene outside a house](PLAY.md#rim-elm-pilot).
2. Choose Ground, Buildings, Foliage and Stone, then **Build 4×**. Confirm replacement of your current pack. Mistfall uses the saved pages and their palettes locally, leaving the disc image alone.
3. Try **5× Clarity** with **Sharp** textures. Walk past the same patch of grass or wooden wall. In **Settings → HD textures**, switch **Off / On** to compare without changing resolution. On a single screen, swipe across the game first.

The [Rim Elm pack](PLAY.md#rim-elm-4x) supports 24 specific page and palette combinations. The number in your scene can vary. Each matched 256 × 256 page becomes 1024 × 1024. The art adds grass blades, gravel, wood grain and stone detail. Other areas still use the original graphics unless they share those pages.

## Tune the screen filter

Open **Visuals** or the companion’s **Settings**. Pick **5× Clarity**, **Sharp** textures, **Fixed 5×** and the **Smart** screen filter. In Rim Elm, walk past a fence or roof and switch between **Crisp** and **Smart**. Keep the same resolution for both. Try **Sharpen → Mild** if you prefer more contrast on fine details.

| Control | What it does |
| --- | --- |
| Smart | Scales width and height separately. This helps when the game frame is narrower and taller than the display. |
| Adaptive | Can lower the GPU scale during sustained slowdowns and work back toward your selected scale. Fixed is the default. |
| Dim lower screen | Optionally darkens the Thor companion after one minute without touch. Tap to wake it. |
| HD textures | [Capture and compare local textures](PLAY.md#rim-elm-pilot), build the Rim Elm 4× pack, select pages manually at 2× or import your own artwork. No game texture pack is included. |
| Export HD report | During play, saves previews, measured resolution, active filters, replacement counts and frame timings to [one ZIP](PLAY.md#export-one-hd-report). |

## Controls and companion

- Click **L3** to toggle fast-forward. Tap the number beside **≫** for speeds up to 10×. **Settings → Controller mapping** lets you reassign the buttons.
- [Party and Arts](COMPANION.md) display live party stats, enemy health during supported battles, the device battery and 60 Arts inputs. Open **Settings → Sample party** to preview the layout without a disc.
- Play offline or sign in for optional [RetroAchievements Softcore](PLAY.md#retroachievements) on an unpatched session. Hardcore is unavailable.
- See the [Thor test checklist](TESTING.md) and [artwork guide](ARTWORK.md).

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
- Only use codes you trust for this serial. Mistfall checks the format, alignment, memory bounds and overlapping writes between selected entries. These checks cannot predict the effect of a code during every game event.
- A preset turns imported mods off without deleting them. Mistfall automatically remembers your choices.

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

- [SwanStation, OpenBIOS, rcheevos and source notices](PLAY.md#source-and-credits).
- [Memoria](https://github.com/Albeoris/Memoria) inspired Mistfall’s configurable patches. The [original patch manager documentation](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/8054f8be8e2af4987042b6cc6b97aabac30da961/README.md#sources) preserves historical cheat format references.
- [CrazyMLC and community contributors](https://www.reddit.com/r/LegendofLegaia/comments/16ltv76/) for US reward locations and adjustments.
- [AndrewAltimit and contributors](https://github.com/AndrewAltimit/legend-of-legaia-re) for the [battle formulas](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle-formulas.md), [encounter setting](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/formats/encounter.md), [Spirit AP sites](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/crates/patcher/src/spirit_ap.rs) and [Arts data](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/data/gamedata/arts.toml). The project provides these under [the Unlicense](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/LICENSE).

Independent community project. The [archived editions](archive/README.md) preserve earlier releases.
