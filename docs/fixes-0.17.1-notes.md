# 0.17.1 notes: defects found by reading the code

No package of the design: a night of reading Eklemeli's own code for defects, in four areas (the engine's rules, the engine's core, the keyboard's wiring, the bench). Each reader only read and wrote down what it found with a test; nothing counted as a finding until that test had been run and had failed. One more reader then reviewed the fixes. What the user sees is in `CHANGELOG.md` under 0.17.1.

## What was fixed in the keyboard

| What went wrong | Where | The test that failed first |
|---|---|---|
| An emoji or an opening quote after a tapped word took the tap's space away (`geliyor"`, `geliyor🍭`) | `InputLogic.handleSeparatorEvent`, the block behind an automatic space | `an opening quote or an emoji after a tapped form keeps the tap's space` |
| A word taken up again from the text had its first letter decided by a key remembered from the word typed before (`Irmak` → `İrmak`) | `InputLogic.restartSuggestions`, `mKeyedAutomaticCapital` | `a word the cursor went back into keeps its first letter`, `a word taken up again by backspace keeps its first letter` |
| In incognito mode a deleted automatic space was still counted for its form | `SuffixChain.learningAllowed` | `in incognito mode a deleted automatic space is not remembered for the form` |
| `ı` and `i` were one letter where the bar compares words without their capitals | `NextWordBar.guess`, `NextWordBar.same`, `SuffixBar.continuesTyped`; new `Capitals` in the engine | `aLearnedWordThatStartsWithTheOtherIIsNoGuess`, `aWordThatDiffersOnlyInItsIIsAnotherWord`, `a word with the other i does not continue the typed letters` |
| A form of a learned stem written with a capital was offered twice (`Slackte`, `slackte`) | `PersonalEngine.plain` | `aFormOfALearnedStemWrittenWithACapitalIsOfferedOnce` |
| After a word was taken back, the spelling that led its capitalisations was no longer the one written most | `PersonalEngine.index`, `indexUnder` | `takingAWordBackGivesTheLeadBackToTheSpellingWrittenMoreOften` |

**What the review of these fixes changed.** Four of the first six were found sound as they were. Two were not, and one more point was raised:

- The duplicate was first removed by comparing every suggestion without its capitals. That also removed the pack's own word behind the owner's capital spelling of it: with `Deniz` written as a name, `den` showed `Deniz` and no `deniz`. Now only a word the pack does not have is merged (`aPackWordWrittenWithACapitalDoesNotHideTheSmallOne`).
- The remembered key was first dropped whenever the keyboard marked a word again. That also dropped it for the word being typed, when an app moves the cursor away and back or restarts the input in the middle of it: `İf` at a sentence start then stayed `İf`. Now the keyboard remembers where the word with that capital begins and drops the key only for a word that begins elsewhere (`a word that is marked again while it is typed still gets its capital decided`).
- A keyboard without the Turkish letters types `i` for `ı` too. There the bar goes on comparing as it did, so a typed `kisa` is still continued by `kısaca` (`on a keyboard without Turkish letters a typed i may stand for the other one`, `theGuessFollowsTheKeyboardsWayOfComparingTypedLetters`).

**Decisions inside the fixes.**

- An emoji keeps the space by HeliBoard's own test for an emoji, which is also true for a few signs that are no faces: `™ ‼ ⁉ ↔ ♥ ☺ ✔`. After a tapped word they stand behind a space too, as they do after a typed word.
- A capital `I` still stands for either small letter (`Işık` continues a typed `ı`, `İyi` a typed `i`, and `Is` a typed `i`): the bar does not know the word's language at that place.
- When two spellings of a word are written equally often, the one written last leads while the keyboard runs. After a restart it is one of the two, and which one is not fixed. Left as it was.

## What was fixed in the bench

The reader of places (`NextPlaces`, behind `next.sh` and `language.sh`) took every word from a `word` line. Three things the keyboard writes without one ran into the next word:

- **A word tapped from the bar that gets its space.** It is a `pick` line and no `word` line (every tap in the pack's language since 0.13.0). The word typed behind it was read with the word before the tap, with the bar from before the tap, without its bars after one and two letters, and as "tapped". The four recordings hold 164 such taps. The made-up 0.15 recording had a `word` line behind such a `pick`, which no phone writes; that line is gone. A tapped word with its space is now a place like any other; if its space is deleted, the keyboard takes it up again and its `word` line follows, so it still counts once.
- **A number typed on its own.** Its digits counted as letters of the next word.
- **A fix taken back.** The typed letters come back as text; the next word was read with the word before the fix.

**The same four recordings, before and after** (`next.sh`, the row "as built"; `language.sh`, the first row):

| | before | after |
|---|---|---|
| Kept places | 3,164 | 3,332 |
| Before the first letter: today's bar | 341 (10.8%) | 369 (11.1%) |
| Before the first letter: with the tables | 488 (15.4%) | 526 (15.8%) |
| In Turkish sentences: today's bar, with the tables | 62, 120 of 1,495 | 79, 147 of 1,639 |
| After one letter: today's bar | 349 of 1,613 (21.6%) | 367 of 1,678 (21.9%) |
| After one letter: with the tables | 451 (28.0%) | 472 (28.1%) |
| The gate of 7.21 | met | met |
| Words whose language is read wrong, 0.15 | 143 of 3,101 | 145 of 3,130 |
| Words whose language is read wrong, the rule of 7.22 | 25 | 27 |

The numbers in `docs/wp14-notes.md` and `docs/wp16-notes.md` are those of the day and stay as they are. The kept words of `language.sh` rise by 31 although a tapped word is still no `word` line there: a number deleted again, or a tapped word deleted again, used to take the word before it along as "taken back". `replay.sh` reads its words in its own way and prints the same counts as before.

## Found and not fixed here

- **A form that changes the stem's last letter is not one of "your forms" once the stem is typed in full.** With `kitabım` written three times, `kitap` on the bar shows the pack's order and not `kitabım` first; one letter earlier (`kita`) it leads. This touches every stem that ends in `p`, `ç`, `t`, `k`, so also `yapacak` → `yapacağım`. It changes what the bar prefers, so it waits for a count on the recordings.
- **A word of the pack written once with a capital, or once in capitals, is written that way from then on** (first on the bar, and by the space when it fixes a typo: `yaoacak` → `YAPACAK`). How many uses make a spelling is a choice, so it waits too.
- **A count at the largest number wraps with the next use.** Only a damaged or hand-edited table file can hold such a count.
- **The bench: a backspace run that goes through the last word into the word before** leaves the earlier word counted as "typed right" in `replay.sh`. Whether that is a defect is the owner's call: the sibling case (the cursor moved back into a word) is a known limit of package 8.

## On the emulator

Android 15, Turkish keys with English and Swedish, the signed normal APK of 0.17.1 on a clean package, in the message app's box. 0.17.0 was typed first for the lines of the first block.

| Typed (`L` = a tap on the bar's left word) | 0.17.0 | 0.17.1 |
|---|---|---|
| `gel`, `L`, `"sonra` | `Geliyor"sonra` | `Geliyor "sonra` |
| `"gel`, `L`, `"sonra` (the quote closes) | `"Geliyor"sonra` | `"Geldi"sonra` |
| `gel`, `L`, `(sonra` | `Geldi (sonra` | `Geliyor (sonra` |
| `gel`, `L`, `)sonra` | `Geldi)sonra` | `Geldi)sonra` |
| `gel`, `L`, `?sonra` | `Geliyor? Sonra` | `Geliyor? Sonra` |
| `gel`, `L`, `!` | `Geldi! ` | `Geldi! ` |
| `gel`, `L`, space, `sonra` | `Geliyor sonra` | `Geliyor sonra` |
| `gel`, `L`, two spaces, `sonra` | `Geldi. Sonra` | `Geldi. Sonra` |

