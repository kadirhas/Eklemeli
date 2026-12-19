# Package 20, being found: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Turkish and an English web page for Eklemeli on GitHub Pages, a Turkish section in the README, Eklemeli's own store texts, and ready-to-paste texts for the repository's settings, so that Google, Bing and the chatbots that read them have something correct to find.

**Architecture:** Hand-written static pages in a new folder `site/`, published by one workflow. One Python test file checks the pages, the store texts and the README; the same tests run in the workflow before publishing. Nothing in `app/` or `suffix-engine/` changes and no app version is made.

**Tech Stack:** HTML and CSS without JavaScript, Python 3 standard library (`unittest`, `html.parser`, `json`, `xml.etree`), headless Chrome for pictures and one width check, GitHub Actions and GitHub Pages.

**Spec:** `docs/superpowers/specs/2026-12-18-being-found-design.md`

## Global Constraints

- Addresses, exactly: `BASE = https://kadirhas.github.io/Eklemeli/` (Turkish), `BASE + "en/"` (English), download `https://github.com/kadirhas/Eklemeli/releases/latest`, source `https://github.com/kadirhas/Eklemeli`.
- Every sentence about what the keyboard does or does not do is taken from `CHANGELOG.md`, `README.md` or the code, and is listed with its source in the claims table of `docs/wp20-notes.md`.
- No "best", "fastest", "en iyi", "en hızlı". Other keyboards are named only for checkable facts.
- The pages load nothing from another server, run no script, count no visitors and set no cookie.
- No version number, year or date in any text of the pages or the store descriptions.
- Nothing says or hints that the app is on Google Play or F-Droid, and nothing promises F-Droid.
- The owner appears only as the GitHub account `kadirhas`. The full name, the owner's employer and any private person appear nowhere: not in visible text, tags, structured data, file names or commit messages beyond the configured author.
- The pages and the store texts do not say which of the two files on the release page to take, and do not mention the `-recording` file. The README's "Try it" section is not edited.
- Turkish text uses "siz" without going formal, and the first person where the owner speaks about the project (changed by the owner on 2026-12-19; the first version used "sen").
- The builder changes no setting of the GitHub repository and uses `gh` for nothing that writes. Pushing goes through the repository's deploy key, only at the owner's word.
- `main` is not pushed before the owner has switched Pages on (Task 7).
- Pictures and other artefacts made for the owner's review go to `/home/kadirhas/.local/share/eklemeli-wp20/`, never into the repository.
- Headless Chrome: `/home/kadirhas/.cache/ms-playwright/chromium_headless_shell-1247/chrome-headless-shell-linux64/chrome-headless-shell` (confirm the path; `art/launcher_icon/make_icon.py` shows how it is called).
- Tests: `python3 -B -m unittest tools/site/test_site.py -v` from the repository's top folder. Tests that need Chrome read its path from the environment variable `CHROME` and are skipped without it; the test that fetches outside links runs only with `SITE_CHECK_LINKS=1`.

## Review Focus

1. A phone 360 px wide: no sideways scrolling; the chain `yap → yapacak → yapacaklar → yapacaklarınız` and every `code` example wrap inside the screen. (Task 1, `test_no_sideways_scroll_at_360`.)
2. The link pasted into WhatsApp or Telegram: the preview needs an absolute address of a PNG, 1200 x 630, under 300 kB. (Task 1, `test_share_picture`.)
3. The page lives under `/Eklemeli/`, not at the top of the host: a link that starts with `/` leads to a 404. (Task 1, `test_links_are_relative_and_exist`; live check in Task 7.)
4. Turkish letters: the file is UTF-8 and says so in its first 1,024 bytes; no CSS turns letters into capitals (`i` would become `I` instead of `İ`). (Task 1, `test_charset_first`, `test_no_text_transform`.)
5. A reader who gets no pictures (a chatbot, a screen reader, a slow connection): the name, the claim and every feature are text; every picture has an `alt` in the page's language. (Task 1, `test_one_h1_with_name`, `test_pictures_have_alt`.)

## File Structure

