# Mistfall 0.5.0-alpha.15

## Alpha 15 · Combo Builder on the Thor

1. Back up your card, quit and update in place. Check **v0.5.0-alpha.15**, your card, patches, visual settings and controller bindings.
2. Choose **Settings → Preview battle → Combos → Power**. Vahn should show **Somersault → PK Combo**, **↑ ↓ ↑ ↑ ←**, **42 AP · 22 left** and **2 shared arrows**. Both HP panels should stay visible.
3. Switch goals. **Learn** should highlight new Arts. Browse both ways, then try **Damage** for Noa and **Heal** for Gala. Check the name, bar and AP. **Singles** should return to the usual moves. Close the preview.
4. In a real fight, use **Party** with **Live Arts**, then tap **Combos**. Check the active hero and AP before and after **Spirit**. If the bar is short, a single move or an explanation is expected.
5. Select a different suggestion. Enter its first two arrows in Attack. They should turn mint and the next should get a gold outline. Change one direction or clear the bar. Suggestions should follow your input and should never enter commands themselves.
6. Check the Arts that actually play, AP and any new Art notice. If the result differs, note the fighter, gear and exact arrows. A **Data only** report with a **Mark** before confirming can help diagnose it.

## Live portrait regression checks from Alpha 14.11

1. Back up the memory card and quit. Install over the existing app. Check **v0.5.0-alpha.15**, then **Settings → Preview battle → Victory**. Try **Back to battle**. The preview uses sample rewards and should leave your bestiary unchanged.
2. In the US game, choose **Settings → Companion layout → Enemy portraits → Live + loop**. Select **Balanced** and **PGXP geometry → Auto**. Keep Party on the lower screen. Start a **Data only** battle report before fighting Gimard alone. Stay on **Begin / Run** at normal speed for 40 seconds. Tap **Mark** immediately if you see a jump. Keep the game running for at least a second after the tap. Check both the card and the enlarged portrait. Watch for a one-tick freeze, missing wing motion or a sudden reduction in size that lasts for the rest of the shot.
3. Tap Gimard, look for **Live model**, then tap the picture to zoom. Watch for clipping, jumps or motion that differs from the game. Choose **Begin** and wait on the next command for three seconds. If an **Idle loop** appeared, check for forward playback without a reversal. Compare **Peak shift** and **Edge shift** at both sizes. Without a loop, the portrait should return to a still after the live view ends. Back out to **Begin / Run** and check that the live view returns quickly. Pause for five seconds and resume. That pause should not appear as a long live gap.
4. Tap the battle timer. Compare the totals against HP lost, excluding overkill. Try learning an Art and check for the alert and badge. Compare **Victory** with the EXP, gold, level changes and moves shown in the game. Wait for rewards to settle. Check **Last win** after returning to the field.
5. [Export the report](PLAY.md#export-a-battle-report) and run `python3 tools/check-battle.py --frames Mistfall-battle-report.zip`. Check the [portrait lock measurements](COMPANION.md#portrait-lock-measurements). A note about any visible jump helps because the ZIP omits companion portrait frames.
6. Check a group, fast-forward, pause, **Still**, reduced motion, a retreat and a single-screen fight with the companion hidden. Look for stable play without repeated capture, no victory on retreat and a recap available when you swipe back after a win. Confirm the next encounter starts without the previous lock. Check **Settings → Bestiary** after relaunch. Two identical foes in one win should add two sightings and one win.
7. At 538 × 469, verify the battery icon and percentage remain visible while changing 2× to 10×. Try a low battery or charging indicator. Compare 85%, 92% and 100% combat opacity. Check the lettering, portraits and HP bars stay bright. Restart and check that the saved choice returns.

### Reading the portrait check

- For each mark, compare **Before tap** and **After tap**. A large input shift with a hold and zero output shift means the guard kept the previous portrait. Look at gaps, queue depth and draw work alongside the output shift. Input and output have different framing. A short draw can still follow a long gap.
- Check **Within recording** for timing between samples. The cumulative totals in the summary can include time before you started recording. Pausing or leaving the shot should break the trace.

- Compare **Live pose checks** and **Frame expansions** with the visible motion. Look at the offline checker’s output for each **Mark**. A hold with no frame expansion means the outlier did not resize the rest of the shot. An unconfirmed pose played because a complete comparison was unavailable.
- Read **Missed captures**, **Draws delayed waiting for a pose** and **Live edge shift** together. Check the offline output for each mark. A jump with a large change in outline but no missed captures or delays needs a different investigation from a pause in delivery. A large shift alone can be normal motion.
- In `SUMMARY.txt`, compare **Live pacing** against the target of 30 draws/s. Look for gaps over 50 ms, especially those over 100 ms. Inspect **Live drops** and **Packet timeouts**. Cleared frames can occur on a camera change. A marked reading in `report.json` helps locate a burst of late frames. The saved loop has a separate timing probe.
- Check that the loop search stops at or before 120 requests. A long idle can have many more real captures. Check live received, drawn and dropped counts against the capture total. A saved loop should have 30–90 forward steps over one to three seconds and a locked scale. Check that `returnTrip` stays false.
- Check the selection result. Strict rejections cannot exceed candidate windows. A relaxed loop should have every strict candidate rejected. When no loop is available, check for the reason and PGXP readings on raw captures.
- For the same battle, compare the center and edge **peak** pairs in `SUMMARY.txt` with **Peak shift** and **Edge shift** in combatant details. The mean, peak and wrap each compare the same loop before and after framing. The wrap is the jump from the last step to the first. Record equal or larger values too. A lower peak alone cannot verify smooth playback. Check the probe’s longest gap and skipped steps separately.
- Compare the count of steps using fractional coordinates to the count with PGXP enabled. If practical, repeat with PGXP off in a new session. Both counts should then be zero. The before-and-after pairs compare framing within a loop. Real animation and camera changes can move the silhouette with either setting.
- A pending or failed lock has no before-and-after pair. If the report ends at pending, leave Party visible longer on the next attempt. A failed lock should keep a still. A lineup with no loop can omit the lock entirely.

### Desktop checks and earlier Thor readings

The 14.10 Thor report contained five marks and eight holds. Its largest measured output shift was 10.20 px. During the recorded live intervals, 13 gaps exceeded 50 ms in 36.01 seconds. On 14.9 there were six in 36.73 seconds. Those figures exclude gaps already counted at the first sample.

For 14.11, comparisons against 14.10 gave identical distances and wrap values across 2,490 synthetic poses. The desktop median cost per outline comparison fell from 0.468 to 0.025 ms on adjacent wing poses over seven runs of 900 poses. This benchmark measures one calculation.

A separate simulated clock test ran eight starting phases of 1,080 poses per refresh rate with jitter, missed callbacks and short UI stalls. At 60 Hz, late drops went from 65 to 12 and gaps over 50 ms went from 201 to 152. Mean simulated delay rose from 154.6 to 158.4 ms. At 120 Hz, late drops went from 39 to zero, long gaps from 103 to 99 and mean delay from 150.5 to 149.6 ms. These are stress tests. Use a Thor recording to evaluate the device.

The 14.9 Thor report had 25 changes above 6 px in 1,094 measured live pairs, with a peak of 30.81 px. Seven of eight marks had a change above 6 px inside the preceding sampled window. Only one had a draw gap above 50 ms. The reports contain counters and cannot establish the cause of an individual jump.

In 14.10, synthetic PNG tests on Skia canvases for the card and enlarged view at simulated 60 and 120 Hz held isolated shape and span spikes for one tick. The next normal pose retained its expected width of 46 px. Sustained movement still advanced, and gaps in the emulator frame sequence prevented a hold across missing data. These checks do not establish Thor performance.

A 14.8 Thor report showed 19 gaps over 50 ms during 38.47 seconds of live drawing. Four marks fell within the same live shot. In the busiest 3.79 seconds the source delivered 109 poses across 226 emulator frames, four below the expected count.

A desktop comparison used the observed sample intervals and varied the placement of missing poses and display callbacks across 48 simulated runs per version at 60 and 120 Hz. Gaps over 50 ms averaged 4.31 per run on 14.8 and zero on 14.9. Estimated mean capture-to-draw delay rose from 97 to 133 ms. These runs used synthetic poses and estimated packet timing. Additional tests with delivery jitter and more missed poses still produced longer gaps. Test on the Thor to see how the change feels.

The 14.7 Thor recording showed 227 dropped poses out of 1,593 received. In a two-second window the companion drew 20 of 60 poses while the game reported 100% speed. The saved loop advanced at 29.8 steps/s in the probe.

The 14.8 test in Chromium at 538 × 469 used 200 synthetic three-pose packets at 100.55 ms intervals with controlled timestamps. At both 60 Hz and 120 Hz, 14.7 drew 504 of 600 poses and 14.8 drew all 600. The longest gaps improved from 100 to 50 ms at 60 Hz and from 108 to 42 ms at 120 Hz. In separate wall-clock tests under load, delivery stalls still caused drops. Only a new device recording can confirm Thor performance.

The 14.6 Thor report had 120 distinct poses in 4,024 ms and no saved loop. Its zero PGXP step count could not establish whether the raw capture used PGXP. The 14.7 checker still matched 1,931 comparisons in that ZIP.

The 14.7 desktop test replayed the timing of all 188 battle samples using synthetic shapes. All three runs produced 644 source frames and 214 complete live batches. The regular motion yielded a strict 48-step loop. Slow scale drift yielded a relaxed 33-step loop despite 3,721 strict rejections. Alternating extreme positions yielded no loop and retained all capture diagnostics. A Chromium test at 538 × 469 covered 44 simulated report views, zoom, ownership checks, the live-to-loop transition, a stalled feed, reduced motion, pause and KO. These tests do not establish frame pacing on the Thor.

The 14.6 host test passed 64 fractional camera positions through SwanStation’s actual PGXP lookup. The same rigid shape rendered identically every time. Replaying the 107 battle readings from the 14.5 device report with a synthetic 72-step motion produced one 2.4-second forward loop. The browser check exercised 30, 48 and 90 steps, zoom, resets and reduced motion. A clean 90-step run observed every step and one skipped timeline step in 3,050 ms. Timing varied under load. Across 1,917 synthetic transitions, edge measurements matched an independent nearest-pixel calculation. The checker retained the same results on five earlier device reports.

The 14.5 Thor capture selected 48 steps over 1,600 ms with a reversal every 800 ms. The center peak fell from 4.08 to 0.07 px. The timing probe measured 29.9 steps per second with no skips, yet the player still saw jitter. That version did not measure edges or report PGXP use.

The bundled 14.5 interface ran in Chromium at 538 × 469 and 960 × 720 with synthetic 30- and 60-step strips. In the 60-step case, mean shift fell from 3.63 to 0.06 px, peak from 3.82 to 0.12 px and wrap from 3.82 to 0.06 px. Playback, zoom, pause, reduced motion, KO, replacement and stale capture checks passed. These numbers describe the synthetic fixture only.

The Alpha 14.5 checker produced the same output as the previous checker on four Thor ZIPs spanning 14.1–14.4. Synthetic 14.5 checks covered a full 2,400-sample report, state changes, matching step counts, numeric limits, missing fields and mixed results where one movement measure fell while another rose.

The Alpha 14.4 Thor report showed a 56-step forward-and-back loop lasting 1,867 ms. The probe saw all 56 steps at 29.9 steps per second. The longest gap was 34 ms and the probe skipped no steps. Before correction the center moved up to 5.00 px per step and 1.50 px at the wrap. That version adjusted 38 steps without measuring the result. Use both readings from a single 14.5 loop when judging the lock.

The Alpha 14.3 Thor report captured 60 distinct Gimard poses and looped just 12 of them in 400 ms. The probe saw 60 changes in 2,011 ms with no skipped steps. The report did not contain the portrait frames.

Alpha 14.4 tests replayed the timing from those 78 battle samples with synthetic poses. An early 12-step match during a simulated camera pan produced a two-second loop. The selector also passed repeated swings, held frames, alternating two-pixel offsets, static poses, size limits and camera cuts. Chromium exercised the maximum position adjustment at 12 screen sizes. The first playback run missed one step, then 30- and 60-step runs passed at 538 × 469 and 960 × 720. Verify appearance on the Thor.

Alpha 14.3 desktop checks used synthetic poses for repeating swings, camera pans, held frames and missing draws. A replay using the timing of 154 Thor battle samples and a simulated 15 Hz source produced a one-second forward loop with 15 held steps. Chromium exercised 12, 29 and 60 steps at 538 × 469 and 960 × 720. The longest loop advanced 59 times in two seconds in both tests. Some shorter runs showed gaps and missed probe callbacks. The solo tile grew from 85.6 to 95.6 CSS pixels at 538 × 469. Layout checks covered 12 screen sizes. Actual motion and capture cost on the Thor still need verification.

The Alpha 14.2 Thor report showed 18 distinct images and 24 changes in 2,010 ms. An average near 12 Hz still looked choppy on the companion. The game images show a moving camera during Begin / Run.

Alpha 14.1 desktop checks include the wide camera prompt, skipping the hero close-up, interrupted capture, repeated frames and retries. Replaying 768 samples with reconstructed result packets reproduced the recorded battle statistics and victory readings. The simulated Android bridge exercised the battery badge and speed selector on 16 screen sizes. A later Thor recording confirmed all six poses under Alpha 14.1.

Desktop checks used the US reader fixtures and a replay of a recorded fight. Result-phase counters were reconstructed from the recording’s numeric evidence. The replay covered the 538 × 469 layout, 99 HP dealt, 56 taken, 83 seconds, three new Arts, 42 EXP, 15 G and a level-up. A separate synthetic test checked the animation timeline and reduced motion. Native tests cover repeated capture, bounded retries and the still fallback. Visual quality and performance on a physical Thor remain unverified.

## Learned Arts and compact combat

1. In landscape with **Live Arts** selected, start a fight with Vahn alone. Check for his card on the left, arrows on the right and the enemy above. Tap Gimard to compare the larger picture with the one on the HP row.
2. Start **Party → Battle report → Data + game images → Start recording**. Compare a known Art with one you have yet to learn. Use a new regular Art and wait for the game to register it. Mark the change and check **All Arts** for the updated count. Super Arts should have no badge.
3. Return to the field and export the recording through **REC · Report**. Check `view.viewport`, `readings.party[].learned` and `view.arts.learned` in the ZIP. Load another save and compare its own Arts with the guide.

The desktop tests use simulated memory and a browser. They cover all 45 learned IDs, changing lists during play, invalid data, 16 landscape sizes and a portrait layout. A physical Thor check of the new badges remains open.

## Other battle checks

1. Back up the card, quit and install the update over the existing app. Check **v0.5.0-alpha.15**. Choose **Settings → Preview battle**. Damage switches from Vahn to Noa and Heal switches to Gala. Verify the selected Arts change and enemy HP stays visible while you scroll.
2. Start a report with **Data + game images** on the US game. Leave **Party** open in **Live Arts** mode and fight Gimard. Compare name and HP. After several seconds, tap Gimard and check whether **Portrait** says **In-game model** or **Illustration**. Check framing, colors and any extra geometry. Close details.
3. Mark the Attack screen, use Spirit, then mark the next Attack screen. Compare AP and the number of arrows with the game. Enter one direction, check the highlighted starts and cancel. Try switching heroes. Check that **All Arts** stays on the selected hero. Return to Party.
4. After combat, check that the field replaces the turn list. Export the ZIP. The checker reports which source appeared on visible enemy cards and whether the command hero matched. The ZIP omits portrait pixels, so mention any framing issues separately.
5. If available, try a formation with duplicate enemies, a different species, a guest or a boss. Compare Original and HD. Check the paused companion on a single display. An icon is an expected fallback when the mesh or texture cannot be identified.

### Desktop checks and limits

Synthetic US memory exercises input widths, Spirit, Rot, Mettle Gem, a book, enemy glyphs, actor slots and HP. The native renderer was checked with synthetic packets and a purpose-built test CHD on a Linux SwanStation host with HD off and on. Layout checks use a simulated WebView bridge. These checks cannot confirm actual game portraits, attack-bar decoding, timing or performance on an AYN Thor.

## Battle report check

1. Back up your memory card, quit the game and update in place. Confirm **v0.5.0-alpha.15**. Check the globe next to Mistfall where the companion title fits.
2. Follow [Export a battle report](PLAY.md#export-a-battle-report) with images. Keep Party visible at normal speed. Pause on the target list, mark it, resume, take damage and mark the new HP. Finish the fight and walk a few steps.
3. Cancel the first save. Retry, save to Downloads and review the ZIP. Match MARK rows to the corresponding images and JSON samples. Compare HP and turn with the game. Check `lag_ms`, missed images and loading rows. Keep zero-battle reports for investigation.
4. Clear the recording, try **Data only** and verify there are no images. Quit the game before export, then save from Settings. Try the hidden single-screen companion and verify that readings continue and views return when you swipe in.

### Alpha 12.1 desktop results

- The signed release build passed the reader, ZIP, recorder, companion, HD report and update checks. Alpha 12 and 12.1 have the same package name and signing certificate.
- With synthetic game memory and the bundled UI in Chromium, the checker matched 38 raw and 38 displayed values, then flagged a deliberately incorrect Vahn HP value at the marked sample. Touch checks included both capture modes, switching tabs, stopping, clearing, canceling and retrying.
- Actual Android image capture, the save picker, a retail fight and dual-display performance still need a Thor check.

## Alpha 12 quick check

1. Back up your card, quit and update over the existing player. Check **v0.5.0-alpha.15**, your saved game, controller mapping, HD library and graphics settings.
2. From Play, open **Settings → Preview battle**. Check the three new portraits, tap **Damage**, then **Heal**. Look for red and green numbers. Tap an enemy and a portrait. Check **Field** for the new Genesis Tree and EXP bars. Reset the sample and use **Play** to exit.
3. Start a real US save. On **Party**, compare hero names, HP, MP, gold and EXP remaining with the game. A new game should have only Vahn in the roster. Ignore the other heroes in the background painting.
4. At normal speed, enter a fight. Check the enemy count and names against the target picker, who is outlined in gold during commands and actions, and any status effects. If a name fails, the HP gauge should remain. Watch an enemy take damage, heal a hero and check for KO. Tap an enemy during the fight and watch the values change. The details should close when the actor goes away.
5. Open a hero's **Arts** list and finish the battle. Confirm Arts stays open. Go back to **Party**. The enemy bars should be gone, EXP should reflect the reward and the full texture row should return in Auto. Check Original and HD.
6. Try **Settings → Companion layout → Party first**, **Compact** cards and **Large** text. Quit and relaunch to check persistence. Test a single display by swiping into the paused battle and back to the game. Tiny screens may scroll vertically.
7. If anything looks wrong, use **Mark** in a battle recording. A short note about what the game displayed also helps.

### Alpha 12 desktop results

- The Java reader and platform-independent companion model passed 89 synthetic readings, including field transitions, one to five foes, damage, healing, KO, actor changes, invalid reads, pause and recovery. Separate reader tests exercise EXP, status flags, phase selection, optional names and invalid pointers.
- Chromium with a simulated Android bridge exercised the bundled interface at 17 sizes between 320 × 600 and 1280 × 720. The default layout fit three heroes and five foes at 640 × 480, 720 × 540, 960 × 720 and 1080 × 810. Touch checks covered the preview, details, Arts, settings persistence, texture folding and a single display.
- The APK build checks the embedded UI and signature. All retail game readings, Android installation, actual dual screens and performance still need a Thor check.

## Alpha 11 quick check

1. Back up the card and quit. From Alpha 10, use **Update → Download update → Install update** or install [Mistfall.apk](https://github.com/whostolemymfname/mistfall-legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk) over the existing app. Check **v0.5.0-alpha.15** and your saved game, installed pack and gallery.
2. Select **5× Clarity**, **Fixed**, **Sharp**, **Smart** and **Game textures → Original** in Visuals. Leave scanning and capture off. Start a game, load a save and walk outside. Check that Active stays at zero.
3. Tap **HD** in Party while standing near a wall or path. Walk around for 10–20 seconds, then enter a house. Tap the [counters](PLAY.md#automatic-hd). Check for automatic builds or reuse. If your pack already matches, look for active pack pages and try another area. Watch speed, sound, text, colors and seams in a battle, the menu and a new town.
4. Switch **Original → HD** in the same spot and move a few steps each time. Check that Active drops to zero in Original, Storage stays put and the measured resolution and filter are unchanged. Repeat on a single screen by swiping in. Check **Original 1×** separately and return to **Enhanced**.
5. Save and quit with HD selected. Relaunch and revisit the same area. The choice should persist. Look for **Reused** on the detail panel when an eligible saved automatic page returns. With an installed pack, try **Unmatched textures in HD → Keep original**, then return to **Auto 4×**.
6. Optionally export an HD report while playing and inspect `session.video.automatic`. After quitting, cancel **Visuals → HD textures → Clear library** and verify the saved count remains. If you choose to clear it, check that only the automatic library goes away. The card, pack and saved gallery should remain.

### Desktop results

- Replaying 39 decoded Rim Elm pages through the worker reproduced all 24 known 4× results, enhanced 5 additional pages and skipped 10. A second pass loaded all 29 saved results from disk. This measures eligibility on a capture. Visible results depend on the current game draws.
- Mesa GLES and synthetic 4-bit and 8-bit discs exercised the indexed renderer. Desktop JNI tests checked cold generation, reuse on relaunch, mixed pack and automatic pages, 5× PGXP with Smart and a temporarily reduced adaptive scale. The restored Original and HD frames each matched their starting pixels exactly.
- Chromium tested the live switch and status panel at 13 viewport sizes with a simulated Android bridge. The tests include persistence, library clearing, software fallback, single-screen play and the separate 1× preview. Physical Thor performance and real-game coverage still need verification.

## Alpha 10 quick check

1. Check your existing gallery and card, then try **Update** at the new repository address.
2. Open **Visuals → HD textures → Compare** on a [saved Rim Elm scene](PLAY.md#rim-elm-pilot). Check **Detail** and **Full page**, switch palettes quickly and drag the split in both directions. Check small single-screen windows too.
3. Try **Ground** alone, then all matched groups. Confirm the installed count follows the build count and HD starts enabled. Cancelling a replacement must preserve the old pack.
4. At Fixed 5× with Sharp and Smart, revisit the exterior. Switch between **Original** and **HD** in **Settings → HD textures**. Check grass, paths, roofs and doors for color leaks, shimmering, seams or pauses when moving. Keep the scale unchanged. Watch indexed matches. Enter a house and return, then test a battle and menus.
5. Export the HD report while playing. Check `rim-elm-4x/` for relevant 1024² pages, `matches.json` for use and `report.json` for timing. Rebuild a legacy 2× selection and verify the 4× installed count clears.

Desktop verification used a 39-page capture with 24 matches, including 3 ground, 9 building, 5 foliage and 7 stone palettes. The JVM test checked transparency and report contents with a passthrough PNG encoder. Mesa GLES resolved all 32 stripes on an eight-texel quad at 4× internal scale and kept all 24 pages resident across six redraws. Chromium exercised comparison, selection and live switching with a simulated Android bridge. Physical device performance and Android bitmap encoding still need a Thor check.

## Alpha 9 quick check

1. Back up your card and install over the built-in player. Confirm **v0.5.0-alpha.15** on Play and check your previous filter, patches, card and HD pack.
2. In **Visuals**, use **5× Clarity**, **Sharp**, **16:9** and **Fixed 5×**. Walk past a fence in Rim Elm. In the companion’s **Settings → Screen filter**, switch between **Crisp** and **Smart** and repeat the walk. Compare motion, fine lines and text. Try **Sharpen → Mild** and look for **Smart+** beside the frame size.
3. Try **Original 1×**, then **Enhanced**. Quit and relaunch to check the filter persists. Try the same controls on a single screen. Check movies, menus, battle HUDs and transitions for stale pixels or new borders.
4. Turn on **Adaptive** and play a demanding area at normal speed. The scale should hold on brief dips and change in single steps after sustained slowdowns. Fast-forward must not trigger a change. Return to Fixed before comparing filters.
5. Enable **Dim lower screen → After 1 min**. Leave the companion untouched during play. Confirm only the lower panel darkens, then tap Arts to wake it. Check pause, background, single screen and turning dimming off.
6. After changing filters, play at normal speed for at least five seconds before [exporting a report](PLAY.md#export-one-hd-report). Check for the selected output, actual Smart and sharpening flags, HD matches and frame timings.

## Companion and battery checks

1. Back up the card and update over Alpha 8.1. Check that the saved gallery, installed textures and card are still present.
2. Start Play. Compare the battery beside **Arts** with Android. Check Party, Arts and Pause. Plug in and unplug the charger below full charge. The bolt should track active charging. At 20% or below, look for amber when discharging.
3. Switch away and return. Check the current reading, switch to single screen and swipe to open the companion. The game image should have no battery overlay. Quit and check that the badge disappears.
4. Export an HD report while playing and extract the entire ZIP. Check the first original PNG and the corresponding enhanced PNG. Battery status should be absent from the ZIP.

## HD report checks

1. If upgrading from Mistfall Play Alpha 8, back up your card, quit the game and tap **Update → Download update → Install update**. Verify Android offers an update, the new label reads **Mistfall**, and the gold name fits over the globe. Check the card, game, settings, installed pack and saved gallery.
2. Follow [Export one HD report](PLAY.md#export-one-hd-report) in Rim Elm. Try canceling the picker first, retry, then wait for **ZIP saved**. Share just that ZIP for review, without unpacking it.
3. Verify both PNG folders have the same filenames and match the gallery count, including unselected pages. Compare `gallery.csv` with the selection in `report.json` and the installed IDs in `installed.csv`. Try pausing before export, and test a single display. Opening the picker should preserve settings.
4. Export from home and check for `session: null` and no live matches. With no gallery, confirm a warning appears before creating a stats-only ZIP. Saving or canceling a report should leave the gallery and pack unchanged.

## Earlier feature checks

1. Export a card backup, then update over the existing app. Confirm the globe icon opens Mistfall and the home screen says **v0.5.0-alpha.15**. Focus Settings with the controller. There should be space above its border on both displays.
2. Tap **Update**. When this is the current release, expect a current-version message. Check offline behavior and retry. Once a newer signed version exists, verify the download, Android confirmation and cancellation. Back out of the installer to test that your game and card stay available.
3. Try the [Rim Elm pilot](PLAY.md#rim-elm-pilot). Capture one exterior, compare a page in both modes, assign a category and select it. Save normally and quit. Confirm that your selection remains and build the pack. Return to the same position at 3× or 5×. Look for an increasing **indexed draws matched** counter and compare the roofline or wall with the pack enabled and disabled.
4. Repeat on one screen. Check that opening the gallery leaves the game paused, that the capture option resets next session and that an empty capture preserves the previous gallery. Check text, transparency, speed and color. Export an HD report while still in the game. Keep disc, saves and BIOS private.

## Graphics and control regression checks

1. Export your card and install the signed update over Mistfall. Select **5× Clarity**, **Sharp**, **Crisp** and **PGXP Auto**. Compare a roofline in Rim Elm using **Settings → Original 1×** and **Enhanced**. Move slightly with each switch. The first line should return to 5×. Quit during Original preview and verify that Play still shows Clarity.
2. Try **Edge AA** on a diagonal and check that the readout shows it. Compare JINC2, Sharp, PGXP Precise and Off in town and battle. Check text, shadows, audio, frame pacing and the reported speed. Try Smooth movie colors during a 24-bit movie. It stays at native resolution.
3. [Scan from launch](PLAY.md#scan-rim-elm) without a pack. Load a save, go outside in Rim Elm and watch the upload and draw counts. Stop and export. Check the texture rows, zero hits and summary. If IDs stay at zero despite activity, export the activity report instead. After quitting, verify that the saved report matches. Repeat on one screen. The next session should start with scanning off.
   - Start a separate scan after a scene has loaded. Watch for draws with no new IDs. A scan with activity alone should preserve the earlier texture CSV. An empty scan should disable export for that session.
   - In **Settings → Controller mapping**, swap A and B. Confirm the actions change immediately. Move fast-forward to R3, then a trigger. One press should toggle once, even if held. Check a D-pad binding on the left stick as well. Reopen the app to check persistence. **Reset defaults** should put fast-forward back on L3 and leave R3 unassigned.
4. If you have compatible artwork, import it in **Visuals → HD textures**. Verify a cancelled or invalid replacement leaves it installed. Check the match counter with the pack enabled, then disabled, entering the same area each time. The running total should stop increasing when disabled. Reload the area when comparing.
5. If reporting a problem, include the app version, where you stood, your graphics choices and the first two lines of Settings. For the Rim Elm texture pilot send only the HD report ZIP.

## Check the update on the Thor

1. Export a backup of the card, then install over the existing Mistfall. Confirm the CHD and card are still available.
2. Start Balanced in Rim Elm. Under **Settings → Aspect ratio**, switch from 4:3 to 16:9. On a full 1080p display the picture should widen from 1440 × 1080 to 1920 × 1080. Compare a battle and a menu. Check Fill, then choose your preferred mode and verify it survives Quit and Play.
3. In a 3D field, switch **3D resolution** from 3× to 1× and 5×. The dual-screen panel should stay open. For a 318 × 220 view, expect 954 × 660, 318 × 220 and 1590 × 1100. Screen dimensions stay fixed. Walk after each switch. Compare Sharp, Smooth and xBR, then Crisp and Auto. Quit after saving, check the last scale on Play, relaunch and compare the measured size. Try 4× and 6× if speed allows.
4. Tap and hold Play, Settings and Party. Only the pressed control should light up. Check both game edges during play, after touching the companion, and after returning from another app. Android bars revealed by an edge swipe should disappear again.
5. Tap the number beside **≫**, step through 2×, 4×, 6×, 8× and 10×, then choose 1×. Verify sound returns. Try 1.5× and 3× too. Check the measured percentage and L3 toggle. Disable the fast-forward key and confirm the touch toggle still works. Switch apps during fast-forward and check playback returns to normal. Repeat in single-screen mode.

6. Confirm the Patches banner shows the lion. With Fast Boot on, Play should skip the OpenBIOS logo. Try Show BIOS for comparison. Check the opening balance against the game menu and compare again after the first reward. Verify 500 G displays normally later.
7. Optional online check with a clean card. Sign in under Settings, start Original and check for Softcore active. Compare progress and one legitimate unlock with the website. Quit, verify sign-in persists and confirm Play patched says achievements are off. Test Sign out and verify normal offline play.

## First test on the Thor

Use your own US SCUS-94254 CHD and keep the original card. Start with a fresh game or an expendable copy. [Installation guide](PLAY.md).

1. **Boot.** With both screens active, open Mistfall on the upper display. Choose CHD. Cancel once and retry. Confirm the title and the default 3× Balanced, Original and Dual screen settings. Tap Play. Check for the title screen, music, working D-pad and Cross. For a black screen try 1× Compatibility and your own US BIOS.
2. **Two displays.** The game should stay on top. Touch Party and Arts below and verify the controller still reaches the game. Pause, resume, cover the lower panel and return. If the lower panel never appears, swipe across the game and report the Thor firmware and display mode.
3. **Live data.** Load a regular save or reach the field. Compare party level, HP, MP and gold. In battle check AP, foe damage and party order. Tap a hero's Arts button. Compare AP after Spirit. Check that the party returns after the fight. Menus or unmapped modes can show a waiting screen.
4. **Save round trip.** Make a normal save into a spare slot. Wait for the save to finish. Quit, export the card under a new filename and close the app. Relaunch and verify you can load it. Compare the original DuckStation card against your backup. Avoid overwriting your original files.
5. **Patch toggle.** On a copy of one save, compare the same battle with Original, Restored via Play patched, and Restored via Play original. Restored should raise EXP roughly a third and double battle gold. Check that the original run returns to baseline. Do not save over the baseline.
6. **Single display.** Choose Single from the companion or launch with Single screen. Swipe on the game to pause. Swipe right on Party to resume. Check the touch controls and Quit confirmation. Repeat after a sleep and wake cycle.
7. **Performance.** Compare one town and one battle at 1×, 2×, 3× and 5×. Note the actual renderer, speed percentage, audio breakup and visual glitches. Avoid treating a 100% reading as a higher game frame cap.

## Artwork checks

- Cold-start the app. Tap to skip the orb and gold lettering. Check the battle scene behind Play, the four shortcuts, and the wide cover in Patches. Switch back to Play and confirm the splash stays dismissed. Launch the game. The upper display should remain clear of artwork.
- Confirm the Genesis Tree appears behind Party and faintly behind Arts. All three heroes are part of the painting. Only Vahn should have a card and Arts selector at the start. Check the three badges in Settings → Preview battle. Tap the Arts star twice and confirm that the empty outline and gold favorite are easy to tell apart.
- Recheck the pause and fast-forward icons on the lower display. During a battle, check both enemy gauges remain readable. On a single screen swipe to open the companion and check that Resume returns to play.

## Verified outside the Thor

- The [Smart GLES test](android/tests/boot/smart.cpp) used a synthetic 1590 × 1100 source on a 1920 × 1080 target. Smart preserved all 53 vertical and 55 horizontal one-pixel bars. Crisp missed one horizontal bar. Checks included exact 1× and 2× enlargement, reduction, orientation, stale padding, borders, sharpening limits and shared GLES state.
- Desktop JNI tests on synthetic 4-bit and 8-bit scenes exercised both HD palettes, 5× → 4× → 3× → 4× → 5× changes with simulated speeds, 1× preview, Enhanced and all output modes. Browser tests covered the controls at 13 sizes. These tests cannot predict Thor battery life or performance.

- The battery tests cover unknown, zero, low, full and charging readings, duplicate events and hiding the badge on exit. Chromium checked 104 layouts with simulated readings across 13 sizes in dual and single modes. Physical battery events still need a device check.
- Alpha 8.2 exported all 48 original and enhanced pairs byte-for-byte against gallery previews. Six synthetic JNI reports covered 4-bit and 8-bit scenes with zero, one or two installed pages. All 24 PNGs decoded at the expected sizes and preserved the two palettes. Per-page matches and GPU batch counts survived HD toggles and reset on launch. The desktop test used a substitute for Android’s pack encoder.
- Chromium with a simulated Android bridge checked the HD report flow and panel widths from 320 to 1280 CSS pixels. These checks exclude the Android picker and physical display behavior.

- Mesa GLES rendered two test quads using the same packed data and different palettes. Matching the first page produced 40 stripe transitions at 5×, kept 800 original pixels under transparent PNG samples and preserved all 1,600 pixels on the other palette. Both 4-bit and 8-bit runs passed all four filters and live pack switching.
- An offline JNI test captured synthetic 4-bit and 8-bit scenes, built the 2× pack with the Java gallery and measured indexed matches on the next boot. The Android bitmap encoder was substituted. JVM tests also checked preview colors, malformed gallery records, pilot size limits, update version checks, package name, signing identity, download integrity and progress. Installer and HTTPS simulations used test data.
- Chromium with a simulated Android bridge exercised capture, labeling, preview, selection, pack install and update states. At eight widths from 320 to 1280 CSS pixels, the launcher kept at least 13 pixels between Settings and the tiles above.
- The signed APK was built for ARM64 and checked for v2/v3 signatures, matching upgrade certificate, DEX checksum, alignment, release metadata, bundled assets and exactly the Internet and request-package-installs permissions.
- JavaScript tests covered 20,480 combinations, 7,680 incompatible sets, 60 Arts, card parsing, launch choices, controls and persistence. Chromium with a simulated Android bridge checked the live resolution panel from 320 to 1280 CSS pixels wide.
- Java probes covered the 500 G opening seed, unchanged game RAM, subsequent balances, party and enemy data, card storage, player input and playback timing.
- Linux Mesa and the bundled OpenBIOS booted an original synthetic CHD. The test program started at frame 183 with Fast Boot versus 556 with the intro. The 318 × 220 triangle test measured 176 distinct edge positions at 1×, 528 at 3× and 803 at 5×. The probe also covered 4×, 6×, xBR, output sampling and software fallback.
- A synthetic 8 × 8 upload rendered a 40 × 40 replacement with 40 stripe transitions at 5× on Mesa GLES. The same pattern survived Edge AA. The test also covered live pack changes, disabled scans, session reset, CSV counts and matches. The geometry probe switched JINC2, PGXP, movie smoothing and Original preview and measured the same edge count after restoring 5×.
- The synthetic upload test recorded three masked transfers that the earlier scanner missed. The JNI probe also counted three copies without inventing a texture ID. The resolution change added no full-frame ID. Controller tests covered duplicate trigger reports, simultaneous input, L3, remapping while held and reset. Simulated Android controls and both scan exports were checked in Chromium.
- JVM tests checked PNG and ZIP validation, failed imports, pack replacement, recovery and scan persistence. The JVM tests substitute the final Android bitmap encoder. Chromium with a simulated bridge exercised the scan and export menus at eight widths from 320 to 1280 CSS pixels.
- The offline JNI probe used the real rcheevos client, a synthetic CHD and canned HTTP responses for login, token errors, session setup, a Softcore unlock, unknown games, immediate exit after the last award, logout and stale replies. A separate mocked worker check verified signed-out and patched games skipped identification. No user credentials or live unlocks were used.
- Still to verify on hardware are the Android install prompt on a future release, launcher masking, retail palette matches, Thor rendering and speed with the retail game, Android PNG decoding, actual Legaia replacement matches, the opening balance against your menu, Android Keystore, online service acceptance and real unlocks.

## Repeat the desktop boot probe

Use Linux with g++, CMake 3.x, Mesa EGL/GLES development packages, Python 3.12 with pycdlib and chdman. Run from the project root. The test builds a small original PS1 program and disposable disc. No game or firmware dump is needed.

```sh
source_dir=$(python3 android/native/prepare_core.py android/build/desktop)
cmake -S "$source_dir" -B android/build/linux -DCMAKE_BUILD_TYPE=RelWithDebInfo -DGIT_HASH=da9ec3df -DGIT_VERSION=da9ec3df
cmake --build android/build/linux --target swanstation_libretro --parallel 4
bash android/tests/boot/run.sh "$source_dir" "$PWD/android/build/linux"
# Also requires ImageMagick for the generated stripe pattern
bash android/tests/boot/textures.sh "$source_dir" "$PWD/android/build/linux"
bash android/tests/boot/indexed.sh "$source_dir" "$PWD/android/build/linux"
```

The core may log that there is no disk control interface. This host supports one disc. The probe verifies the disc identifier, code execution, nonblank frames, audio, scaled GPU targets, GL errors and patch writes.


## Repeat the offline RetroAchievements probe

Use the same Linux core and the Android build’s extracted rcheevos sources. Use JDK 17+ with JNI headers and set JAVA_HOME if necessary.

```sh
python3 -B android/tests/retro/run.py android/build/swan/rcheevos-1433173220a7eaede6a9ed7a18e94117be1821e0 android/build/linux
```
