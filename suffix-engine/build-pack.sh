#!/bin/sh
# Builds the Turkish language pack and the held-back test set into data/ (not committed).
set -e
cd "$(dirname "$0")"
. ./env.sh
mkdir -p data
LIST=data/tr_full.txt
if [ ! -f "$LIST" ]; then
    curl -fL -o "$LIST" https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/tr/tr_full.txt
fi
./gradlew -q :model-builder:run --args="--freq $PWD/$LIST --out $PWD/data/tr.pack.gz --compiled-out $PWD/data/tr.pack --min-count 3 --test-out $PWD/data/tr.test.tsv --test-share 0.1 --seed 42 --name-min-count 50 --struck-names $PWD/names-struck.txt --marked-names $PWD/names-with-mark.txt --names-out $PWD/data/names.tsv"
