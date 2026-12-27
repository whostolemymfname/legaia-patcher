# Mistfall 0.1 test checklist

## Automated checks

The Node tests cover the generated code text, profile validation, the Arts data shape, write ranges and overlap checks. They simulate the guarded Spirit instructions and the save hotkey on synthetic memory. The interaction test runs the bundled JavaScript with DOM and drawing test doubles.

All 20,480 setting combinations are enumerated. There are 7,680 combinations where a fixed gold balance would obscure battle gold, 12,799 exportable combinations and one unchanged configuration. The unchanged configuration produces no codes.

These tests do not emulate the game. Android layout, file import and gameplay are unverified until tested on a real device.

## Thor and DuckStation

Use a spare memory card or back up your current card first. Record the DuckStation version, Android version and game serial. Use the USA game, SCUS-94254. Start from a normal memory-card save with auto-resume off.

1. **Baseline.** With all codes off, take a screenshot of the party’s total EXP and gold, win a repeatable encounter and record the payout. Use the same monsters, same surviving party and same accessories each time. Avoid captures, escapes and level-up bonuses.
2. **Restored.** Import the supplied .cht, or use the two # blocks in the text version. Expect two entries. Enable only those two, restart and repeat step 1. Check the party totals as well as the results screen. Expect about one-third more EXP and twice the gold than in the baseline, allowing for integer rounding.
3. **Revert.** Turn both entries off and shut the game down. Start from the CHD and load the same original save. Expect baseline payouts. A state made while the codes were active can retain changes.
4. **Offline UI.** Open the HTML file from Downloads in a JavaScript-capable browser on the Thor. Try both screens. Select Explorer, review three patches and download the file. Try Text, a single entry and Copy. Verify the text starts with a # heading and that the copy includes its code.
5. **Profiles.** Save a named set. Export JSON and import it in another tab or on a PC. Imported custom codes should be disabled for review. Locally saved sets should retain their switches when loaded.
6. **Conflict detection.** With Restored active, import the supplied text into Mods, then enable its duplicate EXP entry. The editor should refuse the overlapping export. Disable the duplicate before continuing.
7. **Encounters.** Test one rate at a time in an area with random battles. Compare several routes, since the first fight can reflect a counter already in progress. Restore the default before any required encounter.
8. **Spirit AP.** In a normal battle without AP-boosting accessories, use Spirit below the cap. Compare the normal gain with the +64 option. Check the on-screen meter, the next turn’s actual AP, another battle and a return to the menu. If A0 comparisons are unsupported, disable the entire entry.
9. **Lower screen.** In Arts guide, select Vahn and tap Up, Down, Up. Somersault should be listed at 18 AP. Save a favorite, enter and exit Focus, then check that DuckStation on the other screen was unaffected.
10. **Optional extras.** Keep a separate save. Test one fixed balance at a time, switch it off and verify that spending works again. Avoid saving in cutscenes, timed events, battles and inaccessible areas.

If anything looks wrong, disable all Mistfall codes and cold boot. For a bug report, include the app versions, serial, selected entries, observed behavior and a screenshot of the import error if available. Do not attach CHDs, BIOS files or memory cards.

## Updates and Solo

- Check that Updates identifies each edition and its installed version. Sign into GitHub in a browser that has repository access. Confirm Get latest downloads the same edition and the alternate link downloads the other one.
- Make a Thor backup after selecting Explorer and starring a move. Open Solo, restore the backup and check your choices and favorite. In Solo, toggle Starred only and use Back to settings.
- Compare the exported codes across the editions with the same settings. They should match byte for byte. Try restoring a profile file through Updates. It should be rejected without changing your set.
