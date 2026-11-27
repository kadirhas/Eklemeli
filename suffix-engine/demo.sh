#!/bin/sh
# Shows the suggestion bar. ./demo.sh yap yapacak   or   ./demo.sh  (interactive)
set -e
cd "$(dirname "$0")"
. ./env.sh
[ -f data/tr.pack.gz ] || ./build-pack.sh
./gradlew -q :cli:installDist
exec cli/build/install/cli/bin/cli demo "$PWD/data/tr.pack.gz" "$@"
