#!/usr/bin/env bash
# Builds a portable Windows x64 folder and zip. Needs the Electron win32-x64 zip.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ELECTRON_ZIP="${ELECTRON_ZIP:-/tmp/electron-dl/electron.zip}"
OUT="${OUT:-/tmp/Platen-4.3-windows}"
rm -rf "$OUT" "${OUT}.zip"
mkdir -p "$OUT"
unzip -q "$ELECTRON_ZIP" -d "$OUT"
mv "$OUT/electron.exe" "$OUT/Platen.exe"
# Keep only the English UI strings. The app itself does not use Chromium's locale packs.
find "$OUT/locales" -type f ! -name 'en-US.pak' -delete
rm -rf "$OUT/resources/default_app.asar"
mkdir -p "$OUT/resources/app/web"
cp "$ROOT/windows/main.js" "$ROOT/windows/package.json" "$OUT/resources/app/"
cp "$ROOT/web/assets/img/icon-512.png" "$OUT/resources/app/icon.png"
cp "$ROOT/web/assets/img/icon-512.png" "$OUT/icon.png"
# Ship the web app beside the shell. Tests stay out of the download.
cp "$ROOT/web/index.html" "$ROOT/web/manifest.webmanifest" "$OUT/resources/app/web/"
cp -a "$ROOT/web/css" "$ROOT/web/js" "$ROOT/web/assets" "$OUT/resources/app/web/"
# A tiny .ico so Explorer shows the platen icon (PNG-in-ICO, Windows 10/11).
python3 - "$ROOT/web/assets/img/icon-512.png" "$OUT/Platen.ico" <<'PY'
import struct, sys
png = open(sys.argv[1], "rb").read()
# width/height 0 means 256 in the ICO directory; the PNG itself is 512 and Windows scales it.
entry = struct.pack("<BBBBHHII", 0, 0, 0, 0, 1, 32, len(png), 22)
open(sys.argv[2], "wb").write(struct.pack("<HHH", 0, 1, 1) + entry + png)
PY
# Put the icon inside Platen.exe so Explorer and the taskbar show it.
npm install --prefix /tmp/platen-resedit resedit >/dev/null
RESEDIT_ROOT=/tmp/platen-resedit node "$ROOT/windows/embed-icon.mjs" "$OUT/Platen.exe" "$OUT/Platen.ico"
ZIP="${ZIP:-/tmp/Platen-4.3-windows.zip}"
rm -f "$ZIP"
( cd "$(dirname "$OUT")" && zip -qr "$ZIP" "$(basename "$OUT")" )
echo "wrote $ZIP"
ls -lh "$ZIP" "$OUT/Platen.exe"
echo "locales left: $(ls "$OUT/locales" | wc -l)"