| File | Purpose |
|---|---|
| `tools/site/test_site.py` (new) | All checks of this package |
| `tools/site/make_share_picture.py` (new) | Draws `site/img/share.png` from the header picture with headless Chrome |
| `site/index.html`, `site/en/index.html` (new) | The Turkish and the English page |
| `site/style.css` (new) | The one style sheet for both |
| `site/img/` (new) | `eklemeli-header.svg`, `suffix-bar.png`, `icon.png`, `share.png` |
| `site/sitemap.xml` (new) | The two addresses |
| `.github/workflows/pages.yml` (new) | Runs the tests, then publishes `site/` |
| `fastlane/metadata/android/{en-US,tr-TR}/{title,short_description,full_description}.txt` | Eklemeli's own store texts |
| `README.md` | Turkish section, two links in the top row |
| `docs/wp20-notes.md` (new) | Claims table, texts for GitHub's settings, the owner's steps, the release rule, results |
| `docs/wp11-store-listing-proposal.md`, main design ("Later" list and state line) | What moved here |

---

### Task 1: The checks and the English page

**Files:**
- Create: `tools/site/test_site.py`, `tools/site/make_share_picture.py`, `site/en/index.html`, `site/style.css`, `site/img/*`, `docs/wp20-notes.md` (claims table only)

**Interfaces:**
- Produces: in `test_site.py` the constants `BASE`, `DOWNLOAD`, `PAGES = {"tr": "site/index.html", "en": "site/en/index.html"}`, `SECTION_IDS = ["what", "limits", "privacy", "install", "faq", "who"]`, and a helper `load(lang) -> Page` whose `Page` has `.raw` (str), `.title`, `.metas` (dict name-or-property → content), `.links` (list of `(rel, hreflang, href)`), `.hrefs`, `.srcs`, `.imgs` (list of attribute dicts), `.sections` (dict id → inner text), `.jsonld` (list of parsed objects), `.text` (visible text). Per-page tests loop over `PAGES` with `self.subTest(lang=...)`, so Task 2 adds no test code for the Turkish page.
- Produces: the page skeleton Task 2 translates: six `<section id>` in the order of `SECTION_IDS`, six `<li>` in `#what`, four `<li>` in `#limits`, an `<ol>` in `#install`, seven `<h3>` in `#faq`.

- [ ] **Step 1: Write `tools/site/test_site.py` with these tests.** Each loops over both pages unless it says otherwise.

