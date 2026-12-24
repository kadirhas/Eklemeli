# Package 18 draft: a first start that asks for the languages and shows the bar (not approved)

Prepared in the night of 2026-12-23/24 on a local branch, for the owner to decide. The design below is a proposal with options; the branch builds the recommended option of each part so that there are screens to look at. Nothing here is released, and the texts are a first wording.

## What the branch builds

- `FirstLanguages` (Eklemeli's own code): what the page offers (the languages with a word list in the app, Turkish first, then the phone's, then the rest), what is ticked when it opens (Turkish and the phone's languages), and the keyboards the ticks become (one keyboard with the Turkish letters and the other Latin languages added; a language with other letters gets its own). `FirstLanguagesTest`, 11 tests, each failed before the code was written.
- `FirstStartPages`: the two screens. They show in HeliBoard's welcome sequence right after the keyboard was chosen and before "all set", once, and only on a fresh install where nobody has chosen languages. An update of an installed keyboard marks the question as answered, so a keyboard that runs on the phone's languages keeps them (`UpdateKeepsSettingsTest`, two tests).
- The texts in English and Turkish (`eklemeli_strings.xml`). Swedish falls back to English.

Not built: the line in the settings that opens the language page again; a Swedish wording.

## On the emulator

Android 15, the draft's debug build installed fresh.

- Phone in Turkish: the page lists 18 languages with only `Türkçe` ticked. With `English (United States)` ticked too, the keyboard saved is the Turkish one with English added. The second page's box: `gel` shows `geliyor | geldi | geldik`, a tap writes `geliyor `; `yaoacak` and a space write `yapacak `; one backspace gives `yaoacak` back. `Bitti` leads to HeliBoard's "all set".
- Phone in English: `Türkçe` and `English (United States)` are ticked and stand first; the pages are in English; the keyboard saved is the same, and the box on the second page already shows the Turkish letters with English added (`gel` shows `geliyor | geldi | geldik`).
- Opened again, the app asks nothing.

Seen on the way: HeliBoard's own Turkish "all set" line says `Tebrikler, artık hazırsın!` (the informal form), next to lines in the formal one.

## Calls made in the draft (each is the owner's to change)

1. On a phone in Turkish only, English is not ticked (the open question below).
2. The languages after the phone's stand in the order of their codes, so Bulgarian is second on a Turkish phone. English first after Turkish may read better.
3. Only a fresh install is asked. An installed keyboard is never asked, also one that was switched off and is set up again; it reaches the page only through the settings line, which is not built yet.
4. Each language is named in its own words (`Deutsch`, `Svenska`).
5. The box on the second page starts no sentence with a capital, so `gel` stays `gel`.
6. A phone in English of a country without its own word list (`en-SE`, `en-AU`) gets British English; Portuguese of another country gets the Brazilian list.
7. The box on the second page is an ordinary text box: what is typed there is learned like anywhere else (`geliyor`, `yapacak`).
8. The two pages use the app's ordinary look, HeliBoard's welcome screens their own colours; and the way out of the language page without an answer is the back key, which closes the app.

An independent review read the branch: the saving uses the same mechanism as HeliBoard's own language screens, and nothing changes for an installed keyboard. Its findings (the guard that did not do what its comment said, the English that depended on chance) are fixed with tests; its remarks are calls 7 and 8.

---

## The design proposal: a first start that asks for the languages and shows the bar (DRAFT, not approved; written in the night of 2026-12-23/24 for the owner to decide)

**For whom.** A person who installs Eklemeli and changes no setting. Package 17 (7.18) gave them the switches; this package gives them the right languages and one look at what the bar does. Nothing here is for the owner's own typing.

**What a fresh install does today** (read from the code; the first step of the build is to watch it on the emulator):

- The first start shows HeliBoard's three screens: switch the keyboard on in Android's settings, choose it, "all set". Nothing says what Eklemeli does.
- The keyboard takes the phone's languages, one keyboard for each. No language is added to another.
  - A phone in Turkish gets a Turkish keyboard and no English: an English word is unknown, is not suggested, and can be "fixed" into a Turkish one.
  - A phone in English gets an English keyboard and no Turkish: the suffix bar, the reason for this keyboard, never shows, because it works only where Turkish is one of the keyboard's languages.
- Putting two languages into one keyboard is possible (Settings, Languages & Layouts, a language, "Multilingual typing"), but a new user does not find it. The owner's phone has Turkish with English and Swedish, set by hand.

**The proposal has two parts. Each is a question to the owner.**

### Part 1: the languages

A new screen in the first-start sequence, after the keyboard is chosen:

> **Hangi dillerde yazıyorsunuz?** / **Which languages do you type in?**
> ☑ Türkçe ☑ English ☐ Svenska ☐ Deutsch ☐ Français …
> *Hepsi tek klavyede: dil değiştirmeden yazarsınız.* / *All in one keyboard: you type without switching.*

- Ticked when the screen opens: Turkish, and the phone's own languages.
- The answer becomes ONE keyboard: the Turkish letters, with the other ticked languages added to it. A ticked language with other letters (Russian, Greek, Bulgarian, Bengali) becomes a keyboard of its own, as HeliBoard does it. Without Turkish ticked the keyboard is the first ticked language's, and Eklemeli's bar stays off, as today.
- The list holds the languages whose word list is in the app (18 today). Others are added in the settings as before.
- It shows only where nobody has chosen languages yet. An installed keyboard keeps its languages with the update, also one that runs on the phone's language without a choice: for it nothing changes until its owner opens the screen from the settings (a line "Which languages do you type in?" at the top of Languages & Layouts).

Options:

1. **The screen, as above (recommended).** Costs one more tap at first start. Gets the languages right for the person, not by a guess.
2. **No screen, a silent rule:** the first keyboard is Turkish with the phone's languages added. A phone in Turkish alone stays Turkish alone, so the person who also writes English gains nothing.
3. **The silent rule plus English always.** No tap, right for most, wrong for someone who writes Turkish only (English words then show on the bar).

Open under option 1: should English be ticked on a phone that is in Turkish only? (It is what most people who mix the two need; it is a guess.)

### Part 2: what the bar does

One screen after the languages, with a box to type in:

> **Nasıl çalışır?** / **How it works**
> 1. *Yazarken kelimenin devamı üstte çıkar. `gel` yazın, sonra `geliyorum` kelimesine dokunun.* / *As you type, the rest of the word shows above the keys. Type `gel`, then tap `geliyorum`.*
> 2. *Yanlış harfe basarsanız boşluk tuşu düzeltir: `yaoacak` → `yapacak`.* / *A wrong key is fixed by the space bar: `yaoacak` → `yapacak`.*
> 3. *Düzeltmeyi istemezseniz bir kez silme tuşuna basın.* / *If you did not want a fix, press backspace once.*
> [ Burada deneyin / Try it here ]

Options:

1. **The screen with the box (recommended).** The person sees the bar work before the first message.
2. **The three lines without a box.**
3. **Nothing:** HeliBoard's "all set" stays the last screen.

The Turkish lines are a first wording in the voice the owner asked for in public texts ("siz", written as Turkish); they are theirs to change before anything is public.

**Not in this package.** The strength of the correction. A page for the recording APK. Any permission. A look or theme.

**How it would be checked.** An untouched install on the emulator with the phone in Turkish, in English, in Swedish with English second, and in German: the ticks, the keyboard that results, and one line typed in each. An update over 0.17.1 with languages set by hand, and one with none set: both keep their keyboard. The function that turns the ticks into keyboards gets tests of its own; the screens are checked by eye, with pictures for the owner.

**Size.** Small to medium: two screens in the existing sequence, one function with tests, the emulator runs.
