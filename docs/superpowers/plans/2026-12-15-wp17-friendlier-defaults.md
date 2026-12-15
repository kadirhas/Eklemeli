# Package 17, settings that help from the first word: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A phone where no setting was touched gets the corrections, the bar and the comma space that today need three switches found by hand; shipped as 0.11.2.

**Architecture:** Four values in `Defaults.kt` change. Every reader of these settings already falls back to `Defaults`, so nothing else in the app changes. The work is in proving it: a unit test that reads the settings of an untouched install per kind of field, and the same typed list on an untouched emulator install before and after.

**Tech Stack:** Kotlin and Java (HeliBoard), Robolectric unit tests, Gradle, the Android 15 emulator (AVD `eklemeli`) driven with adb.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.18.

## Global Constraints

- The four values, exactly: `PREF_MORE_AUTO_CORRECTION = true`, `PREF_ALWAYS_SHOW_SUGGESTIONS = true`, `PREF_ALWAYS_SHOW_SUGGESTIONS_EXCEPT_WEB_TEXT = false`, `PREF_AUTOSPACE_AFTER_PUNCTUATION = true`.
- No other code of the app changes: no new setting, no conversion in `AppUpgrade.kt`, no change to the strength of the correction, nothing about languages (package 18).
- A stored setting is never rewritten: only a setting that is not stored reads the new value.
- Version 0.11.2, version code 19. Never lower or reuse a version code.
- HeliBoard's full unit test run hangs: run test classes one by one with `--tests`. Tests named `...Fails` are HeliBoard's known failures.
- Build environment: `. suffix-engine/env.sh; export ANDROID_HOME=/home/kadirhas/.local/share/ekle-toolchain/android-sdk`. Stop the Gradle daemons before an emulator run and build nothing while it types.
- Emulator artefacts (runs, screenshots, APKs) go to `/home/kadirhas/.local/share/eklemeli-wp17-emulator/`, never into the repository.
- Nothing personal in the repository, the changelog or the notes: the reason is "a new user with untouched settings".
- No push, no tag: merging, pushing and the release wait for the owner's word.

## Review Focus

1. A password field, in an app and on a web page: no bar, no correction, no automatic space, also with all three switches on. (Task 2 unit test, Task 3 web page.)
2. A phone updated from 0.11.1 where someone had switched one of the three off by hand: it stays off. (Task 2 unit test, Task 3 update run.)
3. A field that asked for no suggestions and is no password (user name, file name): what a dot inside the text does now (`rapor.pdf`, `ali.veli`). Expected by the design: `rapor. pdf`. Task 2 pins it in a unit test; Task 3 types it; the result goes into the notes and to the owner.
4. A browser's fields with the bar now on: typed text must not double or lose letters, held backspace included. (Task 3, Firefox.)
5. A web address or e-mail field: the bar shows words now, but nothing is corrected and no space follows a dot (`ornek.com`, `ali@ornek.com`). (Task 2 unit test, Task 3 address bar and web page.)

---

### Task 1: What an untouched 0.11.1 does (emulator, no code)

**Files:**
- Create (outside the repository): `/home/kadirhas/.local/share/eklemeli-wp17-emulator/before.tsv` and screenshots beside it
- Create: `suffix-engine/emulator/fields.html` (the web page of the list below)

**Interfaces:**
- Produces: the list of fields and typed lines below, and `before.tsv` with one line per case: field, typed, text in the field, whether the bar showed words. Task 3 types the same list.

- [ ] **Step 1: Start the emulator** (`[ -w /dev/kvm ]` first; `-gpu swangle_indirect`), phone language Turkish (`getprop persist.sys.locale` or `settings get system system_locales`).
- [ ] **Step 2: An install that was never touched.** `adb uninstall io.github.kadirhas.eklemeli.debug`, install `/home/kadirhas/.local/share/eklemeli-wp12-emulator/Eklemeli_0.11.1-debug.apk`, `ime enable`, `ime set`. Write no settings file. Record: which layout shows, whether the pack's "loaded tr.pack" line is logged, the content of `shared_prefs` (which keys exist).
- [ ] **Step 3: Write `fields.html`:** one page with a labelled `input type=text`, `input type=text autocomplete=username`, `input type=email`, `input type=password`, `input type=search` and a `textarea`. Serve it from a copy in the session scratchpad (`python3 -m http.server`, `adb reverse`).
- [ ] **Step 4: Type the list** in each field, the field emptied before each line, and read the text back (`uiautomator dump`) plus one bar screenshot per field:

  | Line | Why |
  |---|---|
  | `gelirkem ` | a wrong key, fixed at the space (`gelirken`) where correction is on |
  | `gelirken,sonra` | the comma's space |
  | `rapor.pdf` | a dot inside a name |
  | `ali@ornek.com` | an address |

  Fields: the SMS message field; the system settings' search (`android.settings.APP_SEARCH_SETTINGS`); Firefox's address bar; the six fields of `fields.html` in Firefox. In the password field type only `gelirkem ` and `rapor.pdf`, and read it through the page's "show" toggle or the keyboard's bar only.
