<p align="center">
  <img src="docs/images/eklemeli-header.svg" width="860" alt="ek · le · me · li: with the adding of suffixes. Eklemeli is the Turkish word for agglutinative: building words by adding suffix after suffix.">
</p>

<h3 align="center">An Android keyboard that follows a Turkish word as it grows.</h3>

<p align="center">
  <code>yap</code> → <code>yapacak</code> → <code>yapacaklar</code> → <code>yapacaklarınız</code>
</p>

<p align="center">
  <a href="https://github.com/kadirhas/Eklemeli/releases"><b>Download the APK</b></a> ·
  <a href="https://kadirhas.github.io/Eklemeli/en/">Web page</a> ·
  <a href="CHANGELOG.md">What each version adds</a> ·
  <a href="docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md">Design</a> ·
  <a href="docs/wp1-results.md">Measured results</a> ·
  <a href="suffix-engine/">Suffix engine</a> ·
  <a href="#türkçe">Türkçe</a>
</p>

## Türkçe

Eklemeli, Android için ücretsiz ve açık kaynak bir Türkçe klavye. Bir öneriye dokunduğunuzda kelime bitmiş sayılmaz; öneri çubuğu sıradaki ekleri gösterir: `yap` → `yapıyor` → `yapıyorsun` → `yapıyorsunuz`. Yanlış basılan tuşları ve İngilizce klavye düzeniyle yazılan Türkçe karakterleri düzeltir (`yaptim` → `yaptım`), internete bağlanmaz ve reklam içermez.

