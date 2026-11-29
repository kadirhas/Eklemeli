#!/bin/sh
# Prints the text of a release page: how to install, then what CHANGELOG.md says about the
# version given as the first argument (for example 0.4.1).
set -e
VERSION="$1"
echo "Download the APK below on your phone and open it to install."
echo
echo "## What this version adds"
echo
SECTION=$(awk -v version="## $VERSION" '$0 == version { on = 1; next } /^## / { on = 0 } on' CHANGELOG.md)
if [ -n "$SECTION" ]; then
    echo "$SECTION"
else
    echo "See [CHANGELOG.md](https://github.com/kadirhas/Eklemeli/blob/main/CHANGELOG.md)."
fi
