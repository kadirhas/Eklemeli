#!/bin/sh
# Sums up each session of a recording shared from the keyboard's recording mode.
# usage: ./recording.sh <eklemeli-recording-DATE.txt>
# A recording holds what its owner typed: keep it outside this repository.
set -e
[ $# -eq 1 ] || { echo "usage: $0 <recording file>" >&2; exit 2; }
FILE=$(cd "$(dirname "$1")" && pwd)/$(basename "$1")
cd "$(dirname "$0")"
. ./env.sh
./gradlew -q :cli:installDist
cli/build/install/cli/bin/cli recording "$FILE"
