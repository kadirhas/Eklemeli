#!/bin/sh
# Swedish å and ä from a plain a (design 7.31 and 7.34): what the rule would write on public text
# and on recordings of the keyboard's recording mode, with the pack, the dictionaries, the Swedish
# table of word pairs and the order list that ship. The proof of 7.34 is the lines that begin
# with "proof" (its lines 6 and 7 are the table's: see docs/wp39-notes.md).
# usage: ./twins.sh <folder with sv.txt.gz, tr.txt.gz and en.txt.gz> [--case <plain letters>] [<eklemeli-recording-DATE.txt> ...]
# --case: plain letters whose cases in the recordings (the phone's corrector wrote one of their
# spellings with å or ä) get a line of their own.
# The Swedish text is read behind its first 150,000,000 words, which the table was counted on
# (build-next-words.sh); of the Turkish and the English text the first 3,000,000 lines.
# Give all recordings in one call, oldest first. A recording holds what its owner typed: keep it
# and the text outside this repository. The report prints counts, and words of the public text
# only; it writes no file.
set -e
[ $# -ge 1 ] || { echo "usage: $0 <text folder> [--case <plain letters>] [<recording file> ...]" >&2; exit 2; }
TEXT=$(cd "$1" && pwd)
shift
START=$(pwd)
cd "$(dirname "$0")"
HERE=$(pwd)
. ./env.sh
./gradlew -q :cli:installDist
cd "$START"
ASSETS="$HERE/../app/src/main/assets"
BENCH="$HERE/cli/build/install/cli/bin/cli"
export JAVA_OPTS="${JAVA_OPTS:--Xmx4g}"
ask() { "$BENCH" twins "$ASSETS/suffixchain/tr.pack" --dicts "$ASSETS/dicts" --tables "$ASSETS/suffixchain" "$@"; }
ask --text "$TEXT/sv.txt.gz" --as sv --skip-words 150000000
ask --text "$TEXT/tr.txt.gz" --as other --lines 3000000
ask --text "$TEXT/en.txt.gz" --as other --lines 3000000
[ $# -eq 0 ] || ask "$@"
