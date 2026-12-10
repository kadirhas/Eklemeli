# Eklemeli's own app icon

Approved by the owner on 2026-12-10.

## Why

Eklemeli still carries HeliBoard's icon: coloured orange on Android 8 and later, HeliBoard's own pink and purple on older Android and in the store icon. On a phone with both keyboards the two cannot be
told apart, and F-Droid's inclusion policy asks a fork for its own name, icon and texts. The icon
is the first step towards listing the app in a store.

## Goals

- An icon that is plainly Eklemeli's and reads at home-screen size (48 dp).
- The same picture everywhere: launcher (every mask shape), themed icon on Android 13+, the older
  Android versions the app supports (minSdk 21), the About screen, and the store icon.
- It matches the README header (`docs/images/eklemeli-header.svg`): same letters, same colours.

Not in this change: store texts, screenshots and the feature graphic (next package), the app name
(already Eklemeli).

## Approaches considered

Shown to the owner as rendered sheets at real size, in round, squircle and rounded-square masks
and as a themed icon:

- **A, chosen:** "ek" in amber (`#f5b83d`) from the header's Young Serif lettering, with the
  header's amber underline at 60% opacity, on the header's dark card (radial gradient from
  `#232842` to `#11131c`). Clearest at 48 dp and tied to the README.
- B: four rows of coloured blocks growing from ek to eklemeli. Reads as a chart at small size.
- C: one keyboard key with "ek" on it, on amber.
- D: "e" followed by three suffix dots. The dots vanish at small size.
- Attached keys (jigsaw-joined keycaps, an idea the owner brought): drawn flat in four colour sets
  with two and three keys. Three keys do not survive 48 dp; two keys do. The owner preferred A.

## Design

- Adaptive icon (Android 8+): background layer = the dark radial gradient filling the 108 dp
  canvas; foreground layer = "ek" plus underline, centred, inside the 66 dp safe circle; the
  monochrome layer is the foreground in one colour. All three are vector drawables.
- Android 5 to 7: PNG `ic_launcher` (rounded square) and `ic_launcher_round` (circle) at mdpi to
  xxxhdpi (48 to 192 px), rendered from the same drawing.
- Store icon: `fastlane/metadata/android/en-US/images/icon.png`, 512 x 512, full square (stores
  apply their own rounding).
- Source drawings: `art/launcher_icon/` holds Eklemeli's foreground and background SVGs in place
  of HeliBoard's.
- One icon for all build types (release, recording, debug); they already share `main` resources.

## Checks

On the emulator with a release build: the app list, the themed icon, the keyboard picker and the
About screen.

## Builder's calls (told to the owner, not objected to)

- Released as 0.10.1 with a one-line changelog entry; the tag waits for the owner's word.
- The owner's generated image is not added to the repository.
