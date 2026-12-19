# Package 20: being found

Written on 2026-12-18. Approved by the owner the same day ("looks good").

## Why

The owner wants more people to use Eklemeli, Turkish speakers above all, and named two places
where they should meet it: Google search, and the answers of the common chatbots.

Today neither can find it. Looked up on 2026-12-18:

- A search for "Eklemeli klavye Android" returns nothing about the project. The word alone is
  taken ("eklemeli dil", "eklemeli üretim"), so the name only works together with "klavye" or
  "Keyboard".
- The README is English only. The repository's description on GitHub is close to HeliBoard's
  ("Customizable and privacy-conscious open-source keyboard for agglutinative languages"), it has
  no topics and no web page.
- "Açık kaynak Türkçe klavye" is answered mostly from F-Droid's Turkish pages, "en iyi Türkçe
  klavye" from old lists on news sites. Eklemeli's store texts, which F-Droid would show, are
  still HeliBoard's.
- Chatbots look things up through the search engines (ChatGPT through Bing, Gemini through
  Google) and repeat what they find there. A special "file for AI" (`llms.txt`) is ignored by
  Google and, by a study of 137,000 sites, read by almost nothing.
- Baseline: 56 downloads of the normal APK over 23 releases, the owner's own included.

## Goals

1. A person who searches for the name ("Eklemeli klavye", "Eklemeli Keyboard") finds a page of
   ours first, in their language, in both Google and Bing.
2. A person or a chatbot that lands on that page learns in a minute what the keyboard does, what
   it does not do, that it costs nothing and sends nothing, and how to install it.
3. The narrower questions have a page that answers them in the words people use: an open-source
   Turkish keyboard for Android, suffix suggestions, a keyboard without ads that works offline,
   Turkish letters from an English layout, an alternative to Gboard or SwiftKey.
4. The texts F-Droid will show are Eklemeli's own, in English and Turkish, ready for the request.
5. No new version of the app is needed.

## Not in this package

- Posts about Eklemeli on other sites (forums, Reddit, Ekşi). The owner chose "not now" on
  2026-12-18. Mentions on other sites are what moves chatbots most, so results without them come
  slower and smaller; this was said to the owner.
- The request to F-Droid, new screenshots, the banner image, and what happens to HeliBoard's
  store texts in the 30 other language folders and its old `changelogs/` files. They stay with
  package 11 (`docs/wp11-store-listing-proposal.md`), for late February 2027, when F-Droid's
  three-months rule allows the request.
- The line "100% FOSS keyboard, based on AOSP." on the About screen. It is in the app, so it
  goes with the next app release.
- The first start inside the app (package 18).
- `llms.txt` and anything else made only for chatbots.
- Being shown for "en iyi Türkçe klavye" beside Gboard. Not reachable for a new project by pages
  of its own.

## What must not happen

- A claim the app does not keep. Every sentence about what the keyboard does is taken from
  `CHANGELOG.md`, the README or the code, and the limits are said as plainly as the features.
- "Best", "fastest" or any comparison that is not a checkable fact. Other keyboards are named
  only for facts (ads, internet access, open source, the suffix chain).
- Words stuffed in for search engines. Each search word appears where a reader would expect it.
- Anything on the page that is loaded from another server, counts visitors or sets a cookie. The
  keyboard's promise is that nothing leaves the phone; its page behaves the same way.
- Any hint that the app is on Google Play or F-Droid.
- The owner's employer, or any private person, in any text (the project's standing rule).

## Constraints

- No cost: hosting, tools and accounts are free.
- The owner is not a web developer. The page must be something that can be left alone: plain
  files, nothing to install, nothing to build.
- Settings of the GitHub repository (description, topics, switching the page on) and the
  sign-ups at Google and Bing are done by the owner by hand. The builder does not change
  repository settings: the GitHub command-line sign-in on the build computer has no rights on the repository.
  Pushing goes through the repository's deploy key, as always.
- The owner reads every Turkish text before it is public. It speaks in their voice.
- From January 2027 Google rolls out developer verification; an APK from GitHub then installs
  only through a longer "advanced flow". The owner decided on 2026-12-10 not to pay for an
  account. The install steps must cover it.

## Approaches considered

- **A. Repository only:** a Turkish section in the README, a new description and topics, own
  store texts. Least work, nothing new to keep up to date. But Google shows a repository under
  one title in one language, and Turkish text inside an English page matches Turkish searches
  poorly.
