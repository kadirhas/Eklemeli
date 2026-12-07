# What each version adds

Eklemeli's own changes, newest first. Everything else is [HeliBoard](https://github.com/HeliBorg/HeliBoard) 4.3-beta2. Each version's APK is on the [releases page](https://github.com/kadirhas/Eklemeli/releases).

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
