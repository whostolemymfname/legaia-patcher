# Mistfall releases

## 0.5.0-alpha.15 · Combo Builder

- Tap **Combos** in Live Arts to compare up to five suggestions by **Power**, **Save AP**, **Learn** or **Longest**. **Singles** restores the individual Art list.
- Each suggestion shows a single row of inputs, the component Arts, AP cost and AP left. Mint arrows follow the game. A gold border marks the next input and gold names mark new Arts.
- The planner checks the fighter, attack bar, weapon widths, blocked directions, special Art requirements and AP. It can flag a Super ending when its component Arts are learned. Power is an estimate.
- **Settings → Preview battle** includes different bar sizes for all three fighters. Play, saves and the live portrait timing are unchanged.

## 0.5.0-alpha.14.11 · Live portrait timing

- The companion checks only changed outline pixels first. The filter keeps the same thresholds, two-frame buffer and saved forward loop.
- Small variations in packet arrival no longer shift every deadline. A missed refresh has more time to recover before Mistfall skips a pose.
- **Battle report → Data only** records individual live draws around **Mark**. The offline checker shows timing within the recording and accepts `--frames` for a closer look at each tap.

## 0.5.0-alpha.14.10 · Isolated portrait jumps

- The Thor companion checks a sudden shape or size change against its neighbors. When the neighbors agree, the previous image can stay up for one extra tick. This keeps a single outlier from shrinking the rest of the shot.
- Playback keeps the existing two-frame buffer. A missing or undecoded neighbor lets the current pose play on schedule. The PGXP settings and saved loop are unchanged.
- **Battle report → Data only** records flagged poses, holds, unavailable comparisons, projected size changes and framing changes. The offline checker shows the new counts around each mark.

## 0.5.0-alpha.14.9 · Live portrait recovery

- The Thor companion holds one extra pose in reserve. A failed capture releases any waiting poses early, and playback rebuilds the reserve gradually. PGXP and forward-loop selection are unchanged.
- **Battle report → Data only** measures missed captures, partial batches discarded during transitions, draws that waited for a pose, and outline movement between live poses. Saved-loop readings stay separate.
- The offline checker shows up to one second of activity leading into a **Mark** during live playback. Older reports still work.

## 0.5.0-alpha.14.8 · Live portrait timing

- Live playback adjusts to incoming poses. A late batch can restart the draw clock without skipping fresh frames.
- The same solo enemy returns to live motion sooner when **Begin / Run** reopens after the search. The first camera check, PGXP settings and forward-only loop selection stay unchanged.
- **Battle report → Data only** now includes live draw rate, longest gap, counts over 50 and 100 ms, dropped frames by reason and packet timeouts. Pausing or playing the saved loop ends the current timing interval.

## 0.5.0-alpha.14.7 · Live enemy portraits

- The Thor shows a solo enemy’s current pose on **Begin / Run** as soon as the camera settles and the first live batch arrives. Tap the enemy to check **Live model** or zoom in.
- The companion keeps streaming while it searches for a forward loop. It can accept a closer fallback when the strict search fails. It still rejects abrupt cuts and oversized strips.
- **Battle report → Data only** records live frame delivery, PGXP and subpixel use for all valid captures, the loop decision and rejection counts. These remain available even without a loop. The ZIP excludes portrait images.
- **Settings → Companion layout → Enemy portraits** now offers **Live + loop** and **Still**. Existing preferences carry over.

## 0.5.0-alpha.14.6 · Forward-only enemy portraits

- Portrait capture now reads SwanStation’s PGXP vertex positions when available. It preserves fractional positions through drawing and falls back to ordinary coordinates when needed. Existing graphics settings stay in effect.
- A solo portrait samples up to four seconds of movement and plays a continuous one to three second section forward at 30 steps per second. If repeating would cause a large jump, the companion keeps a still.
- Tap the enemy for **Edge shift** alongside the center measurement. Both battle recording modes include mean, peak and wrap movement for each, plus the number of steps with PGXP enabled and the number using fractional coordinates. The timing probe now covers the longest loops.

