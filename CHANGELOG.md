# What each version adds

Eklemeli's own changes, newest first. Everything else is [HeliBoard](https://github.com/HeliBorg/HeliBoard) 4.3-beta2. Each version's APK is on the [releases page](https://github.com/kadirhas/Eklemeli/releases).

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
