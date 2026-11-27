#!/bin/sh
# Measures taps and keys per word on the held-back test words.
set -e
cd "$(dirname "$0")"
. ./env.sh
[ -f data/tr.pack.gz ] || ./build-pack.sh
./gradlew -q :cli:installDist
exec cli/build/install/cli/bin/cli eval "$PWD/data/tr.pack.gz" "$PWD/data/tr.test.tsv"
