#!/bin/sh
# Arma Códice.app (con su propio Java mínimo adentro) y un DMG con fondo de diseño.
#
#   herramientas/empaquetar-mac.sh            usa target/codice.jar (compílalo antes con ./compilar.sh)
#   VERSION=1.1.0 herramientas/empaquetar-mac.sh
#
# Deja target/Códice-<versión>.dmg. Se arma fuera de la carpeta del proyecto porque iCloud le agrega
# metadatos a los archivos y la firma de macOS los rechaza.
set -e
ROOT=$(CDPATH= cd -- "$(dirname "$0")/.." && pwd)
VERSION=${VERSION:-1.0.0}
NOMBRE="Códice"
JAVA_HOME=${JAVA_HOME:-/opt/homebrew/opt/openjdk@17}
JAR="$ROOT/target/codice.jar"
[ -f "$JAR" ] || { echo "Falta $JAR: corre ./compilar.sh primero." >&2; exit 1; }

TRABAJO=$(mktemp -d -t codice-empaque)
trap 'hdiutil detach "/Volumes/$NOMBRE" -quiet >/dev/null 2>&1 || true; rm -rf "$TRABAJO"' EXIT
mkdir -p "$TRABAJO/entrada" "$TRABAJO/disco/.background"
cp "$JAR" "$TRABAJO/entrada/"
cp "$ROOT/empaque/Codice.icns" "$TRABAJO/"

echo "1/4  Armando $NOMBRE.app…"
"$JAVA_HOME/bin/jpackage" --type app-image --dest "$TRABAJO" --input "$TRABAJO/entrada" \
  --name "$NOMBRE" --main-jar codice.jar --main-class codice.Aplicacion \
  --icon "$TRABAJO/Codice.icns" --app-version "$VERSION" --vendor "$NOMBRE" \
  --copyright "© 2026 $NOMBRE" --description "Editor de código en español" \
  --mac-package-identifier cl.codice.editor --mac-package-name "$NOMBRE" \
  --add-modules java.base,java.desktop,java.prefs,jdk.localedata,jdk.crypto.ec,jdk.unsupported \
  --jlink-options "--strip-debug --no-man-pages --no-header-files --strip-native-commands --include-locales=es,en" \
  --java-options "-Dapple.awt.application.appearance=system" --java-options "-Xmx1g"

echo "2/4  Dibujando el fondo…"
"$JAVA_HOME/bin/java" -Djava.awt.headless=true "$ROOT/herramientas/FondoDmg.java" \
  "$ROOT/src/main/resources/codice/fuentes" "$TRABAJO/fondo"
tiffutil -cathidpicheck "$TRABAJO/fondo.png" "$TRABAJO/fondo@2x.png" -out "$TRABAJO/disco/.background/fondo.tiff" >/dev/null

echo "3/4  Preparando el disco…"
ditto "$TRABAJO/$NOMBRE.app" "$TRABAJO/disco/$NOMBRE.app"
# El acceso se llama « » para que el Finder no le dibuje un nombre negro: el fondo trae «Aplicaciones» en blanco.
ln -s /Applications "$TRABAJO/disco/ "
hdiutil detach "/Volumes/$NOMBRE" -quiet >/dev/null 2>&1 || true
hdiutil create -quiet -srcfolder "$TRABAJO/disco" -volname "$NOMBRE" -fs HFS+ -format UDRW -ov "$TRABAJO/borrador.dmg"
hdiutil attach -quiet -readwrite -noverify -noautoopen "$TRABAJO/borrador.dmg"

# Finder acomoda la ventana: tamaño, fondo, íconos grandes y en su lugar.
osascript <<EOF
tell application "Finder"
  tell disk "$NOMBRE"
    open
    set current view of container window to icon view
    set toolbar visible of container window to false
    set statusbar visible of container window to false
    set the bounds of container window to {200, 120, 860, 568}
    set opciones to the icon view options of container window
    set arrangement of opciones to not arranged
    set icon size of opciones to 112
    set text size of opciones to 13
    set background picture of opciones to file ".background:fondo.tiff"
    set position of item "$NOMBRE.app" of container window to {170, 196}
    set position of item " " of container window to {490, 196}
    close
    open
    update without registering applications
    delay 2
    close
  end tell
end tell
EOF
# Ícono propio para el disco montado (el que se ve en el escritorio). Va después del Finder: si se
# copia antes, el Finder lo descarta al guardar la ventana.
cp "$ROOT/empaque/Codice.icns" "/Volumes/$NOMBRE/.VolumeIcon.icns"
SetFile -a C "/Volumes/$NOMBRE"
sync
hdiutil detach -quiet "/Volumes/$NOMBRE"

echo "4/4  Comprimiendo…"
SALIDA="$ROOT/target/$NOMBRE-$VERSION.dmg"
rm -f "$SALIDA"
hdiutil convert -quiet "$TRABAJO/borrador.dmg" -format ULFO -o "$SALIDA"
echo "Listo: $SALIDA ($(du -h "$SALIDA" | cut -f1))"
