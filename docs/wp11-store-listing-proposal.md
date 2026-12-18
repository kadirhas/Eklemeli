# Package 11 (proposed): Eklemeli's own store listing

Proposed on 2026-12-10, not started. The owner starts it when there is time.

**Changed on 2026-12-18 by package 20** (`docs/wp20-notes.md`): item 1 is done for English and
Turkish (title, short and full description; the `changelogs/` files and the other 30 language
folders are still HeliBoard's and stay with this package). Of item 5, how to install is now on
the web page; the README's "Try it" stays as it is by the owner's decision of 2026-12-10. Items
2, 3, 4 and 6 and the icon credit are open, for late February 2027.

## Why

To take Eklemeli to more people. F-Droid's inclusion policy asks a fork for its own name, icon
and texts, "including translation adjustments". The name has been Eklemeli since 0.1.0 and the
icon since 0.10.1; the store texts, the pictures and a few lines in the app are still
HeliBoard's.

The project stays free: no paid store accounts. That rules out Google Play for now (a US$25
one-time fee) and leaves F-Droid, which is free.

## What the package would contain

1. **Store texts** in `fastlane/metadata/android/en-US/` and `tr-TR/`: `title.txt` (Play allows
   30 characters, F-Droid 50), `short_description.txt` (80), `full_description.txt` (4,000) and
   `changelogs/<versionCode>.txt` (500) for the current version. F-Droid reads them from these
   folders in the repository.
2. **Screenshots**, 2 to 8, taken on the emulator with made-up text: the suffix bar, the
   automatic space, Turkish letters from plain typing, a fixed wrong letter.
3. **The banner image** `featureGraphic.png` (1024 x 500), today HeliBoard's; it could be cut
   from the README header.
4. **HeliBoard's lines in the app**, such as "100% FOSS keyboard, based on AOSP." on the About
   screen: find them all and write Eklemeli's.
5. **README:** whether to add a credit and licence line for the new icon (the icon credit in the
   README sits in HeliBoard's quoted part), and how to install.
6. **The F-Droid request:** a "Request for Packaging" issue at https://gitlab.com/fdroid/rfp
   (needs a free GitLab account), or a merge request to `fdroiddata` with a metadata file.

## Decisions for the owner at the start

- Which languages get Eklemeli's own store texts (English and Turkish at least; Swedish?).
- What happens to HeliBoard's store texts in the 30 other language folders: remove them, or
  leave them (F-Droid would then show HeliBoard's description in those languages).
- Which screenshots.
- When to send the F-Droid request. Their policy says an app "should have been actively
  developed for at least 3 months in public, unless" it "has been proven to have some users".
  Eklemeli is public since 2026-11-27, so the three months end in late February 2027.

## What only F-Droid's review will settle

- **The 30 MB word pack** (`app/src/main/assets/suffixchain/tr.pack`) is committed as a built
  file. Reviewers check for prebuilt files; they may ask to build it during their own build
  (`suffix-engine/build-release-pack.sh` does that, with Zemberek from Maven and the
  FrequencyWords list from GitHub). Its data licence, CC-BY-SA-4.0, is a free licence.
- **Signing.** F-Droid signs with its own key unless their build gives exactly our APK
  (reproducible build). Otherwise someone who installed from GitHub has to uninstall to switch,
  and loses what the keyboard learned.
- Only the normal APK goes there, never the `-recording` one.

## Outside this package: Android developer verification

From January 2027 Google rolls out developer verification worldwide, over several months, "to
cover all installation sources", which includes an APK downloaded from GitHub. An app whose
developer is not registered then installs only through an "advanced flow" (developer options,
a one-day wait, a warning). A free "limited distribution" account covers up to 50 devices, but
only for package names never seen on Android before; a full account costs US$25. To be decided
when it reaches the owner's country.

## Sources (read on 2026-12-10)

- F-Droid: https://f-droid.org/en/docs/Inclusion_Policy/ ,
  https://f-droid.org/en/docs/Submitting_to_F-Droid_Quick_Start_Guide/ ,
  https://f-droid.org/en/docs/All_About_Descriptions_Graphics_and_Screenshots/
- Google Play: https://support.google.com/googleplay/android-developer/answer/6112435 ,
  https://support.google.com/googleplay/android-developer/answer/9866151
- Developer verification: https://developer.android.com/developer-verification/guides/faq ,
  https://support.google.com/android-developer-console/answer/17131204
