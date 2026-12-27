# Party and Arts

[Install Mistfall Play](PLAY.md). The embedded player reads small sections of PS1 memory between frames, about four times a second, after SwanStation identifies the US disc. No external connection is needed. The companion only reads. Selected gameplay patches run separately.

- Field readings show level, HP, MP, AP when valid, gold and play time. Battle readings switch to active actor records and include up to five enemy health bars.
- Invalid modes, incomplete actor tables or an unfamiliar layout bring back the waiting screen. AI guests do not have Arts lists. Enemy labels use battle slots.
- Tap **Arts** on a party member to filter moves by direction and compare costs with current AP. Stars save favorites locally. AP alone cannot determine unlocks, equipment effects or input space.
- The top screen runs the game. Mistfall tries a second Android presentation or a private second activity. If neither is available, swipe across the game to pause and open Party. A right swipe on Party resumes the game.
- To see the layout before importing a disc, choose **Settings → Sample party**. This is simulated data. Tap **Play** in the top navigation to return.

## Implementation

[LiveParty](android/src/com/mistfall/legaia/LiveParty.java) validates a two MiB buffer, field mode, seat IDs, actor pointers and HP. [LiveLinkProbe](android/tests/LiveLinkProbe.java) tests synthetic field and battle data. Actual US game readings still need [verification](TESTING.md).

- Community documentation for [US memory layout](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/reference/memory-map.md), [mode and seat globals](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/reference/memory-map/gp-globals.md), [battle actors](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle.md), [Arts gauge](https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/arts-command-gauge.md) and [card format](https://github.com/AndrewAltimit/legend-of-legaia-re/tree/main/crates/save/src/card).
