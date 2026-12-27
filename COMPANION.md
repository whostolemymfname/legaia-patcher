# Party and Arts

[Install Mistfall](PLAY.md). The embedded player reads small sections of PS1 memory between frames, about four times a second, after SwanStation identifies the US disc. No external connection is needed. The companion only reads. Selected gameplay patches run separately.

- On a fresh game, the [initial party table](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/formats/new-game-table.md) already contains three records. Mistfall checks the [opening scenes](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/cutscene/opening.md) and story flags to show Vahn alone while that table is still prefilled. Party and Arts then use the active roster. Between readings, Arts keeps the last known names without guessing AP.
- The US [initialization routine](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/formats/new-game-table.md) seeds 500 G. The reported menu balance is 0 G during the opening. While Vahn is alone in the recognized opening field scenes, the companion shows that initial 500 as 0. This display rule ends with the house event in town. It leaves battles, other balances, later visits, saves and game memory alone.
- Field readings show level, HP, MP, AP when valid, gold and play time. Battle readings switch to active actor records and include up to five enemy health bars.
- Invalid modes, incomplete actor tables or an unfamiliar layout bring back the waiting screen. AI guests do not have Arts lists. Enemy labels use battle slots.
- Tap **Arts** on a party member to filter moves by direction and compare costs with current AP. Stars save favorites locally. AP alone cannot determine unlocks, equipment effects or input space.
- **Settings → Dim lower screen → After 1 min** darkens the lower panel after a minute of play without companion touch input. Touch to wake and use a control. The setting is optional.
- The top screen runs the game. Mistfall tries a second Android presentation or a private second activity. If neither is available, swipe across the game to pause and open Party. A right swipe on Party resumes the game.
- The device battery appears beside Party and Arts during play. Android supplies the percentage and charging state while the app is visible. These values stay in memory and are excluded from HD reports.
- On Party, tap **Original / HD** to compare textures at your current resolution. Tap the [texture counters](PLAY.md#automatic-hd) for automatic builds, reuse, active pack pages and saved library size.
- **Settings** shows the current SwanStation renderer, frame size, texture filter and speed controls. See the [controls and graphics guide](PLAY.md#controls-and-screens).
- To see the layout before importing a disc, choose **Settings → Sample party**. This is simulated data. Tap **Play** in the top navigation to return.

## Implementation

[LiveParty](android/src/com/mistfall/legaia/LiveParty.java) validates a two MiB buffer, field mode, seat IDs, actor pointers and HP. [LiveLinkProbe](android/tests/LiveLinkProbe.java) tests synthetic field and battle data. Actual US game readings still need [verification](TESTING.md).

- Community documentation for [US memory layout](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/reference/memory-map.md), [mode and seat globals](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/reference/memory-map/gp-globals.md), [battle actors](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle.md), [Arts gauge](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/arts-command-gauge.md) and [card format](https://github.com/AndrewAltimit/legend-of-legaia-re/tree/main/crates/save/src/card).
