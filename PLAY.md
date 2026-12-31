# Mistfall · AYN Thor

[Download Mistfall.apk](https://github.com/whostolemymfname/mistfall-legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) · [Changes](CHANGELOG.md) · [Device checks](TESTING.md)

This is **0.5.0-alpha.15** for ARM64 Android. The integrated player updates in place. Mistfall includes SwanStation, the PS1 emulator, and OpenBIOS. Supply your own US Legend of Legaia disc image. No separate emulator, network commands, folder link or cheat import is needed.

**Updating from Alpha 10 through 14.11** — Back up your memory card, quit the game and tap **Update → Download update → Install update** on Play. Android handles the final install.

**Updating from Alpha 9 or earlier** — Back up your card and quit the game. Your updater uses the previous repository name. Install the APK linked above over the built-in player so Android keeps your saves and gallery. Confirm **v0.5.0-alpha.15** on Play. Future checks use **Update → Download update → Install update** at the new repository.

## First launch

1. Sign in to GitHub in the Thor browser if prompted. Download and open the APK. If the browser shows a file page, tap **Download raw file**. Install **Mistfall**.
2. Open the app on the **top screen**. Tap **Choose CHD** and select your US **SCUS-94254** game. Leave enough internal space for another copy of the CHD plus room for saves. Android may take a minute to copy the disc. You only choose it once.
3. To continue a DuckStation game, use **Import card** before making a new save here. Choose a copy of a 128 KiB raw PS1 memory card with a US Legaia save, usually `.mcd`. Skip this step for a fresh game. Save states cannot transfer.
4. Start with **Original**, **3× Balanced** and **Dual screen**. Tap **Play**. Choose New Game or Load in the game itself. The app checks the disc identifier before connecting the card and patches. A successful file copy alone does not verify a disc.
5. On the next launch, just tap **Play**. To use patches, pick a preset in **Patches**, tap **Back to Play**, then **Play**. Review the list and choose **Play patched** or **Play original**. The latter skips those changes for one session.

## Controls and screens

The orb and gold lettering appear briefly when the app opens. Tap to skip. Play uses the battle illustration, with shortcuts for Visuals, Patches, Display and Arts. On a narrow phone, scroll down for Settings. The patch editor keeps the wide cover.

Choose **Settings → Preview battle** to try a simulated fight. Tap **Field** for the Genesis Tree and EXP progress. Tap **Play** in the toolbar to return home. During gameplay, all three heroes are in the background painting. The cards and Arts tabs show the active roster. The flame marks Vahn, the wind marks Noa and the lightning bolt marks Gala.

- Use the D-pad or left stick, Start, Select and the shoulder buttons. Android A, B, X and Y map to Cross, Circle, Square and Triangle. Button labels can differ with the Thor's controller layout. Turn on the touch pad in Settings if needed.
- On a usable second display, **Party** and **Arts** appear below the game. Tap a hero's Arts to see AP costs. Swipe between the two views. **Pause** stops the game. **Single** brings the companion back to the game display.
- The top-screen Menu/Pause button starts hidden. Turn on **Floating button** in Settings to restore it. On one screen, swipe horizontally across the game or use Android Back to pause and view Party. Swipe right on Party or tap **Resume**. You can select **Settings → Single screen** before launching.
- During play, check the battery next to **Arts** on either companion layout. A gold bolt means Android reports charging. At 20% or below the indicator turns amber unless charging. It stays hidden when the reading is unavailable.
- In dual mode, **Settings → Dim lower screen → After 1 min** darkens only the companion after one minute without touch during play. A touch wakes it and operates the control you tap. Pause and opening Settings restore the normal view. This option starts off.
- **Change speed now.** Tap the number beside **≫** and choose 1.5×, 2×, 3×, 4×, 6×, 8× or 10×. Picking a speed resumes play. Select **1×** to restore normal speed and audio. The speed percentage shows what your device actually achieves in the current scene.
- **Toggle fast-forward.** Tap **≫** or click the left stick (**L3**) to switch between 1× and the last fast speed (initially 2×). The arrow button lights up mint and sound mutes while fast-forwarding. The number shows the saved target even when the arrow is off. Switching away or starting another session returns to normal. If you previously turned the shortcut off, it stays off. Select **Fast-forward key** to enable it again.
- **Remap a button.** Before or during play, open **Settings → Controller mapping**. Tap a physical button and pick its action. Assigning an action already in use swaps the two bindings. Choose **Unassigned** to clear a button. The **D-pad & shoulders** tab includes triggers. D-pad and left-stick directions share bindings. The touch controls keep their original symbols.
- Changes apply immediately and persist across launches. **Reset defaults** restores all bindings and turns L3 fast-forward back on. R3 starts unassigned.
- If the lower panel is unavailable, use the single-screen controls. Open Mistfall from the top screen with the lower screen turned on before starting a dual session. Other connected displays may affect which display Android exposes.
- **Waiting for your party** is expected during boot, menus, transitions and unsupported scenes. Compare the first field and battle readings against the game. The numbers need verification on retail hardware. See [companion details](COMPANION.md).

## Battle dashboard

On **Party**, the lower screen follows the fight. The top screen stays clear. On a single display, swipe into the companion to see the paused battle. Check the [illustrated guide](COMPANION.md) for the readings available on the US disc.

- **Live Arts** is the default battle view. It follows the hero choosing a command, then keeps the last eligible hero between turns. Stars come first. The AP cost and arrows describe one Art from the start of the bar. Try **Spirit**, then choose **Attack** on the next turn. The longer bar can fit additional moves.
- Check the badge by the arrows. **✓ Learned** means the current hero knows the move. **Unlearned** means the game has yet to record it for that hero. **All Arts** counts up to 15 per hero. Super Arts stay unmarked. Missing or invalid readings hide the badges.
- Begin entering a move in the game to highlight matching arrows. If no move starts that way, clear the input in Legaia. **All Arts** opens the full guide, including moves outside your current budget. It stays open while the fight continues.
- Tap the battle timer to see the HP each side has lost. The timer uses in-game time and stops at the last enemy KO. Damage above the target’s remaining HP is excluded. Damage and healing between readings can cancel out.
- Look for **New Art learned** when the game adds a tracked Art. **Victory** shows the new moves and their directions alongside your rewards and level changes. A dash means the gain is unknown or pending. **Last win** on Party keeps the recap until the next fight or the end of the session. To see a sample from home, use **Settings → Preview battle → Victory**.
- Open **Settings → Bestiary** for local counts across saves. Seen counts individuals and Wins counts victorious battles per species. Two identical enemies in one win add two sightings and one win. The HP range covers observed maximums. Preview battles never count.
- Tap an enemy, then tap the picture to zoom. **In-game model** uses temporary poses drawn during combat. **Illustration** is the Gimard fallback. An icon means no picture was available. Duplicates can share a picture. Names, model matching and attack-bar readings are experimental on the US disc.
- On a Thor, keep **Party** open at normal speed against one enemy. After the camera settles on **Begin / Run**, tap the enemy to check for **Live model**. Try **Balanced** with **PGXP geometry → Auto**. Leave the prompt open for about five seconds to give Mistfall a full loop search. Live movement continues until the camera moves. A suitable loop then repeats one to three seconds in the original order. If none fits, the portrait returns to a still. Returning to **Begin / Run** with the same enemy restores live motion after a shorter camera check once the search has finished.
- Tap the enemy for the **Idle loop** duration, **Peak shift** at the center and **Edge shift** on the silhouette. Tap the picture to zoom. **Settings → Companion layout → Enemy portraits** switches between **Live + loop** and **Still**. The paused single-screen companion uses a still.
- Tap an enemy or a hero's portrait to see their full readings. In dual mode the details follow changes while the game runs. Tap **Done** to go back. Tap **Arts** on a hero for their moves.
- Red and green numbers show the net HP lost or gained in about 1.6 seconds. Several attacks can add up, especially during fast-forward. The gold outline shows command selection or action when recognized.
- **Settings → Companion layout → Combat opacity** changes panel backgrounds without dimming labels or portraits. Choose **85%**, **92%** (default) or **100%**.
- **Settings → Companion layout** offers **Live Arts**, **Party first** or **Enemy HP**, **Detailed** or **Compact** cards, larger type, optional HP changes and texture display preferences. The same settings work inside the preview. Mistfall remembers them locally.
- With **Texture stats → Auto**, the counters collapse during a battle. **Original / HD** stays accessible. Use the chevron to keep a full or compact row, or select **Auto** again in Companion layout.

### Build a combo

Tap **Combos** in **Party → Live Arts** while choosing an attack. For a dry run, use **Settings → Preview battle → Combos**. Tap **Damage** for Noa, **Heal** for Gala or the reset arrow for Vahn.

| Goal | What comes first |
| --- | --- |
| Power | Highest estimated attack strength |
| Save AP | Highest estimated strength per AP |
| Learn | Most distinct unlearned Arts, then lowest AP cost |
| Longest | Most Art activations, then most inputs |

Use **‹** and **›** to compare suggestions. The row already combines shared arrows. Enter each direction once in the game. For Vahn, **Somersault → PK Combo** is **↑ ↓ ↑ ↑ ←**. The moves share **↓ ↑**, so five inputs fit both for a standard total of 42 AP. The preview starts with 64 AP, leaving 22 before any gains.

Mint arrows are already entered. The gold border shows what comes next. Gold names are unlearned Arts. Changing your start in the game updates the suggestions. Use **Singles** to go back or **All Arts** to browse the full guide. If only one Art fits, try **Spirit** and check again on your next turn.

Mistfall never enters a command for you. Treat power as a comparison between suggestions. Equipment, defense, hit timing and misses can change the actual damage.

## Export a battle report

The [recorder](docs/battle-report-compact.png) opens on request. Finishing a fight returns you to the field without a pop-up.

1. Tap **Battle report** on Party during play or open **Settings → Battle report** at home or in the game. **Data only** is the default. Choose **Data + game images** if you want to compare Party with the game screen. Tap **Start recording**. From home, press **Play** and use your regular US save. Preview battle uses simulated data and stays out of reports.
2. Leave **Party** open and play one fight at normal speed. Try **Pause → Mark** with the enemy list or party stats visible, then resume. Mark any other moment you want checked. On one screen, swipe across the game to reach Party.
3. Return to the field. Tap **REC · Report → Export battle report**, pick **Downloads** and tap **Save**. Wait for **Battle ZIP saved**. Export stops recording. Even if Battles stays at zero, you can save the readings to help diagnose a missed fight.
4. Review and share just `Mistfall-battle-report.zip` privately. It contains `SUMMARY.txt`, `timeline.csv`, `report.json` and any game images. Character names can appear. Mistfall leaves out the disc, BIOS, save files, full memory, account details and device identifiers. Nothing uploads automatically.

**Checking a live portrait?** Start a **Data only** recording and keep **Party** visible at normal speed. Fight one enemy and stay on **Begin / Run** for about 40 seconds. If the movement jumps, tap **Mark** immediately while the game is still running. Give it another second after the last tap to record what happened next. Choose **Begin**, wait on a command for three seconds, then back out to **Begin / Run** and check that the live view returns. Finish the fight and export the ZIP.

On a computer, run `python3 tools/check-battle.py --frames Mistfall-battle-report.zip` to inspect each live draw from one second before a tap to a quarter second after it. Check **Within recording** to exclude earlier gaps if you started recording during a fight.

In `SUMMARY.txt`, **Live pose checks** shows how many abrupt changes Mistfall flagged, how often it held the previous image and how often it lacked a usable neighbor. **Frame expansions** counts increases of at least 10% in the space reserved for the enemy. A bigger frame can make the enemy look smaller.

Check **Missed captures** for gaps at the source. **Live pacing** shows the longest gap between draws. **Live drops** lists discarded poses and **Packet timeouts** counts interruptions of at least 400 ms. **Live edge shift** measures movement between successive live poses. A wing moving quickly can produce a large shift even when the animation is smooth. The **Saved loop** section covers replay only. See the [measurement guide](COMPANION.md#portrait-lock-measurements).

**Before you close Mistfall**, export the recording. The last 2,400 readings, about ten minutes of active play, stay in memory. Quitting the game stops recording. You can find the report again in Settings until you clear it or close the app. Canceling the Android picker keeps the recording available for another attempt. Choose **Clear recording** to start a new one. Files you already saved stay on your device.

With images enabled, Mistfall requests a game-only picture at battle entry, when the first valid battle reading arrives, about every four seconds in combat, at marks and on return to the field. It keeps up to 16, giving marks priority. Images can lag behind a reading or fail when the game surface is unavailable. A missed image leaves the numbers intact. For a closer comparison, pause before marking.

## Picture shape

Tap **Settings → Aspect ratio** on the companion, or **Display** or **Visuals** before launch. The choice carries over to the next session.

| Mode | What changes |
| --- | --- |
| 4:3 | The original composition and the default. On a 1920 × 1080 screen the picture is 1440 × 1080 with black sides. |
| 16:9 | Fills a 1920 × 1080 display and asks SwanStation to widen the 3D camera. Experimental. Menus and movies can stretch and scenery can pop in at the edges. |
| Fill | Stretches the original frame to the entire available display. Try this if widescreen reveals missing scenery. |

## RetroAchievements

1. Before starting a game, open **Settings → RetroAchievements → Sign in**. Use your RetroAchievements username and password in the Android dialog. The feature is optional. Sign out in the same panel after quitting.
2. Choose **Original** or **Play original**. If a launch applies any codes, Mistfall keeps achievements off for that session. Use a clean save for achievement runs. Mistfall cannot tell whether a saved game previously used codes.
3. Open the companion’s **Settings**. Wait for **Softcore active** and the earned count. The game keeps running during sign-in and disc identification. Earlier events may be missed. A toast shows new unlocks, and Settings shows the latest title. Check your profile for confirmation if a request fails. Keep the session open during a short outage so pending awards can retry. They do not survive app termination.

This experimental integration supports [Legend of Legaia for PlayStation](https://retroachievements.org/game/11299) in Softcore only. An unknown disc, a failed connection or an unsupported release can prevent tracking. Hardcore and leaderboard submissions are unavailable. Fast-forward, resolution scaling and display aspect ratio can stay on for original play. Mistfall would need its own [Hardcore verification](https://docs.retroachievements.org/general/hardcore-compliance-requirements) even though SwanStation is supported in RetroArch.

Mistfall uses the Internet for optional achievements and manual update requests. The native client sends credentials to RetroAchievements over HTTPS, then uses a token for future sign-ins. Android Keystore protects the stored token. Mistfall never saves the password. The client computes a disc identifier locally and sends it with session activity and unlocks. CHD, BIOS and card files stay on the device. Account secrets stay outside the WebView and editor backups.

## Graphics and troubleshooting

| Mode | Rendering | When to use it |
| --- | --- | --- |
| Native GPU | 1× GPU with PGXP | Compare native 3D against higher resolutions. |
| Balanced | 3× GPU with PGXP | Default. Sharper 3D with reduced geometry wobble. |
| Performance | 2× GPU without PGXP | Try if speed drops below 100% or sound crackles. |
| Detail | 4× GPU with PGXP | A middle ground between Balanced and Clarity. |
| Clarity | 5× GPU with PGXP | Try after a smooth battle and town at 3×. |
| Ultra | 6× GPU with PGXP | Highest GPU load. Check speed and audio. |
| Compatibility | 1× software | First fallback for a graphics glitch or black screen. |

On the Thor, try **Visuals → 5× Clarity** with **Sharp** textures, **Smart** output and **Fixed 5×**. During play, open **Settings** on the companion. On a single screen, swipe to the companion first. A graphics change resumes play. The lower screen stays open on a dual setup.

- **Original 1×** temporarily uses native GPU resolution, Sharp textures and Crisp output. It switches off PGXP, true color, movie smoothing, Edge AA and replacement loading. **Enhanced** restores the saved options. The aspect ratio, game, patches and memory card stay in place. Editing a filter or scale also returns to Enhanced. Preview ends on quit.
- **3D resolution** saves your choice from 1× to 6×. A live 1× selection keeps the GPU. Compatibility uses software rendering and requires a fresh launch.
- **Texture filter** offers Sharp, Smooth, xBR and JINC2. Try JINC2 on scenery or xBR on pixelated edges. Both cost more GPU time and can soften text.
- **Screen filter** offers Crisp, Auto, Edge AA and Smart. Smart scales each axis independently and includes **Sharpen → Mild** as an option. Look for **Smart** or **Smart+** beside the live frame size after moving. The plus sign means sharpening is active. If Smart or Edge AA cannot run, Mistfall uses Crisp.
- **Compare filters** by walking along the same Rim Elm fence with Crisp, Smart, then Smart with Mild sharpening. Keep the same texture filter, resolution and aspect ratio. The Original 1× preview changes several settings at once.
- **3D scale** defaults to Fixed. At 3× and higher, Adaptive can reduce scale by up to two steps, with a 2× minimum. For example, 5× can fall to 4× and then 3×. A drop requires three consecutive seconds below 95% speed after warmup. Recovery takes at least 15 stable seconds at 99% or higher. Fast-forward holds the scale. Manual graphics changes can restore your chosen maximum.
- **PGXP geometry** reduces polygon wobble and texture warping. Auto follows the launch preset in the table. Precise retains extra projection precision. Switch it off if geometry breaks up.
- **Movie colors → Smooth** reduces color fringing on 24-bit video by default. It cannot add detail to the opening movie.

**To check 5×**, switch between 1× and 5× in Rim Elm. Walk a few steps after each switch so the game redraws the scene. Compare diagonal edges on Vahn or a building. Settings shows the base size, internal size, PGXP and final picture size. A 318 × 220 scene becomes 954 × 660 at 3× or 1590 × 1100 at 5×. With Fixed 5× selected, if the readout still says 3× after a few seconds, save, quit and launch with 5× Clarity. The final size stays the same until the display or aspect choice changes. A software fallback means the chosen GPU mode did not take effect.

24-bit movies display at native detail. Title artwork and other flat textures can still look pixelated. Resolution scaling changes the 3D raster size and leaves the game's frame cap alone.

**Settings → Fast Boot → Skip BIOS** is on by default. It skips the console intro after Play. The app’s own opening is still skippable by touch. If a game fails to boot, select **Show BIOS**, **Original** and **1× Compatibility**. If OpenBIOS struggles, use **Settings → Add BIOS** with your own 512 KiB US PlayStation BIOS dump. Keep that file private. If the serial fails, check the disc region and CHD. The importer accepts v5 CD CHDs with 2448-byte units. Renaming another format is insufficient.

## HD textures

### Automatic HD

Select a GPU preset such as **5× Clarity**. Set **Visuals → Game textures → HD** and press **Play**. You can also start in **Original** and switch in town. Walk around for several seconds so the same scenery appears in several frames. Mistfall works locally as you explore. No capture, CSV, pack download or area report is required.

On the Thor, tap **Original / HD** in **Party** on the lower screen. For a single display, swipe across the game to reach Party. Move a few steps after switching. Indexed pages change on their next draw. Re-enter the area for imported raw uploads already in video memory.

- **Original** stops automatic generation and disables replacements. The library and your installed pack stay on the device.
- **HD** uses your installed pack first and enhances eligible unmatched pages at 4×. With a pack installed, choose **Unmatched textures in HD → Keep original** for pack-only mode. Choose **Auto 4×** to restore automatic coverage.
- Mistfall remembers the switch. A fresh install starts on Original. An existing HD choice carries over. Both modes keep your screen filter, resolution, aspect ratio and PGXP settings. Use **Fixed** resolution for comparisons. **Original 1×** is a separate preview that also changes other settings. Return to **Enhanced** to use the texture switch.

Tap the numbers in Party for details. A texture page can hold several objects. Different palettes can give the same page different IDs.

| Party reading | What it measures |
| --- | --- |
| Found | Distinct automatic candidates this launch. Some may be skipped. |
| Built | Newly generated pages accepted this launch. The detail panel lists **Reused** pages loaded from disk separately. |
| Active | Indexed pages used by GPU batches in the last 90 game frames, including installed artwork. A draw can be obscured or offscreen. Pack matches can raise Active while Found stays at zero. |
| Storage | Compressed automatic pages kept across launches. Tap for the saved page count and available budget. |

The automatic library uses up to 512 MiB. Older entries make room for new ones. Low storage can limit saving. After quitting, **Visuals → HD textures → Clear library** removes only automatic pages. The next HD session can rebuild them. Your installed pack, gallery and memory card stay intact.

**Coverage.** Mistfall looks for stable 4-bit and 8-bit textures on opaque 3D polygons. It renders eligible pages at 1024 × 1024 from 256 × 256 sources. Known Rim Elm matches use the recipes below. Elsewhere it smooths edges and adds material detail where colors and patterns support it. Movies, sprite-only graphics, translucent effects and many text-like pages are skipped. Software mode uses original graphics. If you see artifacts, switch to **Original** and compare in the same spot.

### Rim Elm 4x

**Already have an outdoor Rim Elm gallery?** Open **Visuals → HD textures** at home. If you have matches, use your existing capture. If you have none, follow steps 1 and 2 of [scene capture](#rim-elm-pilot), save your progress and quit to the main screen.

1. Under **Rim Elm 4×**, tap **Compare**. Drag the divider to reveal more of the original on the left or the 4× rendering on the right. Use the arrows or the list for another palette. **Full page** shows the whole sheet. **Detail** zooms back in. You can preview before installing.
2. Return to **HD textures**. Choose **Ground** (3 known pages), **Buildings** (9), **Foliage** (5) and **Stone** (7) in any combination. All available groups start selected. A page can contain multiple objects. Only exact page and palette matches from the saved gallery qualify.
3. At home, tap **Build 4×** and confirm. Keep the app open until the installed count appears. Each build replaces your active pack, so keep the source file of any custom pack. Your gallery, disc and memory card stay intact. A failed build keeps the old pack.
4. Try **5× Clarity**, **Fixed**, **Sharp** and **Smart**. During play open **Settings → HD textures**. Use **Original / HD** while looking at the same path, then walk a few steps so the game draws it again. Leave the other settings alone. The **Original 1×** button changes the resolution and filters too.

Mistfall blends new material detail into the original colors at 1024 × 1024 and retains the transparency mask. Rising indexed matches during play mean the game has requested replacement pages. A page can match outside Rim Elm if it is reused there. Texture dimensions and GPU resolution are independent.

A full set can use about 96 MiB of decoded images plus up to 96 MiB of GPU copies. If entering town stutters, try a **Ground**-only build. Choose **Unmatched textures in HD → Keep original** to limit HD to the selected groups. Tap **Original** on Party to restore the game textures.

### Rim Elm pilot

Steps 1 and 2 capture a gallery for either pack. For [Rim Elm 4×](#rim-elm-4x), return to that section after capturing. Steps 3–5 build the older manual 2× pack with Scale2x edge smoothing.

1. Choose **Visuals → 3× Balanced** or **5× Clarity**. Under **HD textures**, tap **Capture on next Play**. This one-launch option is separate from CSV scanning.
2. Return to Play, load a save, and walk to a house in Rim Elm. Stay outside with a roof and grass in view. On the companion, open **Settings → HD textures → Save scene**. On a single screen, swipe across the game to reach Settings. The game can be paused.
3. **Gallery** shows up to 48 recently drawn pages, each decoded with its active palette. Tap one to compare **Original** and **2×**. Tap the image to zoom. A sheet can contain several objects, and a single scene may use several color variations. Categories are your own labels. Try one recognizable roof or wall first. Use **Select page** on one to sixteen pages. Tap the short ID to copy a full filename for custom art.
4. Save at a regular save point and quit the game. Open **Visuals → HD textures → Gallery → Build 2× pack**. Selections survive quitting. A successful build replaces the installed pack. Keep any imported pack file so you can restore it. The new pack starts enabled.
5. Relaunch and revisit the same spot. **Settings → HD textures** reports indexed draws matched during the session. Switch between **Original** and **HD** to compare. Watch the counter as you move. The upload match count can stay zero throughout this test.

**What stays local.** Saving a new scene replaces the previous gallery after confirmation. The installed pack is independent. The gallery only saves when you choose **Save scene**. An empty capture leaves the last one intact. No previews, game data or scans are uploaded by Mistfall.

A page match depends on the page contents and its palette. A changing palette, a page partly overwritten by animations, or data rendered directly into video memory can prevent a match. Try a stationary exterior before trying a moving object or effect. If colors look wrong, turn off the pack. Capture another scene only after you finish testing the first one.

### Export one HD report

1. With the saved [Rim Elm gallery](#rim-elm-pilot) and your pack enabled, walk outside near the same house for about ten seconds. An existing gallery works. Leave the CSV scanner off.
2. While the game is open, tap **Settings → HD textures → Export HD report**. On a single display, swipe to the companion first. The game can be paused.
3. Pick **Downloads** and tap **Save**. Wait for **ZIP saved** and the number of preview pairs. Share just `Mistfall-HD-report.zip` privately if you want help. Mistfall never sends the report automatically.

Every saved page has a matching filename in `original/` (256 × 256) and `enhanced/` (512 × 512). The enhanced version is the same Scale2x preview you can inspect in Gallery. These images show the decoded page and the pilot’s smoothing. The `rim-elm-4x/` folder adds regenerated 1024 × 1024 previews for known saved pages with an installed 4× match. The ZIP can reach around 61 MiB with all 24 pages. Imported artwork stays private even if its ID and size match. A regenerated image can differ from your custom file.

To measure a filter, walk for at least five seconds at normal speed after switching. The ZIP records up to 300 recent frame intervals, the median, the 95th percentile and how many intervals exceeded 1.5 times the target. Pause and fast-forward gaps are excluded. These measurements describe emulation timing. They do not measure GPU utilization.

During play, `report.json` includes automatic counters and library usage under `session.video.automatic`. The automatic library images stay private. `matches.json` covers the installed pack.

The ZIP also includes selections, categories, installed IDs, measured resolution, graphics settings and recent counters. It distinguishes replacement matches from GPU batches that used them. A batch can be hidden or offscreen. The report leaves out screenshots, CHD, BIOS, memory card, account information and file paths.

**Visuals → HD textures** also exports the gallery from home. Live counters are available only during play. If you see a stats-only warning, cancel and use **Capture on next Play → Save scene** to get previews. The ZIP is meant for review. Use **Build 4×** or **Build 2× pack** to install textures.

### Scan Rim Elm

1. Before launching, go to **Visuals → HD textures** and turn on **Scan on next Play**. Tap **Play** and load a memory-card save. This captures early uploads for one launch. For a shorter scan during play, choose **Settings → HD textures → Start scan** before entering the area.
2. Walk outside a house in Rim Elm. On a single screen, swipe to reopen the companion. In **Settings → HD textures**, compare the texture IDs and uploads with the draw and copy counters. A scene can reuse graphics already loaded in video memory. A movie can also play without adding IDs.
3. Choose **Stop scan → Export CSV**. Save `Mistfall-textures.csv` to Downloads. If there was activity without any texture IDs, choose **Export activity** for `Mistfall-activity.csv`. If there was no activity at all, resume the game and retry from launch.
4. Share the CSV with a short description of the route. An optional screenshot of that spot helps identify what to check. Keep your disc, firmware and memory card private.

Scanning works in GPU and software modes. It starts off by default and records up to 2,048 distinct filename and size combinations per session. **Resume scan** continues the current list. A fresh launch starts a new list. Stopping or quitting with a nonempty scan updates the saved report of that type. Activity reports and empty scans preserve the last texture list. Export either saved report later under **Visuals → HD textures**. Export before scanning another area if you want to keep both.

The first five columns are `filename,width,height,uploads,hits`. A zero in `hits` is normal without a matching pack. The CSV contains metadata only. One upload might describe a palette, several images or a temporary buffer. An ID alone cannot identify what appeared on screen.

- For direct-color replacement tests use rows with `kind=upload` and a GPU preset. For indexed artwork use the gallery filename. Raw VRAM upload IDs can represent packed indices and can give incorrect colors if replaced with an ordinary PNG. The coordinates show the first location seen. A `masked` row means all uploads of that ID required a mask check, which prevents replacement.
- A `page` row identifies a texture page by location and bit depth and counts textured draws. It has no replacement filename. The `summary` row gives totals, including video-memory copies and 24-bit movie writes. Do not add those totals to the individual rows.

### Try a replacement

While the game is closed, use **Visuals → HD textures → Import pack**. Pick a normal ZIP of compatible PNGs, or one PNG with the exact name from the scan, such as `vram-write-<32 hexadecimal digits>.png`. Keep the source file. A successful import replaces the entire installed pack, even for one PNG, and enables it. A rejected import leaves the previous pack in place.

Start with art you made or have permission to use. For a first test, preserve the original proportions and try an integer multiple of the reported width and height. Use the original filename. Generic PNGs and other emulators’ texture names will not match automatically.

Use **Original / HD** on Party or in the HD textures panel. Re-enter the area to reload art already in video memory. The replacement counter counts all session matches, including repeats. A match confirms the core found a replacement. Check the result visually for colors, seams, text readability and incorrect transparency. If a replacement causes problems, quit and disable it in Visuals.

## Saves and updates

Finish saving at a normal save point. Wait until the game has finished writing before pausing or closing. Choose **Quit → Quit game**, then **Settings → Export card** to keep a portable backup. This exports the whole card, including any other games on it. Store it privately with a new filename. Mistfall keeps its own card and never syncs it back to DuckStation automatically. Card import is disabled once a local card exists.

**Uninstalling or clearing storage removes the imported disc, personal BIOS, card, settings, texture pack, gallery and saved scan.** Keep the original files.

Tap **Update** on the home screen next to the installed version. Mistfall checks GitHub only after you open Updates. For a newer build, choose **Download update**, wait for verification, then **Install update**. Allow installs from the app if Android asks and approve the update in the system installer. If Android restarts the app during the permission change, open Update again to recover the verified download. The browser link remains available if needed. Android handles installation. The JSON backup under Updates contains editor choices, mods, profiles and favorite Arts only. Export your card separately.

## Source and credits

The [Android source and build guide](android/README.md) and [patch references](README.md#sources) are in this branch. The build uses [SwanStation at da9ec3d](https://github.com/libretro/swanstation/tree/da9ec3dfb4a286a55344b85914b94a56d5b501dd) under [GPLv3](https://github.com/libretro/swanstation/blob/da9ec3dfb4a286a55344b85914b94a56d5b501dd/LICENSE), [PCSX-Redux OpenBIOS](https://github.com/libretro/swanstation/blob/da9ec3dfb4a286a55344b85914b94a56d5b501dd/dep/openbios/LICENSE.txt) under MIT, the libretro API and [rcheevos](https://github.com/RetroAchievements/rcheevos/tree/1433173220a7eaede6a9ed7a18e94117be1821e0). [Build changes](android/native/prepare_core.py) expose the running disc identifier and renderer state, record texture matches and optional scan metadata, preserve the image during resolution changes, clear borders to opaque black and rename the library. [Notices](android/native/ThirdParty.txt) are also packaged in the APK. No retail disc, commercial BIOS or user saves are included.
