#!/bin/bash
# Builds CLYA.app (with the CLYA icon) for macOS. Run this ON A MAC:   bash packaging/build-mac.sh
# Needs: JDK 23 or newer (it includes jpackage) and Maven.
set -e
cd "$(dirname "$0")/.."

echo "== 1/4 building the jar and collecting libraries"
mvn -q clean package dependency:copy-dependencies -DoutputDirectory=target/libs -DskipTests
cp target/CLYA_v3.5-0.2.jar target/libs/

echo "== 2/4 making CLYA.icns from the logo (packaging/icon.svg)"
LOGO=packaging/icon.png      # square 1024x1024, made from packaging/icon.svg (the master)
if command -v rsvg-convert >/dev/null 2>&1; then     # brew install librsvg  -> re-draws the PNG from the SVG
  rsvg-convert -w 1024 -h 1024 packaging/icon.svg -o "$LOGO"
fi
SET=target/CLYA.iconset
rm -rf "$SET"; mkdir -p "$SET"
for s in 16 32 128 256 512; do
  sips -z $s $s           "$LOGO" --out "$SET/icon_${s}x${s}.png"    >/dev/null
  sips -z $((s*2)) $((s*2)) "$LOGO" --out "$SET/icon_${s}x${s}@2x.png" >/dev/null
done
iconutil -c icns "$SET" -o target/CLYA.icns

echo "== 3/4 building CLYA.app"
rm -rf dist; mkdir dist
jpackage --type app-image --name CLYA --app-version 1.0.0 \
  --input target/libs --main-jar CLYA_v3.5-0.2.jar --main-class clya.Main \
  --icon target/CLYA.icns --dest dist

echo "== 4/4 done:  dist/CLYA.app   (drag it to Applications)"
# optional installer:  jpackage --type dmg --name CLYA --app-version 1.0.0 --app-image dist/CLYA.app --dest dist
