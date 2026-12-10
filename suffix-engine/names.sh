#!/bin/sh
# Types ordinary words and names in one piece with their suffix, and reports what the space
# makes of them once the engine reads the names of the pack. The lists for reading go to data/.
set -e
cd "$(dirname "$0")"
. ./env.sh
[ -f data/tr.pack ] || ./build-pack.sh
./gradlew -q :cli:installDist
cli/build/install/cli/bin/cli names "$PWD/data/tr.pack" "$PWD/data/tr.test.tsv" "$PWD/data/tr_full.txt" \
    --dicts "$PWD/../app/src/main/assets/dicts" --out "$PWD/data" | tee data/names-report.txt
