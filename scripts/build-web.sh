#!/usr/bin/env bash
# Assemble la version web dans build/site : pages de web/, moteur compilé en JavaScript,
# paquet de cartes et images de l'appli Android (une seule source pour les deux).
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
site="$root/build/site"

"$root/gradlew" -p "$root" :engine:jsBrowserDistribution --console=plain -q

rm -rf "$site"
mkdir -p "$site/img"
cp -R "$root/web/." "$site/"
cp "$root/engine/build/dist/js/productionExecutable/engine.js" "$site/engine.js"
cp "$root/app/src/main/assets/questions.json" "$site/questions.json"
# backgroundAsset des cartes : chemins relatifs au dossier assets (images/…), gardés tels quels.
cp -R "$root/app/src/main/assets/images" "$site/images"
cp "$root/app/src/main/res/drawable-nodpi/"*.webp "$site/img/"
echo "abwar.snowballe.fr" > "$site/CNAME"

# Version du cache hors ligne : change à chaque contenu différent, pour que le service worker se mette à jour.
version="$(cd "$site" && find . -type f ! -name sw.js -print0 | sort -z | xargs -0 sha256sum | sha256sum | cut -c1-12)"
if [[ -f "$site/sw.js" ]]; then sed -i "s/__ABWAR_CACHE_VERSION__/$version/" "$site/sw.js"; fi
echo "Site prêt : $site (cache $version)"
