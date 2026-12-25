# Package 30: ready for F-Droid

The owner asked on 2026-12-24 to prepare the F-Droid listing. Nothing was sent to F-Droid: the request is the owner's to make, and F-Droid's rules say when (below). This note holds what F-Droid asks, what is ready in the repository, the recipe that was tried, and the steps that are left.

## What F-Droid asks (its pages, read on 2026-12-25)

- **Six months in public.** The inclusion policy asks for "at least 6 months" of public development, unless the app "has been proven to have some users". Eklemeli is public since 2026-11-27, so the plain date is about **2027-05-27**. (An earlier note of this project said three months; the policy page says six.)
- **A fork is its own app.** Own application id, name and icon, and its own texts. Eklemeli has all four (`io.github.kadirhas.eklemeli`).
- **Built from source, no closed parts.** F-Droid builds the app itself from a tag. Its scanner looks for binaries and for package sources it does not know.
- **Two ways in.** A "request for packaging" issue on F-Droid's GitLab (recommended for a first app), or a merge request to `fdroiddata` with a working recipe. Either needs a GitLab account.
- **The listing is read from the repository:** `fastlane/metadata/android/<language>/` with `title.txt` (at most 50 characters), `short_description.txt` (80, no full stop at the end), `full_description.txt` (4,000), `changelogs/<versionCode>.txt` (500), and `images/` (`icon.png`, `featureGraphic.png`, `phoneScreenshots/`).

Not read: the page on "anti-features" (labels F-Droid puts on an app, such as for network use). Eklemeli asks for no network permission; whether another label applies is for F-Droid's reviewers.

## What is ready in the repository

- **Only Eklemeli's own listing is left.** `fastlane/metadata/android/` held HeliBoard's texts in 30 more languages and HeliBoard's news for its own versions; F-Droid would have shown them as Eklemeli's. They are removed. `en-US` and `tr-TR` stay.
- **The descriptions say what the keyboard does today** (next word, the sentence's language, wrong keys in English and Swedish words), in both languages.
- **News per version:** `changelogs/<versionCode>.txt` in both languages, from version code 33 (0.21.0) on.
- **Own pictures:** three screenshots from the emulator with made-up text (the suffix bar, the next word, an English sentence on the Turkish keyboard) in place of HeliBoard's fourteen, and a banner drawn from the page's share picture (`tools/site/make_store_banner.py`).
- **Two checks** in `tools/site/test_site.py`, which run before the page is published: the store folder holds `en-US` and `tr-TR` only; and the version in `app/build.gradle.kts` has its news file in both languages, at most 500 characters, without HeliBoard's name.

**For every release from now on:** write `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` and the same under `tr-TR` in the commit that sets the version. The check fails without them.

## The recipe, tried on this computer

F-Droid's own tools (`fdroidserver` 2.4.6) were installed outside the repository and run on the tag `v0.21.0`.

```yaml
Categories:
  - Keyboard & IME
License: GPL-3.0-only
AuthorName: kadirhas
WebSite: https://kadirhas.github.io/Eklemeli/
SourceCode: https://github.com/kadirhas/Eklemeli
IssueTracker: https://github.com/kadirhas/Eklemeli/issues
Changelog: https://github.com/kadirhas/Eklemeli/blob/HEAD/CHANGELOG.md

AutoName: Eklemeli

RepoType: git
Repo: https://github.com/kadirhas/Eklemeli.git
Binaries: https://github.com/kadirhas/Eklemeli/releases/download/v%v/Eklemeli_%v-release.apk

Builds:
  - versionName: 0.21.0
    versionCode: 33
    commit: 4a411a86019806fdab8f8a52982f0f5a35245b49
    subdir: app
    sudo:
      - apt-get update
      - apt-get install -y openjdk-21-jdk-headless
      - update-java-alternatives -a
    gradle:
      - yes
    rm:
      - suffix-engine/model-builder
      - suffix-engine/cli
    prebuild: sed -i -e '/Zemberek-NLP publishes/,/^        }/d' -e 's/include("engine",
      "model-builder", "cli")/include("engine")/' ../suffix-engine/settings.gradle.kts

AllowedAPKSigningKeys: 1ccf5388941638d8fb1e3bb2f8f3427129b7ee4ca79db147b4f1c88e8d33fb44

AutoUpdateMode: Version
UpdateCheckMode: Tags ^v[\d.]+$
CurrentVersion: 0.21.0
CurrentVersionCode: 33
```

What was found with it:

- **The scanner's one finding** was the package source of Zemberek in `suffix-engine/settings.gradle.kts`. Only the tools that build the language pack use Zemberek, never the app. The `rm` and `prebuild` lines take those tools out before the build; the scanner then reports nothing. (The pack itself, `tr.pack`, and the word lists are data files in the repository and were not flagged.)
- **The app comes out the same on two computers.** The release built here from F-Droid's prepared copy of the source, without a signing key, has the same 690 files with the same content, in the same order, as the APK published on GitHub; the published one has three more, its signature. F-Droid's own comparison (`verify_apks`, what its build server runs for a recipe with `Binaries`) accepts the pair.
- **So F-Droid can hand out the very APK that GitHub has**, signed with Eklemeli's key (`Binaries` and `AllowedAPKSigningKeys`, as HeliBoard's own recipe does). Someone who installed from GitHub can then update from F-Droid and the other way round. The fingerprint above is that of the release key's certificate; it is public by nature.
- **New versions need nothing by hand:** `AutoUpdateMode` and `UpdateCheckMode` make F-Droid pick up each new tag `vX.Y.Z`. The version name and code must stay plain numbers in `app/build.gradle.kts`, as they are.
- `fdroid lint` on this computer calls the category "Keyboard & IME" not valid. HeliBoard's live recipe uses exactly that category; the list of categories lives in `fdroiddata`, which the tool here did not have. Not a finding about the recipe.

Not tried: F-Droid's build inside its own virtual machine (the `sudo` lines are HeliBoard's, for Java 21 there). The build here ran on this computer's Java 21.

## What is left, and whose it is

1. **The owner reads the Turkish texts** of the listing (`tr-TR/full_description.txt`, `tr-TR/changelogs/`) with those of the page.
2. **When the date is reached** (or sooner, if the owner wants to argue "proven users" with download counts): open a request on F-Droid's GitLab. The recipe above goes into it, with the version, code and commit of the newest tag in `Builds`, `CurrentVersion` and `CurrentVersionCode`.
3. F-Droid's reviewers may ask for changes; those come as comments on the request.

A simpler recipe would be possible if `suffix-engine/settings.gradle.kts` named the pack-building tools only where their folders exist; then the `prebuild` line could go. Not done: it changes the build for a request that is months away.
