# What each version adds

Eklemeli's own changes, newest first. Everything else is [HeliBoard](https://github.com/HeliBorg/HeliBoard) 4.3-beta2. Each version's APK is on the [releases page](https://github.com/kadirhas/Eklemeli/releases).

## 0.14.0

- **Letters that are no word become the word that was meant, in English and Swedish sentences too.** Until now a slip in a word of English or Swedish was fixed only where HeliBoard's own correction was sure of it, and never once a digit had slipped in as well. Now, when the letters you typed are no word of any of your languages, the keyboard takes the first word of its own suggestions and asks two things: do your touches speak for that word, and how common is it. If the two together are enough, the space writes it. `toge4jer` becomes `together` (the `4` touched below its key, over the `t`, and the `j` touched towards the `h`), and `tgw` becomes `the` when the `g` and the `w` were touched towards the `h` and the `e`. A common word needs less from the touches than a rare one.
- **How far the letters may be from the word.** The touches and the word's commonness are weighed together. Two wrong keys touched in the middle of their keys stay as typed (`wjst`, `tgw`). One wrong key touched in its middle is still fixed when the word is very common, and one letter too many or too few when it is common: for those the touches are not needed. Random letters, a code such as `k7m2p` and anything shorter than three characters stay. A digit touched on its own key is a digit. Letters with a digit that 0.12.0 reads as two words without deciding (`hea4`) are still left with both words on the bar. A digit hit in passing between two letters is not removed (`wee4k` stays).
- **A name or an abbreviation that no list has can be changed,** when it lies one key or one letter from a common word and that word is the keyboard's first suggestion. One backspace right after the space restores what you typed, and from then on this rule leaves that string alone. The keyboard remembers this the way it remembers your words: with HeliBoard's "Personalized suggestions" switched off it is not remembered, and the string is changed again the next time.
- **Not in a Turkish sentence, and not with Turkish alone.** After a Turkish word, and while the keyboard goes by Turkish for the sentence, the rule is not asked: there the Turkish rules act as before. The keyboard judges the language by the last words, so after a few Turkish sentences the rule can come in a word late in an English one, and after English sentences the first word of a Turkish one can be read as English if it is no word the keyboard knows. With Turkish as the only language nothing changes at all.
- **The bar** shows the word the space will write the way it shows a correction, and the letters you typed stay beside it.
- **A slow phone can miss it.** At the space the keyboard waits 0.2 seconds for a suggestion that is still being worked out, as it does for every correction. If the answer comes later, the letters stay as typed.
- **The `-recording` file says which suggestion the rule looked at,** how strongly the touches spoke for it, how common the word is and whether the space would write it; a word the rule wrote names the rule. The reader and the replay on the PC read recordings of 0.7.0 to 0.14.0.
- **How it was checked.** Before the keyboard was touched, the rule was replayed on four recordings of real typing (3,449 words in 101 sessions): 19 words more come out as they were meant, and no string that was meant as typed is changed. Five strings the replay first counted as broken had been slips left standing, by the typist's own reading; without that reading the count is 15 words gained for 5 changed. Then on an Android 15 emulator against 0.13.1, 28 lines of made-up text with the same keys on both: with Turkish, English and Swedish the two differ on the six lines the rule is for, with Turkish alone on none. On the emulator HeliBoard's own correction already writes most single slips in letters alone (`shoukd`, `becuse`, `teh`); what the rule adds there are letters with a digit and letters touched only a little towards the meant key.

## 0.13.1

- **Two spaces after a tapped word make a dot again.** After a tap the keyboard has already written the space, so the first space you type yourself adds nothing. It did not count as the first of two either: tap, space, space gave two spaces. Now it counts: tap `geliyor`, press space twice, and you get `geliyor. `, as after a word you typed. This needs HeliBoard's "Double-space period" setting, which is on unless you switched it off, and the two presses have to follow each other as quickly as elsewhere.
- **Still three presses in one case:** after a tap, a backspace and a space typed by hand, the next space is taken as the one that is there, and only the one after it makes the dot.
- **How it was checked.** A unit test with the clock set as on a phone, and on the emulator in the SMS app.

## 0.13.0

- **A space after every word tapped on the bar.** Until now a tapped word got its space only when the word usually ends at that form. A short form such as `yap` or `gel` stayed open, and a next word typed at once stuck to it (`yapbugün`). Now the keyboard writes the space after every such tap, and the next word stands apart. These are the taps that take a word on along its suffixes: a Turkish word, a fix, or any word in a Turkish sentence. A word of English or Swedish tapped in a sentence of that language is picked as HeliBoard picks it: its space comes with the next letter, as before.
- **The chain still goes by taps.** Behind the space the bar offers what can come next. Tap `yap`, then `yapacak`, then `yapacaklar`: each longer form replaces the shorter one and its space, and gets a space of its own. Behind a form that usually goes on, the bar now shows three longer forms; behind one that usually ends the word, two and a guess for the next word, as before.
- **A comma, a dot or Enter takes the space back,** as it did behind the automatic space before: the mark sits right behind the word, Enter leaves no space at the end of the line, and a space you type yourself is not doubled.
- **The price: an ending typed by hand after a tap needs one backspace first.** The backspace takes the space away and opens the word again; the letters typed then go on with the word, and a wrong letter among them is still fixed at the space. A word tapped by mistake costs one backspace more than before. A text field you leave right after a tap keeps a space at its end.
- **Where no space is written.** In a field for an e-mail address or a password, in text that looks like a web or e-mail address, and with HeliBoard's automatic spaces switched off, a tapped word stays open as before. So does a word tapped in the middle of a text, in front of a space or a mark that is already there: `gel yarın` with a tap on `geliyor` behind `gel` gives `geliyor yarın`. Until now a form at which the word usually ends wrote a second space there.
- **Before a word, the bar shows your most used words of the language you are writing in.** It showed your most used words of any language, so a Turkish sentence could show `the` and `to` before every word. Now a word of English only shows in an English sentence and a Turkish one in a Turkish sentence. A name, a word of your own and a word of both languages show in both. In a sentence of another language a place on the bar can stay empty where it showed a word of the wrong language. The sentence's language is the one the keyboard already goes by; it is not judged better than before.
- **Words of both languages still show in both.** `is`, `in` and `on` are Turkish words as well, so they can show before a word in a Turkish sentence when they are among your most used.
- **The setting's description** in Settings said that a tapped suggestion keeps the word open. It now says that the next suffixes are offered after a tapped suggestion, in English, Turkish and Swedish.
- **The `-recording` file** writes `autoSpaceShare` as 0 in its session line: no share decides the space any more. The reader and the replay on the PC read recordings of 0.7.0 to 0.13.0.
- **How it was checked.** On an Android 15 emulator against 0.12, Turkish with English and Swedish, the same keys on both. `ya`, a tap on `Yap` and `bugün`: `Yapbugün` before, `Yap bugün` now. A tapped fix and the next word: `Yapacakbugün` before, `Yapacak bugün` now. `Yap`, `Yapıyor`, `Yapıyorum` by three taps, a comma and Enter after a tap, and a tap, a backspace and an ending typed by hand came out the same on both. Before a word in a Turkish sentence the bar showed `to · the · dedim` before and `geldim · dedim · bir` now. In a browser's address bar a tapped word that is no address gets its space too (`yap bugün`), as 0.12 already wrote it there behind a form at which the word usually ends.

## 0.12.1

- **Key vibration no longer stays dead after do-not-disturb.** With key vibration on, the keys are silent while the phone is in do-not-disturb mode, and they should vibrate again when it ends. The keyboard only heard about that mode when the ring mode changed with it. On a phone where a schedule or a mode switches do-not-disturb on and off without touching the ring mode, the keyboard missed the end: the keys stayed dead although the setting was on, until another keyboard was chosen and this one chosen again. Now the keyboard also listens to the phone's own announcement of do-not-disturb, and it looks at the phone's state again every time a text field opens.
- **The start is noticed too.** On such a phone the keys could also go on vibrating after do-not-disturb had begun. They stop now, at once or at the latest in the next text field. The key sound follows the same state.
- **The setting still decides.** With "Vibrate in do not disturb mode" on (Settings, Preferences) the keys vibrate during do-not-disturb as before. Whoever switched it on only to get the vibration back can switch it off again.
- **How it was checked.** On an Android 15 emulator, with the ring mode's announcement silenced as on such a phone: 3 of 3 key presses vibrated with do-not-disturb off, 0 of 3 with it on, 3 of 3 after it ended. The same with both announcements silenced, once the text field was opened again. Without the change the keys stayed dead there after do-not-disturb ended.

## 0.12.0

- **A digit hit for a letter is fixed in a word of English or Swedish too.** With the number row shown, a finger that reaches for the `t` and lands a little too high writes a `4`. Since 0.8.0 the space fixes that in a Turkish word (`yapı5or` becomes `yapıyor`). Now it does so in a word of any other language added to the keyboard: `toge4her` becomes `together`, `myck3t` becomes `mycket`. The word is looked up in that language's word list, so nothing but the digit changes, and it is written with the capital you typed.
- **A digit that was meant stays.** Where the key was touched decides. A digit touched on its own key is taken as meant; only a touch below the key, on the way to the letters, is read as the letter under it, also on the wide, low keys of a phone held sideways. `mp3`, `win10`, `b2b` and `2025` stay as typed, and so does every word a list has with its digit.
- **When two words fit, the touch decides.** `hea4` touched above the `t` becomes `heat`, above the `r` it becomes `hear`. Touched between the two, the far more common word is written (`sea4` becomes `seat`); when both are common, nothing is written.
- **A Turkish word comes first where the sentence is Turkish.** In a sentence the keyboard takes for Turkish, the digit is read towards a Turkish word first, as since 0.8.0, and towards the other languages only when no Turkish word is clear. `ca4` can so become `car` in a Turkish sentence and `cat` in an English one.
- **One backspace takes it back, and it stays taken back.** Right after the space, one backspace puts the digit back, and the same letters are left as typed from then on, wherever the keyboard may learn (not in a private window). That now holds for a Turkish word with a digit as well, on every keyboard.
- **The offer can be seen.** Since 0.8.0 the bar offers a far more common word when the word you typed may be a slip of it: `gelirin`, with its last letter touched near the `m`, offers `gelirim`. With HeliBoard's setting "Always use middle suggestion" on, the offer was the fourth word of a bar that shows three, and never seen. While a word is typed it now takes the third place, on every keyboard.
- **The `-recording` file says more:** which words of the bar were on the screen, whether the typed word is shown in the middle, and how common the lists say a word is when two fit. The reader and the replay on the PC read recordings of 0.7.0 to 0.12.0.
- **Not done.** A digit as the first character of a word, a word with a digit and a second mistake (`toge4jer`), and words of two characters are left as typed. On a keyboard with Turkish as its only language no word of another language is read.

## 0.11.2

- **Correction, the bar and the comma's space are on from the start.** Three of HeliBoard's settings were off until someone found them: "More auto-correction", "Always show suggestions" and "Autospace after punctuation" (Settings, Text correction). Without them a fresh install fixed a mistyped word only where the app's text field asked for it, showed an empty bar in fields that asked for no suggestions, and had none of 0.10.0's comma and dot. All three are on now. Typed on an emulator where no setting was touched, in six kinds of text field: `gelirkem` and a space became `gelirken` in two of them before and in all six now, and `gelirken,sonra` came out as `gelirken, sonra` in none before and in all six now.
- **An update switches them on too, where they were never touched.** No reinstall is needed. A switch you set yourself, on or off, stays as it is. If you had left one off on purpose without ever tapping it, switch it off under Settings, Text correction: "More auto-correction", "Always show suggestions" (its switch "Don't always show suggestions for web edit fields" is off now, so the bar also shows in a browser's text fields) and "Autospace after punctuation".
- **Fields that still refuse.** A password field shows no words, is never corrected and learns nothing. A field for a web address or an e-mail address is not corrected, and an address typed there gets no space after its dots (`ornek.com`, `ali@ornek.com`). A browser's address bar also takes a search: once its text has a space in it, a comma or a dot gets its space as anywhere else (`whois ornek.com` comes out as `whois ornek. com`).
- **The price.** A field that asked for no suggestions or no correction is now treated like any other text field. In a box for a user name or a file name, `rapor.pdf` comes out as `rapor. pdf`, a word can be corrected at the space or at a mark, and the words typed there are learned and can show on the bar later, as from any text field (not in incognito mode, and not where the app asks for no learning). One backspace after the dot deletes the space, and one backspace after a correction puts your letters back. In a message `rapor.pdf` comes out as `Rapor. Pdf`, as it has since 0.10.0 with the setting on, and so does an e-mail address with a dot before its `@`: `ali.veli@ornek.com` comes out as `Ali. Veli@ornek.com`.
- **No capital inside an address.** With "Autospace after punctuation" on, an e-mail address typed in a message came out as `ali@ornek.Com`: the capital was chosen for a space that is never written there. It stays `ali@ornek.com` now.
- **Not done.** The first keyboard still follows the phone's language alone: a phone in English starts with an English keyboard and without Turkish. Languages are added under Settings, Languages & Layouts.

## 0.11.1

- **A word of English that is also a name is no longer taken for a name.** 0.11.0 still had some 260 common English words in its list of names, because the keyboard's English list has them with a capital too. On a keyboard with Turkish only, `good` became `Good` and `house` became `House`; with English added, `branch'ı` became `Branch'ı`. All but thirty of them are out of the list now, and the keyboard treats them as it did before 0.11.0.
- **Thirty first names stay names** although they are English words too (`Bill`, `Jack`, `Will`, `Rose`, `Grace`, `Robin`): `bill'i` still becomes `Bill'i`. A surname that is also a word is no name any more: `brown'un` and `king'in` keep their small letter unless you type the capital.
- **Not done.** On a keyboard with Turkish as its only language, a handful of English words are still read as a listed name with an ending: `little` becomes `Litt'le` and `police` becomes `Police`. With English added to the keyboard none of them is touched.

## 0.11.0

- **A name typed in one piece gets its capital and its apostrophe.** The space writes `ankaraya` as `Ankara'ya`, `ahmetin` as `Ahmet'in`, `istanbulda` as `İstanbul'da` and `almanyadaki` as `Almanya'daki`; 0.10.1 left such a word as typed or split it (`Türkiye de`). The apostrophe comes before a case ending, a possessive and the endings of "to be" (`Ahmet'ti`, `Ankara'dır`); the plural and word-building suffixes take none (`Ahmetler`, `Ankaralı`), and names built with a suffix take none either (`Türkçenin`). A name typed alone gets its capital (`ahmet` becomes `Ahmet`). This needs auto-correction to be on.
- **The bar follows a name.** While `ahme` is typed the bar offers `Ahmet`; after `ahmet` it offers the name's forms (`Ahmet'i`, `Ahmet'in`), and a tap on one goes on with the chain, as for any other word (`Londra'sı`, then `Londra'sında`).
- **A typed apostrophe stays.** 0.10.1 could take it out again (`Ankara'ya` came out as `Ankaraya`). Now the keyboard never writes a word with fewer apostrophes than you typed, in a name or in anything else (`merge'i`, `5'te`, `TBMM'de`). Behind a typed apostrophe a listed name gets its capital: `ahmet'in` becomes `Ahmet'in`. That is also the way to write a name that is an ordinary word too: `can'ın` becomes `Can'ın`, while `canın` stays `canın`.
- **One backspace takes it back, and it stays taken back.** Right after the space, one backspace puts your letters back. That word is then left as typed from then on, also where the keyboard's own correction would change it. Removing the word from the bar by a long press forgets that. In incognito mode and with personalised suggestions off, nothing is remembered.
- **Without Turkish keys too.** On the English layout `gokhanin` becomes `Gökhan'ın` and `turkiyede` becomes `Türkiye'de`.
- **Names that are also words of English or Swedish.** With those languages added to the keyboard, letters that are a word there stay that word: `bill` is never `Bill`. A name inside a longer word is written when the word of the other language is rare (`peterin` becomes `Peter'in`) and only offered on the bar when it is common (`billi` stays, as the English word with a Turkish ending). A name typed alone that the other language's list has too (`ankara`, `istanbul`, `paris`) is left to the keyboard's own correction, as before: it writes `İstanbul` and `Paris` and leaves `ankara`. While such letters are typed the bar may show the foreign word's forms and not the name.
- **A wrong key is still fixed first.** Where the letters are one wrong key away from a far more common word, that word is written and not a name.
- **Not done.** The list of names comes from film subtitles and holds well-known names only, about 8,200 of them: a name it lacks stays as typed (`hayriye`), and so does a name that is also an ordinary word, unless you type the apostrophe (`elifin`, `denize`). Everyday English words that subtitles write with a capital (`Hotel`, `Online`, `Review`) are taken out of the list. Some 260 words that are an English word and a name at once are still in it (`Bill`, but also `Good` and `House`): behind a typed apostrophe such a word gets a capital (`branch'ı` becomes `Branch'ı`), and on a keyboard with Turkish only also when typed alone (`good` becomes `Good`). One backspace takes it back. A few names take their endings against the usual rule of the vowels (`Kemal'in`); those are not read yet. Abbreviations and numbers get no apostrophe by themselves (`5te`, `TBMMde`). Words written by sliding are not changed.
- **The spell checker accepts what the keyboard writes:** `Ankara'ya` and `Ahmetler` get no red line where Eklemeli is the system's spell checker.
- **The `-recording` file says when a name was written,** and the reader and the replay on the PC read recordings of 0.7.0 to 0.11.0.

## 0.10.1

- **Eklemeli has its own icon:** "ek" in amber on a dark card, with the letters of the README's header. It replaces HeliBoard's icon, which Eklemeli had only coloured orange, and only on Android 8 and later, so the two keyboards can now be told apart on one phone. Phones that colour their icons to match the wallpaper (themed icons, Android 13 and later) show it in their own colours.

## 0.10.0

- **A comma or a dot sits directly behind the word, and the space behind it is on the screen at once.** This is for HeliBoard's setting "Autospace after punctuation" (Settings, Text correction), which is off unless you switched it on. With it on, the keyboard used to remember the space and write it with the next letter, and only after a word that was still being typed: after a word tapped from the bar the next word followed the comma directly (`geldi,sonra`). Now `gelirken,` shows `gelirken, ` before the next key, however the word was written.
- **A mark takes the place of a space in front of it.** `gelirken ` and a comma, dot, `!` or `?` give `gelirken, `, whether you typed that space or the keyboard wrote it after a tapped word. One backspace puts a typed space back (`add. ` becomes `add .`), which is also how to write a mark after a space on purpose. A colon or semicolon after a space stays where it is, so that `geldim :)` still works.
- **The space is taken back when the next key shows it is not wanted.** More dots or `?!` move in front of it (`tamam... `, `ne?! `), a closing bracket, a closing quote or a slash takes its place (`(geldim.)`, `http://`), enter takes it away, and a typed space is not added to it. One backspace deletes it, the next one the mark.
- **The next word starts as after a typed space:** with a capital after a dot, `!` or `?` where automatic capitals are on. That now also holds for a `?` or `!` typed on the page of symbols: the letters come back with the capital. (Before, letters that were left in the middle of a word came back small, whatever the text asked for.)
- **One backspace after a correction still puts your letters back,** now together with the mark and its space: `gelirkem,` written as `gelirken, ` becomes `gelirkem, `.
- **Left as it was:** a mark behind a digit or a sign (`3,5`, `10.30`, `"hello",`), the dot that two spaces make, fields that take no automatic spaces (passwords, web and e-mail addresses), fields that show no suggestions (user names, file names, many search fields: `rapor.pdf` stays `rapor.pdf`), and text that looks like a web or e-mail address. In a message, `google.com` still comes out as `google. Com` with the setting on; one backspace after the dot deletes the space, and the letters then follow the dot.
- **A sign typed right behind that space stays behind it.** `*Not:*` typed with the setting on comes out as `*Not: *`, and `tamam:-)` as `tamam: -)`: a `*`, `_`, `'` or `-` opens something as often as it closes it, and the keyboard does not guess. One backspace before the sign deletes the space. (0.9.0 wrote no space in front of such a sign, also where one was wanted: `Tamam.*önemli*`.)
- **With the setting off nothing changes** but the capital after the page of symbols, named above: it holds there too, for instance after an enter pressed on that page.
- **The `-recording` file says what the keyboard did with such a space** (a line of its own: written, moved, taken or kept). The reader and the replay on the PC read recordings of 0.7.0 to 0.10.0.

## 0.9.0

- **Turkish letters from plain typing, on a keyboard that has no keys for them.** This is for writing Turkish on the English layout (Turkish as the language, `QWERTY` as its layout), where `ç ğ ı ö ş ü` are left to the correction. The space now writes `yaptim` as `yaptım`, `simdi` as `şimdi`, `bugun` as `bugün` and `yapacaklarindan` as `yapacaklarından`; 0.8.0 left the first three as typed, and a long form like the last was left too or split into two words. One backspace right after the space puts your letters back. This needs auto-correction to be on.
- **Nothing changes on a layout that has the keys.** On the Turkish layouts `yaptim` stays `yaptim`, as before.
- **The suffix bar works from plain letters.** `ogre` shows `öğret`, `öğren` and `öğrenci`, and `ogrend` shows `öğrendi` and `öğrendik`. A tap on one goes on with the chain, and plain letters typed after a tapped form are read the same way: `öğrendi` tapped, `gimiz` typed.
- **A word with two readings.** The space writes the one that is far more common (at least three times): `isi` becomes `işi`. Where neither is that far ahead your letters stay, and the other reading is among the first three words of the bar: `oldu` stays, `öldü` is offered.
- **A restore taken back is not made again.** After a backspace has put your `sure` back, `sure` is left as typed from then on, also where the keyboard's own correction would change it. Removing the word from the bar by a long press forgets that. In incognito mode and with personalised suggestions off, nothing is remembered.
- **A wrong key beside plain letters is read together with them:** `ogrwndim` becomes `öğrendim`, and `gub` with the `b` hit near the `n` becomes `gün`.
- **Words of English.** With Turkish as the keyboard's language and English added, a word of English is restored after a Turkish word (`bugun sure` gives `bugün süre`). At the start of a sentence the keyboard's own correction decides as it did (0.8.0 already wrote `One` as `Öne` there); new is that a very common Turkish word is restored there too: `Sure`, `Super` and `Ask` at the start of an English sentence become `Süre`, `Süper` and `Aşk`. One backspace puts the word back, and it is then left alone. With English as the keyboard's language and Turkish added, the new rule restores no word of English at the start of a sentence. The keyboard's own correction still decides there as it did in 0.8.0, and it can turn a short word into a Turkish one (`Once` typed alone into `Önce`).
- **An English keyboard with Turkish added now knows its English words.** The keyboard took Turkish for the main language of such a keyboard, so the suffix engine was never told which words are English. That is fixed; it changes nothing for a Turkish keyboard with English added.
- **Words learned by 0.8.0 do not stand in the way.** 0.8.0 learned `bugun` as one of your words when you typed it; 0.9.0 restores it all the same. Nothing is deleted from what the keyboard learned.
- **Not done.** A name the pack does not know (`Gokhan`) and a word with an apostrophe are left to HeliBoard's correction, as before. With English as the keyboard's language, a capital `I` that stands for `ı` or `İ` is not handled. Words written by sliding are not restored.
- **The `-recording` file says more:** whether a fix restored letters, which letters the keyboard on screen lacks, and whether the keyboard's own language is Turkish. The reader and the replay on the PC read recordings of 0.7.0 to 0.9.0.

## 0.8.0

- **A digit hit instead of the letter under it is fixed.** With the number row shown, a finger that aims at `y` and lands on the lower edge of the `5` writes `yapı5or`. The bar now shows `yapıyor`, and the space writes it. One backspace right after the space puts `yapı5or` back. This needs auto-correction to be on.
- **A digit that was meant stays.** A digit touched in the middle of its key, a digit typed from the symbols page, and words like `a4`, `mp3` or `win10` are left as they are. That also holds where the digit read as a letter would give one of your own words, and for a word with a digit that the keyboard's dictionaries have.
- **A word that may be a slip gets the other word in the bar.** When what you typed is a word, one of its letters was hit near the edge of the key next to it, and the word that gives is far more common (at least ten times), that word is offered in the bar: `gelirin` with the `n` hit near the `m` shows `gelirim` in the third slot. When the bar also has to show what you typed (the keyboard's own correction is about to change the word, the word has a capital letter, or the setting "centre suggestion text to enter" is on), the offer is one place further back, among the further suggestions. The space never changes a word like this; only a tap on the offer does. A word you have typed and kept twice gets no offer.
- **The `-recording` file writes more for each answer:** the offer, the kind of a fix, in which language a suggestion goes on with your letters, and what the dictionaries answered about the letters you typed. A recording is about a tenth larger.
- The reader and the replay on the PC (`suffix-engine/recording.sh`, `suffix-engine/replay.sh`) read recordings of 0.7.0, 0.7.1 and 0.8.0.

## 0.7.1

- **Nothing changes in how the keyboard types, and nothing in the `-release` file but its version.**
- **The `-recording` file writes a recording about half the size.** A first real recording grew by about 9 KB per word, so a thousand words would have reached the 10 MB limit; now there is room for about two thousand. A line for the bar now holds its first six words (the three on screen and three more) and says how many there were; before it held all of them, often more than twenty. A keyboard is written with all its keys once per recording session; when it comes back, as letters and capitals do at every sentence, one short line names it.
- The reader on the PC (`suffix-engine/recording.sh`) reads recordings of 0.7.0 and of 0.7.1.

## 0.7.0

- **Nothing changes in how the keyboard types.** This version is about measuring: the next steps are to be designed on real typing, not on a simulated finger.
- **A second file on the releases page: `-recording`.** It is the same keyboard with a recording mode, made for the developer's own analysis. While its Record key is on, and only then, it writes what is typed in that app to a file on the phone: keys with where the finger landed, what the bar showed, what the space wrote and what was taken back. A red dot at the left of the bar shows that it is on. It stops when the app is left and after 15 minutes, and records nothing in password fields. The file leaves the phone only when its owner presses Share; the app has no permission to use the network.
- **Everyone else takes the `-release` file**, which does not contain the recorder. Both files are the same app, so either installs over the other and keeps settings and learned words.
- **HeliBoard's swipe-typing study is switched off.** Eklemeli never shipped the swipe library the study needs, so it never ran here; now its page, its reminders and its toolbar key are gone as well.

## 0.6.0

- **Where your finger landed counts.** A letter tapped near the edge of its key, towards another key, may have been meant as that key; a letter tapped in the middle of its key is taken as meant. So `yaoan` becomes `yapan` or `yalan` by where the `o` was hit, and a rare word that is typed cleanly is left alone far more often than in 0.5.0.
- **Up to three wrong letters are fixed.** Two from four typed letters, three from eight: `yaoacaklsr` becomes `yapacaklar` when the taps speak for it. One backspace right after the space still puts your letters back.
- **A typo that still begins another word is fixed too**, when its tap speaks for it: `feldi` with the `f` hit near the `g` becomes `geldi`, although `feldispat` begins like that. The bar then shows your letters, the fix and one continuation. Tapped in the middle of the key, nothing changes. This needs auto-correction to be on.
- **The sentence counts.** Once a sentence has a word that only Turkish has (`geldim`, `bugün`), an English or Swedish word that happens to match what you typed no longer holds such a fix back: `vet` near the `r` becomes `ver`. At the start of a sentence, and for words you have used twice, nothing changes.
- **The letters of a suggestion you tapped are never changed.** Only what you type after it can be fixed.
- **Still the same for everyone.** The keyboard does not learn your own tapping habits yet; that is the next step. With the phone upright, a clean hit on a wrong key in another row is offered in the bar and no longer written by the space.

## 0.5.0

- **One wrong letter is forgiven.** A Turkish word with one letter hit on a neighbouring key still gets its suggestions: `yaoacak` offers `yapacak`, `yapacağım`, `yapacağız`. The neighbours come from the keys on your screen.
- **The space fixes it when the fix is clear.** With auto-correction on, the space writes the fix if no other word is nearly as likely, HeliBoard has no correction of its own, and no dictionary still continues what you typed. One backspace right after it puts your letters back.
- **A word you keep is learned on its second use.** Undo the fix twice for the same word and it is left alone from then on. One use is not enough, so a typo is not learned by accident.
- **A word you taught it can be removed.** Long-pressing a word in the bar and tapping the bin also removes what Eklemeli learned about it; it comes back only after you write it twice again. Words of the built-in Turkish list are still offered.

## 0.4.2

- **Likely words as soon as a field opens.** In 0.4.0 the bar was filled after a space and in a field you had emptied, but a field that was just opened stayed blank until the first key. It now shows the likely words at once, unless "Auto show toolbar" is on.

## 0.4.1

- **Held backspace no longer writes the word twice, also for long words.** Some search fields and address bars take the keyboard's mark off a word. Version 0.3.1 handled that once per word; a long word could still be doubled (`yapıyorumduyapıyorumd`). The keyboard now stops marking existing words in such a field until another field is opened.
- **Fewer red underlines.** The built-in spell checker asked only the dictionary of the keyboard's language. It now also accepts every Turkish form the suffix pack has, words you have used twice or more, forms of stems you have taught (`branchten`), and words of the other languages added to the keyboard.
- **This page.** Release notes now say what the version adds.

## 0.4.0

- **The keyboard learns the forms you write.** A form you wrote once is offered first the next time: `göndereyim` leads the bar at `gönder`.
- **English and Swedish words take Turkish suffixes.** In a Turkish sentence `push` offers `pushladım`. Write `branche` once and `branch` offers `branchi`, `branchte`, `branchten`.
- **The automatic space follows you.** Delete an automatic space and go on with the word, and that form stops getting the space.
- **The bar is not empty before a word.** An empty field and the bar after a space show your most used words, then the most frequent Turkish words.
- A word you have used twice, and a foreign word with Turkish suffixes, is no longer auto-corrected.
- What is learned stays on the phone, follows "Personalised suggestions", and is cleared with it.

## 0.3.1

- Fixed: holding backspace in Firefox's address bar or Google Photos' search could write the word a second time behind itself (`yapıyorumyapıyo`).

## 0.3.0

- **The right capital I.** With Turkish and another language on one keyboard, a first letter the keyboard capitalised by itself follows the language of the word: `İyi` but `I think`.
- Fixed: every update reset some settings, among them the languages added to a layout.

## 0.2.1

- Fixed: a tapped spelling correction (`kwndim` → `kendim`) now keeps the word open or adds its space, like every other tapped Turkish word.

## 0.2.0

- **The suffix bar.** While you type a Turkish word, the bar shows its most likely longer forms. A tap keeps the word open and offers what can come next: `yap` → `yapıyor` → `yapıyorsun`.
- When a word usually ends at the tapped form, the keyboard adds the space itself. Backspace takes the space back and opens the word again.
- A setting to switch it off: Settings → Text correction → Suffix suggestions.

## 0.1.0

- HeliBoard 4.3-beta2 under the name Eklemeli, with its own app id, so it installs next to other keyboards.