- [ ] **Step 5: Held backspace in the web text field** after `gelirken sonra` (hold 1.2 s): the text must shrink cleanly.
- [ ] **Step 6: Save `before.tsv`** and the screenshots; commit `fields.html` (`test: a page of web fields for emulator runs`).

### Task 2: The four values and their tests

**Files:**
- Create: `app/src/test/java/io/github/kadirhas/eklemeli/FriendlyDefaultsTest.kt`
- Modify: `app/src/test/java/io/github/kadirhas/eklemeli/UpdateKeepsSettingsTest.kt`
- Modify: `app/src/main/java/helium314/keyboard/latin/settings/Defaults.kt` (lines 67, 74, 75, 111)
- Modify: `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt` and any other test class that relied on the old values

**Interfaces:**
- Produces: nothing new in the app; `FriendlyDefaultsTest.valuesFor(inputType: Int): SettingsValues` inside the test.

- [ ] **Step 1: Baseline of the existing tests.** Run and note the counts of `helium314.keyboard.latin.InputLogicTest`, `helium314.keyboard.latin.SuggestTest`, `io.github.kadirhas.eklemeli.*` before any change.
- [ ] **Step 2: Write `FriendlyDefaultsTest`** (Robolectric, same runner and shadows as `UpdateKeepsSettingsTest`). `valuesFor(inputType)` clears the preferences and loads the settings for an `EditorInfo` of that type, the way `InputLogicTest.setText` does. Tests, with `TEXT = InputType.TYPE_CLASS_TEXT`:

  | Test | Field | Asserts |
  |---|---|---|
  | `a plain field is corrected and gets the mark's space` | `TEXT` | `mAutoCorrectEnabled`, `mAutospaceAfterPunctuation`, `isSuggestionsEnabledPerUserSettings` (or the field `mSuggestionsEnabled`), `needsToLookupSuggestions()` all true |
  | `a field that asks for no suggestions shows them` | `TEXT or TYPE_TEXT_FLAG_NO_SUGGESTIONS` | suggestions on, `needsToLookupSuggestions()` true, `mAutoCorrectEnabled` true |
  | `a web text field shows them too` | `TEXT or TYPE_TEXT_VARIATION_WEB_EDIT_TEXT or TYPE_TEXT_FLAG_NO_SUGGESTIONS` | suggestions on, `mAutoCorrectEnabled` true |
  | `a password field shows and corrects nothing` | `TEXT or TYPE_TEXT_VARIATION_PASSWORD`, `…WEB_PASSWORD`, `…VISIBLE_PASSWORD` | suggestions off, `needsToLookupSuggestions()` false, `shouldInsertSpacesAutomatically()` false |
  | `an address field is not corrected` | `TEXT or TYPE_TEXT_VARIATION_URI`, `…EMAIL_ADDRESS`, `…WEB_EMAIL_ADDRESS` | `mAutoCorrectEnabled` false, `shouldInsertSpacesAutomatically()` false |
  | `a number field has no suggestions` | `TYPE_CLASS_NUMBER` | suggestions off, `needsToLookupSuggestions()` false |
  | `a switch set off by hand stays off` | `TEXT or TYPE_TEXT_FLAG_NO_SUGGESTIONS`, the three settings stored as false (and the web one as true) | `mAutoCorrectEnabled` false, suggestions off, `mAutospaceAfterPunctuation` false |

