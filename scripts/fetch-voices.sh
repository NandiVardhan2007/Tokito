#!/bin/sh
# Fetches what the build needs for speech and git does not hold (about 115 MB to download, 52 MB kept):
#   - sherpa-onnx 1.13.8 AAR (Apache-2.0), the on-device speech engine. 2.x dropped the built-in espeak the Telugu voices need.
#   - espeak-ng pronunciation data (GPL-3.0 data files), only the part Telugu, Hindi and English need: 1 MB instead of 18.
# The voices themselves are not in the APK; the app downloads them (models/Downloads.kt). Safe to re-run.
set -e
cd "$(dirname "$0")/.."
A=app/src/main/assets/voices; C=voice-cache; B=https://github.com/k2-fsa/sherpa-onnx/releases/download; V=vits-piper-en_US-amy-medium
mkdir -p app/libs "$A" "$C"
[ -f app/libs/sherpa-onnx-1.13.8.aar ] || curl -fL -o app/libs/sherpa-onnx-1.13.8.aar $B/v1.13.8/sherpa-onnx-1.13.8.aar
if [ ! -d "$A/espeak-ng-data" ]; then
  [ -d "$C/$V" ] || { curl -fL -o "$C/$V.tar.bz2" $B/tts-models/$V.tar.bz2; tar -xjf "$C/$V.tar.bz2" -C "$C"; }
  mkdir "$A/espeak-ng-data"
  for f in en_dict hi_dict te_dict intonations phondata phonindex phontab lang; do cp -r "$C/$V/espeak-ng-data/$f" "$A/espeak-ng-data/"; done
fi
echo "Ready"
