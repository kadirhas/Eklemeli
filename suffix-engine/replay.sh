#!/bin/sh
# Replays recordings of the keyboard's recording mode through the engine, with the pack the app
# ships, and reports what the space would write under today's rule and under others.
# usage: ./replay.sh [--half 0|1] [--cases] <eklemeli-recording-DATE.txt> [<recording> ...]
# A recording holds what its owner typed: keep it outside this repository. The report prints
# counts and categories, never typed text, and writes no file.
set -e
[ $# -ge 1 ] || { echo "usage: $0 [--half 0|1] [--cases] <recording file> [<recording file> ...]" >&2; exit 2; }
START=$(pwd)
cd "$(dirname "$0")"
HERE=$(pwd)
. ./env.sh
./gradlew -q :cli:installDist
cd "$START"
# The keyboard's own dictionaries answer "is this a word of another language" where the recording does not.
"$HERE/cli/build/install/cli/bin/cli" replay "$HERE/../app/src/main/assets/suffixchain/tr.pack" \
    --dicts "$HERE/../app/src/main/assets/dicts" "$@"
