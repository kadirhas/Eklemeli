#!/bin/sh
# Prints the text of a release page: how to install, then what CHANGELOG.md says about the
# version given as the first argument (for example 0.4.1). From 0.7.0 on a release has two
# APKs, and the text ends with a sentence that says which one is which.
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
# Eklemeli: versions before 0.7.0 have only the one APK.
if [ "$(printf '%s\n' "0.7.0" "$VERSION" | sort -V | head -1)" = "0.7.0" ]; then
    echo
    echo "The \`-recording\` file is the same keyboard with a recording mode for the developer's own analysis of typing; everyone else takes the \`-release\` file."
fi