- **B. A plus a small web page, chosen by the owner on 2026-12-18:** a free page hosted by
  GitHub from the repository, one Turkish and one English page, each with its own title and
  summary for the search engines. The price is one more thing to keep true at each release.
- C. Let GitHub turn the README into the page automatically. Dropped: English only, and
  HeliBoard's whole README would hang underneath.

## Design

### 1. The web page

**Where.** `https://kadirhas.github.io/Eklemeli/` (GitHub Pages, free). Turkish at that address,
English at `/en/` under it. Turkish is the first page because Turkish speakers are who the page
is for (builder's call).

The account has no site of its own and no own domain (looked up on 2026-12-18), so this address
stands. For the same reason there is no place for a `robots.txt`, which only counts at the top
of a host: the sitemap reaches the engines through the sign-ups in step 5 of "Order of going
live".

**How it is made.** Hand-written HTML and one CSS file in a new folder `site/` at the top of the
repository. No JavaScript, no build step, no fonts or pictures from other servers. A workflow
`.github/workflows/pages.yml` publishes the folder when `site/` changes on `main`, and can be
started by hand. `docs/` is not used as the source, so the design papers do not become web
pages.

**Look.** The README's look: the dark card and the amber of `docs/images/eklemeli-header.svg`,
the header picture at the top, the app icon as the page's icon. It must read well on a phone
first, since that is where someone decides to install a keyboard. The header picture keeps its
English words on both pages; its `alt` text is translated for the Turkish page.

**What each page holds, top to bottom:**

```
[ ek · le · me · li header picture ]
Eklemeli Klavye
Android için açık kaynak Türkçe klavye: kelimeyi ek ek tamamlar.
yap → yapacak → yapacaklar → yapacaklarınız
[ APK'yı indir ]   GitHub'da kaynak kodu          English

Ne yapar              five or six short items, each with one example, one picture
Ne yapmaz             the limits, plainly
Gizlilik ve ücret     offline, no internet permission, no ads, free, GPL-3.0
Nasıl kurulur         numbered steps
Sık sorulan sorular   six to eight questions
Kim yapıyor           one person's project, a fork of HeliBoard, written with an AI assistant
[ footer: licence, issues, HeliBoard, English ]
```

- **What it does:** the suffix bar; a wrong key forgiven; Turkish letters from plain typing on an
  English layout; names with capital and apostrophe; English words with Turkish suffixes; comma
  and dot with their space. Shorter than the README; the README and the changelog are linked for
  the rest. The picture is `docs/images/wp3-emulator.png`, copied into `site/`.
- **What it does not do:** no swipe typing out of the box (it needs a closed library that is not
  included), no voice typing of its own, Android only, early project. The builder checks each
  against the code and HeliBoard's README before writing it.
- **Install:** the button and the steps point to
  `https://github.com/kadirhas/Eklemeli/releases/latest`, never to a version. The steps say how
  to allow the install, how to switch the keyboard on, and that on a phone that is not set to Turkish, Turkish is added under
  the keyboard's settings, "Languages & Layouts" ("Diller ve Düzenler"). The builder reads the
  developer-verification pages again on the day of the build and words that step from what they
  say then, with a link to Google's own page; it cannot be tried on the emulator. The steps do
  not say which of the two files on the release page to take: the owner decided on 2026-12-10,
  for the README, that the release page's own sentence about the `-recording` file is enough,
  and the same holds here (builder's call to extend it to the page and the store texts).
- **Questions:** worded as people ask them. At least: is it free; does it send what I type; how
  is it different from Gboard or SwiftKey; can I write English or another language with it; does
  it have swipe or voice typing; why is it not on Google Play; who makes it. Answers are two or
  three sentences.
- **Who makes it:** first person, as the README. The owner appears as the GitHub account
  `kadirhas`, linked to its profile; the full name is written nowhere, also not in the parts a
  reader does not see (author tags, structured data). Builder's call, following the README; a
  name can be added later, taking one back cannot.
- **Why it is not on Google Play:** the facts only (a paid account, a project without a budget).
  No word about a planned F-Droid request, which would be a promise with a date.
- **Voice of the Turkish page:** "siz", without going formal, and the first person where the owner speaks of himself or herself. The owner's decision of 2026-12-19, after reading a first version in "sen": it read as a translation and did not flow, and "sen" sounds like a big brand acting young. The Turkish is written as Turkish, not sentence by sentence from the English; where a native would say "düzeltir", it says "düzeltir".
- **No version numbers, dates or "new in" text** anywhere on the page, so a release does not make
  it wrong. The measured result (39.5% of typing actions saved, 48.0% on words of 11+ letters)
  may be quoted with a link to `docs/wp1-results.md`.

**For the search engines, per page:** a `<title>` and a summary line (`meta description`) in the
page's language; the page's own address as its canonical address; links that tell the engines
the two pages are the same content in two languages; the tags that make a link to the page show
a title, a line and a picture when it is shared in a chat (a 1200 x 630 picture drawn from the
header, kept in `site/`); and one block of structured data that says "this is a free Android
app, here is its name, licence and download address". A `sitemap.xml` with both addresses.
Working titles: "Eklemeli Klavye: Android için açık kaynak Türkçe klavye" and "Eklemeli
Keyboard: an open-source Turkish keyboard for Android".

### 2. The README

- A short Turkish section under the header links, before "Why I'm building this": three or four
  sentences on what Eklemeli is, and a link to the Turkish web page for everything else. The
  full Turkish text lives in one place, the web page.
- The row of links at the top gets the web page and "Türkçe".
- "Try it" stays as it is.

### 3. Texts for GitHub's settings

A file `docs/wp20-notes.md` holds, ready to paste: the repository's description (English, one
sentence that contains "Turkish keyboard for Android", "open-source" and "suffix"), the web
page's address for the "Website" field, and ten to twelve topics (for example `android`,
`keyboard`, `turkish`, `turkish-language`, `input-method`, `open-source`, `autocorrect`,
`offline`, `agglutinative`, `heliboard`, `klavye`, `turkce`), with the clicks to set them.