Ne yaptığını, ne yapmadığını ve nasıl kurulduğunu Türkçe sayfada okuyabilirsiniz: **[kadirhas.github.io/Eklemeli](https://kadirhas.github.io/Eklemeli/)**

## Why I'm building this

I type in Turkish, English and Swedish every day, often in one sentence. Keyboards handle the last two well. Turkish is different: a single word can carry a whole sentence's worth of suffixes. *Yapacaklarınızdandı* is one word, and it means "it was one of the things you were going to do". A suggestion bar that thinks in finished words gives up after the first suffix.

I wanted a keyboard that follows the word as it grows. Nobody makes one, so I'm building it. No ads, no paid tier, and GPL so it stays free. If it works for Turkish, Finnish, Hungarian and Japanese are next in line.

## What it does today

<img src="docs/images/wp3-emulator.png" align="right" width="270" alt="Typing Yap, then tapping Yapıyor, Yapıyorsun and Yapıyorsunuz: after each tap the bar offers the next suffixes">

**The suffix bar.** Tap a suggestion and the bar offers what can come next: `yap` offers `yapıyor`, which offers `yapıyorsun`, which offers `yapıyorsunuz`. The keyboard writes the space itself after every tap, so the next word you type stands apart, and a tap on what comes next takes the word on.

**It forgives a wrong key.** A Turkish word with a letter hit on the next key still gets its suggestions, and the space fixes up to three wrong letters: `yaoacaklsr` becomes `yapacaklar`. Where the finger landed counts: a letter hit near the edge of its key may be meant for the neighbour, one hit in the middle is taken as meant. With the number row shown, a digit hit for the letter under it is fixed too (`yapı5or`), also in a word of another language you added to the keyboard (`toge4her` becomes `together`); a digit touched on its own key stays (`mp3`). One backspace right after the space puts your letters back.

**A slip in an English or Swedish word.** Letters that are no word in any of your languages become the first word of the keyboard's own suggestions when your touches and the word's commonness speak for it: `toge4jer` becomes `together`, and `tgw` becomes `the` if the two wrong keys were touched towards the right ones. The further the letters are from the word, the more common it has to be; random letters and a code stay. A name no list has can be changed if it lies one letter from a common word: one backspace takes the fix back, and that string is then left alone. In a Turkish sentence the Turkish rules act instead.

**The shortest words.** A word of two or three letters with one wrong key is too short for the rules above. When the letters are no word in the language of the sentence, one neighbouring key gives a common word of that language, and your touch leaned towards that key, the space writes that word: `ib` becomes `in`. Touched in the middle of its keys, a short word is never changed, and a name typed with its capital stays.

**A correction that changes no letter.** Where the keyboard's own correction would only put a word in capitals or add a mark to a letter (`trt` to `TRT`), Eklemeli first looks for the word you meant: with the last touch leaning towards `y` the space writes `try`. Typed precisely, an abbreviation keeps its capitals.

**The right capital I.** Turkish has two: `İ` and `I`. With Turkish and another language enabled, a first letter the keyboard capitalised by itself follows the language of the word: `İyi` but `I think`, on either layout.

**It learns how you write.** A form you wrote once is offered first the next time. Before you type, the bar shows your most used words of the language you are writing in. All of it stays on the phone.

**It guesses the next word.** After `teşekkür` the bar shows `ederim` before you type a letter, and after `çok` and a `g` it shows `güzel`. It looks two words back: after `i would like` it shows `to`, after `her şey` `yolunda`, and a word that very often follows the two words before it stands in the middle of the bar. The guesses come from a table of which word most often follows which, and which follows two words in a row, for Turkish, English and Swedish, and what you write often keeps its place in front of them, unless a word follows the two words before often enough to take the middle. A guess is only shown: the space never writes it.

**It follows the language you write in.** With several languages on one keyboard, each word you write counts for the languages in which it is common, so after Turkish text `maybe i should go` gets its `I` and `jag har` is Swedish from the second word, while one English word in a Turkish sentence changes nothing. Each app starts in the language you last wrote in it.

**Swedish `å` and `ä` without their keys.** On a layout that lacks them, such as the Turkish one, type a plain `a`: in a Swedish sentence the space writes `jag är här` for `jag ar har` and leaves `jag har` alone. The word before chooses the spelling, through the same table that guesses the next word. A Turkish `da` or `var` and an English `at` stay as they are. Letters that are no word at all become the spelling the word before speaks for (`vi ater` → `vi äter`, `livet ater` → `livet åter`), or the one Swedish text has more often (`Jasa` → `Jaså`, and `Förlat` → `Förlåt` behind Swedish text); the other spelling stands on the right of the bar.

**English words with Turkish suffixes.** In a Turkish sentence, `push` offers `pushladım`. Type `branche` once and the keyboard knows that `branch` takes front vowels: `branchi`, `branchten`.

**Turkish letters without Turkish keys.** For writing Turkish on an English layout: the space writes `yaptim` as `yaptım` and `bugun` as `bugün`, and `ogre` offers `öğret`, `öğren` and `öğrenci`. The Turkish layout behaves as before.

**A comma or a dot with its space.** `gelirken,` shows its space at once, also after a word tapped from the bar, and a comma or dot takes the place of a space in front of it. (HeliBoard's "Autospace after punctuation", on from the start since 0.11.2.)

**It helps before you find the settings.** Correction, the bar and the comma's space work in every text field from the first word, also where the app did not ask for them; a password field is left alone, and a field for a web or e-mail address is not corrected.

**The first start asks which languages you type in.** Turkish and the phone's languages are ticked, and your answer becomes one keyboard: the Turkish letters with the other languages added. A second page shows what the bar does, with a box to try it in; "How it works" in the settings opens it again.

**Names with their capital and their apostrophe.** The space writes `ankaraya` as `Ankara'ya` and `ahmetin` as `Ahmet'in`; the plural takes no apostrophe (`Ahmetler`). An apostrophe you type yourself always stays. The list holds well-known names only, and one backspace takes a fix back for good.

**Everything else is [HeliBoard](https://github.com/HeliBorg/HeliBoard)** 4.3-beta2, which Eklemeli is a fork of: fully offline, themes, layouts and typing in several languages at once.

The project is early. The suffix bar arrived in 0.2, the capital I in 0.3, learning and foreign stems in 0.4, the fixes for a wrong key in 0.5, 0.6 and 0.8, Turkish letters without Turkish keys in 0.9, the comma and dot in 0.10, names with their apostrophe in 0.11, a digit hit for a letter in English and Swedish words in 0.12, other slips in such words in 0.14, the next word from the word before in 0.15, the new reading of the sentence's language in 0.16, the first start in 0.19, the corrections that change no letter and the shortest words in 0.20 and 0.21, Swedish `å` and `ä` from a plain `a` in 0.23, the two words before in 0.24, and the choice among Swedish spellings of letters that are no word in 0.25. Since 0.11.2 the settings that all of this needs are on from the start.

<br clear="right">

## Does it help?

I measured it before building the keyboard, with a simulated typist on 20.8 million held-back Turkish word occurrences. The numbers are the share of typing actions saved.

| | All words | Words of 11+ letters |
|---|---|---|
| Ordinary suggestion bar | 36.3–38.3% | 37.7% |
| Eklemeli | **39.5%** | **44.5%** |

The lead is small overall, because three quarters of typed words are 7 letters or shorter and any keyboard is good at those. The suffix chain earns its place on the long ones. The [results](docs/wp1-results.md) have the method and the caveats.

## Try it

- **Install:** download the APK from [Releases](https://github.com/kadirhas/Eklemeli/releases) on your phone and open it. It installs next to HeliBoard and other keyboards.
- **Switch it off:** Settings → Text correction → Suffix suggestions.
- **Problems with Eklemeli** belong in [this repository's issues](https://github.com/kadirhas/Eklemeli/issues), not HeliBoard's.

## Under the hood

- **Design and plans:** [`docs/`](docs/), starting with the [design](docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md).
- **Suffix engine:** [`suffix-engine/`](suffix-engine/), a plain Kotlin library with a terminal demo. It builds without Android tools.
- **How it is built:** the Eklemeli-specific code and documents are written with an AI assistant (Claude) under the owner's direction.
- **Licence:** GPL-3.0, as HeliBoard. The Turkish data comes from Zemberek-NLP and OpenSubtitles frequency lists; see [`suffix-engine/DATA-SOURCES.md`](suffix-engine/DATA-SOURCES.md).
- **Names:** the keyboard is called Eklemeli in English, Turkish and Swedish. Other translations still say HeliBoard in a few settings titles.

Thanks to the HeliBoard, OpenBoard and AOSP keyboard developers, whose work this builds on. Everything below is HeliBoard's own README.

---

# HeliBoard
HeliBoard is a privacy-conscious and customizable open-source keyboard, based on AOSP / OpenBoard.
Does not use internet permission, and thus is 100% offline.

[<img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png" alt="Get it on F-Droid" height="80">](https://f-droid.org/packages/helium314.keyboard/)
[<img src="https://user-images.githubusercontent.com/663460/26973090-f8fdc986-4d14-11e7-995a-e7c5e79ed925.png" alt="Get APK from GitHub" height="80">](https://github.com/HeliBorg/HeliBoard/releases/latest)
[<img src="https://gitlab.com/IzzyOnDroid/repo/-/raw/master/assets/IzzyOnDroid.png" alt="Get it on IzzyOnDroid" height="80">](https://apt.izzysoft.de/fdroid/index/apk/helium314.keyboard)

## Table of Contents

- [Features](#features)
- [Contributing](#contributing-)
   * [Reporting Issues](#reporting-issues)
   * [Translations](#translations)
   * [To Community](#to-community)
   * [Code Contribution](CONTRIBUTING.md)
- [Links](#links)
- [License](#license)
- [Credits](#credits)
  * [Funding](#funding)

# Features
<ul>
  <li>Add dictionaries for suggestions and spell check</li>
  <ul>
    <li>build your own, or get them  <a href="https://codeberg.org/Helium314/aosp-dictionaries#dictionaries">here</a> (quality may vary)</li>
    <li>additional dictionaries for emojis or scientific symbols can be used to provide suggestions (similar to "emoji search")</li>
    <li>note that for Korean layouts, suggestions only work using <a href="https://github.com/openboard-team/openboard/commit/83fca9533c03b9fecc009fc632577226bbd6301f">this dictionary</a>, the tools in the dictionary repository are not able to create working dictionaries</li>
  </ul>
  <li>Customize keyboard themes (style, colors and background image)</li>
  <li>Emoji search (inline and separate, requires <a href="https://codeberg.org/Helium314/aosp-dictionaries">emoji dictionary</a>)</li>
  <ul>
    <li>can follow the system's day/night setting on Android 10+ (and on some versions of Android 9)</li>
    <li>can follow dynamic colors for Android 12+</li>
  </ul>
  <li>Customize keyboard <a href="https://github.com/HeliBorg/HeliBoard/blob/main/layouts.md">layouts</a> (only available when disabling <i>use system languages</i>)</li>
  <li>Customize special layouts, like symbols, number,  or functional key layout</li>
  <li>Multilingual typing</li>
  <li>Glide typing (<i>only with closed source library</i> ☹️)</li>
  <ul>
    <li>library not included in the app, as there is no compatible open source library available</li>
    <li>can be extracted from GApps packages ("<i>swypelibs</i>"), or downloaded <a href="https://github.com/erkserkserks/openboard/tree/46fdf2b550035ca69299ce312fa158e7ade36967/app/src/main/jniLibs">here</a> (click on the file and then "raw" or the tiny download button)</li>
  </ul>
  <li>Clipboard history</li>
  <li>One-handed mode</li>
  <li>Split keyboard</li>
  <li>Number pad</li>
  <li>Backup and restore your settings and learned word / history data</li>
</ul>

For [FAQ](https://github.com/HeliBorg/HeliBoard/wiki/FAQ), [hidden features](https://github.com/HeliBorg/HeliBoard/wiki/9.-Hidden-features) and more information about the app and features, please visit the [wiki](https://github.com/HeliBorg/HeliBoard/wiki)

# Contributing ❤

## Reporting Issues

Whether you encountered a bug, or want to see a new feature in HeliBoard, you can contribute to the project by opening a new issue [here](https://github.com/HeliBorg/HeliBoard/issues). Your help is always welcome!

Before opening a new issue, be sure to check the following:
 - **Does the issue already exist?** Make sure a similar issue has not been reported by browsing [existing issues](https://github.com/HeliBorg/HeliBoard/issues?q=). Please search open and closed issues. In case of feature requests you could also check the [FAQ](https://github.com/HeliBorg/HeliBoard/wiki/FAQ) and [hidden features](https://github.com/HeliBorg/HeliBoard/wiki/9.-Hidden-features).
 - **Is the issue still relevant?** Make sure your issue is not already fixed in the latest version of HeliBoard.
 - **Is it a single topic?** If you want to suggest multiple things, open multiple issues.
 - **Did you use the issue template?** It is important to make life of our kind contributors easier by avoiding issues that miss key information to their resolution.
 - **Is it written by a human?** Do not use LLMs or similar to generate issues. Having LLMs help with translation or similar is acceptable, but must be disclosed. See also [AI_USAGE.md](AI_USAGE.md)
Note that issues that that ignore part of the issue template will likely get treated with very low priority, as often they are needlessly hard to read or understand (e.g. huge screenshots, not providing a proper description, or addressing multiple topics). Blatant violation of the guidelines may result in the issue getting closed.

If you're interested, you can read the following useful text about effective bug reporting (a bit longer read): https://www.chiark.greenend.org.uk/~sgtatham/bugs.html

## Translations
Translations can be added using [Weblate](https://translate.codeberg.org/projects/heliboard/). You will need an account to update translations and add languages. Add the language you want to translate to in Languages -> Manage translated languages in the top menu bar.
Updating translations in a PR will not be accepted, as it may cause conflicts with Weblate translations.

Some notes on translations
* when translating metadata, translating the changelogs is rather useless. It's available as it was requested by translators.
* the `hidden_features_message` is horrible to translate with Weblate, and serves little benefit as it's just a copy of what's already in the wiki: https://github.com/HeliBorg/HeliBoard/wiki/9.-Hidden-features. It's been made available in the app on user request/contribution.

## To Community
There is the [discussions on GitHub](https://github.com/HeliBorg/HeliBoard/discussions), or if you prefer a more open network there is [Lemmy](https://lemmy.world/c/Heliboard).
You can share your themes, layouts and dictionaries with other people:
* Themes can be saved and loaded using the menu on top-right in the _adjust colors_ screen
  * you can share custom colors in a separate [discussion section](https://github.com/HeliBorg/HeliBoard/discussions/categories/custom-colors)
  * there are theme collections available at [Star-Trowa/heliboard-themes](https://github.com/Star-Trowa/heliboard-themes) and [PickleHik3/droid-tings](https://github.com/PickleHik3/droid-tings)
* Custom keyboard layouts are text files whose content you can edit, copy and share
  * this applies to main keyboard layouts and to special layouts adjustable in advanced settings
  * see [layouts.md](layouts.md) for details
  * you can share custom layouts in a separate [discussion section](https://github.com/HeliBorg/HeliBoard/discussions/categories/custom-layout)
  * [Roccobot's Layout Maker](https://roccobot.github.io/HeliBoard-RLM/) is a browser-based editor for json layout files
* Creating dictionaries is a little more work
  * first you will need a wordlist in the format from [here](https://codeberg.org/Helium314/aosp-dictionaries/src/branch/main/wordlists/sample.combined) and in the repository readme
    * you can load the wordlist dictionary directly in HeliBoard like you would load a dictionary, but other AOSP keyboard forks will likely need the .dict file
  * then you need to compile the dictionary using [external tools](https://github.com/remi0s/aosp-dictionary-tools)
    * when you want to add the dictionary to the [repository](https://codeberg.org/Helium314/aosp-dictionaries/), no need to compile to a .dict file
  * the resulting file (and ideally the wordlist too) can be shared with other users
  * note that there will not be any further dictionaries added to this app, but you can add dictionaries to the [dictionaries repository](https://codeberg.org/Helium314/aosp-dictionaries)

## Code Contribution
See [Contribution Guidelines](CONTRIBUTING.md)

# Links
* Info
  * [Wiki](https://github.com/HeliBorg/HeliBoard/wiki), including FAQ, help on customizing layouts, and gesture data gathering
  * [Layout documentation](layouts.md) (more technical info regarding layout customization)
  * [For creating custom dictionaries](https://codeberg.org/Helium314/aosp-dictionaries#wordlist-information) (see also top of the linked readme)
* Community
  * [Lemmy](https://lemmy.world/c/Heliboard)
  * [Reddit](https://www.reddit.com/r/HeliBoard)
  * GitHub [discussions](https://github.com/HeliBorg/HeliBoard/discussions)
* Other
  * [Translations](https://translate.codeberg.org/projects/heliboard/)
  * [Dictionaries](https://codeberg.org/Helium314/aosp-dictionaries)
  * [k3lp](https://codeberg.org/k3lp/k3lp) is a WIP library for keyboard layout parsing that will be implemented in HeliBoard when ready (created by [FlorisBoard](https://github.com/florisboard/florisboard/) maintainers)
  * [swipe-o-scope](https://codeberg.org/eclexic/swipe-o-scope) for visualizing gesture data as created when using gesture data gathering

# License

HeliBoard (as a fork of OpenBoard) is licensed under GNU General Public License v3.0.

 > Permissions of this strong copyleft license are conditioned on making available complete source code of licensed works and modifications, which include larger works using a licensed work, under the same license. Copyright and license notices must be preserved. Contributors provide an express grant of patent rights.

See repo's [LICENSE](/LICENSE) file.

Since the app is based on Apache 2.0 licensed AOSP Keyboard, an [Apache 2.0](LICENSE-Apache-2.0) license file is provided.
The icon is licensed under [Creative Commons BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). A [license file](LICENSE-CC-BY-SA-4.0) is also included.

# Credits
- Icon by [Fabian OvrWrt](https://github.com/FabianOvrWrt) with contributions from [The Eclectic Dyslexic](https://github.com/the-eclectic-dyslexic)
- [OpenBoard](https://github.com/openboard-team/openboard)
- [AOSP Keyboard](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/)
- [LineageOS](https://review.lineageos.org/admin/repos/LineageOS/android_packages_inputmethods_LatinIME)
- [Simple Keyboard](https://github.com/rkkr/simple-keyboard)
- [Indic Keyboard](https://gitlab.com/indicproject/indic-keyboard)
- [FlorisBoard](https://github.com/florisboard/florisboard/)
- Our [contributors](https://github.com/HeliBorg/HeliBoard/graphs/contributors)

## Funding

This project is funded through [NGI Mobifree Fund](https://nlnet.nl/mobifree), a fund established by [NLnet](https://nlnet.nl) with financial support from the European Commission's [Next Generation Internet](https://ngi.eu) program. Learn more at the [NLnet project page](https://nlnet.nl/project/GestureTyping).

[<img src="https://nlnet.nl/logo/banner.png" alt="NLnet foundation logo" width="20%" />](https://nlnet.nl)

Further the project benefits from donations provided by many users (thank you all!).
