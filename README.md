# Mistfall for Legend of Legaia

**Mistfall runs the US PlayStation release of Legend of Legaia on ARM64 Android with SwanStation built in.** One APK handles the game, patches and live companion. On the AYN Thor, play on the upper screen and check Party and Arts below. On a single screen, swipe across the game to open the companion.

[Download Mistfall.apk](https://github.com/whostolemymfname/mistfall-legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) · [Setup and controls](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md) · [Release notes](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/CHANGELOG.md) · [Build from source](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/android/README.md)

## Start playing

1. Install **Mistfall** and open it on the Thor’s top screen. Both [SwanStation](https://github.com/libretro/swanstation/tree/da9ec3dfb4a286a55344b85914b94a56d5b501dd) and OpenBIOS are included.
2. Tap **Choose CHD** and select your own **SCUS-94254 (USA)** disc image. Mistfall keeps a private copy. The game is not included.
3. To continue an existing save, use **Import card** before starting a new game. See [memory card setup](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md#first-launch).
4. Tap **Play** for the original rules at 3× Balanced. To change the rules, choose **Patches → Back to Play → Play**, then review the selection. Mistfall applies enabled patches at launch. Your original CHD stays intact.

**Updating after the repository rename?** Back up your card, quit the game and install [Mistfall.apk](https://github.com/whostolemymfname/mistfall-legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) over your current Mistfall player. Keep it installed to preserve saves and your texture gallery. Older updaters still request the old address. Starting with Alpha 10, use **Update → Download update → Install update** from home.

## Try Rim Elm 4× in Alpha 10

1. Open **Visuals → HD textures**. If **Rim Elm 4×** shows matches, tap **Compare** and drag across the image. Switch between a detail and the full texture page. If you have no matches, [capture a scene outside a house](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md#rim-elm-pilot).
2. Choose Ground, Buildings, Foliage and Stone, then **Build 4×**. Confirm replacement of your current pack. Mistfall uses the saved pages and their palettes locally, leaving the disc image alone.
3. Try **5× Clarity** with **Sharp** textures. Walk past the same patch of grass or wooden wall. In **Settings → HD textures**, switch **Off / On** to compare without changing resolution. On a single screen, swipe across the game first.

The [Rim Elm pack](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md#rim-elm-4x) supports 24 specific page and palette combinations. The number in your scene can vary. Each matched 256 × 256 page becomes 1024 × 1024. The art adds grass blades, gravel, wood grain and stone detail. Other areas still use the original graphics unless they share those pages.

## Tune the screen filter

Open **Visuals** or the companion’s **Settings**. Pick **5× Clarity**, **Sharp** textures, **Fixed 5×** and the **Smart** screen filter. In Rim Elm, walk past a fence or roof and switch between **Crisp** and **Smart**. Keep the same resolution for both. Try **Sharpen → Mild** if you prefer more contrast on fine details.

| Control | What it does |
| --- | --- |
| Smart | Scales width and height separately. This helps when the game frame is narrower and taller than the display. |
| Adaptive | Can lower the GPU scale during sustained slowdowns and work back toward your selected scale. Fixed is the default. |
| Dim lower screen | Optionally darkens the Thor companion after one minute without touch. Tap to wake it. |
| HD textures | [Capture and compare local textures](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md#rim-elm-pilot), build the Rim Elm 4× pack, select pages manually at 2× or import your own artwork. No game texture pack is included. |
| Export HD report | During play, saves previews, measured resolution, active filters, replacement counts and frame timings to [one ZIP](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md#export-one-hd-report). |

## Controls and companion

- Click **L3** to toggle fast-forward. Tap the number beside **≫** for speeds up to 10×. **Settings → Controller mapping** lets you reassign the buttons.
- [Party and Arts](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/COMPANION.md) display live party stats, enemy health during supported battles, the device battery and 60 Arts inputs. Open **Settings → Sample party** to preview the layout without a disc.
- Play offline or sign in for optional [RetroAchievements Softcore](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md#retroachievements) on an unpatched session. Hardcore is unavailable.
- See the [Thor test checklist](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/TESTING.md) and [artwork guide](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/ARTWORK.md).

## Current source and older versions

Use the [thor-native branch](https://github.com/whostolemymfname/mistfall-legaia-patcher/tree/thor-native) for the current **Mistfall** app, [patch settings](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/README.md#patches), [source credits](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/README.md#sources) and [license notices](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/android/native/ThirdParty.txt). The in-app updater also uses that branch.

The other files on `main` belong to the retired 0.3 patch manager. Its [original instructions](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/8054f8be8e2af4987042b6cc6b97aabac30da961/README.md) and [later archived builds](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/archive/README.md) remain available for reference.

Independent community project.
