#!/bin/sh
# Types the held-back words with a simulated finger and reports what the space makes of them.
set -e
cd "$(dirname "$0")"
. ./env.sh
[ -f data/tr.pack ] || ./build-pack.sh
./gradlew -q :cli:installDist
cli/build/install/cli/bin/cli taps "$PWD/data/tr.pack" "$PWD/data/tr.test.tsv" "$PWD/data/tr_full.txt" | tee data/taps-report.txt
