#!/bin/sh
# Puts one wrong letter into each held-back word and reports what the bar and the space make of it.
set -e
cd "$(dirname "$0")"
. ./env.sh
[ -f data/tr.pack ] || ./build-pack.sh
./gradlew -q :cli:installDist
exec cli/build/install/cli/bin/cli typos "$PWD/data/tr.pack" "$PWD/data/tr.test.tsv" "$PWD/data/tr_full.txt"
