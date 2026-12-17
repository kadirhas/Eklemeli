# Work package 13 notes: a digit hit for a letter in a word of another language, and an offer that can be seen

Design: section 7.17 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-15-wp13-digit-slips-other-languages.md`.

## The bench: a row is a change to the rule of the session's keyboard

Owed since 0.8.0. Every row of the replay but `today` asked under one fixed rule built on the rule of 0.7 (`FixRule.TAPS`). On a session of 0.8.0 or later it therefore counted every digit fix the keyboard had written as broken, and since 0.11.0 every name. A row is now a change to the rule of the keyboard that wrote the session (`Setting.change`); `missed` and `keyboard` still name a whole rule.

The three recordings replayed in one call before and after the change, table "Rules, in all" (counts only; `a+b` is whole words + rebuilt words; a cell with an arrow changed):

| Row | 2026-12-06: newly right | newly broken | 2026-12-10: newly right | newly broken | 2026-12-15: newly right | newly broken |
|---|---|---|---|---|---|---|
| `today` | - | - | - | - | - | - |
| `digits` | 7+0 | 2 | 0+0 | 0 | 0+0 | 1 → 0 |
| `mix-up 0.05` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `mix-up 0.1` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `mix-up 0.2` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `length from 5` | 0+10 | 4 | 0+2 | 5 → 3 | 3+9 | 18 → 8 |
| `length from 4` | 0+11 | 6 | 0+2 | 5 → 3 | 4+9 | 18 → 8 |
| `length from 6` | 0+9 | 3 | 0+2 | 5 → 3 | 2+8 | 18 → 8 |
| `length halved` | 0+10 | 1 | 0+2 | 5 → 3 | 2+9 | 15 → 5 |
| `length doubled` | 0+11 | 6 | 0+2 | 5 → 3 | 3+10 | 19 → 9 |
| `length halved from 4` | 0+11 | 3 | 0+2 | 5 → 3 | 3+9 | 15 → 5 |
| `length halved from 6` | 0+9 | 1 | 0+2 | 5 → 3 | 1+8 | 15 → 5 |
| `extra only, halved` | 0+10 | 1 | 0+2 | 5 → 3 | 1+9 | 15 → 5 |
| `missing only, halved` | 0+0 | 0 | 0+0 | 2 → 0 | 2+0 | 10 → 0 |
| `digits + too many` | 6+10 | 3 | 0+2 | 3 | 1+9 | 6 → 5 |
| `missed` | 7+0 | 2 | 0+0 | 0 | 0+0 | 1 |
| `keyboard` | 7+0 | 2 | 0+0 | 0 | 0+0 | 1 |
| `no floor` | 1+3 | 0 | 0+1 → 1+1 | 4 → 2 | 3+1 → 5+1 | 10 → 1 |
| `floor 0.1` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `floor 0.25` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `picture measured` | 0+1 | 2 | 0+0 | 3 → 1 | 1+0 | 11 → 1 |
| `any sentence` | 0+0 | 0 | 2+0 | 2 → 0 | 3+0 → 4+0 | 10 → 0 |
| `spelling yields` | 3+1 | 0 | 0+0 | 2 → 0 | 2+2 | 11 → 1 |
| `from 2 letters` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 1 |
| `word 0.3 x3` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.3 x5` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.3 x10` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.3 x20` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.5 x3` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.5 x5` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.5 x10` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.5 x20` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.8 x3` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.8 x5` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.8 x10` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.8 x20` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |

- **Unchanged:** every `today` row, and for each recording the blocks "What was read" and "The proof".
- **The recording of 2026-12-06** was written by 0.7.1, whose rule is the rule the rows started from before: no cell of it changed.
- **No count of newly right words fell** in any table of any recording. Newly broken counts changed in 223 cells and fell in 221.
- **The two that rose,** each from 0 to 1, in the recording of 2026-12-15: `no floor` under NEIGHBOUR and `from 2 letters` under "DIGIT, after the last letter". Both rows now carry what the session's keyboard does (digits read, names among the candidates), so they show what that switch would do on today's keyboard, which is what a row is for.
