# Package 20: being found, notes

Design: `docs/superpowers/specs/2026-12-18-being-found-design.md`. Plan:
`docs/superpowers/plans/2026-12-18-wp20-being-found.md`.

## Claims and their sources

Every sentence on the two web pages and in the store texts that says what the keyboard does, does
not do, costs or is, with where it comes from. A sentence without a row here does not go on the
page. Sources were read on 2026-12-18.

| Claim, as the English page says it | Source |
|---|---|
| Tap a suggestion and the bar offers what can come next: `yap`, `yapıyor`, `yapıyorsun`, `yapıyorsunuz` | `README.md`, "The suffix bar" |
| The space fixes up to three wrong letters in a Turkish word (`yaoacaklsr` → `yapacaklar`); one backspace right after the space puts the letters back | `README.md`, "It forgives a wrong key" |
| On an English layout the space writes `yaptim` as `yaptım` and `bugun` as `bugün` | `README.md`, "Turkish letters without Turkish keys" |
| The space writes `ankaraya` as `Ankara'ya` and `ahmetin` as `Ahmet'in`; well-known names only | `README.md`, "Names with their capital and their apostrophe" |
| In a Turkish sentence, `push` offers `pushladım` | `README.md`, "English words with Turkish suffixes" |
| `gelirken,` gets its space at once, also after a word tapped from the bar | `README.md`, "A comma or a dot with its space" |
| It learns the forms you write and offers them first the next time | `README.md`, "It learns how you write" |
| 39.5% of typing actions saved against 36.3 to 38.3% for an ordinary bar; 48.0% against 37.7% on words of 11+ letters; simulated typist, 20.8 million word occurrences | `README.md`, "Does it help?"; `docs/wp1-results.md` |
| No swipe typing as installed: it needs a closed-source library that is not included | HeliBoard's part of `README.md`: "Glide typing (only with closed source library)" |
| No voice typing of its own: the microphone key hands over to a voice input app on the phone, if one is installed | `RichInputMethodManager.kt`, `switchToShortcutIme`: the key switches to another input method's voice subtype and does nothing if there is none |
| No next-word guessing from a large language model: before you type, the bar shows your own most used words | `README.md`, "It learns how you write"; main design, "Later", package 14 |
| Android 5.0 and later | `app/build.gradle.kts`: `minSdk = 21` |
| No iPhone version; one person builds it; early, changes from release to release | `README.md`: "The project is early", "Why I'm building this" |
| Free, no ads, no paid tier, GPL-3.0 keeps it free | `README.md`: "No ads, no paid tier, and GPL so it stays free"; `LICENSE` |
| The app does not have the permission to use the internet; works offline | `app/src/main/AndroidManifest.xml` and `app/src/recorder/AndroidManifest.xml`: no `INTERNET` permission in either |
| What you type and what the keyboard learns stays on the phone | `README.md`: "All of it stays on the phone"; no internet permission |
| Contacts are read only after "Look up contact names" is switched on and allowed; off when installed | `Defaults.kt`: `PREF_USE_CONTACTS = false`; `TextCorrectionScreen.kt` asks for the permission at that switch; every reader checks the permission first |
| Android may ask for a one-time setup before installing an app from an unregistered developer: developer mode, restart, one-day wait, confirm with fingerprint, face or PIN, "Install anyway" | Google's FAQ, "How does the advanced flow work for users?", https://developer.android.com/developer-verification/guides/faq |
| The first screen leads through "Enable Eklemeli" and "Switch to Eklemeli" | `strings.xml`: `setup_step1_title`, `setup_step2_title` |
| Turkish is added under the settings' "Languages & Layouts" | `strings.xml`: `language_and_layouts_title`; `MainSettingsScreen.kt` |
| Installs next to other keyboards | `README.md`, "Try it" |
| The bar offers the next suffixes of the same word; open source; no internet permission | rows above |
| Gboard and SwiftKey are not open source | neither publishes its source code; Trusted Reviews' explainer on keyboard privacy lists both as closed source |
| Gboard and SwiftKey have swipe typing, voice typing and next-word prediction | each app's own store description |
| Layouts and typing in several languages at once are HeliBoard's; `İyi` but `I think` | `README.md`, "Everything else is HeliBoard", "The right capital I" |
| A Google Play developer account costs a one-time fee; the project has no budget | `docs/wp11-store-listing-proposal.md` |
| Published as `kadirhas` on GitHub; a fork of HeliBoard; own code and texts written with an AI assistant (Claude) under the owner's direction | `README.md`, "Under the hood" |

Left out on purpose: that Gboard and SwiftKey can use the internet. It is true of both, but the
only source at hand for Gboard was second-hand, and the page does not need it: it says what
Eklemeli's own permission list holds.