### 4. Store texts

`fastlane/metadata/android/en-US/` and `tr-TR/`: `title.txt` ("Eklemeli Keyboard", "Eklemeli
Klavye"; 30 characters at most), `short_description.txt` (80 at most) and
`full_description.txt` (4,000 at most, the simple HTML these files already use). They say what
the web page says. Nothing else in `fastlane/` changes in this package.

### 5. Keeping it true

- The line about what to update at a release (today: the README when a release adds something a
  user would notice) is written nowhere in the repository. The builder writes it into
  `docs/wp20-notes.md`: the README, the web page and the two store descriptions.
- `docs/wp11-store-listing-proposal.md` is updated: store texts and the README's install part
  are done here; the rest stays.
- The main design's "Later" list gets one line pointing to this document.

### 6. Order of going live, and the owner's steps

1. The builder shows the owner both pages as pictures (phone width and desktop width) and the
   Turkish texts to read. Changes are made until the owner says yes.
2. The owner switches the page on: repository Settings, Pages, Source "GitHub Actions". Only
   then is `main` pushed, so the first run of the workflow does not fail.
3. The builder checks the live addresses, including whether `/Eklemeli/` and `/eklemeli/` both
   answer, and corrects the addresses written inside the pages if needed.
4. The owner pastes the description, the website and the topics.
5. The owner registers the page at Google Search Console and Bing Webmaster Tools (free; steps in
   `docs/wp20-notes.md`). Each gives a small file or a line to prove ownership; the builder adds
   it to `site/` in one more commit, and the owner submits the sitemap.

Steps 4 and 5 can happen any time after 3. Without step 5 the engines still find the page, later.

## How we will know

- At the build: every link on both pages answers; the store texts are within their limits; no
  address on the pages loads anything from another server; an independent reviewer has compared
  every claim with the changelog and the code.
- Two weeks after going live: both pages appear for `site:kadirhas.github.io/Eklemeli` in Google
  and Bing, and a search for "Eklemeli klavye" shows one of ours on the first page.
- Later, read by the owner: Search Console's searches and clicks, the repository's Insights,
  Traffic (visitors and where they came from), the download count against 56, and what ChatGPT
  and Gemini answer to "Eklemeli klavye nedir?".

## Left to the builder

- The exact wording in both languages, within the rules above.
- The page's layout and CSS, and whether the pictures are copied or redrawn for `site/`.
- How the checks at the build are run (a small script or by hand).
- Whether the structured data also marks the questions and answers.
- The branch is `wp20-being-found`; merging and pushing happen at the owner's word.
