#!/bin/sh
# Builds the Turkish pack that ships in the app: all occurrences, nothing held back for testing.
# Since 0.11.0 with the names (design 7.16), under the same switches as build-pack.sh.
set -e
cd "$(dirname "$0")"
. ./env.sh
mkdir -p data ../app/src/main/assets/suffixchain
LIST=data/tr_full.txt
if [ ! -f "$LIST" ]; then
    curl -fL -o "$LIST" https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/tr/tr_full.txt
fi
./gradlew -q :model-builder:run --args="--freq $PWD/$LIST --out $PWD/data/tr.release.pack.gz --compiled-out $PWD/../app/src/main/assets/suffixchain/tr.pack --min-count 3 --name-min-count 50 --struck-names $PWD/names-struck.txt --marked-names $PWD/names-with-mark.txt"
