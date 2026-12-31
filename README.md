# Mistfall for Legend of Legaia

**Mistfall runs the US PlayStation release of Legend of Legaia on ARM64 Android with SwanStation built in.** One APK handles the game, patches and live companion. On the AYN Thor, play on the upper screen and check Party and Arts below. On a single screen, swipe across the game to open the companion.

[Download Mistfall.apk](https://github.com/whostolemymfname/mistfall-legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) · [Setup and controls](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md) · [Release notes](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/CHANGELOG.md) · [Build from source](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/android/README.md)

## Start playing

1. Install **Mistfall** and open it on the Thor’s top screen. Both [SwanStation](https://github.com/libretro/swanstation/tree/da9ec3dfb4a286a55344b85914b94a56d5b501dd) and OpenBIOS are included.
2. Tap **Choose CHD** and select your own **SCUS-94254 (USA)** disc image. Mistfall keeps a private copy. The game is not included.
3. To continue an existing save, use **Import card** before starting a new game. See [memory card setup](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md#first-launch).
4. Tap **Play** for the original rules at 3× Balanced. To change the rules, choose **Patches → Back to Play → Play**, then review the selection. Mistfall applies enabled patches at launch. Your original CHD stays intact.

**Updating from Alpha 10 through 14.11?** Back up your card and quit the game. From home, choose **Update → Download update → Install update**. From Alpha 9 or earlier, use the APK link above once because the repository moved. Install over the existing player to keep your saves and gallery.

## Alpha 15 · Combo Builder

Open **Settings → Preview battle → Combos** to try it without a save. In battle, choose **Party → Combos** on the lower screen with **Live Arts** enabled. Browse up to five suggestions for the current fighter. **Power** estimates attack strength, **Save AP** favors strength per AP, **Learn** looks for new Arts and **Longest** fits as many Arts as possible.

Read the arrows once from left to right. Vahn can link **Hyper Elbow → Power Punch** with **← → ← ← ↓**. The third arrow counts for both moves. With standard costs that takes five inputs and 36 AP. Mint arrows show what you entered and a gold border marks the next direction. Tap **Singles** to return to the usual list.

### Live portraits

Keep **Party** visible at normal speed against one enemy. At **Begin / Run**, tap the enemy to check for **Live model**. When the camera moves away, the companion plays the saved forward loop or shows a still. To check a jump, start **Battle report → Data only** before the fight and tap **Mark** as soon as you see it.

### Combat controls

The speed selector is larger, and the battery icon stays beside the percentage on small landscape screens. Under **Settings → Companion layout → Combat opacity**, choose **85%**, **92%** (default) or **100%**. The text and portraits stay sharp at each setting.

### Victory and the bestiary

Tap the battle timer for damage dealt and taken. Watch for a **New Art learned** alert, then check the arrows again on **Victory**. The recap shows EXP, gold, level changes and battle time. Missed it during fast-forward? Tap **Last win** on Party before the next battle.

![Victory preview with EXP, gold, a level-up and three new Arts](https://raw.githubusercontent.com/whostolemymfname/mistfall-legaia-patcher/thor-native/docs/victory-alpha14.jpg)

*Simulated battle on a 538 × 469 display. Open Settings → Preview battle → Victory to try it.*

**Settings → Bestiary** keeps a local record of the enemies you’ve seen, their maximum HP and your wins across saves. Preview battles never count.

## Live Arts and enemy portraits

Keep **Party** open on the lower screen. **Live Arts** shows moves that fit the current fighter’s AP and attack bar. Use Spirit, then check the extra space on the next turn. Enter a direction to narrow the list. Enemy HP stays in view as you scroll. Tap **All Arts** to browse freely.

Look for **✓ Learned** or **Unlearned** alongside the arrows. A new regular Art can still fit the bar. Open **All Arts** to check how many of that hero’s 15 tracked Arts you know. Super Arts have no badge.

Tap the picture in enemy details to zoom. **Idle loop** shows the saved duration when a loop is available. Short turns and groups can show a still, an illustration or a generic icon. To disable live motion and replay, choose **Settings → Companion layout → Enemy portraits → Still**.

![Vahn beside the move list with a Learned badge for Hyper Elbow](https://raw.githubusercontent.com/whostolemymfname/mistfall-legaia-patcher/thor-native/docs/companion-solo.jpg)

*Simulated 538 × 469 landscape view with the Gimard illustration. Choose Settings → Preview battle to try it without loading a save.*

## Battle reports

**Battle report** is a manual recorder. Tap it on **Party** during play or open **Settings → Battle report**. For a visual comparison, choose **Data + game images** and tap **Start recording**. Pause and tap **Mark** on Party when something looks off. After the fight, tap **REC · Report → Export battle report** to [save one ZIP](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md#export-a-battle-report). You choose whether to share it.

![Battle report ready to record on a small landscape display](https://raw.githubusercontent.com/whostolemymfname/mistfall-legaia-patcher/thor-native/docs/battle-report-compact.png)

*Simulated recording panel with game images selected. [Larger screen](https://raw.githubusercontent.com/whostolemymfname/mistfall-legaia-patcher/thor-native/docs/battle-report.jpg).*

## Battle dashboard

**Settings → Preview battle** lets you try the dashboard without starting a game. Tap **Damage**, **Heal**, **Victory** or **Field**. Tap a portrait or an enemy for details. Choose **Play** to go home.

On the Thor, leave **Party** open below the game. When a fight starts, up to five enemy HP bars appear above your heroes. Gold marks the combatant choosing a command or acting when Mistfall can identify them. Red and green numbers show recent HP changes. In the field, check how much EXP each hero needs. If you're reading **Arts**, your move list stays open when combat starts.

Choose **Settings → Companion layout** to put heroes first, change card or text size, hide HP changes or adjust the texture strip. See the [dashboard guide](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/COMPANION.md) for what the numbers mean and which readings still need a hardware check.

## Automatic HD

1. Open **Visuals → Game textures → HD** with a GPU preset and press **Play**. Walk around Rim Elm or explore a new area. Mistfall builds eligible 4× textures on your device as you play. You can leave the scanner off.
2. On **Party**, tap **Original** and **HD** while looking at the same roof, path or wall. Walk a few steps to refresh the view. The switch keeps your resolution, filters and PGXP settings. On a single screen, swipe across the game to open Party.
3. Tap **Found · Built · Active · Storage** to see what Mistfall has [generated, reused and drawn](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md#automatic-hd). The automatic library persists between launches and uses up to 512 MiB.

Installed artwork takes priority. The [Rim Elm 4× pack](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md#rim-elm-4x) and gallery still work. Automatic HD also recognizes the same 24 page and palette combinations on its own. In other areas it selects stable 3D textures and skips uncertain pages. Coverage varies by scene.

## Tune the screen filter

Open **Visuals** or the companion’s **Settings**. Pick **5× Clarity**, **Sharp** textures, **Fixed 5×** and the **Smart** screen filter. In Rim Elm, walk past a fence or roof and switch between **Crisp** and **Smart**. Keep the same resolution for both. Try **Sharpen → Mild** if you prefer more contrast on fine details.

| Control | What it does |
| --- | --- |
| Smart | Scales width and height separately. This helps when the game frame is narrower and taller than the display. |
| Adaptive | Can lower the GPU scale during sustained slowdowns and work back toward your selected scale. Fixed is the default. |
| Dim lower screen | Optionally darkens the Thor companion after one minute without touch. Tap to wake it. |
| HD textures | Let Automatic 4× handle eligible pages or [capture and compare local textures](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md#rim-elm-pilot), build the Rim Elm 4× pack, select pages manually at 2× or import your own artwork. No game texture pack is included. |
| Export HD report | During play, saves previews, measured resolution, active filters, replacement counts and frame timings to [one ZIP](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md#export-one-hd-report). |

## Controls and companion

- Click **L3** to toggle fast-forward. Tap the number beside **≫** for speeds up to 10×. **Settings → Controller mapping** lets you reassign the buttons.
- [Party and Arts](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/COMPANION.md) display live party stats, enemy health during supported battles, the device battery and 60 Arts inputs. Open **Settings → Preview battle** to preview the layout without a disc.
- Play offline or sign in for optional [RetroAchievements Softcore](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/PLAY.md#retroachievements) on an unpatched session. Hardcore is unavailable.
- See the [Thor test checklist](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/TESTING.md) and [artwork guide](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/ARTWORK.md).

## Current source and older versions

Use the [thor-native branch](https://github.com/whostolemymfname/mistfall-legaia-patcher/tree/thor-native) for the current **Mistfall** app, [patch settings](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/README.md#patches), [source credits](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/README.md#sources) and [license notices](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/android/native/ThirdParty.txt). The in-app updater also uses that branch.

The other files on `main` belong to the retired 0.3 patch manager. Its [original instructions](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/8054f8be8e2af4987042b6cc6b97aabac30da961/README.md) and [later archived builds](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/thor-native/archive/README.md) remain available for reference.

Independent community project.
