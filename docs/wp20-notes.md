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
| 39.5% of typing actions saved against 36.3 to 38.3% for an ordinary bar; 44.5% against 37.7% on words of 11+ letters; simulated typist, 20.8 million word occurrences | `docs/wp1-results.md`; main design 7.19: with a space after every tap, as the keyboard does today, the simulation gives 39.5% overall and 44.5% on long words. The README's table said 48.0%, the number of the earlier space rule; the owner had it changed to 44.5% on 2026-12-18 |
| No swipe typing as installed: it needs a closed-source library that is not included | HeliBoard's part of `README.md`: "Glide typing (only with closed source library)" |
| No voice typing of its own: the microphone key hands over to a voice input app on the phone, if one is installed | `RichInputMethodManager.kt`, `switchToShortcutIme`: the key switches to another input method's voice subtype and does nothing if there is none |
| No next-word guessing from a language model: before you type, the bar shows your own most used words (HeliBoard's setting "Next-word suggestions" works from the user's own word pairs) | `README.md`, "It learns how you write"; main design, "Later", package 14 |
| It needs Android 5.0 or later | `app/build.gradle.kts`: `minSdk = 21` |
| No iPhone version; one person builds it; early, changes from release to release | `README.md`: "The project is early", "Why I'm building this" |
| Free, no ads, no paid tier, GPL-3.0 keeps it free | `README.md`: "No ads, no paid tier, and GPL so it stays free"; `LICENSE` |
| The app does not have the permission to use the internet; works offline | `app/src/main/AndroidManifest.xml` and `app/src/recorder/AndroidManifest.xml`: no `INTERNET` permission in either |
| What you type and what the keyboard learns is kept in the app's own storage on the phone; Android's own backup, if switched on, may include the learned words | no internet permission; `AndroidManifest.xml`: `android:allowBackup="true"`; main design 7.12: "Android's own backup may copy the app's files" |
| Contacts are read only after "Look up contact names" is switched on and allowed; off when installed | `Defaults.kt`: `PREF_USE_CONTACTS = false`; `TextCorrectionScreen.kt` asks for the permission at that switch; every reader checks the permission first |
| Android may ask for a one-time setup before installing an app from an unregistered developer: developer mode, restart, one-day wait, confirm with fingerprint, face or PIN, "Install anyway" | Google's FAQ, "How does the advanced flow work for users?", https://developer.android.com/developer-verification/guides/faq |
| The first screen leads through "Enable Eklemeli" and "Switch to Eklemeli" | `strings.xml`: `setup_step1_title`, `setup_step2_title` |
| Turkish is switched on in the list under "Languages & Layouts"; once a language is chosen by hand the keyboard no longer follows the phone's languages | `LanguageScreen.kt`: a switch per language; `SubtypeSettings.getEnabledSubtypes`: the phone's languages are used only while nothing is switched on. Read from the code, not typed on the emulator |
| Turkish on English keys: tap Turkish in the list and choose the QWERTY layout | `CHANGELOG.md`, 0.9.0: "Turkish as the language, `QWERTY` as its layout" |
| Installs next to other keyboards | `README.md`, "Try it" |
| The bar offers the next suffixes of the same word; open source; no internet permission | rows above |
| Gboard and SwiftKey are not open source | neither publishes its source code; Trusted Reviews' explainer on keyboard privacy lists both as closed source |
| Gboard and SwiftKey offer swipe typing out of the box and next-word prediction from a language model | generally known of both (Gboard's glide typing, SwiftKey's Flow); not looked up on the day. Voice typing is not named for them: the reviewer recalled that SwiftKey hands voice over to another app, as Eklemeli does |
| Eklemeli keeps HeliBoard's themes, layouts, typing in several languages at once, clipboard history and one-handed mode | HeliBoard's part of `README.md`, "Features" |
| Layouts and typing in several languages at once are HeliBoard's; `İyi` but `I think` | `README.md`, "Everything else is HeliBoard", "The right capital I" |
| A Google Play developer account costs a one-time fee; the project has no budget | `docs/wp11-store-listing-proposal.md` |
| Published as `kadirhas` on GitHub; a fork of HeliBoard; own code and texts written with an AI assistant (Claude) under the owner's direction | `README.md`, "Under the hood" |

Left out on purpose: that Gboard and SwiftKey can use the internet. It is true of both, but the
only source at hand for Gboard was second-hand, and the page does not need it: it says what
Eklemeli's own permission list holds.

## Texts for GitHub's settings

Set on the repository's first page, with the gear beside "About" (only the owner can).

- **Description:**
  `Eklemeli Keyboard: an open-source Turkish keyboard for Android that suggests suffix after suffix. Offline, no ads. A fork of HeliBoard.`
- **Website:** `https://kadirhas.github.io/Eklemeli/`
- **Topics** (type each, press space): `android` `keyboard` `turkish` `turkish-language`
  `input-method` `open-source` `autocorrect` `offline` `agglutinative` `heliboard` `klavye` `turkce`

