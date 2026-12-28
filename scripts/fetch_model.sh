#!/bin/sh
# Downloads the real SOS model over the Git LFS pointer and verifies it.
set -eu
DEST="$(cd "$(dirname "$0")/.." && pwd)/app/src/main/assets/model.onnx"
URL="https://media.githubusercontent.com/media/sinchanabm-ux/cycloneconnect/main/app/src/main/assets/model.onnx"
SHA="b0389075c398510ed6d2878e4ab48dcc0d3cca9b04b981e4448c28dafd3c8b4c"

hash_of() {
    if command -v sha256sum >/dev/null 2>&1; then sha256sum "$1"; else shasum -a 256 "$1"; fi | cut -d' ' -f1
}

if [ -f "$DEST" ] && [ "$(hash_of "$DEST")" = "$SHA" ]; then
    echo "model.onnx is already correct."; exit 0
fi
echo "Downloading model.onnx (about 268 MB)..."
curl -fL -o "$DEST.part" "$URL"
if [ "$(hash_of "$DEST.part")" != "$SHA" ]; then
    rm -f "$DEST.part"; echo "Checksum mismatch. Nothing was changed." >&2; exit 1
fi
mv "$DEST.part" "$DEST"
echo "Done."
