#!/bin/sh
# Builds the Turkish pack that ships in the app: all occurrences, nothing held back for testing.
set -e
cd "$(dirname "$0")"
. ./env.sh
mkdir -p data ../app/src/main/assets/suffixchain
LIST=data/tr_full.txt
if [ ! -f "$LIST" ]; then
    curl -fL -o "$LIST" https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/tr/tr_full.txt
fi
./gradlew -q :model-builder:run --args="--freq $PWD/$LIST --out $PWD/data/tr.release.pack.gz --compiled-out $PWD/../app/src/main/assets/suffixchain/tr.pack --min-count 3"
