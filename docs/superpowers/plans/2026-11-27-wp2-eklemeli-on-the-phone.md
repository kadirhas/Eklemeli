# Work Package 2: Eklemeli on the Phone — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** HeliBoard, unchanged in behaviour but named Eklemeli and signed with its own key, published in the fork and installable on the owner's phone by download.

**Architecture:** The local history is replayed on top of HeliBoard's `main`, so the repository is a true fork. Identity changes are kept to a handful of lines so that upstream updates merge easily. A GitHub Actions workflow builds the signed release APK and attaches it to a GitHub release; the phone downloads it from there.

**Tech Stack:** Android Gradle Plugin 9.1.1, Gradle 9.7.1 (HeliBoard's wrapper), JDK 21, Android SDK platform 37, NDK 28.0.13004108, GitHub Actions.

**Spec:** `/home/kadirhas/keyboard/docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md` (sections 5, 8, 9, 10)

## Global Constraints

- No behaviour change to the keyboard in this package. The suffix engine is not wired into the app yet.
- Application id `io.github.kadirhas.eklemeli`, so it installs next to SwiftKey and stock HeliBoard (`helium314.keyboard`). The code's package names (`helium314.keyboard…`) do not change.
- Version `0.1.0`, version code `1`. APK name `Eklemeli_<version>-<buildType>.apk`.
- The licence stays GPL-3.0. HeliBoard's licence files, notices and credits stay. The icon stays CC-BY-SA-4.0 with attribution.
- The signing key never enters the repository. It lives under `/home/kadirhas/.local/share/ekle-toolchain/` and in two GitHub Actions secrets.
- The Android SDK installs under `/home/kadirhas/.local/share/ekle-toolchain/android-sdk`, without `sudo`.
- The APK reaches the phone by download from a GitHub release.
- Pushes go to `origin` (`kadirhas/Eklemeli`) through the repository's deploy key only. Before every push the outgoing commits are searched for private terms; a hit stops the push.
- Nothing is sent to HeliBoard: no issues, no pull requests.

## Review Focus

1. Installing next to stock HeliBoard: a content-provider authority or permission name that is hard-coded to `helium314.keyboard` makes the second install fail. Check the merged manifest.
2. Updating: an APK built by GitHub must install over one built on this PC. Both must use the same key; compare certificate fingerprints.
3. Native library loading uses `BuildConfig.APPLICATION_ID` in a file path (`JniUtils.java`); confirm the keyboard starts under the new id.
4. In-app links must not send Eklemeli users to HeliBoard's issue tracker.
5. A build without the signing secrets must fail with a clear message, not publish an unsigned or differently signed APK.

---

### Task 1: History on top of HeliBoard

- [ ] **Step 1:** `git rebase --onto upstream/main --root main`. Expected: no conflicts; `git diff --stat upstream/main main` lists only `docs/` and `suffix-engine/`.
- [ ] **Step 2:** `cd suffix-engine && ./gradlew test`. Expected: 55 tests pass.
- [ ] **Step 3:** HeliBoard's `.gitignore` ignores `*.sh`; confirm `git ls-files suffix-engine/*.sh` still lists `build-pack.sh`, `demo.sh`, `eval.sh`, `env.sh`.

### Task 2: Baseline build of unmodified HeliBoard

- [ ] **Step 1:** Write `local.properties` (git-ignored) with `sdk.dir`. Run `./gradlew :app:assembleDebug` with JDK 21. Expected: `BUILD SUCCESSFUL` and `app/build/outputs/apk/debug/HeliBoard_4.3-beta2-debug.apk`.
- [ ] **Step 2:** Run `./gradlew :app:testRunTestsUnitTest`. Record the number of tests and failures as the baseline in the ledger. Failures here are HeliBoard's, not ours; they are recorded, not fixed.

### Task 3: Eklemeli identity and signing

**Files:** `app/build.gradle.kts`, `app/src/main/res/values/donottranslate.xml`, `app/src/main/res/values{,-tr,-sv}/strings.xml`, `app/src/debug/res/values/strings.xml`, `app/src/debugNoMinify/res/values/strings.xml`, `app/src/main/res/drawable-v24/ic_launcher_background.xml`, `app/src/main/java/helium314/keyboard/latin/common/Constants.kt`, `README.md`.

- [ ] **Step 1:** In `app/build.gradle.kts`: application id, version code and name, APK file name as in Global Constraints. Add a `release` signing config that is used only when `EKLEMELI_KEYSTORE_FILE` and `EKLEMELI_KEYSTORE_PASSWORD` are set (environment, or `keystore.properties` in the repository root, which is git-ignored); key alias `eklemeli`, key password equal to the store password. Without them the release build stays unsigned, as upstream.
- [ ] **Step 2:** Names: `english_ime_name` → `Eklemeli`; `spell_checker_service_name`, `ime_settings`, `android_spell_checker_settings` → replace `HeliBoard` with `Eklemeli` in the default, Turkish and Swedish string files; debug variants → `Eklemeli debug …`. Other translations keep the old name for now (recorded in the README).
- [ ] **Step 3:** Icon: change only the background colour of the adaptive icon to `#B5451B` (a brick red, clearly different from HeliBoard's).
- [ ] **Step 4:** `Constants.GITHUB` → `https://github.com/kadirhas/Eklemeli`. Read every use of the constant and confirm each resulting link makes sense for the fork (Review Focus 4).
- [ ] **Step 5:** `README.md`: a new first section — what Eklemeli is, that it is a fork of HeliBoard with thanks and a link, current status (no new features yet), that it is built with an AI assistant, where the design lives (`docs/`), and that issues belong in this repository, not HeliBoard's. HeliBoard's README follows unchanged.
- [ ] **Step 6:** Generate the key with `keytool` (RSA 4096, validity 10,000 days, alias `eklemeli`, `CN=Eklemeli`) into `…/ekle-toolchain/eklemeli-release.jks`, with a random 32-character password saved next to it in a `chmod 600` properties file. Write `keystore.properties` in the repository root and confirm `git status` does not show it.
- [ ] **Step 7:** `./gradlew :app:assembleRelease`. Expected: `app/build/outputs/apk/release/Eklemeli_0.1.0-release.apk`.
- [ ] **Step 8:** Verify with the SDK's tools: `aapt2 dump badging` shows `package: name='io.github.kadirhas.eklemeli'`, `versionCode='1'`, `versionName='0.1.0'`, `application-label:'Eklemeli'`; `apksigner verify --print-certs` succeeds — record the SHA-256 certificate fingerprint in the ledger. Search the merged manifest for `helium314.keyboard` in `android:authorities` and `<permission android:name` (Review Focus 1); fix any hard-coded one by using `${applicationId}`.
- [ ] **Step 9:** `./gradlew :app:testRunTestsUnitTest`. Expected: the same counts as the Task 2 baseline.
- [ ] **Step 10:** Commit: `feat: Eklemeli identity (app id, name, icon colour, signing)`.

### Task 4: Smoke test on an emulator (time-boxed)

At most three attempts at getting a headless emulator running under WSL2. If it cannot run here, record that in the ledger and go on: the owner's phone is then the first real test.

- [ ] **Step 1:** Install `emulator` and `system-images;android-35;default;x86_64`; create an AVD; start it with `-no-window -no-audio -gpu swiftshader_indirect`; wait for `sys.boot_completed`.
- [ ] **Step 2:** `adb install` the release APK. `adb shell ime enable` and `ime set` the Eklemeli input method. Open a text field (`am start` the Settings search), take a screenshot, and look at it: the keyboard is drawn.
- [ ] **Step 3:** Tap a few letter keys by coordinates read from the screenshot; a second screenshot shows the letters in the field and the suggestion bar. `adb logcat -d` has no `FATAL EXCEPTION` from the app (Review Focus 3).
- [ ] **Step 4:** Shut the emulator down.

### Task 5: Release workflow and first push

**Files:** `.github/workflows/release-apk.yml`.

- [ ] **Step 1:** Write the workflow. Triggers: a pushed tag `v*`, and manual start. Permission `contents: write`. Steps: checkout; Temurin JDK 21; Gradle setup; fail with the message `Signing secrets KEYSTORE_BASE64 and KEYSTORE_PASSWORD are not set` when either is empty (Review Focus 5); decode the keystore to the runner's temp directory; `./gradlew :app:assembleRelease` with the two `EKLEMELI_…` variables; print the certificate fingerprint; create the release `v<versionName>` with the APK attached using the `gh` CLI, or replace the APK if that release exists.
- [ ] **Step 2:** Commit: `ci: build and publish the signed release APK`.
- [ ] **Step 3:** Search `git log -p upstream/main..main` for the private terms. Expected: no hits.
- [ ] **Step 4:** `git push origin main`. Expected: fast-forward of the fork's `main`.
- [ ] **Step 5:** Hand over to the owner: enable Actions in the fork, add the two secrets, start the workflow, install from the release page, switch the keyboard on. After the first GitHub build, compare its printed certificate fingerprint with the local one from Task 3 (Review Focus 2).
