#!/bin/sh
# Checks the two APKs of a release before they are published:
#   check-apks.sh <Eklemeli_x-release.apk> <Eklemeli_x-recording.apk>
# The normal APK must not carry the recorder and the recording APK must: the text below is
# the start of the shared recording's file name, which only the recorder's code holds
# (Recording.SHARED_NAME). Both must be signed with the same certificate and have the same
# version code, so that either installs over the other.
# Needs ANDROID_HOME (apksigner and aapt2 from the newest build-tools) and unzip.
set -e
RELEASE="$1"
RECORDING="$2"
MARK="eklemeli-recording-"

if [ ! -f "$RELEASE" ] || [ ! -f "$RECORDING" ]; then
    echo "usage: check-apks.sh <release.apk> <recording.apk>" >&2
    exit 2
fi

TOOLS=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)

# how many of the APK's code files hold the mark
holds_mark() {
    count=0
    for dex in $(unzip -Z1 "$1" | grep -E '^classes[0-9]*\.dex$'); do
        if unzip -p "$1" "$dex" | grep -a -q -F "$MARK"; then count=$((count + 1)); fi
    done
    echo "$count"
}
certificate() { "$TOOLS/apksigner" verify --print-certs "$1" | grep "certificate SHA-256" | head -1 | sed 's/.*: //'; }
version_code() { "$TOOLS/aapt2" dump badging "$1" | sed -n "s/^package:.* versionCode='\([0-9]*\)'.*/\1/p"; }

FAILED=0
fail() { echo "FAILED: $1"; FAILED=1; }

[ "$(holds_mark "$RELEASE")" = "0" ] || fail "the normal APK carries the recorder"
[ "$(holds_mark "$RECORDING")" != "0" ] || fail "the recording APK does not carry the recorder"

CERT_RELEASE=$(certificate "$RELEASE")
CERT_RECORDING=$(certificate "$RECORDING")
[ -n "$CERT_RELEASE" ] || fail "the normal APK is not signed"
[ "$CERT_RELEASE" = "$CERT_RECORDING" ] || fail "the two APKs are signed with different certificates"

CODE_RELEASE=$(version_code "$RELEASE")
CODE_RECORDING=$(version_code "$RECORDING")
[ -n "$CODE_RELEASE" ] || fail "the normal APK's version code cannot be read"
[ "$CODE_RELEASE" = "$CODE_RECORDING" ] || fail "the version codes differ: $CODE_RELEASE and $CODE_RECORDING"

if [ "$FAILED" = "1" ]; then exit 1; fi
echo "ok: the normal APK has no recorder, the recording APK has it; same certificate, version code $CODE_RELEASE"