## 0.5.0-alpha.14.5 · Fixed framing for enemy portraits

- Solo enemy portraits keep a common zoom and center across the loop, including held poses and the return trip. The frame leaves room for the widest and tallest poses. The card and expanded view share the same result.
- Tap the enemy for **Peak shift** in pixels before and after framing. The 30-step-per-second target and capture limits stay the same.
- Data-only battle reports now include before-and-after mean, peak and wrap movement in `SUMMARY.txt` and `report.json`. Mistfall measures both sets of pixels from the same poses. The checker still reads earlier ZIPs.

## 0.5.0-alpha.14.4 · Steadier enemy portraits

- Enemy portraits repeat one to two seconds of movement. Mistfall considers the whole sequence when choosing a loop and avoids cuts that replay a fraction of a second.
- Small, single-frame position changes get a limited correction on the companion. This keeps the same model size, playback speed and capture budget.
- Battle reports include the largest shift of the model’s center, the shift where the loop repeats and the number of adjusted steps.

## 0.5.0-alpha.14.3 · Larger solo portraits and adaptive idle loops

- A solo enemy uses more of its portrait area. The still and animated views share the same scale. Group cards keep their existing size.
- The companion targets 30 playback steps per second, keeps held poses and prepares the images before playback. Leave **Begin / Run** open for about four seconds at normal speed.
- Mistfall waits through the opening camera move and looks for matching poses to repeat. A continuous pan can produce a forward and reverse loop. Tap an enemy to see the duration.
- Battle reports include the selected duration, playback direction, held steps, longest observed gap and skipped steps during the timing check.

## 0.5.0-alpha.14.2 · Smoother idle loops

- Lone enemies can now show 18 different poses at 12 FPS. A full loop takes the same 1.5 seconds as before.
- At normal speed, leave **Begin / Run** visible for about two seconds. The portrait samples the model every five emulated frames, independently of the HP and Arts refresh. Short prompts can produce a shorter loop or a still.
- Battle reports include capture duration and a two-second WebView playback check. The ZIP still excludes portrait images.

## 0.5.0-alpha.14.1 · Combat controls and portrait timing

- The idle loop now samples the wide **Begin / Run** prompt against a lone enemy. Selecting an individual attack can move the enemy off camera. The still remains available if the game supplies too few frames.
- The speed number is larger and easier to tap. The battery icon stays beside the percentage in landscape. The single-screen return button reads **Resume**.
- Choose **Settings → Companion layout → Combat opacity** for 85%, 92% (default) or 100% panel backgrounds.
- Battle reports include idle capture attempts, empty and duplicate frames, and the best distinct pose count per burst. The checker shows these alongside playback steps.

## 0.5.0-alpha.14 · Victory and idle portraits

- **Victory** shows EXP, gold, level changes and newly learned Arts with their directions. Check **Last win** on Party until the next fight. Try **Settings → Preview battle → Victory** without a save.
- Tap the timer to see damage dealt, damage taken and in-game time. Only observed HP loss counts. An alert appears when a hero learns a tracked Art.
- **Settings → Bestiary** remembers named enemies, their observed maximum HP, sightings and wins across saves on this device. Single-screen play also tracks battles while the companion is hidden.
- Lone enemies get a larger portrait. Tap an enemy and tap its picture to zoom. **Idle loop** samples a few poses during normal-speed command selection on the Thor. Choose **Settings → Companion layout → Enemy portraits → Still** to turn it off. Groups and unavailable animations keep a static picture or icon.
- Reports now include battle totals, victory readings, model pose counts and animation steps for visible Party views. No model images are saved. Real movement and capture costs still need a Thor check.

## 0.5.0-alpha.13.1 · Learned Arts and compact combat

