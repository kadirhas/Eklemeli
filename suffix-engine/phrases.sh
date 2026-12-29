#!/bin/sh
# What the tables of word pairs put on the bar behind the words before the last word of a common
# phrase (design 7.33), for the phrases in phrases/: with no guess of HeliBoard's on the bar, and
# whether the word would stand first also before other guesses.
# usage: ./phrases.sh [--tables <folder>] [--share N]
# Without --tables the tables that ship in the app are asked. --share: from which share of the
# times the two words stood in a row (200 is every time) a guess counts as strong; without it,
# the keyboard's own.
set -e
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
"$HERE/cli/build/install/cli/bin/cli" phrases "$HERE/../app/src/main/assets/suffixchain/tr.pack" $TABLES \
    --dicts "$HERE/../app/src/main/assets/dicts" "$@" "$HERE/phrases/en.txt" "$HERE/phrases/sv.txt" "$HERE/phrases/tr.txt"
