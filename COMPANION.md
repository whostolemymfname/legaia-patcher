# Party and Arts

**Try it now.** On Play, open **Settings → Preview battle**. Tap **Damage** twice and **Heal** once. Switch to **Field** to check level progress. The reset arrow restores the sample and the sliders open **Companion layout**. Tap **Play** to return. The preview uses sample enemies and test numbers. It runs offline without opening your game or card.

![Vahn and the live move list in landscape](docs/companion-solo.jpg)

*The live layout at 538 × 469 with simulated combat, battery and texture readings.*

## During a fight

Leave **Party** open on the Thor's lower screen. **Live Arts** puts enemy HP above the party and the current fighter’s directions. **Enemy HP** restores the previous enemy-first layout. **Party first** keeps the Genesis Tree and puts heroes above the enemy row. Existing Party first preferences are preserved. None of these changes interrupt the full **Arts** guide.

| What you see | What it means |
| --- | --- |
| Gold border and corner | The game is taking that hero's command or that combatant is acting. The indicator clears when the phase is unclear. It does not predict who goes next. |
| Enemy name and percentage | Up to five enemy slots. **Foe 1** and similar labels appear if a name is unreadable. A living enemy with very little HP still shows at least 1%. |
| Red or green number | Net HP lost or gained over about 1.6 seconds of real time. Fast-forward can combine several hits or heals. |
| Amber HP bar or KO | At or below 25% HP, or zero HP. The standing count excludes enemies at zero HP and enemies turned to Stone. |
| Status warning | Mistfall recognizes Venom, Toxic, Stone, Rot, Numb, Sleep and Curse. Tap the portrait or enemy to read all detected effects and exact stats. |
| Arts and AP | Tap the hero's Arts button to jump to their move list. Custom display names keep the original portrait and Arts. |

Choose **Settings → Companion layout** at home or in play. Adjust card size and text independently, hide HP changes, or pick Auto, Full, Compact or Hide for texture statistics. The chevron on the texture row saves a fixed size. Choose Auto to restore automatic folding in battle. On small screens, scroll vertically for additional cards or tap a combatant to see omitted values.

## Which Arts fit?

**✓ Learned** and **Unlearned** follow the hero in your current game. The guide updates while open. Each hero has 11 regular, three Hyper and one Miracle Art to track. Super Arts have no entry in the learned list, so they keep their category and arrows without a badge. If the list is unavailable, all learning badges for that hero disappear.

The list follows command selection and recognized party actions. Between commands, it keeps the last available fighter or falls back to the first eligible party member. An extended bar gets a **Spirit** label. **Up to** assumes the cheapest available direction. An expensive weapon hand may leave less room. The list checks each direction separately, current AP, the Mettle Gem discount and directions blocked by Rot. A regular Art can appear before you have discovered it. Hyper Arts require their books and a bonded Ra-Seru. Miracle Arts also require the bond. Favorites move to the top.

In **Singles**, enter a direction to highlight matching starts. Mistfall uses the typed sequence while the count and remaining bar agree. Missing bar data leaves HP available. Try choosing Attack or opening **All Arts**.

### Combo Builder

