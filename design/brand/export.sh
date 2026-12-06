#!/usr/bin/env bash
# Renders the README header, the logo and the launcher's banner and icon with headless Chrome, from header.html,
# logo.html and banner.html, which place icons of design/icons (tile.png, your.png, tv.png) on the paper wall.
# Usage: design/brand/export.sh   (writes docs/tiletv-header.png, docs/tiletv-logo.png and the launcher's
# banner.webp and ic_launcher.webp; needs Chrome, cwebp and macOS's sips)
set -euo pipefail
cd "$(dirname "$0")"
CHROME="${CHROME:-/Applications/Google Chrome.app/Contents/MacOS/Google Chrome}"
[ -x "$CHROME" ] || { echo "set CHROME to a Chrome or Chromium binary" >&2; exit 1; }
shot() {  # <html> <png> <width> <height> <background rgba hex>
  "$CHROME" --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=1 \
    --allow-file-access-from-files --virtual-time-budget=4000 --default-background-color="$5" \
    --window-size="$3,$4" --screenshot="$2" "file://$PWD/$1" >/dev/null 2>&1
}
shot header.html ../../docs/tiletv-header.png 1600 560 E9E3D7FF
shot logo.html ../../docs/tiletv-logo.png 512 512 00000000
echo "wrote docs/tiletv-header.png and docs/tiletv-logo.png"

# The launcher's own icon and banner, as WebP: what the TV's app list shows for TileTV.
command -v cwebp >/dev/null || { echo "cwebp not found: the launcher's icon and banner were not written" >&2; exit 1; }
RES=../../launcher/app/src/main/res
TMP=$(mktemp -d)
shot banner.html "$TMP/banner.png" 640 360 E9E3D7FF
cwebp -quiet -q 82 "$TMP/banner.png" -o "$RES/drawable-nodpi/banner.webp"
sips -Z 192 ../../docs/tiletv-logo.png --out "$TMP/icon.png" >/dev/null
cwebp -quiet -q 90 -alpha_q 100 "$TMP/icon.png" -o "$RES/mipmap-xhdpi/ic_launcher.webp"
echo "wrote the launcher's banner.webp and ic_launcher.webp"
