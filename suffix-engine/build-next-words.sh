#!/bin/sh
# Builds the tables of word pairs that ship in the app (design 7.21): one per language, from a
# text of one sentence or several a line.
# usage: ./build-next-words.sh <folder with tr.txt.gz, en.txt.gz and sv.txt.gz> [seen at least] [at most per word] [out folder] [a triple seen at least]
# The text is read once per language (about 150 million words, a few minutes each); what was
# counted is kept in data/next/, so that a table with other limits is made in seconds.
# Without an out folder the tables go into the app's assets.
# The table's second level (design 7.33), the words that follow two words in a row, is counted in
# the same reading as the pairs: every triple seen 50 times or more is kept in
# data/next/<language>.triples.tsv, and the fifth argument says how often a triple must be seen
# to go into the table (100 without it: the tables that ship, docs/wp37-notes.md). Where the pairs are kept and the triples are not, the text is read once
# more, and the pairs and names of that reading must be the kept ones.
# A word that the keyboard's own dictionary holds back as offensive gets a mark in the table, and
# so does a form the pack builds on such a word: the keyboard guesses a marked word only where
# "Block offensive words" is off. The list of them is made from the app's dictionaries.
# The Swedish table also keeps, for the rule of design 7.31 and 7.34, the pairs that the limit per
# word cuts away where their second word shares its plain spelling (an a for every å and ä) with
# another word of the Swedish dictionary; that list of words is made from the app's dictionary
# too. Beside the table goes the order list sv.order: for plain letters that are no word, their
# spellings with å or ä, the most frequent in the text first. How often those words stand in the
# text is kept in data/next/sv.times.tsv; where it is missing or lacks a word, the text is read
# once more, and the pairs and names of that reading must be the kept ones.
set -e
[ $# -ge 1 ] || { echo "usage: $0 <text folder> [seen at least] [at most per word] [out folder] [a triple seen at least]" >&2; exit 2; }
TEXT=$(cd "$1" && pwd)
MIN=${2:-20}
MOST=${3:-100}
cd "$(dirname "$0")"
. ./env.sh
OUT=${4:-../app/src/main/assets/suffixchain}
TRIPLES=${5:-100}
# three words in a row of 150 million are counted in memory
JAVA_OPTS=${JAVA_OPTS:--Xmx6g}
export JAVA_OPTS
mkdir -p data/next "$OUT"
./gradlew -q :model-builder:installDist :cli:installDist
TOOL=model-builder/build/install/model-builder/bin/model-builder
BENCH=cli/build/install/cli/bin/cli
ASSETS=../app/src/main/assets
for LANGUAGE in tr en sv; do
    if [ ! -f "data/next/$LANGUAGE.pairs.tsv" ]; then
        "$TOOL" next-count --text "$TEXT/$LANGUAGE.txt.gz" --language "$LANGUAGE" --words 150000000 --min-count 20 \
            --pairs-out "data/next/$LANGUAGE.pairs.tsv.part" --names-out "data/next/$LANGUAGE.names.txt" \
            --triples-out "data/next/$LANGUAGE.triples.tsv.part" --min-triples 50
        mv "data/next/$LANGUAGE.triples.tsv.part" "data/next/$LANGUAGE.triples.tsv"
        mv "data/next/$LANGUAGE.pairs.tsv.part" "data/next/$LANGUAGE.pairs.tsv"
    elif [ ! -f "data/next/$LANGUAGE.triples.tsv" ]; then
        # the pairs are kept from an earlier reading: the triples must come from the same text
        "$TOOL" next-count --text "$TEXT/$LANGUAGE.txt.gz" --language "$LANGUAGE" --words 150000000 --min-count 20 \
            --pairs-out "data/next/$LANGUAGE.pairs.tsv.again" --names-out "data/next/$LANGUAGE.names.txt.again" \
            --triples-out "data/next/$LANGUAGE.triples.tsv.part" --min-triples 50
        SAME=yes
        LC_ALL=C sort "data/next/$LANGUAGE.pairs.tsv" > "data/next/$LANGUAGE.pairs.tsv.kept"
        LC_ALL=C sort "data/next/$LANGUAGE.pairs.tsv.again" | cmp -s - "data/next/$LANGUAGE.pairs.tsv.kept" || SAME=no
        LC_ALL=C sort "data/next/$LANGUAGE.names.txt" > "data/next/$LANGUAGE.names.txt.kept"
        LC_ALL=C sort "data/next/$LANGUAGE.names.txt.again" | cmp -s - "data/next/$LANGUAGE.names.txt.kept" || SAME=no
        rm -f "data/next/$LANGUAGE.pairs.tsv.again" "data/next/$LANGUAGE.names.txt.again" "data/next/$LANGUAGE.pairs.tsv.kept" "data/next/$LANGUAGE.names.txt.kept"
        if [ "$SAME" != yes ]; then
            rm -f "data/next/$LANGUAGE.triples.tsv.part"
            echo "$LANGUAGE: the text gives other pairs or names than the kept ones in data/next/: it is not the text they were counted in" >&2
            exit 1
        fi
        mv "data/next/$LANGUAGE.triples.tsv.part" "data/next/$LANGUAGE.triples.tsv"
    fi
    case $LANGUAGE in
        tr) DICTS="--dict $ASSETS/dicts/main_tr.dict --pack $ASSETS/suffixchain/tr.pack" ;;
        en) DICTS="--dict $ASSETS/dicts/main_en-US.dict --dict $ASSETS/dicts/main_en-GB.dict" ;;
        *) DICTS="--dict $ASSETS/dicts/main_$LANGUAGE.dict" ;;
    esac
    "$BENCH" held-back --language "$LANGUAGE" $DICTS --pairs "data/next/$LANGUAGE.pairs.tsv" --out "data/next/$LANGUAGE.held-back.txt"
    TWINS=""
    if [ "$LANGUAGE" = sv ]; then
        "$BENCH" twin-words --dict "$ASSETS/dicts/main_sv.dict" --out data/next/sv.twin-words.tsv
        # the times must be of these very words: a dictionary that changed asks for a new reading
        COUNTED=no
        if [ -f data/next/sv.times.tsv ]; then
            cut -f 2 data/next/sv.twin-words.tsv | LC_ALL=C sort > data/next/sv.twin-words.asked
            cut -f 1 data/next/sv.times.tsv | LC_ALL=C sort | cmp -s - data/next/sv.twin-words.asked && COUNTED=yes
            rm -f data/next/sv.twin-words.asked
        fi
        if [ "$COUNTED" != yes ]; then
            "$TOOL" next-count --text "$TEXT/sv.txt.gz" --language sv --words 150000000 --min-count 20 \
                --pairs-out data/next/sv.pairs.tsv.again --names-out data/next/sv.names.txt.again \
                --times-of data/next/sv.twin-words.tsv --times-out data/next/sv.times.tsv.part
            SAME=yes
            LC_ALL=C sort data/next/sv.pairs.tsv > data/next/sv.pairs.tsv.kept
            LC_ALL=C sort data/next/sv.pairs.tsv.again | cmp -s - data/next/sv.pairs.tsv.kept || SAME=no
            LC_ALL=C sort data/next/sv.names.txt > data/next/sv.names.txt.kept
            LC_ALL=C sort data/next/sv.names.txt.again | cmp -s - data/next/sv.names.txt.kept || SAME=no
            rm -f data/next/sv.pairs.tsv.again data/next/sv.names.txt.again data/next/sv.pairs.tsv.kept data/next/sv.names.txt.kept
            if [ "$SAME" != yes ]; then
                rm -f data/next/sv.times.tsv.part
                echo "sv: the text gives other pairs or names than the kept ones in data/next/: it is not the text they were counted in" >&2
                exit 1
            fi
            mv data/next/sv.times.tsv.part data/next/sv.times.tsv
        fi
        TWINS="--twin-words data/next/sv.twin-words.tsv --times data/next/sv.times.tsv --order-out $OUT/sv.order"
    fi
    "$TOOL" next-pack --pairs "data/next/$LANGUAGE.pairs.tsv" --names "data/next/$LANGUAGE.names.txt" --language "$LANGUAGE" \
        --held-back "data/next/$LANGUAGE.held-back.txt" \
        --triples "data/next/$LANGUAGE.triples.tsv" --min-triples "$TRIPLES" $TWINS \
        --out "$OUT/$LANGUAGE.next" --min-count "$MIN" --max-per-word "$MOST" ${KEEP_NAMES:+--keep-names true}
done