Choose **Combos** on the Live Arts panel. Each row of arrows is one complete input sequence, including any arrows already entered. The planner keeps a selected suggestion while your inputs match. If you change direction, it looks for ways to finish the new start. Tap **?** for the four goals or see [Build a combo](PLAY.md#build-a-combo).

For Vahn, **Hyper Elbow** (← → ←) and **Power Punch** (← ← ↓) share a Left. Enter **← → ← ← ↓**. Sharing saves bar space. Each activation still counts toward the AP budget. The AP left display assumes all listed costs are paid and excludes possible AP gains during the attack.

The planner considers chains of complete Arts up to nine inputs. It checks the [action queue](https://andrewaltimit.github.io/legend-of-legaia-re/subsystems/battle-action-queue.html) from the end, accounts for Hyper Arts consuming their input and checks for a Super ending when the component Arts are known. **Learn** counts each distinct new Art once. Power uses [strike multipliers](https://andrewaltimit.github.io/legend-of-legaia-re/formats/art-data.html) when available, a standard weight for ordinary swings and [typical hit counts](https://shrines.rpgclassics.com/psx/legaia/arts.shtml) as a fallback. It cannot predict exact damage, hit timing, target height, automatic actions or modified rules.

A battle report can include the selected goal, arrows and AP price in `view.arts.chain` while a suggestion is visible. The companion reads game state and leaves the controls to you.

## Enemy pictures

Tap a foe to check its source. Tap the picture again to zoom. **In-game model** means the emulator rendered the enemy’s projected polygons, using the battle pose and the original texture palette. It can show a side or rear view. Identical enemies can share a texture slot and appear together. Complicated bosses, brief scenes, incomplete textures or very large models may have no usable pose. Gimard falls back to an **Illustration**. Other monsters fall back to the beast icon. HP and labels work independently of the picture.

Mistfall first tries to capture a 128 × 128 still. For live movement, keep **Party** visible on the Thor at normal speed against a lone enemy. Mistfall waits 45 emulated frames on **Begin / Run** before checking for a pose every two frames. After the search finishes, the same enemy needs only 15 frames to settle when the wide view returns. A new lineup starts with the full wait. **Live model** in the enlarged view means the dashboard is showing those poses. The center stays fixed and the view makes room for wider poses. The individual Attack menu can show just the hero, so the companion ends live capture as the prompt closes.

On the Thor, the live portrait checks an abrupt change against both adjacent poses before changing its framing. If the middle pose is the only outlier, the previous image stays on screen for that tick. The next pose still plays on schedule. The companion never waits for a future packet. A rapid intentional movement that lasts just one pose can also trigger this check.

The portrait uses SwanStation’s PGXP geometry setting. **Balanced** with **Auto** enables PGXP. When the game supplies precise positions, the portrait keeps fractional coordinates through drawing. An untracked vertex falls back to its ordinary whole-pixel position. No separate portrait setting is needed.

A separate search uses up to 120 requests per lineup. Mistfall looks for 30 to 90 consecutive steps and compares outline, shading, scale and motion across the cut. A close match can win if no strict match passes. The saved loop plays forward at 30 steps per second and keeps the timing of repeated frames and short gaps. Live capture continues even after a failed search. Once the prompt closes, Mistfall uses the saved loop if available and the still otherwise.

One zoom and one center apply across the entire loop. Tap the enemy for **Peak shift** at the center and **Edge shift** along the outline. The left number measures the captured poses fitted individually. The right number measures the same poses after locking the frame. Both sides already include any PGXP correction. Zooming the picture leaves the readings unchanged.

Capture stops during fast-forward, when paused or when the companion is hidden. **Settings → Companion layout → Enemy portraits → Still** or the device’s reduced-motion preference disables both live movement and looping. The companion keeps the poses in memory for this lineup. The portrait images never enter the bestiary or the report. **Data + game images** still captures the game screen separately.

## Battle results

Tap the timer for HP lost and elapsed game time. Mistfall counts the HP each side actually loses between samples. For a foe with 4 HP left, a 46-point hit adds 4. A heal between samples can hide damage. The clock stops when the last enemy falls.

A detected knockout with a surviving party or an EXP increase during results with a survivor can confirm a win. An escape alone cannot. The result reader uses the field roster once the game begins to release battle actors. EXP and gold gains compare your starting totals to subsequent readings through the first valid field sample. A dash means the gain is still pending or unavailable. **Last win** on Party reopens the recap before the next fight.

The bestiary counts individual named opponents, the range of maximum HP observed for each name and one win per species per victorious battle. It’s local to the app across saves. Replaying an encounter can add another sighting. Simulations leave these totals untouched.

## Reading your game

![The Genesis Tree and three new portraits in the field preview](docs/field-alpha12.jpg)

*Use the Field button in the sample to see the new artwork and EXP bars.*

[Install Mistfall](PLAY.md). The embedded player reads small sections of PS1 memory between frames, about four times a second, after SwanStation identifies the US disc. No external connection is needed. The companion only reads. Selected gameplay patches run separately.

- On a fresh game, the [initial party table](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/formats/new-game-table.md) already contains three records. Mistfall checks the [opening scenes](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/cutscene/opening.md) and story flags to show Vahn alone while that table is still prefilled. Party and Arts then use the active roster. Between readings, Arts keeps the last known names without guessing AP.
- The US [initialization routine](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/formats/new-game-table.md) seeds 500 G. The reported menu balance is 0 G during the opening. While Vahn is alone in the recognized opening field scenes, the companion shows that initial 500 as 0. This display rule ends with the house event in town. It leaves battles, other balances, later visits, saves and game memory alone.
- Field readings show level, HP, MP, AP when valid, gold and play time. When valid EXP counters are available, each field card shows EXP remaining. The progress bar requires a recognizable level threshold. Tap the portrait for total EXP. Level 99 shows **Max level**.
- Invalid modes, incomplete actor tables or an unfamiliar layout bring back the waiting screen. AI guests do not have Arts lists. A missing name or EXP value leaves the other readings available.
- Tap **Arts** on a party member to filter moves by direction and compare costs with current AP. Stars save favorites locally. AP alone cannot determine unlocks, equipment effects or input space.
- **Settings → Dim lower screen → After 1 min** darkens the lower panel after a minute of play without companion touch input. Touch to wake and use a control. The setting is optional.
- The top screen runs the game. Mistfall tries a second Android presentation or a private second activity. If neither is available, swipe across the game to pause and open Party. A right swipe on Party resumes the game.
- The device battery appears beside Party and Arts during play, including narrow landscape layouts. Android supplies the percentage and charging state while the app is visible. These values stay in memory and are excluded from HD reports.
- **Settings → Companion layout → Combat opacity** changes the enemy, party and Live Arts panel backgrounds. Choose **85%** for more visible artwork, **92%** for the default or **100%** for solid panels.
- On Party, tap **Original / HD** to compare textures at your current resolution. Tap the [texture counters](PLAY.md#automatic-hd) for automatic builds, reuse, active pack pages and saved library size.
- **Settings** shows the current SwanStation renderer, frame size, texture filter and speed controls. See the [controls and graphics guide](PLAY.md#controls-and-screens).

## Comparing the dashboard with the game

Open **Party → Battle report** or **Settings → Battle report**. [Record a battle](PLAY.md#export-a-battle-report) to compare three stages of a single sample. Each entry in `report.json` (format `mistfall-battle`, schema 1) has a unique recording sample ID, elapsed milliseconds, emulator frame number, speed, pause and fast-forward flags, encounter number and manual mark.

- `evidence` captures selected numeric inputs and validation results for the field roster, battle seats, actors and turn state. It includes values that may be rejected, including inactive heroes.
- `readings` holds the decoded snapshot sent to the companion model. A null value indicates loading or an unreadable state. A field reading or more than three seconds of unreadable data separates inferred battles.
- In Alpha 13, `readings.party` can include the attack bar (`gauge`, `baseGauge`), L/R/U/D costs, discounts, blocked inputs and committed arrows. `readings.enemies` may include a validated `modelSlot`. On Party, `view.arts` records the selected hero, boosted state, prefix, capacity and move sequences. `view.enemies[].portrait` is `model`, `gimard` or `icon`. No thumbnail bytes enter this stream.
- From Alpha 13.1, `readings.party[].learned` lists each hero’s learned IDs. An empty array means none and an omitted field means unknown. `view.arts.learned` lists the known input sequences among the filtered moves when available. `view.viewport` reports the companion width and height in CSS pixels and the device pixel ratio as `density`.
- From Alpha 14, Party reports include `view.stats` during a fight and `view.victory` during the recap. A result transition can have null `readings` while the separate reward reader updates the recap. `view.poses` counts captured model images by enemy, `view.motion` reports the motion preference and `view.enemies[].poseStep` samples the running portrait animation when available. Different steps indicate an advancing animation timeline. They cannot confirm how the poses look.
- From Alpha 14.1, `view.capture` counts idle requests (`attempts`), unusable frames (`empty`), duplicate frames (`repeats`) and the largest number of unique poses in one burst (`best`). Leaving the prompt can interrupt a request. Compare these counters with `view.poses` and `poseStep` to distinguish capture from playback. The counters reset with each lineup.
- From Alpha 14.2, `view.capture` includes the target pose count, sampling interval in emulated frames (`stride`) and time to reach the best count (`spanMs`). During recording, `view.enemies[].playback` counts changes on the WebView animation timeline for about two seconds, extended to a full loop for longer strips from 14.6. The checker uses this measurement when at least one second is available. At 12 FPS the ordinary four-per-second report samples can skip two intervening poses, so `poseStep` alone can undercount motion. Screen refresh rate and the visual quality of the poses still require a device check.
- From Alpha 14.3, `view.poses` counts playback steps, including holds and, in older versions, returning steps. `view.capture` includes the selected `loopSteps`, `loopMs`, `returnTrip` flag and `holds` (identical neighboring images including the wrap, with matching projected spans from 14.5). `target` is the request budget. `best` still counts distinct captured images. The timing probe measures CSS step changes, the longest observed gap in milliseconds (`maxGapMs`) and timeline steps missed by the probe (`skipped`). The WebView can skip a probe callback even when the compositor presents the image. The ZIP excludes portrait pixels.
- Alpha 14.4 reports use `view.capture.adjusted` for the number of position corrections and `peakQ` and `joinQ` for peak and wrap movement in quarter pixels before correction. The checker still reads older reports. The 14.4 counters alone cannot tell us how far the center moved after correction.
- From Alpha 14.5, `view.capture.lock` records the [portrait lock measurements](#portrait-lock-measurements) for a solo idle loop.
- From Alpha 14.6, `returnTrip` is always false. `view.capture.pgxpSteps` counts steps with PGXP enabled. `view.capture.subpixelSteps` counts steps with at least one fractional position actually used. These count playback steps, including holds. A value of zero can mean the coordinates were already whole numbers or no usable tracking data was available.
- From Alpha 14.7, `view.capture.source` counts all valid idle frames, including repeats and frames after the search ends. `pgxp` counts frames with tracking enabled and `subpixel` counts frames that used fractional positions. Missing redraws and holds added to the strip do not increase these counts.
- `view.capture.live` counts frames the dashboard received, drew or dropped. A sample can include up to nine frames still queued. Incomplete batches and packets skipped before delivery can leave fewer received frames than source frames. These counts cannot measure the physical display’s refresh rate. `poseStep`, `playback` and `lock` describe the saved loop.
- From Alpha 14.8, `view.capture.live.timing` measures completed draws on the companion. `intervals` counts adjacent draws within each uninterrupted live session. `ms` is their total elapsed time. Average draws per second equals `1000 × intervals / ms` when both are positive. `maxGapMs` is the longest gap. `over50` and `over100` count rounded gaps exceeding 50 ms and 100 ms. A gap over 100 ms contributes to both counts. Pauses, camera changes and fallback playback separate sessions. The panel’s physical refresh rate is unmeasured.
- The same timing object splits `dropped` into four reasons. `late` counts older poses skipped to catch up with a backlog. `overflow` counts frames displaced when the queue reaches nine. `decode` covers images that could not be decoded or drawn. `cleared` counts queued poses discarded at an interruption or transition. Those can be normal when leaving the prompt. `timeouts` counts breaks in packet delivery of at least 400 ms. Each break ends the live session and resets the draw clock.
- In Alpha 14.9, `view.capture.source.missing` counts failed capture attempts through the entire live shot, including after the loop search. `partial` counts valid poses discarded from incomplete packets at a stop. A short packet sent early after a miss does not count as discarded.
- `view.capture.live.timing.starved` counts completed draws that had to wait past their deadline for a pose to arrive or decode. Each delayed draw counts once. A delay can be shorter than 50 ms.
- During recording, `view.capture.live.motion` tracks the furthest change in the outline between consecutive live draws on the 128 × 128 tile. `pairs` counts comparisons. `mean`, `peak` and `last` are in hundredths of a pixel. `over6` counts changes exceeding 6 px. Natural movement can cross that threshold. The recorder skips comparisons across pauses, a camera cut or a packet timeout and stores only numbers.
- In Alpha 14.10, `view.capture.live.guard` tracks incoming poses separately from the visible outline. `suspects` counts sudden changes, `held` counts confirmed isolated changes that reused the prior image, and `unconfirmed` counts flagged changes without a usable neighbor. The other flagged poses play normally. A hold counts as a draw. It adds no drop or extra tick.
- `scaleJumps` counts incoming projected size changes of at least 15%. `reframes` counts increases of at least 10% in the space reserved for an accepted pose. `peakScale` and `peakFrame` are the largest respective changes in thousandths. Divide by 10 for percentages. An incoming spike can be held without affecting the framing.
- For a **Mark**, the offline checker shows the available counter changes over up to one second before the tap within a live burst. A mark during replay may have no live readings. These are sampled totals and cannot locate a jump to an exact display frame.
- `view.capture.selection.result` is `waiting` or `collecting` until the search runs. A saved loop is `strict` or `relaxed`. Other results are `short`, `static`, `budget`, `unsafe` or `error`. Each candidate window counts toward at most one strict rejection reason, checked in order of encoded size (`bytes`), pose jump, scale change and lack of movement (`still`). A relaxed winner also appears in the strict rejection counts. A full search examines 3,721 windows.
- `view` holds the rendered labels and numbers returned for that ID. A hidden single-screen companion has no view. On Arts, expect the selected hero and budget instead of Party cards.
- `picture` and `lagMs` link an optional game image to its sample. Check the image for what the game actually showed. The counter and decoder share the same underlying memory, so agreement between them alone cannot confirm an address.

Run `python3 tools/check-battle.py Mistfall-battle-report.zip` to list marks and compare available HP, MP and AP fields offline. The [checker](tools/check-battle.py) reports missing data separately from mismatches and leaves the ZIP intact. Review images manually for enemy names, target order, status and whose turn it is.

### Live draw timing around a mark

Alpha 14.11 adds `view.capture.live.trace` while recording live portraits. Run `python3 tools/check-battle.py --frames Mistfall-battle-report.zip` to see each available draw from 1,000 ms before a mark to 250 ms after. **Within recording** subtracts earlier counters between comparable samples. The cumulative summary can include activity before recording began.

Each snapshot carries up to 12 recent draws from one uninterrupted stream. The checker removes duplicate draws from overlapping snapshots. It uses `tap` when available, otherwise the marked view’s `now`. Both use the same WebView clock as the draw times. A pause, camera cut or timeout ends the stream. A delayed sample or a view too large for the bridge can leave gaps.

| Row field in order | Meaning |
| --- | --- |
| Draw | Sequence number in the live feed |
| Tick | Emulator frame of the incoming pose |
| Time | Completed draw on the WebView clock in ms |
| Gap | Rounded ms since the previous draw in the trace |
| Input | Outline shift before fitting, in hundredths of a tile pixel |
| Output | Outline shift after fitting and filtering, in hundredths of a tile pixel |
| Flags | Add 1 for held, 2 for waited, 4 for flagged |
| Queue | Remaining poses, including any still decoding |
| Work | Time spent drawing and measuring, in tenths of a millisecond |

A null value indicates an unavailable measurement. A held pose can have a large input shift and zero output shift. The next input comparison is skipped because the rejected pose cannot serve as its reference. These times describe the companion’s work. The display can present the image later.

### Portrait lock measurements

Open `SUMMARY.txt` in the ZIP for the latest reported lock state in each battle and the measurements in pixels when available. Both recording modes include it.

Look for `view.capture.lock.state` in a Party sample during the fight. The field can be absent when there is no loop. While `pending`, the portrait shows a still as Mistfall prepares the loop. If `failed`, the portrait stays still. Neither state has a measured shift. The checker shows the latest reported lock state per battle.

For a `locked` loop, Mistfall measures the center of the visible silhouette, weighting each pixel by its opacity. It measures the rendered pixels again after scaling and positioning, so the second reading includes any rounding or resampling. The checker converts the following values for you.

| Field inside `lock` | Meaning |
| --- | --- |
| `steps` | Matches `view.capture.loopSteps`, including holds. |
| `scaleMilli` | Divide by 1,000 for the common number of tile pixels per projected game pixel. This is independent of the 3D resolution setting. |
| `before.mean` → `after.mean` | Average distance the silhouette center moved between consecutive steps, including the last step back to the first. |
| `before.peak` → `after.peak` | Largest of those distances. This is the pair to compare with enemy details. |
| `before.join` → `after.join` | Distance from the last step back to the first, labeled **wrap** by the checker. |
| `edges.before.mean` → `edges.after.mean` | Average of the furthest silhouette changes between steps, including wrap. |
| `edges.before.peak` → `edges.after.peak` | Largest silhouette change, shown as **Edge shift**. |
| `edges.before.join` → `edges.after.join` | Silhouette change at wrap. |

Edge shift compares two silhouettes at half opacity. For each occupied pixel, Mistfall measures the distance to the closest occupied pixel in the other pose. It takes the largest distance across both directions, so a folding wing counts just like an opening one. This catches local movement even if the center and outer dimensions never move. A high value can reflect real animation. The measurement cannot tell intentional movement from jitter or see texture changes inside a steady outline.

The ZIP stores distances in hundredths of a tile pixel. A lower center reading means less center movement. A steady center can still leave a jump in a wing, a lighting change or a pause between frames. Check the loop on the lower screen and use the separate playback probe to investigate timing. The ZIP excludes the companion’s portrait frames.

## Implementation

[LiveParty](android/src/com/mistfall/legaia/LiveParty.java) validates a two MiB buffer, field mode, seat IDs, actor pointers and HP. [LiveLinkProbe](android/tests/LiveLinkProbe.java) tests synthetic field and battle data. Actual US game readings still need [verification](TESTING.md).

- Community documentation for [US memory layout](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/reference/memory-map.md), [mode and seat globals](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/reference/memory-map/gp-globals.md), [battle actors](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle.md), [Arts gauge](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/arts-command-gauge.md) and [card format](https://github.com/AndrewAltimit/legend-of-legaia-re/tree/main/crates/save/src/card).

### US data and limits

The [character record](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/formats/save-record.md) supplies total and next EXP at offsets `+0` and `+4`. For the bar, Mistfall reproduces the [US threshold calculation](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/level-up.md) and checks it against the next value before using the previous level's threshold. The remaining amount always comes from the two game counters. Invalid readings are omitted.

The [monster record and actor table](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle.md) provide names and battle stats. Only short printable labels with a letter and a valid pointer are accepted for enemies. The [round loop](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle-round-loop.md) describes the status bits. The active slot only counts during selected [command states](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle-command-flow.md) and [action states](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle-action/state-table.md). Very short actions can fall between samples. Names, effects, active slots and EXP still need comparison with the retail game on the Thor.

### Battle inputs and models

- [US command gauge](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/arts-command-gauge.md) and [action queue](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle-action-queue.md) document the live AGL pair, command pointers, input widths, status bits and special Art gates. [Learned IDs](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/crates/art/src/tables.rs) follow the character record. The count at offset `0x185` limits the list at `0x186`. ID zero is a Miracle Art. Noa skips 2 and 3. The reader rejects duplicate IDs, undefined slots and counts above 15. The [planner](combat.js) is independent of the emulator and Android.
- The [actor loader](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle-actor-rendering.md) and [model format](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/formats/tmd.md) describe element glyphs, relocation and monster VRAM assignments. [MonsterModel](android/src/com/mistfall/legaia/MonsterModel.java) checks the mesh’s palette and page before [the portrait renderer](android/native/mistfall_portrait.inc) listens for matching GPU commands. It uses the existing VRAM mirror. No extra framebuffer readback or disc extraction is required.

## Portable companion

[companion.js](companion.js) has no Android, browser or emulator dependency. A host creates a tracker with `Companion.create()` and calls `update(snapshot, monotonicMilliseconds)`. Pass `null` while loading and call `reset()` when the game closes or a session changes. The output adds `pct` and a signed `delta` to each combatant. The tracker drops history across pauses, transitions, time jumps, changed slots and invalid samples.

- A snapshot supplies `battle`, `paused`, `frames`, `gold`, `party` and `enemies`. Hero rows carry the canonical `hero` key, `level`, `hp`, `maxHp`, `mp` and `maxMp`, plus optional `ap`, `exp`, `nextExp` and `levelExp`.
- Enemy rows carry `hp` and `maxHp`. A host should give each enemy a stable `actorId` for that encounter. This distinguishes enemies sharing the same name and HP. Both rows can supply `name`, `status` and `turn` (command or action).
- [ledger.js](ledger.js) collects battle observations and reward packets (`result: true` with frames, gold and hero totals). [bestiary.js](bestiary.js) aggregates named sightings and wins. Both modules are independent of the WebView. Run `node ledger-test.cjs` and `node bestiary-test.cjs`.
- [dashboard.js](dashboard.js) renders the result in a browser view. [The integration test](android/tests/companion-integration.cjs) exercises the Java reader and the shared model together without a disc. Run `node companion-test.cjs` and `node android/tests/companion-integration.cjs` with Node and a JDK.

A Windows or macOS companion window and a swipeable iOS view could use the same tracker and fixtures. Those hosts would still need emulator, display, input, file and lifecycle integration. Alpha 14 ships on ARM64 Android.
