# The Bar Without the Wait Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The suggestion bar is refreshed right after a key instead of 100 ms later, with one setting that brings the old wait back.

**Architecture:** One plain Kotlin function decides the delay of a refresh from three facts (the setting, a held key, HeliBoard's own number). `LatinIME.UIHandler.postUpdateSuggestionStrip` asks it; nothing else about the timer changes, and `postResumeSuggestions` keeps its wait. The setting is a boolean preference read through `SettingsValues`, shown on the text-correction screen.

**Tech Stack:** Kotlin and Java in `app/` (HeliBoard fork), JUnit with Robolectric, the emulator tools in `suffix-engine/emulator/`.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.32.

## Global Constraints

- Version 0.23.1, version code 39. Merge, push and release each wait for the owner's word; nothing is pushed by this plan.
- The preference key is `bar_without_wait`, default `true`. Off is 0.23.0's timing in every case.
- `postResumeSuggestions` and `config_delay_in_milliseconds_to_update_suggestions` (100) are not changed.
- A refresh keeps the wait when it was asked for by a key that repeats while held, and when its style is `InputStyle.RECORRECTION`.
- App unit tests: one test class per Gradle call, under a timeout (`/home/kadirhas/.local/share/eklemeli-night/t.sh <TestClass>`); tests named `...Fails` are HeliBoard's known failures.
- One heavy job at a time on this computer: no Gradle build while the emulator types; pin `ANDROID_SERIAL=emulator-5554`.
- Nothing about the owner's typed text goes into the repository; emulator artefacts go to `/home/kadirhas/.local/share/eklemeli-wp38-emulator/`.
- A news file per version is required: `fastlane/metadata/android/{en-US,tr-TR}/changelogs/39.txt`. Turkish public text uses "siz" and is written as Turkish.

## Review Focus

1. A held backspace over a long text, also in a box that drops the composing mark (Firefox's address bar): it deletes as in 0.23.0 and writes no word again. Emulator, Task 4.
2. A space pressed right after the last letter: the space writes by the bar for all typed letters (the correction is not one letter behind). `InputLogicTest` unchanged and green, Task 1; the sweep, Task 4.
3. Keys typed faster than a bar is worked out (taps sent without a pause on a loaded emulator): no key lost, none out of order. Emulator, Task 4.
4. The setting switched off: every refresh waits 100 ms again, the recording's `ms` shows it. Unit test Task 1, emulator Task 4.
5. A box without suggestions (password): no bar is worked out, with or without the wait. Covered by `performUpdateSuggestionStripSync`'s first check, unchanged; the sweep's field list, Task 4.

**After the review (2026-12-29):** Task 1's mechanism was replaced. The refresh is not posted with 0 ms; it keeps HeliBoard's wait as the latest moment and runs when the field reports the key (`BarRefresh.comesWithTheReport`, `LatinIME.UIHandler.theFieldHasCaughtUp`). The reasons and the results are in `docs/wp38-notes.md` and design 7.32, approach D. The tasks below are left as they were executed.

---

### Task 1: The delay rule and the setting behind it

**Files:**
- Create: `app/src/main/java/io/github/kadirhas/eklemeli/BarRefresh.kt`
- Create: `app/src/test/java/io/github/kadirhas/eklemeli/BarRefreshTest.kt`
- Modify: `app/src/main/java/helium314/keyboard/latin/settings/Settings.java` (beside `PREF_SUFFIX_SUGGESTIONS`)
- Modify: `app/src/main/java/helium314/keyboard/latin/settings/Defaults.kt` (beside `PREF_SUFFIX_SUGGESTIONS`)
- Modify: `app/src/main/java/helium314/keyboard/latin/settings/SettingsValues.java` (field beside `mSuffixSuggestionsEnabled`, read beside it)
- Modify: `app/src/main/java/helium314/keyboard/latin/LatinIME.java` (`UIHandler.postUpdateSuggestionStrip`, and the call in `updateStateAfterInputTransaction`)

**Interfaces:**
- Produces: `object BarRefresh { @JvmStatic fun delayMs(withoutWait: Boolean, heldKey: Boolean, recorrection: Boolean, stockDelayMs: Int): Int }`; `Settings.PREF_BAR_WITHOUT_WAIT = "bar_without_wait"`; `Defaults.PREF_BAR_WITHOUT_WAIT = true`; `SettingsValues.mBarWithoutWait: boolean`; `UIHandler.postUpdateSuggestionStrip(InputStyle inputStyle, boolean heldKey)` beside the existing one-argument form, which means `heldKey = false`.

- [ ] **Step 1: Write the failing test** `BarRefreshTest` (plain JUnit, no Robolectric):

```kotlin
@Test fun `a key gets its bar at once`() = assertEquals(0, BarRefresh.delayMs(true, false, false, 100))
@Test fun `a held key keeps the wait`() = assertEquals(100, BarRefresh.delayMs(true, true, false, 100))
@Test fun `a word taken up again keeps the wait`() = assertEquals(100, BarRefresh.delayMs(true, false, true, 100))
@Test fun `switched off it is the old wait in every case`() {
    for (held in listOf(false, true)) for (again in listOf(false, true))
        assertEquals(100, BarRefresh.delayMs(false, held, again, 100))
}
@Test fun `the default is without the wait`() = assertTrue(Defaults.PREF_BAR_WITHOUT_WAIT)
```

- [ ] **Step 2: Run it** with `t.sh BarRefreshTest`. Expected: does not compile (`BarRefresh` unknown).
- [ ] **Step 3: Implement** `BarRefresh.delayMs`, the preference key, the default and `SettingsValues.mBarWithoutWait`.
- [ ] **Step 4: Run** `t.sh BarRefreshTest`. Expected: 5 passed.
- [ ] **Step 5: Wire the timer.** `postUpdateSuggestionStrip(InputStyle, boolean heldKey)` sends the message after `BarRefresh.delayMs(settings.mBarWithoutWait, heldKey, inputStyle == InputStyle.RECORRECTION, mDelayInMillisecondsToUpdateSuggestions)`; with no owner instance it uses the stock delay. The one-argument form calls it with `false`. In `updateStateAfterInputTransaction` pass `inputTransaction.getEvent().isKeyRepeat()`. The three calls in `InputLogic` (a tap of the chain, written text, a pick) and the recorrection call stay as they are.
- [ ] **Step 6: Run** `t.sh InputLogicTest`, then `t.sh SuggestTest`, then `t.sh SuffixBarTest`. Expected: the same counts as on `main` (run `InputLogicTest` on `main` first if a failure is not one of the known `...Fails`; the `timestamp` test may miss by 2 ms).
- [ ] **Step 7: Commit** `feat: the bar is refreshed without the wait, a setting brings it back`.

### Task 2: The switch on the settings screen

**Files:**
- Modify: `app/src/main/java/helium314/keyboard/settings/screens/TextCorrectionScreen.kt` (the list entry and the `Setting` block, each right behind `PREF_SUFFIX_SUGGESTIONS`)
- Modify: `app/src/main/res/values/eklemeli_strings.xml`, `values-tr/eklemeli_strings.xml`, `values-sv/eklemeli_strings.xml`

**Interfaces:**
- Consumes: `Settings.PREF_BAR_WITHOUT_WAIT`, `Defaults.PREF_BAR_WITHOUT_WAIT`.
- Produces: strings `bar_without_wait` and `bar_without_wait_summary`.

- [ ] **Step 1: Add the texts.**

| | Title | Summary |
|---|---|---|
| en | Suggestions without a wait | The bar is refreshed right after each key. Off: 100 ms later, as before version 0.23.1 |
| tr | Önerileri beklemeden göster | Öneri çubuğu her tuştan hemen sonra yenilenir. Kapalıyken 0.23.1 öncesindeki gibi 100 ms bekler |
| sv | Förslag utan väntan | Förslagsraden uppdateras direkt efter varje tangent. Av: 100 ms senare, som före version 0.23.1 |

- [ ] **Step 2: Add the entry** `if (suggestionsEnabled) Settings.PREF_BAR_WITHOUT_WAIT else null` and a `Setting` with a `SwitchPreference(it, Defaults.PREF_BAR_WITHOUT_WAIT)` and no reload callback (the value is read with the next key).
- [ ] **Step 3: Build the debug APK** (`./gradlew :app:assembleDebug` with the toolchain environment). Expected: BUILD SUCCESSFUL. The screen is looked at in Task 4.
- [ ] **Step 4: Commit** `feat: a switch for suggestions without a wait`.

### Task 3: Version, news and notes

**Files:**
- Modify: `app/build.gradle.kts` (version code 39, version name 0.23.1)
- Modify: `CHANGELOG.md` (a section `## 0.23.1` above `## 0.23.0`)
- Create: `fastlane/metadata/android/en-US/changelogs/39.txt`, `fastlane/metadata/android/tr-TR/changelogs/39.txt`
- Create: `docs/wp38-notes.md`
- Modify: the design document (a row 38 in the table of section 10, a state line for 2026-12-29)

- [ ] **Step 1: Write the texts.** The changelog says what changes (the bar comes at once; the counted 118 ms and 153 ms; the switch and where it is; what stays: a held key, a word taken up again; in the `-recording` file the `ms` of a bar line shows it). The news files say the same in three sentences, the Turkish one written as Turkish.
- [ ] **Step 2: Run the checks** that guard these files: `python3 -B tools/site/check.py` if it names changelogs (find the check that fails without the news files and run it). Expected: pass.
- [ ] **Step 3: Commit** `chore: version 0.23.1, with its news and notes` (the notes get their emulator results in Task 4, in a further commit).

### Task 4: The proof on the emulator

**Files:**
- Create outside the repository: `/home/kadirhas/.local/share/eklemeli-wp38-emulator/` (APKs, runs)
- Modify: `docs/wp38-notes.md` (results)

- [ ] **Step 1: Build both signed APKs** and run `.github/check-apks.sh <release.apk> <recording.apk>` (copy `signed.sh` from `/home/kadirhas/.local/share/eklemeli-wp36-emulator/apk-0.23.0/` and change its paths). Stop the Gradle daemons afterwards.
- [ ] **Step 2: Time from key to bar.** Signed recording APK on a clean package (Turkish, English, Swedish; number row; recording on). Type the same three lines (one Turkish, one English, one with taps on the bar) with the setting on, then off (`bar_without_wait` false in the preferences file, keyboard started again), in one emulator session. From the recording: the median `ms` of the bar lines per state. Expected: about 100 ms less with the setting on; the same text in the box both times.
- [ ] **Step 3: The settings screen.** Open Settings → Text correction, one picture of the new switch in Turkish; switch it by a tap and read the preference back.
- [ ] **Step 4: A held backspace.** Setting on: a line of twelve words in the SMS box, backspace held until the box is empty; the same in Firefox's address bar. Expected: the box empties, no word is written again; the recording shows fewer bar lines than deleted letters during the hold.
- [ ] **Step 5: Keys without a pause.** One `adb shell` call with the taps of a ten-letter word and a space with no sleep between them, five times. Expected: the box holds the word five times, letters in order.
- [ ] **Step 6: The whole sweep** with the signed release APK: `python3 -B sweep.py run <release apk> --out /home/kadirhas/.local/share/eklemeli-wp38-emulator/sweep` (about 2.5 hours, in the background, nothing else heavy beside it). Expected: every line as its baseline. A line that differs is typed again alone before it counts.
- [ ] **Step 7: Write the results** into `docs/wp38-notes.md` and commit `docs: the emulator's results for 0.23.1`.

### Task 5: The independent review

- [ ] **Step 1:** One fresh reviewer reads the branch against `main` with section 7.32 and this plan's Review Focus.
- [ ] **Step 2:** Fix what it finds with a test that fails first; list what is deferred in the notes.
- [ ] **Step 3:** Report to the owner: what changed, the emulator's numbers, the builder's calls, the Turkish texts for their reading. Stop there.