- Check **✓ Learned** and **Unlearned** in Live Arts and the full guide. Each hero has a separate count out of 15. Super Arts and unavailable readings have no badge.
- Keep the party to the left of the move list on narrow landscape displays. Portrait screens retain stacked cards. One or two enemies get larger portraits. Tap a foe to enlarge it.
- Open **Battle report** on Party during play. Recording remains opt-in. The ZIP now includes learned IDs and the companion viewport to help check the layout.
- Update from Alpha 13 on Play with **Update → Download update → Install update**. See the [Thor checks](TESTING.md) for the first fight.

## 0.5.0-alpha.13 · Live Arts and enemy portraits

- Party now shows enemy HP alongside Arts filtered by the current fighter’s attack bar and AP. Favorites come first. Typed arrows narrow the list. **All Arts** keeps the full reference available.
- **Settings → Companion layout → Battle view** offers Live Arts, Party first and Enemy HP.
- The experimental portrait renderer captures a still from the current battle. Tap the enemy for details. Recognize US monster names with an element badge and display Gimard artwork when the live pose is unavailable.
- Battle reports include the selected moves and portrait source. Store the original JPEG bytes in the ZIP to avoid the damaged first picture seen in an Alpha 12.1 report. The offline checker flags broken images.
- Install over Alpha 12.1 through **Update → Download update → Install update**. Check [the Thor test steps](TESTING.md) for readings awaiting hardware verification.

## 0.5.0-alpha.12.1 · Battle reports

