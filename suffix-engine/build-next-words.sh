#!/bin/sh
# Builds the tables of word pairs that ship in the app (design 7.21): one per language, from a
# text of one sentence or several a line.
# usage: ./build-next-words.sh <folder with tr.txt.gz, en.txt.gz and sv.txt.gz> [seen at least] [at most per word] [out folder]
# The text is read once per language (about 150 million words, a few minutes each); what was
# counted is kept in data/next/, so that a table with other limits is made in seconds.
# Without an out folder the tables go into the app's assets.
# A word that the keyboard's own dictionary holds back as offensive gets a mark in the table, and
# so does a form the pack builds on such a word: the keyboard guesses a marked word only where
# "Block offensive words" is off. The list of them is made from the app's dictionaries.
set -e
[ $# -ge 1 ] || { echo "usage: $0 <text folder> [seen at least] [at most per word] [out folder]" >&2; exit 2; }
TEXT=$(cd "$1" && pwd)
MIN=${2:-20}
MOST=${3:-100}
cd "$(dirname "$0")"
. ./env.sh
OUT=${4:-../app/src/main/assets/suffixchain}
mkdir -p data/next "$OUT"
./gradlew -q :model-builder:installDist :cli:installDist
TOOL=model-builder/build/install/model-builder/bin/model-builder
BENCH=cli/build/install/cli/bin/cli
ASSETS=../app/src/main/assets
for LANGUAGE in tr en sv; do
    if [ ! -f "data/next/$LANGUAGE.pairs.tsv" ]; then
        "$TOOL" next-count --text "$TEXT/$LANGUAGE.txt.gz" --language "$LANGUAGE" --words 150000000 --min-count 20 \
            --pairs-out "data/next/$LANGUAGE.pairs.tsv.part" --names-out "data/next/$LANGUAGE.names.txt"
        mv "data/next/$LANGUAGE.pairs.tsv.part" "data/next/$LANGUAGE.pairs.tsv"
    fi
    case $LANGUAGE in
        tr) DICTS="--dict $ASSETS/dicts/main_tr.dict --pack $ASSETS/suffixchain/tr.pack" ;;
        en) DICTS="--dict $ASSETS/dicts/main_en-US.dict --dict $ASSETS/dicts/main_en-GB.dict" ;;
        *) DICTS="--dict $ASSETS/dicts/main_$LANGUAGE.dict" ;;
    esac
    "$BENCH" held-back --language "$LANGUAGE" $DICTS --pairs "data/next/$LANGUAGE.pairs.tsv" --out "data/next/$LANGUAGE.held-back.txt"
    "$TOOL" next-pack --pairs "data/next/$LANGUAGE.pairs.tsv" --names "data/next/$LANGUAGE.names.txt" --language "$LANGUAGE" \
        --held-back "data/next/$LANGUAGE.held-back.txt" \
        --out "$OUT/$LANGUAGE.next" --min-count "$MIN" --max-per-word "$MOST" ${KEEP_NAMES:+--keep-names true}
done
