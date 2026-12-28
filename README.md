# Abwar

Jeu à boire pour Android. On entre les joueurs, on choisit une difficulté, puis le téléphone
tire des cartes : défis, votes, aveux, règles. `%plr%` est remplacé par un joueur (jamais deux
fois le même dans une carte), `%gog%` par un nombre de gorgées tiré selon la difficulté.

## Structure

| Dossier | Contenu |
|---|---|
| `engine/` | Moteur de jeu en Kotlin pur (cartes, joueurs, tirage, scores), testé, sans Android |
| `app/` | Appli Android en Jetpack Compose |
| `app/src/main/assets/questions.json` | Les cartes |

## Développer

Prérequis : JDK 17 ou plus, SDK Android (plateforme 37.2), `sdk.dir` dans `local.properties`.

```bash
./gradlew :engine:test              # tests du moteur, dont des parties simulées sur le vrai paquet
./gradlew :app:installDebug         # installe sur le téléphone branché (adb)
./gradlew :app:lintDebug
```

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

`./gradlew :engine:test` vérifie le fichier (ids, marqueurs, chemins) et joue 500 parties à 2 joueurs.

## Publier

Pousser un tag `vX.Y.Z` : la CI construit l'APK signé et le publie dans les Releases GitHub.
Secrets du dépôt : `ABWAR_KEYSTORE_B64` (keystore en base64), `ABWAR_KEYSTORE_PASSWORD`,
`ABWAR_KEY_ALIAS`, `ABWAR_KEY_PASSWORD`.

Pour être installable sur les téléphones Android certifiés, l'APK doit venir d'un développeur
vérifié dans l'Android Developer Console.
