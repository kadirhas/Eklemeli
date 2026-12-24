# Package 18 notes: the first start (version 0.19.0)

Drafted in the night of 2026-12-23/24 with an option for each part, decided by the owner on 2026-12-24 (design 7.25): the page that asks for the languages, no tick for English on a phone in Turkish only, and the second page with its box to try. This file says what was built, what was seen on the emulator, and which calls are the builder's.

## What was built

- `FirstLanguages` (Eklemeli's own code): what the page offers (the languages with a word list in the app, Turkish first, then the phone's, then the rest), what is ticked when it opens (Turkish and the phone's languages), and the keyboards the ticks become (one keyboard with the Turkish letters and the other Latin languages added; a language with other letters gets its own). `FirstLanguagesTest`, 11 tests, each failed before the code was written.
- `FirstStartPages`: the two screens. They show in HeliBoard's welcome sequence right after the keyboard was chosen and before "all set", once, and only on a fresh install where nobody has chosen languages. An update of an installed keyboard marks the question as answered, so a keyboard that runs on the phone's languages keeps them (`UpdateKeepsSettingsTest`, two tests).
- After the owner's answers: a line "How it works" on the settings' first page, above "About", which opens the second page again; the texts in Swedish beside English and Turkish; and HeliBoard's Turkish closing line `Tebrikler, artık hazırsın!` as `Tebrikler, klavyeniz hazır!`.

## On the emulator: the draft (night of 2026-12-23/24)

Android 15, the draft's debug build installed fresh.

- Phone in Turkish: the page lists 18 languages with only `Türkçe` ticked. With `English (United States)` ticked too, the keyboard saved is the Turkish one with English added. The second page's box: `gel` shows `geliyor | geldi | geldik`, a tap writes `geliyor `; `yaoacak` and a space write `yapacak `; one backspace gives `yaoacak` back. `Bitti` leads to HeliBoard's "all set".
- Phone in English: `Türkçe` and `English (United States)` are ticked and stand first; the pages are in English; the keyboard saved is the same, and the box on the second page already shows the Turkish letters with English added (`gel` shows `geliyor | geldi | geldik`).
- Opened again, the app asks nothing.

Seen on the way: HeliBoard's own Turkish "all set" line says `Tebrikler, artık hazırsın!` (the informal form), next to lines in the formal one.

## On the emulator: 0.19.0

Android 15. The debug build installed fresh and walked through the welcome screens; then the signed normal APK installed over a signed 0.18.0.

- Phone in Turkish: the language page with only `Türkçe` ticked; with `English (United States)` ticked too the keyboard saved is the Turkish one with English added. The second page, then HeliBoard's closing screen with `Tebrikler, klavyeniz hazır!`.
- The settings' first page has the line `Nasıl çalışır?` above `Hakkında`. It opens the second page; in its box `gel` shows `geliyor | geldi | geldik`, and `Bitti` leads back to the settings.
- Phone in Swedish (walked before three of the Swedish lines got their final wording): both pages in Swedish, `Türkçe` and `Svenska` ticked, and the keyboard saved is the Turkish one with Swedish added. (A second phone language could not be set on the emulator; the ticks for two phone languages are in `FirstLanguagesTest`.)
- An update: the signed 0.19.0 over a signed 0.18.0 whose keyboard is Turkish with English and Swedish. The app opens its settings and asks nothing, the keyboard is the same afterwards, and the question is marked as answered. Typed there: `merhaba`, `yaoacak` and a space, `gel` and a tap give `Merhaba yapacak geliyor `. No crash in the log.
- `.github/check-apks.sh` passes for the signed pair: no recorder in the normal APK, the same certificate, version code 31.

## The builder's calls (each is the owner's to change)

1. The languages after the phone's stand in the order of their codes, so Bulgarian is second on a phone in Turkish. English there may read better.
2. Only a fresh install is asked. An installed keyboard is never asked, also one that was switched off and is set up again.
3. Each language is named in its own words (`Deutsch`, `Svenska`).
4. The box on the second page starts no sentence with a capital, so `gel` stays `gel`.
5. A phone in English of a country without its own word list (`en-SE`, `en-AU`) gets British English; Portuguese of another country gets the Brazilian list.
6. The box on the second page is an ordinary text box: what is typed there is learned like anywhere else (`geliyor`, `yapacak`). A box that asks for no learning would show the incognito icon in the bar.
7. The two pages use the app's ordinary look, HeliBoard's welcome screens their own colours; and the way out of the language page without an answer is the back key, which closes the app.
8. The settings line opens the second page only. The language page is not opened again: its answer would replace keyboards arranged since in Languages & Layouts.
9. The settings line and the pages have no automated test; they were walked on the emulator.
10. The Turkish closing line was put to the owner as one of three and chosen by them (2026-12-24). The other Turkish and Swedish texts are the builder's; the owner released the version without changing them.

The files of the final code (after the fixes of package 24's second review and the Swedish wording) were built again and pass the check; the signed `-recording` file was installed on the emulator and a line typed with it came out as before (`Merhaba yapacak geliyor `), 0 crashes. The two walks above were not repeated on it.

A second review read the settings line and the Swedish texts after they were built: no defect; three Swedish wordings were made more natural at its word. Its remarks: "How it works" is the only page of the settings without the bar and arrow at the top (its button and the back key lead back), and on a keyboard without Turkish the page's `gel` shows nothing.

An independent review read the draft: the saving uses the same mechanism as HeliBoard's own language screens, and nothing changes for an installed keyboard. Its findings (a guard that did not do what its comment said, an English that depended on chance) were fixed with tests.

## The texts

| | English | Turkish | Swedish |
|---|---|---|---|
| Page 1, title | Which languages do you type in? | Hangi dillerde yazıyorsunuz? | Vilka språk skriver du på? |
| Page 1, line | All of them in one keyboard: you type without switching. | Hepsi tek klavyede: dil değiştirmeden yazarsınız. | Alla i ett tangentbord: du skriver utan att byta. |
| Button | Continue | Devam | Fortsätt |
| Page 2, title (and the settings line) | How it works | Nasıl çalışır? | Så fungerar det |
| 1 | As you type Turkish, the rest of the word shows above the keys. Type gel and tap one of the words. | Türkçe yazarken kelimenin devamı tuşların üstünde çıkar. gel yazın ve çıkan kelimelerden birine dokunun. | När du skriver på turkiska visas fortsättningen på ordet ovanför tangenterna. Skriv gel och tryck på ett av orden. |
| 2 | A wrong key is fixed when you press space: yaoacak becomes yapacak. | Yanlış tuşa basarsanız boşluk tuşu düzeltir: yaoacak, yapacak olur. | Trycker du på fel tangent rättas ordet när du trycker på mellanslag: yaoacak blir yapacak. |
| 3 | If you did not want a fix, press backspace once. | Düzeltmeyi istemediyseniz silme tuşuna bir kez basın. | Ville du inte ha rättningen? Tryck på backsteg en gång. |
| The box | Try it here | Burada deneyin | Prova här |
| Button | Done | Bitti | Klar |
