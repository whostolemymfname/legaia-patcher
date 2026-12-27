# Mistfall for Legend of Legaia

**Mistfall runs the US PlayStation release of Legend of Legaia on ARM64 Android with SwanStation built in.** One APK handles the game, patches and live companion. On the AYN Thor, play on the upper screen and check Party and Arts below. On a single screen, swipe across the game to open the companion.

[Download Mistfall.apk](https://github.com/whostolemymfname/legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) · [Setup and controls](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/PLAY.md) · [Release notes](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/CHANGELOG.md) · [Build from source](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/android/README.md)

## Start playing

1. Install **Mistfall** and open it on the Thor’s top screen. Both [SwanStation](https://github.com/libretro/swanstation/tree/da9ec3dfb4a286a55344b85914b94a56d5b501dd) and OpenBIOS are included.
2. Tap **Choose CHD** and select your own **SCUS-94254 (USA)** disc image. Mistfall keeps a private copy. The game is not included.
3. To continue an existing save, use **Import card** before starting a new game. See [memory card setup](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/PLAY.md#first-launch).
4. Tap **Play** for the original rules at 3× Balanced. To change the rules, choose **Patches → Back to Play → Play**, then review the selection. Mistfall applies enabled patches at launch. Your original CHD stays intact.

Already using the built-in player? Back up your card, quit the game and choose **Update → Download update → Install update** on the home screen. Install over the current app to keep your saves and gallery.

## Try Smart scaling in Alpha 9

Open **Visuals** or the companion’s **Settings**. Pick **5× Clarity**, **Sharp** textures, **Fixed 5×** and the **Smart** screen filter. In Rim Elm, walk past a fence or roof and switch between **Crisp** and **Smart**. Keep the same resolution for both. Try **Sharpen → Mild** if you prefer more contrast on fine details.

| Control | What it does |
| --- | --- |
| Smart | Scales width and height separately. This helps when the game frame is narrower and taller than the display. |
| Adaptive | Can lower the GPU scale during sustained slowdowns and work back toward your selected scale. Fixed is the default. |
| Dim lower screen | Optionally darkens the Thor companion after one minute without touch. Tap to wake it. |
| HD textures | [Capture and compare local textures](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/PLAY.md#rim-elm-pilot), build a 2× pack or import your own artwork. No game texture pack is included. |
| Export HD report | During play, saves previews, measured resolution, active filters, replacement counts and frame timings to [one ZIP](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/PLAY.md#export-one-hd-report). |

## Controls and companion

- Click **L3** to toggle fast-forward. Tap the number beside **≫** for speeds up to 10×. **Settings → Controller mapping** lets you reassign the buttons.
- [Party and Arts](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/COMPANION.md) display live party stats, enemy health during supported battles, the device battery and 60 Arts inputs. Open **Settings → Sample party** to preview the layout without a disc.
- Play offline or sign in for optional [RetroAchievements Softcore](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/PLAY.md#retroachievements) on an unpatched session. Hardcore is unavailable.
- See the [Thor test checklist](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/TESTING.md) and [artwork guide](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/ARTWORK.md).

## Current source and older versions

Use the [thor-native branch](https://github.com/whostolemymfname/legaia-patcher/tree/thor-native) for the current **Mistfall** app, [patch settings](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/README.md#patches), [source credits](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/README.md#sources) and [license notices](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/android/native/ThirdParty.txt). The in-app updater also uses that branch.

The other files on `main` belong to the retired 0.3 patch manager. Its [original instructions](https://github.com/whostolemymfname/legaia-patcher/blob/8054f8be8e2af4987042b6cc6b97aabac30da961/README.md) and [later archived builds](https://github.com/whostolemymfname/legaia-patcher/blob/thor-native/archive/README.md) remain available for reference.

Independent community project.