- [ ] **Step 3: Run it.** Expected: the first three fail on the old values, the rest pass.
- [ ] **Step 4: Extend `UpdateKeepsSettingsTest`:** `an update keeps a switch that was set by hand`: store version code 18 and the three settings as false, run `checkVersionUpgrade`, assert the three are still stored as false; and `an update writes none of the three`: store only the version code and the languages, run the upgrade, assert none of the four keys is in the preferences.
- [ ] **Step 5: Change the four values in `Defaults.kt`.** Each gets a trailing `// Eklemeli (design 7.18)`.
- [ ] **Step 6: Run `FriendlyDefaultsTest` and `UpdateKeepsSettingsTest`.** Expected: all pass.
- [ ] **Step 7: Run the classes of Step 1 again** and every other test class that reads settings (`grep -l "prefs()" app/src/test`). A test that now fails relied on an old value without saying so: give it its condition (store the old value at its start, with a short comment), do not change what it asserts. Exception, by design: `a field that takes no suggestions is left as before` in `InputLogicTest` keeps its assertions with "Always show suggestions" stored as off, and gets a twin `a field that takes no suggestions is treated as any text field when the bar shows there` that pins what the untouched settings do with `rapor.pdf` and `ali.veli` (write down what the test shows; the design expects a space behind the dot).
- [ ] **Step 8: Add to `InputLogicTest`:** `with untouched settings a wrong key is fixed in a field that asks for no correction`: plain `TEXT` field, no setting stored, a typo that a test nearby already uses with `TYPE_TEXT_FLAG_AUTO_CORRECT`, the same expected text.
- [ ] **Step 9: Counts as in Step 1 plus the new tests, no new failure. Commit** `feat: correction, the bar and the comma's space are on from the start`.

### Task 3: The same list on the new build (emulator)

**Files:**
- Create (outside the repository): `after.tsv`, `update.tsv`, `english.tsv`, `swedish.tsv` and screenshots in the artefact folder

**Interfaces:**
- Consumes: Task 1's list and `before.tsv`.

- [ ] **Step 1: Build the debug APK** of the branch (`./gradlew :app:assembleDebug`), keep a copy in the artefact folder, stop the Gradle daemons.
- [ ] **Step 2: An untouched install again** (uninstall, install, select), phone in Turkish. Type Task 1's list in the same fields, the held backspace included. Save `after.tsv`.
- [ ] **Step 3: Compare.** Per case: before, after, expected by 7.18. Anything that is neither "as before" nor "as the design says" stops the package for a look (superpowers:systematic-debugging).
- [ ] **Step 4: An update in place.** Uninstall; install the 0.11.1 debug APK; select it; (a) untouched: install the new APK over it with `adb install -r`, type `gelirkem ` and `gelirken,sonra` in the settings' search: now fixed and spaced. (b) Again from 0.11.1, with the three switches stored as false in the preferences file before the update: the same two lines stay as 0.11.1 leaves them. Save `update.tsv`.
- [ ] **Step 5: The phone in English, then in Swedish** (system language changed, emulator restarted if needed), each with an untouched install of the new build: which keyboard shows, whether the suffix bar is there, and two lines in the SMS field and the settings' search (`helo ` and `hello,you`; `hej,du`). Save both files. Put the phone back to Turkish.
- [ ] **Step 6: Leave the emulator in a known state** and shut it down (`adb emu kill`).

### Task 4: Version, changelog, README, notes

**Files:**
- Modify: `app/build.gradle.kts` (version code 19, version name `0.11.2`)
- Modify: `CHANGELOG.md` (new `## 0.11.2` on top)
- Modify: `README.md` (the comma paragraph no longer says "With HeliBoard's ... on"; the status sentence)
- Create: `docs/wp17-notes.md`
- Modify: `docs/wp10-notes.md` line 5 (the setting is on from 0.11.2 unless switched off)
- Modify: the design, section 7.18 ("Set in the build") and the state line of section 10

- [ ] **Step 1: The changelog entry,** in the changelog's own voice: what is on from the start; that an update switches it on where the setting was never touched and where to switch each back (Settings, Text correction, with the switches' names); what a field still refuses (passwords, addresses); what changes besides the wanted, with the measured example from Task 3; "Not done": the first keyboard's languages.
- [ ] **Step 2: `docs/wp17-notes.md`:** the before/after table of Task 3 with counts, the untouched install's facts from Task 1 Step 2, the update run, English and Swedish, known limits, how to run it again.
- [ ] **Step 3: README, wp10 notes, design** as listed.
- [ ] **Step 4: Version.** Then `./gradlew :app:assembleRelease :app:assembleRecording` with the signing values loaded from the toolchain folder into the environment, and `.github/check-apks.sh <release.apk> <recording.apk>`. Expected: both built, the check passes. Keep both APKs in the artefact folder.
- [ ] **Step 5: `.github/release-notes.sh`** prints the 0.11.2 section.
- [ ] **Step 6: Commit** `docs: package 17, what the emulator showed` and `chore: version 0.11.2`.

### Task 5: Review and hand-over

- [ ] **Step 1: One independent review of the whole branch** (`main..HEAD`) against section 7.18 and this plan's Review Focus. Fix what it finds, with tests.
- [ ] **Step 2: Search the outgoing commits** for anything personal or about a workplace.
- [ ] **Step 3: Hand over** in plain words: what an untouched phone does now, the before/after numbers, what changes besides the wanted, what was not checked, and the questions for the owner (merge, push, release; the cost named in 7.18).