## The owner's steps, in order

1. **Read** the Turkish texts and look at the pictures of both pages (the builder says where they
   are). Changes come back to the builder.
2. **Switch the page on:** the repository's Settings → Pages → "Build and deployment" → Source:
   "GitHub Actions". Nothing else on that screen. Tell the builder; only then is `main` pushed,
   so the first run of the "Web page" workflow has somewhere to publish to.
3. The builder checks the live addresses.
4. **Paste** the description, the website and the topics from the section above.
5. **Register with the search engines** (free, any time after step 3):
   - Google Search Console (https://search.google.com/search-console) → Add property → "URL
     prefix" → `https://kadirhas.github.io/Eklemeli/` → verification by "HTML file": download the
     file and give it to the builder, who adds it to `site/` unchanged and pushes it; then press
     "Verify". The file has to stay in `site/` for as long as the registration shall hold.
     Then Sitemaps → enter `sitemap.xml` → Submit.
   - Bing Webmaster Tools (https://www.bing.com/webmasters) → sign in → import the site from
     Google Search Console if that is offered; otherwise add `https://kadirhas.github.io/Eklemeli/`
     by hand and give the builder Bing's file (`BingSiteAuth.xml`) the same way. Then Sitemaps →
     submit `https://kadirhas.github.io/Eklemeli/sitemap.xml`.
   - ChatGPT's search reads Bing and Gemini's reads Google, so these two cover both.
   Without this step the engines still find the page through the link in the README, later.

The page has no place for a `robots.txt` (it only counts at the top of a host, and the account
has no site of its own), so the sitemap reaches the engines only through step 5.

## At every release

When a release adds or changes something a user would notice, update in the same package:

1. `README.md`, "What it does today", the line about the versions, and the Turkish section;
2. both web pages, `site/index.html` and `site/en/index.html`, if a feature, a limit or an
   install step on them is no longer true (they hold no version numbers on purpose);
3. the two store descriptions, `fastlane/metadata/android/en-US/full_description.txt` and
   `tr-TR/full_description.txt`;
4. the claims table above, for every sentence that changed;

and run `python3 -B -m unittest tools/site/test_site.py`. A push that changes `site/` publishes
the page by itself; the workflow runs the same tests first and publishes nothing if one fails.

## The checks

`tools/site/test_site.py`, run from the top folder. With `CHROME=<headless Chrome>` it also
measures that neither page is wider than a phone 360 px wide; with `SITE_CHECK_LINKS=1` it also
fetches every outside link. `tools/site/make_share_picture.py --chrome <headless Chrome>` redraws
`site/img/share.png` (it needs Pillow). To see the page on the PC:
`python3 -m http.server -d site 8000`, then `http://localhost:8000/` in a browser.

## How we will know

Baseline on 2026-12-18: a search for "Eklemeli klavye" finds nothing of ours; 56 downloads of the
normal APK over 23 releases, the owner's own included.

- Two weeks after going live: both pages appear for `site:kadirhas.github.io/Eklemeli` in Google
  and Bing, and "Eklemeli klavye" shows a page of ours on the first page of results.
- Later, read by the owner: Search Console's searches and clicks; the repository's Insights →
  Traffic (visitors and where they came from); the download count; and what ChatGPT and Gemini
  answer to "Eklemeli klavye nedir?".

Not done in this package, by the owner's choice of 2026-12-18: posts about Eklemeli on other
sites. Mentions elsewhere are what moves chatbots most, so results come slower without them.

## Results

- **Live since 2026-12-19.** The owner switched Pages on and said "lets push"; `main` went to GitHub
  at `419d2206` and the "Web page" workflow published `site/` on its first run.
- Checked the same hour: `https://kadirhas.github.io/Eklemeli/`, `/en/`, `sitemap.xml`, the style
  sheet and the four pictures all answer 200; the Turkish page arrives as UTF-8 and both live pages
  are byte for byte the files in the repository. `/Eklemeli` and `/Eklemeli/en` without the last
  slash are redirected to the right address.
- **The address needs its capital E:** `https://kadirhas.github.io/eklemeli/` answers 404. Every
  link we write uses `Eklemeli`.
- The Turkish texts are a second version: the owner read the first, found it translated and in
  the wrong voice, and had it rewritten in "siz" (design, "Voice of the Turkish page").
- **Registered with both search engines on 2026-12-19.** Google Search Console: verified with
  Google's file `site/google5e90b82b523b143d.html` (it has to stay; a check in
  `tools/site/test_site.py` keeps it), sitemap submitted. Bing Webmaster Tools: imported from
  Google Search Console, so Bing needed no file of its own.
- **GitHub's "About" filled in the same day:** description and website as written above. Of the
  topics, `android` and `keyboard` arrived glued together as `androidkeyboard`, and
  `turkish-keyboard` is there in addition; told to the owner.
- Not tried on the emulator: the install step for a phone that is not set to Turkish (worded from
  the code).
