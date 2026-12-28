# Abwar

Jeu à boire pour Android et le web (https://abwar.snowballe.fr, installable sur iPhone depuis Safari). On entre les joueurs, on choisit une difficulté, puis le téléphone
tire des cartes : défis, votes, aveux, règles. `%plr%` est remplacé par un joueur (jamais deux
fois le même dans une carte), `%gog%` par un nombre de gorgées tiré selon la difficulté.

## Structure

| Dossier | Contenu |
|---|---|
| `engine/` | Moteur de jeu en Kotlin Multiplatform (cartes, joueurs, tirage, scores), compilé pour la JVM et en JavaScript, testé sur les deux |
| `app/` | Appli Android en Jetpack Compose |
| `web/` | Version web (PWA) : HTML, CSS et JavaScript, sans framework |
| `app/src/main/assets/questions.json` | Les cartes, partagées par l'appli et la version web |

## Développer

Prérequis : JDK 17 ou plus, SDK Android (plateforme 37.2), `sdk.dir` dans `local.properties`.

```bash
./gradlew :engine:allTests          # tests du moteur (JVM et JavaScript), dont des parties simulées sur le vrai paquet
./gradlew :app:installDebug         # installe sur le téléphone branché (adb)
./gradlew :app:lintDebug
scripts/build-web.sh                # assemble la version web dans build/site
python3 -m http.server -d build/site  # la sert sur http://localhost:8000
```

La version web est déployée sur GitHub Pages à chaque push sur `main` (`.github/workflows/pages.yml`).

## Ajouter des cartes

**Dans l'appli**, sans rien connaître au code : accueil › « Mes cartes ». Les boutons « + Un joueur » et
« + Des gorgées » placent les marqueurs, l'aperçu montre la carte telle qu'elle sortira. Les cartes perso se
mélangent aux officielles ; « Partager mes cartes » les envoie par message, « Importer » ajoute celles d'un pote.

**Dans le paquet officiel** : `questions.json`, une entrée par carte :

```json
{ "id": 131, "question": "%plr% bois %gog% gorgées", "backgroundColor": null, "backgroundAsset": null }
```

- `id` unique.
- Marqueurs : `%plr%` (un joueur distinct par occurrence), `%gog%` (gorgées, même valeur dans toute la carte).
  Une carte n'est tirée que s'il y a assez de joueurs pour tous ses `%plr%`.
- `backgroundColor` : couleur `#RRGGBB`, ou `null` pour le fond tournant.
- `backgroundAsset` : image sous le texte, chemin relatif à `app/src/main/assets/` (`images/backgrounds/…`).
- `minDifficulty` (facultatif) : `MEDIUM` ou `HARD`, la carte ne sort qu'à partir de cette difficulté.
- `maxDifficulty` (facultatif) : `EASY` ou `MEDIUM`, la carte ne sort plus au-delà.
- Texte entre `**` : affiché en gras souligné (`Le **1er arrivé**…`).
- « cul sec » ou « finis ton verre » dans le texte : le bouton de score propose +15 gorgées (si la carte n'a pas de `%gog%`).
- `durationCards` (facultatif) : la carte pose une règle valable ce nombre de cartes. Elle reste affichée
  dans la colonne des scores, et sa fin est annoncée.

`./gradlew :engine:allTests` vérifie le fichier (ids, marqueurs, chemins) et joue 500 parties à 3 joueurs.

## Publier

Pousser un tag `vX.Y.Z` : la CI construit l'APK signé et le publie dans les Releases GitHub.
Secrets du dépôt : `ABWAR_KEYSTORE_B64` (keystore en base64), `ABWAR_KEYSTORE_PASSWORD`,
`ABWAR_KEY_ALIAS`, `ABWAR_KEY_PASSWORD`.

Pour être installable sur les téléphones Android certifiés, l'APK doit venir d'un développeur
vérifié dans l'Android Developer Console.
