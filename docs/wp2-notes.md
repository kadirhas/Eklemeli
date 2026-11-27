# Work package 2 notes

Date: 2026-11-27. Plan: `docs/superpowers/plans/2026-11-27-wp2-eklemeli-on-the-phone.md`.

## What changed compared with HeliBoard 4.3-beta2

- **Application id** `io.github.kadirhas.eklemeli`, version `0.1.0` (code 1). The code's package names are unchanged.
- **Content-provider names.** HeliBoard hard-codes `helium314.keyboard.provider` and `helium314.keyboard.clipprovider`. With those, Android refuses to install a second app next to HeliBoard, so they are now `io.github.kadirhas.eklemeli.provider` and `…clipprovider` (plus `.debug` variants).
- **Name** Eklemeli in the default, Turkish and Swedish strings. **Icon** background changed to brick red and amber.
- **Links.** The About screen's project and licence links point to this fork. Wiki, layout and colour discussions and community links still point to HeliBoard.
- **Signing.** Release builds are signed when `EKLEMELI_KEYSTORE_FILE` and `EKLEMELI_KEYSTORE_PASSWORD` are set, in the environment or in `keystore.properties` (git-ignored). The key itself is not in the repository.
- **Release workflow** `.github/workflows/release-apk.yml` builds the signed APK and attaches it to a GitHub release.

Nothing about how the keyboard behaves has changed.

## Checking an APK

Every Eklemeli release is signed with a certificate whose SHA-256 fingerprint is:

```
1c:cf:53:88:94:16:38:d8:fb:1e:3b:b2:f8:f3:42:71:29:b7:ee:4c:a7:9d:b1:47:b4:f1:c8:8e:8d:33:fb:44
```

`apksigner verify --print-certs Eklemeli_<version>-release.apk` prints it.

## Verified

- `./gradlew :app:assembleDebug` on unmodified HeliBoard: builds.
- `./gradlew :app:assembleRelease` after the changes: builds `Eklemeli_0.1.0-release.apk` (22 MB). `aapt2` reports the new application id, version and the label Eklemeli (also for Turkish and Swedish); `apksigner` reports the fingerprint above; the two provider names inside the APK are the new ones.

## Verified on GitHub and on a phone

- The release workflow ran on tag `v0.1.0`: all steps passed, including the signing check, and it published `Eklemeli_0.1.0-release.apk` on the releases page.
- The owner installed that APK on their phone on 2026-11-27 and reported that it works.

## Not verified

- **HeliBoard's unit tests.** At this upstream commit they do not compile (`InputTest.kt:101`, a nullable `MainKeyboardView`), with or without the Eklemeli changes. The task name used by HeliBoard's test workflow, `testRunTestsUnitTest`, does not exist under the current build setup either.
- **Updating an installed version.** Only one version exists so far. Every build uses the same key by design, and the workflow prints the certificate fingerprint so it can be compared.
- **Installing next to stock HeliBoard.** The provider names that would block it were changed, but nobody has tried it with both apps on one device.
