#!/bin/sh
# Types the held-back words on a US layout, in the plain letters of its keys, and reports what
# the space makes of them and which words of the keyboard's dictionaries a restore would change.
set -e
cd "$(dirname "$0")"
. ./env.sh
[ -f data/tr.pack ] || ./build-pack.sh
./gradlew -q :cli:installDist
cli/build/install/cli/bin/cli plain "$PWD/data/tr.pack" "$PWD/data/tr.test.tsv" "$PWD/data/tr_full.txt" \
    --dicts "$PWD/../app/src/main/assets/dicts" | tee data/plain-report.txt
