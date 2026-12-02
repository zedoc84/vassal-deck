#!/usr/bin/env bash
# Construit VassalDeck.vmdx (extension « plugin » universelle de Vassal 3.7+)
# Usage : VASSAL_LIB=/chemin/vers/VASSAL/lib ./build.sh
#   macOS : VASSAL_LIB=/Applications/VASSAL.app/Contents/Resources/Java
set -euo pipefail
cd "$(dirname "$0")"
LIB="${VASSAL_LIB:-../../vassal/VASSAL-3.8.4/lib}"
VERSION=$(grep -o 'VERSION = "[^"]*"' src/vassaldeck/VassalDeck.java | cut -d'"' -f2)
rm -rf build/classes build/pkg && mkdir -p build/classes build/pkg dist
# Java 11 visé : Vassal refuse les classes plus récentes que Java 17 et accepte tout ce qui précède
javac --release 11 -encoding UTF-8 -Xlint:all,-options,-serial,-path,-classfile -cp "$LIB/*" -d build/classes src/vassaldeck/*.java
cp -r build/classes/vassaldeck build/pkg/
NOW=$(($(date +%s) * 1000))
cat > build/pkg/buildFile.xml <<XML
<?xml version="1.0" encoding="UTF-8" standalone="no"?>
<VASSAL.build.module.ModuleExtension anyModule="true" description="Vassal Deck — Stream Deck" extensionId="vdk" module="" moduleVersion="" nextPieceSlotId="0" vassalVersion="3.7.0" version="$VERSION">
    <VASSAL.build.module.ExtensionElement target="">
        <vassaldeck.VassalDeck/>
    </VASSAL.build.module.ExtensionElement>
</VASSAL.build.module.ModuleExtension>
XML
cat > build/pkg/extensiondata <<XML
<?xml version="1.0" encoding="UTF-8" standalone="no"?>
<data version="1">
  <version>$VERSION</version>
  <VassalVersion>3.7.0</VassalVersion>
  <dateSaved>$NOW</dateSaved>
  <description>Vassal Deck — Stream Deck</description>
  <universal>true</universal>
</data>
XML
rm -f dist/VassalDeck.vmdx
(cd build/pkg && zip -qrX ../../dist/VassalDeck.vmdx buildFile.xml extensiondata vassaldeck)
echo "dist/VassalDeck.vmdx ($VERSION)"
