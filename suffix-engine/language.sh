#!/bin/sh
# How the keyboard would have read the sentence's language in recordings of its recording mode
# (design 7.22): the reading run over the written words with the pack and the dictionaries that
# ship, against the reading that was recorded and against hindsight.
# usage: ./language.sh [--half 0|1] [--near N --limit N] <eklemeli-recording-DATE.txt> [<recording> ...]
# Give all recordings in one call, oldest first: the reading's numbers carry from one stay in an
# app to the next. --half counts the even or the odd stays; --near and --limit give the rows for
# two values in place of the table of values.
# A recording holds what its owner typed: keep it outside this repository. The report prints
# counts, never typed text, and writes no file.
set -e
[ $# -ge 1 ] || { echo "usage: $0 [--half 0|1] [--near N --limit N] <recording file> [<recording file> ...]" >&2; exit 2; }
START=$(pwd)
cd "$(dirname "$0")"
HERE=$(pwd)
. ./env.sh
./gradlew -q :cli:installDist
cd "$START"
"$HERE/cli/build/install/cli/bin/cli" language "$HERE/../app/src/main/assets/suffixchain/tr.pack" \
    --dicts "$HERE/../app/src/main/assets/dicts" "$@"