Only the opening quote differs. Which form stands at the left (`Geldi`, `Geliyor`) changes from line to line in both versions, as the bar learns from the taps.

On 0.17.1 alone:

- `gel`, a tap on the bar, then an emoji from the emoji page: `Geliyor 😀`, the space stays.
- `ırmak geldi.iyi` gives `Irmak geldi. İyi`; the cursor moved behind `Irmak` with the arrow keys and a space typed: `Irmak  geldi. İyi`, the first letter stays.
- `ıspanak`, Enter, `i`, two backspaces, space: `Ispanak `, the first letter stays.
- The twelve lines of `suffix-engine/emulator/mark-list.txt` that tap the bar or type a quote or a bracket: the marks and their spaces are as the list expects in all twelve; three lines show another form than the list names (`Geliyor` where the list has `Geldi` or `Gelirken`), from the same learning.
- `suffix-engine/emulator/language-list.txt`, which types the capital `I` and `İ` in sentences of three languages: 16 of 16 lines as the list expects.
- No crash in the phone's log during the runs.

Not typed: the incognito fix, the two `ı`/`i` comparisons, the form offered twice and the spelling after a word is taken back. Each needs a learned table that is tedious to build by taps; their tests stand for them.

## Checked

All of the engine's tests (532) and the bench's (304), every test class of Eklemeli in the app, `InputLogicTest` (298, with the one failure of HeliBoard's own that it has always had, `insertLetterIntoWordHangulFails`), the normal APK's code compiled without the recorder, both signed APKs checked by `.github/check-apks.sh`.