| Test | Asserts |
|---|---|
| `test_pages_exist_with_language` | file exists; `<html lang>` is `tr` for the Turkish page, `en` for the English one |
| `test_charset_first` | `<meta charset="utf-8">` within the first 1,024 bytes; the file decodes as UTF-8 |
| `test_title_and_summary` | one `<title>`, 30 to 65 characters, contains `Eklemeli Klavye` (tr) or `Eklemeli Keyboard` (en); `meta description` 70 to 160 characters |
| `test_canonical_and_languages` | `link rel=canonical` is the page's own address; `rel=alternate` links: `hreflang=tr` → `BASE`, `en` → `BASE + "en/"`, `x-default` → `BASE + "en/"` |
| `test_share_tags` | `og:title`, `og:description`, `og:url` (own address), `og:type` = `website`, `og:locale` = `tr_TR` or `en_US`, `og:image` = `BASE + "img/share.png"`, `twitter:card` = `summary_large_image` |
| `test_share_picture` | (once) `site/img/share.png` is a PNG of 1200 x 630 (read from the file's header) and under 300,000 bytes |
| `test_structured_data` | exactly one `application/ld+json` block; it parses; `@type` = `SoftwareApplication`; `operatingSystem` = `Android`; `offers.price` = `"0"`; `downloadUrl` = `DOWNLOAD`; `url` = own address; `inLanguage` = page language; no key named `author`, `softwareVersion`, `aggregateRating` or `review` |
| `test_no_outside_resources_no_script` | every `src`, every `href` of a `<link>` other than `canonical`/`alternate`, and every `url(...)`/`@import` in `site/style.css` is relative; no `<script>` other than the ld+json block; no `<iframe>`, `<form>`, `<object>`, `<embed>` |
| `test_links_are_relative_and_exist` | no `href` or `src` starts with `/`; every relative one points to a file that exists under `site/` (a folder counts if it holds `index.html`) |
| `test_download_link` | `DOWNLOAD` appears at least twice in `hrefs`; no `href` contains `/releases/tag/` or `/releases/download/` |
| `test_sections` | the six ids of `SECTION_IDS` in that order; 6 `<li>` in `#what`, 4 in `#limits`, at least 4 `<li>` in the `<ol>` of `#install`, exactly 7 `<h3>` in `#faq` |
| `test_one_h1_with_name` | exactly one `<h1>`; its text is `Eklemeli Klavye` or `Eklemeli Keyboard` |
| `test_pictures_have_alt` | every `<img>` has a non-empty `alt`, `width` and `height` |
| `test_language_switch` | the Turkish page links to `en/`, the English page to `../` |
| `test_no_versions_or_dates` | visible text and ld+json match neither `\b0\.\d{1,2}(\.\d+)?\b` nor `\bv\d` nor `\b20\d\d\b` |
| `test_banned_words` | (pages, `site/style.css`, and the six store text files) lower-cased text contains none of: the words of the owner's own name (read from the last commit's author), `en iyi`, `en hızlı`, `best `, `fastest`, `-recording`, `f-droid`; lower-case with Turkish rules for the Turkish files (`İ` → `i`, `I` → `ı`) |
| `test_no_text_transform` | `site/style.css` does not contain `text-transform` |
| `test_no_sideways_scroll_at_360` | needs `CHROME`: for each page, a temporary harness page outside the repository holds an `<iframe>` 360 px wide on the page and writes the inner document's `scrollWidth` into its own DOM; run Chrome with `--allow-file-access-from-files --dump-dom`; assert `scrollWidth <= 360` |
| `test_outside_links_answer` | needs `SITE_CHECK_LINKS=1`: every `https://` link on both pages except those under `BASE` answers with a status below 400 |

- [ ] **Step 2: Run the tests.** Expected: every test fails or errors because `site/` does not exist.

