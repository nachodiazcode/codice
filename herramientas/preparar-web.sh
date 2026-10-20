#!/bin/sh
# Copia los instaladores a web/descargas para publicar la web con descargas incluidas.
#   herramientas/empaquetar-mac.sh     (arma target/Códice-<versión>.dmg)
#   herramientas/preparar-web.sh       (los deja en web/descargas)
# Después arrastra la carpeta web a https://app.netlify.com/drop, o usa: netlify deploy --dir web --prod
set -e
ROOT=$(CDPATH= cd -- "$(dirname "$0")/.." && pwd)
VERSION=${VERSION:-1.0.0}
mkdir -p "$ROOT/web/descargas"
DMG="$ROOT/target/Códice-$VERSION.dmg"
[ -f "$DMG" ] || { echo "Falta $DMG: corre herramientas/empaquetar-mac.sh primero." >&2; exit 1; }
# Sin tilde en el nombre: los enlaces de descarga quedan simples en cualquier navegador.
cp "$DMG" "$ROOT/web/descargas/Codice-$VERSION.dmg"
cp "$ROOT/target/codice.jar" "$ROOT/web/descargas/codice.jar"
if [ "$VERSION" != "1.0.0" ]; then
  sed -i '' "s/Codice-[0-9.]*\.dmg/Codice-$VERSION.dmg/" "$ROOT/web/index.html"
fi
echo "Listo: web/descargas tiene el DMG y el jar. La carpeta web está lista para Netlify."
ls -lh "$ROOT/web/descargas"
