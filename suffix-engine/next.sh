#!/bin/sh
# What the tables of word pairs would have put on the bar in recordings of the keyboard's
# recording mode (design 7.21 and 7.33): before a word, after one letter and after two, against
# the bar that was recorded.
# usage: ./next.sh [--half 0|1] [--tables <folder> ...] [--skip <file name>:<sessions>] [--apart <file name>:<sessions>] [--proof]
#                  <eklemeli-recording-DATE.txt> [<recording> ...]
# Without --tables the tables that ship in the app are asked; every folder gets every row.
# --skip leaves sessions of a file out, --apart reports them under a heading of their own
# (<sessions>: all, n or a-b, counted from 0 in that file); a session that a later file holds
# again is read once. --proof ends the report with the share's rule and the lines of design 7.33.
# A recording holds what its owner typed: keep it outside this repository. The report prints
# counts, never typed text, and writes no file.
set -e
[ $# -ge 1 ] || { echo "usage: $0 [--half 0|1] [--tables <folder> ...] [--skip <file name>:<sessions>] [--apart <file name>:<sessions>] [--proof] <recording file> [<recording file> ...]" >&2; exit 2; }
START=$(pwd)
cd "$(dirname "$0")"
HERE=$(pwd)
. ./env.sh
./gradlew -q :cli:installDist
cd "$START"
case " $* " in
    *" --tables "*) TABLES="" ;;
    *) TABLES="--tables $HERE/../app/src/main/assets/suffixchain" ;;
esac
"$HERE/cli/build/install/cli/bin/cli" next "$HERE/../app/src/main/assets/suffixchain/tr.pack" $TABLES \
    --dicts "$HERE/../app/src/main/assets/dicts" "$@"