- In **Settings → Battle report**, record a fight and [save one ZIP](PLAY.md#export-a-battle-report) with a summary, timeline, selected game counters and the companion's displayed values. Recording starts only when requested.
- Select **Data + game images** to include up to 16 pictures of the game surface. Use **Mark** on Party to flag a moment. Export still works when the reader misses the fight or a picture fails.
- The [offline checker](tools/check-battle.py) compares available HP, MP and AP values by sample ID. The companion title now shows the Mistfall globe.
- Use **Update → Download update → Install update** from Alpha 10 through 12. This release keeps the same package name and signing certificate.

## 0.5.0-alpha.12 · Battle dashboard

- Update from Alpha 10 or 11 on Play using **Update → Download update → Install update**, or [install Mistfall.apk](https://github.com/whostolemymfname/mistfall-legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) over the existing app.
- The updated Genesis Tree frames the field view. New Vahn, Noa and Gala portraits appear on party cards and Arts buttons.
- **Party** follows field and battle automatically. See enemy health, recent damage or healing, low HP and knockouts. Tap a portrait or enemy for details. Open **Arts** to keep a move list on screen.
- Field cards show EXP remaining when available. Enemy names, status effects and a gold highlight for the current command or action are experimental on SCUS-94254. See the [Thor checks](TESTING.md#alpha-12-quick-check).
- Try **Settings → Preview battle** with no disc. Use **Companion layout** to choose card order, size, text, HP changes and texture counters. Automatic texture stats shrink in a fight and expand in the field.
- The [companion model](COMPANION.md#portable-companion) can run outside Android. This build ships for ARM64 Android only.

## 0.5.0-alpha.11 · Automatic HD

- Use **Update → Download update → Install update** in Alpha 10 or [install Mistfall.apk](https://github.com/whostolemymfname/mistfall-legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) over your existing player.
- [Automatic HD](PLAY.md#automatic-hd) enhances eligible 3D textures at 4× as you play. It reuses saved pages across launches and gives installed packs priority. The private automatic library has a 512 MiB limit.
- Switch between **Original** and **HD** on Party or in Visuals. Your saved resolution, screen filter and PGXP choices stay in place.
- Tap **Found · Built · Active · Storage** for recent GPU usage, saved pages and reuse. The HD report includes automatic counters. See the [Thor checklist](TESTING.md#alpha-11-quick-check).

## 0.5.0-alpha.10 · Rim Elm 4×

- [Install Mistfall.apk](https://github.com/whostolemymfname/mistfall-legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) over the previous player. The updater, downloads and help links now point at `mistfall-legaia-patcher`. Older installations may need this direct download once.
- [Build a local 4× pack](PLAY.md#rim-elm-4x) from a saved Rim Elm gallery. Choose ground, buildings, foliage or stone. Compare 256 × 256 originals with 1024 × 1024 pages using the draggable divider. The existing 2× builder is still available.
- During play, the HD switch and match count appear first when a pack is installed. Reports add matching regenerated 4× previews to the same ZIP.
- The on-demand GPU cache now fits 24 full 4× pages. See the [Thor test checklist](TESTING.md#alpha-10-quick-check) for the hardware checks still needed.

## 0.5.0-alpha.9 · Smart scaling

- Switch between Crisp and Smart at the same resolution. Smart scales the two axes independently and offers optional mild sharpening. Your existing screen filter carries over.
- Select Adaptive at 3× through 6× to step down after sustained slowdowns and recover when speed stabilizes. Fixed stays on by default.
- Turn on **Dim lower screen** for a one-minute touch timeout in dual play. Mistfall leaves the game display and system brightness alone. Single-screen play skips hidden party updates.
- Reduced repeated companion redraws and unnecessary texture lookups. The HD report now includes active Smart and sharpening flags and recent normal-speed frame timings.
- [Compare filters on the Thor](TESTING.md#alpha-9-quick-check).

## 0.5.0-alpha.8.2 · Companion battery

- The live Party and Arts toolbar shows the device battery percentage on dual and single screens. A gold bolt indicates charging. The indicator turns amber at 20% or below when the battery is not charging.
- Fixed a damaged first preview in some Android HD report ZIPs. Mistfall stores the compressed PNG files directly in reports and local pilot packs.

## 0.5.0-alpha.8.1 · Mistfall

- Use [Export HD report](PLAY.md#export-one-hd-report) for a single ZIP with every saved page in original and 2× sizes, selections, labels and installed IDs. During play, the ZIP adds measured graphics settings, recent counters and indexed GPU batches per replacement.
- Both launcher shapes show the supplied Mistfall lettering over the globe. The app label is now **Mistfall**. Install over Mistfall Play with the same package and signer.
- [Archived](archive/README.md) the last two standalone HTML editions and Mistfall Play APK unchanged. Future builds produce one Android app for dual and single displays.

## 0.5.0-alpha.8 · Rim Elm pilot and in-app updates

- Capture a scene and inspect 4-bit and 8-bit texture pages with their game palettes. Label pages, compare previews, and turn selected pages into a local 2× Scale2x pilot pack. [Rim Elm walkthrough](PLAY.md#rim-elm-pilot).
- Render matching full-color PNGs at draw time. The game keeps control of transparency and blending. The CSV scanner and direct-color upload replacements remain available separately.
- Added the installed version and **Update** to Play. The app can download a newer signed release, verify it and open the Android installer for confirmation. The installer requires Android’s install-from-this-source permission.
- Separated the Settings focus outline from the tiles above it. Both round and regular Android launcher icons use the Mistfall globe.
- Export your card and install this signed APK over the previous Mistfall Play. [Thor checklist](TESTING.md).

## 0.5.0-alpha.7.1 · Texture scanner and controller mapping

- **L3** toggles fast-forward by default. An existing preference to disable the shortcut is preserved. In **Settings → Controller mapping**, swap buttons, move fast-forward or leave a button unassigned. Changes work during play and persist on restart.
- **Visuals → HD textures → Scan on next Play** records early uploads for one session. Both GPU and software scans see masked uploads. Changing resolution no longer creates a false texture ID.
- The scan shows texture IDs, uploads, pages, draws and copies independently of pack matches. Activity with no new IDs has its own export. An empty scan no longer offers an earlier texture list as the current result.
- [Scan Rim Elm](PLAY.md#scan-rim-elm) · [Test the update on the Thor](TESTING.md)

## 0.5.0-alpha.7 · Graphics and HD texture tools

- Compare **Original 1×** and **Enhanced** in the same game session. The preview leaves the saved graphics preset, aspect ratio, card and patch choices alone.
- Added Edge AA, JINC2 filtering, PGXP Auto / Off / On / Precise and 24-bit movie color smoothing. Edge AA runs on the final picture so texture replacement stays available. Frame timing recovers after long stalls.
- Import a SwanStation VRAM replacement ZIP or PNG under **Visuals → HD textures**. Switch the pack during play, revisit an area and check matched uploads. The first build includes the tools only. There is no bundled HD artwork.
- The optional scan creates a local CSV of replacement filenames, dimensions and counts. [Rim Elm instructions](PLAY.md#hd-textures).
- Fixed a rare crash when exiting immediately after a final achievement unlock. Achievement eligibility is unchanged. No additional Android permissions.
- [Update over the current Play app](PLAY.md) and [test on the Thor](TESTING.md).

## 0.5.0-alpha.6 · Fast Boot, graphics and achievements

- Skip the OpenBIOS intro by default. Choose **Show BIOS** in Settings to restore it.
- Choose GPU resolutions from 1× through 6×, with separate 1× software compatibility. The companion keeps the settings panel open on dual screens and reports a mismatch if SwanStation stays on another scale. Scale and filters carry over to the next game.
- Added Crisp output and optional xBR texture filtering. Reframed the Patches art to show the lion.
- Corrected the opening 500 G readout to match the reported 0 G in the menu. Only the prologue display changes.
- Added optional RetroAchievements sign-in, disc recognition, progress and unlocks for unpatched Softcore sessions. The APK requests Internet permission. [Setup and privacy](PLAY.md#retroachievements).
- [Install over the current Play app](PLAY.md) and [check on the Thor](TESTING.md). Export your memory card first.

## 0.5.0-alpha.5 · Genesis Tree

- Added the green orb and gold lettering to a brief skippable opening and to Play. The battle painting fills the launcher with a separate layout for portrait screens.
- Placed the Genesis Tree behind Party and dimmed it for Arts. Live cards and Arts selectors still follow the active roster. Compact layouts leave space for enemy gauges.
- Moved the four launch shortcuts below Play. Open **Settings → Sample party** to see the artwork without starting a game.
- Preserved the Android icon, panoramic editor cover and portraits. The native player, Android bytecode and save format are unchanged from alpha 4. [Update instructions](PLAY.md) and [test checklist](TESTING.md).

## 0.5.0-alpha.4 · Display and live speed controls

- [Install over your existing Mistfall Play](PLAY.md). Your CHD and card stay in place. Export a backup of the card first.
- Removed the fixed 4:3 output. Choose original 4:3, experimental 16:9 widescreen or Fill before or during play. Mistfall remembers the choice.
- Settings shows internal resolution and the final picture dimensions separately. Sharper enlargement avoids sampling stale pixels along frame edges.
- Tap the number beside **≫** to switch immediately between 1×, 1.5×, 2×, 3×, 4×, 6×, 8× and 10×. R3 toggles your last fast speed. Higher targets depend on device performance.
- Kept tap feedback inside controls, hid Android system bars during play and made the renderer's borders opaque. [Thor checks](TESTING.md) cover the reported wash and gray strip.

## 0.5.0-alpha.3 · Artwork and icons

- [Update Mistfall Play](PLAY.md) with the green and gold launcher mark and illustrated cover. The game display stays clear and the companion keeps the quieter lake background.
- Party and Arts use the supplied portraits. The live tabs still follow the current roster.
- 35 interface symbols have faceted and outline versions. Controls on gold buttons use the dark outline. [Artwork and SVG export](ARTWORK.md).
- The game engine, patch behavior and save format are unchanged from alpha 2. [Testing notes](TESTING.md).

## 0.5.0-alpha.2 · SwanStation controls

- Install [Mistfall Play](PLAY.md) over alpha 1. The upper screen starts clear. Swipe or use Android Back to access controls, or restore the floating button in Settings.
- Choose a 1.5×, 2×, 3× or 4× fast-forward target. Click R3 or tap ≫ to toggle. Audio returns at normal speed.
- Switch GPU scale and texture filtering for the running session. The companion shows the renderer and measured source size, including 24-bit video. Fixed a blank picture during live scale changes on the test disc.
- Party and Arts now share a roster that accounts for the prefilled opening records and battle seats. [Thor checklist](TESTING.md) and [artist brief](ARTWORK.md).

## 0.5.0-alpha.1 · Mistfall Play

- [One ARM64 APK](PLAY.md) with SwanStation, OpenBIOS, CHD import, audio, gamepad and optional touch controls.
- Dual display and single-screen swipe menu. Direct party snapshots replace the optional network connection. No Android Internet permission.
- Start with original rules or choose patches at launch. Choose 1× software or 2×, 3× and 5× hardware rendering.
- Import a raw US Legaia card before the first save. Export it separately from settings. Mistfall Play has separate storage from previous packages.
- [Checks and limitations](TESTING.md) include a generated test CHD. Physical Thor and retail testing are pending.

## 0.4.0-preview.1 · Thor companion

- Separate preview APK with a sample battle, swiping between Party, Arts and Visuals, and AP-aware Arts costs.
- Experimental local RetroArch link for field HP, MP, AP, gold and playtime, plus battle-specific party and enemy gauges. [Setup and device test](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/companion-preview/COMPANION.md).
- SwanStation 2×, 3× and 5× per-game graphics presets. Test performance on the handheld.
- Optional read-only US memory-card view. The Android preview can remember one card and check for saves while visible.
- Update links point to preview downloads. Stable v0.3 remains separate.

## 0.3.0 · Link DuckStation Beta

- [Update the Thor app](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/main/dist/Mistfall.apk?raw=true) over v0.2.0. Back up DuckStation and [link the same Cheats folder](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/main/README.md#link-duckstation-beta-on-the-thor) in both apps.
- **Apply & launch** writes the selected codes as one **Mistfall → Active profile** entry, verifies the file and opens DuckStation. Enable that entry on first use. **Apply only** leaves the emulator where it is.
- **Turn off Mistfall** clears the linked codes. **Unlink** releases folder access and leaves the file alone.
- The app checks for file ownership and external edits, blocks conflicting code sets, and attempts to restore the previous contents if writing fails.
- The manual .cht and text exports, existing profiles, browser editions and lower-screen Arts guide remain available. The app opens the emulator’s launcher. It cannot select a CHD, force a restart or read enabled cheats.
- Simulated file, launcher and UI tests passed. Physical Thor testing and beta behavior are still unverified.

## 0.2.0 · Android for the AYN Thor

- [Install Mistfall.apk](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/main/dist/Mistfall.apk?raw=true) and open it from the launcher, including offline. Tap Lower screen to use the Arts guide.
- Save a standard .cht directly with Android's file picker. Review individual entries or copy text codes when needed. Advanced options keep the review step.
- Active choices now persist in the app. Back closes a dialog, exits Focus or returns to Patches before closing the app.
- Move browser settings into the app with Updates → Back up and Restore. Get future APKs from Updates. Both standalone browser versions remain available.
- No changes to the code engine or game files. First APK build, pending a physical Thor test.

## 0.1.0 · First preview

- [Thor edition](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/main/dist/Mistfall-Thor.html?raw=true) with a lower-screen shortcut, direction filtering and 60 Arts.
- [Solo edition](https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/main/dist/Mistfall-Solo.html?raw=true) with a compact editor, starred Arts filter and quick return.
- DuckStation exports in native .cht and # text formats for SCUS-94254. Original CHDs stay untouched.
- Four presets, eight configurable options, per-entry export, named profiles and simple custom mods with overlapping-write checks.
- Manual updates from the private repository. Backup and restore works across editions.

This is a first preview. Emulator and handheld testing are pending. Spirit AP uses experimental comparisons against the loaded battle overlay. Keep a spare memory-card save.