- [ ] **Step 3: Collect the claims.** In `docs/wp20-notes.md`, write the table "Claim, as the English page says it | Source" before writing the page. Rows needed, each with a file and line or a changelog version as source:
  - the six features of `#what`, in this order: the suffix bar; a wrong key forgiven; Turkish letters from plain typing on an English layout; names with their capital and apostrophe; English words with Turkish suffixes; comma and dot with their space (sources: `README.md` "What it does today", `CHANGELOG.md`);
  - the four limits of `#limits`: no swipe typing as installed (HeliBoard's README: "Glide typing (only with closed source library)"); no voice typing of its own (read what the voice key does in the code and say exactly that); Android only, from Android 5.0 (`minSdk = 21` in `app/build.gradle.kts`); an early project (README: "The project is early");
  - privacy and price: no internet permission (`grep -c INTERNET app/src/*/AndroidManifest.xml` gives 0 for both manifests); what the keyboard learns stays on the phone (README); no ads, free, GPL-3.0 (`LICENSE`); the permissions the app does declare (`READ_CONTACTS`, the user dictionary, vibration, start after boot): read in the code when contacts are read and say so in one sentence, because a reader who checks the permission list must not be surprised;
  - the measured result, if quoted: 39.5% of typing actions saved against 36.3 to 38.3% for an ordinary bar, 48.0% against 37.7% on words of 11+ letters, simulated (`docs/wp1-results.md`), with a link to that file on GitHub;
  - Gboard and SwiftKey, facts only: closed source; they have internet access (source: each app's page on Google Play, "App permissions", read on the day of the build); what they have that Eklemeli lacks (swipe typing, voice typing). Nothing about ads, speed or quality;
  - Google Play: a developer account costs a one-time fee and the project has no budget (`docs/wp11-store-listing-proposal.md`);
  - who makes it: one person, GitHub account `kadirhas`; a fork of HeliBoard; Eklemeli's own code and texts are written with an AI assistant under the owner's direction (README, "Under the hood").
  A claim without a source is not written on the page.

- [ ] **Step 4: Read the developer-verification pages again** (`https://developer.android.com/developer-verification/guides/faq`, `https://support.google.com/android-developer-console/answer/17131204`) and add one row to the claims table for the install step that covers it. The step names no date: it says that Android may ask for extra steps before installing an app from outside a store, what those steps are as the pages describe them on the day of the build, and links to Google's page.

- [ ] **Step 5: Copy and draw the pictures into `site/img/`.** `eklemeli-header.svg` from `docs/images/`; `suffix-bar.png` from `docs/images/wp3-emulator.png` (540 x 1165); `icon.png` from `fastlane/metadata/android/en-US/images/icon.png` (512 x 512); `share.png` from `tools/site/make_share_picture.py --chrome <path>`: the header picture 1200 px wide, centred on a 1200 x 630 canvas of `#11131c`, saved as PNG; reduce colours if it is over 300 kB.

- [ ] **Step 6: Write `site/style.css` and `site/en/index.html`.**
  - Look: background `#11131c`, cards `#1c2032` with border `#272b3d`, accent `#f5b83d` (the header picture's colours); system fonts (`system-ui` stack; `ui-monospace` stack for `code`); text and link colours with a contrast of at least 4.5 to 1 against their background; one column, at most about 44 rem wide; built for 360 px first.
  - Head: the tags the tests name; `<link rel="icon" href="../img/icon.png">`; title "Eklemeli Keyboard: open-source Turkish keyboard for Android".
  - Structured data, exactly these keys: `@context`, `@type`, `name` ("Eklemeli Keyboard"; "Eklemeli Klavye" on the Turkish page), `alternateName` (the other language's name), `description` (the page's summary line), `operatingSystem`, `applicationCategory` ("UtilitiesApplication"), `inLanguage`, `url`, `downloadUrl`, `sameAs` (the repository), `license` ("https://www.gnu.org/licenses/gpl-3.0.html"), `isAccessibleForFree` (true), `image` (`BASE + "img/share.png"`), `offers` (`Offer`, price "0", priceCurrency "USD"). The questions and answers are not marked as structured data (the plan's call: Google shows that marking only for government and health sites, and the visible text is what the engines read).
  - Body, top to bottom: header picture (`alt` from the SVG's own description); `<h1>`; the one-line claim; the chain `yap → yapacak → yapacaklar → yapacaklarınız`; the download button and the links "Source on GitHub" and "Türkçe"; then the six sections. `#what`: six items, each one sentence and one `code` example, with `suffix-bar.png` beside or under them and links to the README and the changelog on GitHub for the rest. `#install`: download from `DOWNLOAD`; open the file and allow the install; the verification step of Step 4; switch the keyboard on and choose it (the keyboard's own first screen leads through both: `setup_step1_title`, `setup_step2_title` in `app/src/main/res/values/strings.xml`); on a phone that is not set to Turkish, add Turkish under the keyboard's settings, "Languages & Layouts". `#faq`, seven `<h3>` in this order: Is it free? · Does it send what I type anywhere? · How is it different from Gboard or SwiftKey? · Can I also write in English or another language? · Does it have swipe typing or voice typing? · Why is it not on Google Play? · Who makes it? Each answer is two or three sentences; the last one is one sentence with a link to `#who`. `#who`: first person, the account `kadirhas` linked to its GitHub profile, HeliBoard named and linked as what Eklemeli is a fork of, the AI assistant, where to report a problem (this repository's issues, not HeliBoard's). Footer: licence, source, issues, HeliBoard, the other language.

- [ ] **Step 7: Run the tests** with `CHROME` set. Expected: every test passes for `en`; the subtests for `tr` fail because `site/index.html` is missing.

- [ ] **Step 8: Look at it.** Take a full-page picture of the English page with headless Chrome at 390 px and at 1280 px width into `/home/kadirhas/.local/share/eklemeli-wp20/` and read both pictures. Fix what looks broken: text touching the edge, a picture stretched, the button below the first screen on a phone.

- [ ] **Step 9: Commit.** `git add tools/site site docs/wp20-notes.md`; message `feat: a web page for Eklemeli, English, with its checks`.

### Task 2: The Turkish page and the sitemap

**Files:**
- Create: `site/index.html`, `site/sitemap.xml`
- Modify: `tools/site/test_site.py` (two tests), `docs/wp20-notes.md` (a column in the claims table)

**Interfaces:**
- Consumes: the skeleton, `style.css` and `load()` from Task 1.

- [ ] **Step 1: Add two tests.** `test_pages_match`: both pages have the same number of `<li>` in `#what`, `#limits` and `#install`, the same number of `<h3>` in `#faq`, the same number of `<img>` and of `<code>` elements. `test_sitemap`: `site/sitemap.xml` parses as XML in the namespace `http://www.sitemaps.org/schemas/sitemap/0.9` and its `<loc>` values are exactly `BASE` and `BASE + "en/"`.
- [ ] **Step 2: Run.** Expected: both new tests and all `tr` subtests fail.
- [ ] **Step 3: Write `site/index.html`.** The English page written again in Turkish, not translated word for word. Title "Eklemeli Klavye: Android için açık kaynak Türkçe klavye"; `<h1>` "Eklemeli Klavye"; claim "Android için açık kaynak Türkçe klavye: kelimeyi ek ek tamamlar." (the owner may change it); section headings "Ne yapar", "Ne yapmaz", "Gizlilik ve ücret", "Nasıl kurulur", "Sık sorulan sorular", "Kim yapıyor"; the seven questions: Ücretsiz mi? · Yazdıklarımı bir yere gönderiyor mu? · Gboard veya SwiftKey'den farkı ne? · İngilizce ya da başka bir dilde de yazabilir miyim? · Kaydırarak yazma ya da sesle yazma var mı? · Neden Google Play'de yok? · Kim yapıyor? Paths are `style.css`, `img/...`, `en/`. Names of menus are the app's own Turkish strings (`app/src/main/res/values-tr/strings.xml`: "Diller ve Düzenler", the set-up screen's steps). The words people search with appear where a reader expects them, at least once each in running text: "Türkçe klavye", "açık kaynak", "ek önerisi" or "ek ek", "reklamsız", "çevrimdışı" or "internet izni yok", "Türkçe karakter". The header picture's `alt` is in Turkish.
- [ ] **Step 4: Add the Turkish sentence beside each row of the claims table**, so the owner and the reviewer see that both pages claim the same.
- [ ] **Step 5: Write `site/sitemap.xml`** with the two addresses and no dates.
- [ ] **Step 6: Run the tests** with `CHROME` set. Expected: all pass.
- [ ] **Step 7: Look at it**, as Task 1 Step 8, for the Turkish page. Turkish words are longer: check the button and the headings at 360 px.
- [ ] **Step 8: Commit.** Message `feat: the web page in Turkish, and its sitemap`.

### Task 3: Eklemeli's own store texts

**Files:**
- Modify: `fastlane/metadata/android/en-US/{title,short_description,full_description}.txt`, the same three in `tr-TR/`, `tools/site/test_site.py`

- [ ] **Step 1: Add `test_store_texts`** over both folders: `title.txt` is `Eklemeli Keyboard` (en-US) or `Eklemeli Klavye` (tr-TR); `short_description.txt` is at most 80 characters, does not end with a full stop, does not contain `HeliBoard`; `full_description.txt` is at most 4,000 characters, contains `Eklemeli` and `HeliBoard`, contains no `<script`, and passes `test_no_versions_or_dates`' patterns. Lengths are counted after stripping the final newline. `test_banned_words` already covers these files.
- [ ] **Step 2: Run.** Expected: fails on the titles ("HeliBoard").
- [ ] **Step 3: Write the six files.** The short description says what the page's claim says. The full description uses the simple HTML these files already use (`<ul>`, `<li>`, `<a>`, `<i>`): what it does (the six features), what it does not, privacy, that it is a fork of HeliBoard and keeps HeliBoard's features, where to report problems. Every sentence is a row of the claims table. Nothing else under `fastlane/` changes.
- [ ] **Step 4: Run the tests.** Expected: all pass.
- [ ] **Step 5: Commit.** Message `docs: Eklemeli's own store texts in English and Turkish`.

### Task 4: README, texts for GitHub's settings, and the papers

**Files:**
- Modify: `README.md`, `docs/wp20-notes.md`, `docs/wp11-store-listing-proposal.md`, `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, `tools/site/test_site.py`

- [ ] **Step 1: Add `test_readme`:** `README.md` contains the line `## Türkçe` before `## Why I'm building this`; it contains `https://kadirhas.github.io/Eklemeli/` at least twice (top row and Turkish section); the text between `## Try it` and `## Under the hood` is byte for byte what `git show main:README.md` has there.
- [ ] **Step 2: Run.** Expected: fails.
- [ ] **Step 3: Edit `README.md`.** In the top row of links add `<a href="https://kadirhas.github.io/Eklemeli/">Web page</a>` after the download link and `<a href="#türkçe">Türkçe</a>` at the end. Under the row, before "Why I'm building this", add `## Türkçe`: three or four sentences in Turkish on what Eklemeli is (the Turkish page's claim and two of its features) and a link "Türkçe sayfa" to `BASE`. Nothing else in the README changes; HeliBoard's part stays.
- [ ] **Step 4: Finish `docs/wp20-notes.md`** with these parts, after the claims table:
  - "Texts for GitHub's settings": the description (English, one sentence, at most 350 characters, containing "Turkish keyboard for Android", "open-source" and "suffix"); the website `BASE`; twelve topics, lower case: `android`, `keyboard`, `turkish`, `turkish-language`, `input-method`, `open-source`, `autocorrect`, `offline`, `agglutinative`, `heliboard`, `klavye`, `turkce`; and the clicks: on the repository's first page, the gear beside "About".
  - "The owner's steps": the five steps of the design's "Order of going live", each with its clicks: Settings → Pages → Build and deployment → Source: "GitHub Actions"; Google Search Console → Add property → "URL prefix" → `BASE` → verification by HTML file; Bing Webmaster Tools → import from Google Search Console; in both, submit `BASE + "sitemap.xml"`. Read the two services' help pages on the day of the build and correct the clicks if they changed.
  - "At every release": when a release adds or changes something a user would notice, update the README's "What it does today", both web pages and the two store descriptions, and run the tests.
  - "How we will know": the design's list, with the baseline of 2026-12-18 (56 downloads of the normal APK over 23 releases; "Eklemeli klavye" finds nothing of ours).
- [ ] **Step 5: Update the papers.** In `docs/wp11-store-listing-proposal.md`, mark item 1 (store texts) as done in package 20 for English and Turkish, and say that the README's install part stays as it is by the owner's decision. In the main design, add one line to the "Later" list ("Being found: package 20, `docs/superpowers/specs/2026-12-18-being-found-design.md`") and bring the state line near the top up to date in the form the earlier packages used.
- [ ] **Step 6: Run the tests.** Expected: all pass.
- [ ] **Step 7: Commit.** Message `docs: a Turkish section in the README, and package 20's notes`.

### Task 5: The workflow that publishes the page

**Files:**
- Create: `.github/workflows/pages.yml`

- [ ] **Step 1: Write the workflow.** Name "Web page". Triggers: push to `main` with paths `site/**`, `tools/site/**`, `.github/workflows/pages.yml`; `workflow_dispatch`. Permissions: `contents: read`, `pages: write`, `id-token: write`. Concurrency group `pages`, `cancel-in-progress: false`. One job on `ubuntu-latest` with environment `github-pages` (url from the deploy step): `actions/checkout`; run `python3 -B -m unittest tools/site/test_site.py` (the Chrome and outside-link tests skip there); `actions/configure-pages`; `actions/upload-pages-artifact` with `path: site`; `actions/deploy-pages`. Use the current major version of each action as its own releases page shows on the day of the build; `release-notes.yml` shows the file's house style (a comment under the name that says what the workflow does).
- [ ] **Step 2: Check the file.** `python3 -c "import yaml,sys; yaml.safe_load(open('.github/workflows/pages.yml'))"` if PyYAML is there, otherwise read it against GitHub's own example for a static Pages site. `test_readme`'s check that fetches `main`'s README must work in a fresh checkout: `actions/checkout` fetches one commit, so that test compares with `main` only when the ref exists and is skipped otherwise; adjust the test and say so in the notes.
- [ ] **Step 3: Run all tests.** Expected: all pass.
- [ ] **Step 4: Commit.** Message `ci: publish the web page from site/`.

### Task 6: The independent review, and what the owner reads

**Files:** none in the repository beyond fixes; artefacts in `/home/kadirhas/.local/share/eklemeli-wp20/`.

- [ ] **Step 1: Run every check once more:** the tests with `CHROME` and with `SITE_CHECK_LINKS=1`; `git diff --stat main` shows changes only in `site/`, `tools/site/`, `.github/workflows/pages.yml`, the six store files, `README.md` and `docs/`; `git log main..` and the diff contain no mention of the owner's employer.
- [ ] **Step 2: Independent review** by a fresh reviewer who gets the design, this plan and the branch, with three tasks: (a) compare every row of the claims table with its source and every sentence of both pages and both store descriptions with the table: report any claim that is stronger than its source or has no row; (b) read the Turkish page and the Turkish store text as a native reader: spelling, suffixes, the "sen" voice, sentences that sound translated; (c) the design's "What must not happen" list, point by point. Fix what is found, rerun the tests, commit.
- [ ] **Step 3: Make the owner's pictures:** `tr-phone.png`, `tr-desktop.png`, `en-phone.png`, `en-desktop.png` (full page, 390 px and 1280 px wide) and `turkce-metinler.md` (every Turkish text in one file: the page, the README section, the three store texts) in the artefacts folder.
- [ ] **Step 4: Stop and hand over.** Tell the owner where the pictures and the Turkish texts are, how to see the page live on their own computer (`python3 -m http.server -d /home/kadirhas/keyboard/site 8000`, then `http://localhost:8000/` in the browser), what the review found, and that nothing is public until they say so. Their changes to the Turkish come back through Steps 1 and 3.

### Task 7: Going live (only after the owner's yes to Task 6)

- [ ] **Step 1:** The owner switches Pages on (notes, step 2) and says so. Before that, nothing is merged or pushed.
- [ ] **Step 2:** At the owner's word, merge `wp20-being-found` into `main` and push through the deploy key, after the usual search of the outgoing commits for mentions of the owner's employer. Watch the "Web page" run; if it fails, read why before anything else is tried.
- [ ] **Step 3: Check the live page.** `curl -s -o /dev/null -w "%{http_code}"` gives 200 for `BASE`, `BASE + "en/"`, `BASE + "sitemap.xml"`, `BASE + "img/share.png"` and `BASE + "style.css"`; try `https://kadirhas.github.io/eklemeli/` and write into the notes what it answers; fetch `BASE` and confirm the Turkish letters arrive intact and the response says UTF-8. If the live address differs from `BASE` in any way, correct the constant, the pages, the sitemap, the README and the notes in one commit.
- [ ] **Step 4:** Give the owner the description, website and topics to paste (notes, step 4) and the sign-up steps (notes, step 5). When they bring Google's file (and Bing's, if they did not import), add it to `site/` as it is, commit, push at their word, and confirm the file answers with 200.
- [ ] **Step 5:** Write the results into `docs/wp20-notes.md` (what is live, what the owner has done, what is open), update the project memory, and put a reminder in the owner's Google Calendar two weeks after the day the page went live (free, pop-up at start), with the folder `/home/kadirhas/keyboard` and the sentence to paste: "check how package 20's pages show up in Google and Bing, and what the numbers say".
