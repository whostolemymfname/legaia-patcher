# Mistfall 0.4 preview

Start with the [companion checklist and limits](COMPANION.md). Test against a saved copy before linking a live card. The stable v0.3 app and the preview use separate packages, so skip in-place upgrade steps below. For the prior editor checks, tap **Patches** and use a fresh test folder.

## Prior v0.3 regression checks

## First Thor test with DuckStation Beta

Start with a memory-card backup and a second save slot. Record the DuckStation build, confirm SCUS-94254, and avoid auto-resume. Close the game before every apply. A successful file verification only confirms what Mistfall wrote.

1. **Update in place.** Install over v0.2.0. Check a saved profile and favorite. Open Setup and check the folder instructions. No storage prompt should appear until you ask to link.
2. **Link.** In DuckStation set **Settings → Folders → Cheats** to a new local folder. Choose **Copy Files**. In Mistfall tap **Link DuckStation Beta**, cancel once and confirm manual exports still work. Link the same folder again. No new file should appear yet.
3. **First write.** Select Restored, then **Manage → Apply only**. Confirm a single new `SCUS-94254-Mistfall.cht` in the linked folder. Any previous `SCUS-94254.cht` must be unchanged. Check that **Apply & launch** opens DuckStation without creating a duplicate.
4. **Enable once.** Open Legend of Legaia, disable old imports and overlapping cheats, enable cheats and tick **Mistfall → Active profile**. Cold boot and compare a repeatable battle with the baseline below. If the entry is absent, check the serial and both folder locations. Record the filename and beta version.
5. **Switch.** Close the game. Reopen Mistfall after a full app restart and confirm the link persists. Select Explorer and **Apply & launch**. Confirm the same single entry is still enabled. Expect higher EXP than Restored and fewer random encounters over several routes. There should be no import step. Check lower-screen Arts using **Apply only**.
6. **Clear.** Close the game. Select **Original → Turn off Mistfall** and confirm. The file should contain only a comment. Cold boot and expect the baseline. Reapply Restored and check whether the entry needs ticking again.
7. **Disconnect.** Clear first, then **Manage → Unlink**. The comment-only file should stay in place. Verify manual export returns. On an expendable test folder, check that replacing the managed file with unrelated text blocks Apply and launch without changing the foreign text.

If an apply fails, keep the error message and the folder name. Avoid sharing game files, memory cards or personal folders. Report whether the file was written, whether the entry appeared, and whether it stayed enabled.

## Android smoke test without a linked folder

1. Install the APK on the Thor. Open Mistfall from the launcher with Wi-Fi off. Check the Thor editor and the two selected Restored entries. No CHD selection, login or permissions should be required inside the app.
2. Tap **Save .cht**, cancel, then save to Downloads. Check for the success prompt only after saving and confirm the .cht extension. Compare the file with the supplied Restored export. If the same codes are already enabled, skip importing duplicates.
3. Choose **Review → Text → Copy**. Paste into a scratch note and compare with the supplied Restored text. Try saving a single code.
4. Choose Explorer, star an Art and force-close Mistfall. Reopen, confirm three entries and the favorite. Use **Lower screen**, switch displays, then press Back to exit Focus, return to Patches and finally exit.
5. Restore a browser backup and check your profiles, mods and stars. Check that cancelling file selection changes nothing. Try a wrong file and verify it shows an error.
6. With Wi-Fi on, check **Updates → Get latest Android app** opens the GitHub download. Install over the existing app and confirm your settings are still there. Never uninstall to fix a signature mismatch. Back up your settings first and verify the signing key.

## Automated checks

The Node tests cover the generated code text, profile validation, the Arts data shape, write ranges and overlap checks. They simulate the guarded Spirit instructions and the save hotkey on synthetic memory. The interaction test runs the bundled JavaScript with DOM, Android bridge and drawing test doubles. The Android builder runs the standalone JVM tests below for failed writes, rollback, repeat writes, file ownership and clearing.

```sh
mkdir -p android/build/tests
javac -d android/build/tests android/src/com/mistfall/legaia/ManagedProfile.java android/tests/ManagedProfileTest.java
java -cp android/build/tests com.mistfall.legaia.ManagedProfileTest
```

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
