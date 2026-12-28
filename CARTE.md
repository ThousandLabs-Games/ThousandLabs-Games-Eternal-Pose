# Carte du code d'Eternal Pose

Sources : `app/src/main/java/com/thousandlabs/eternalpose/` (abrégé `K/`).

| Sujet | Fichier | Repère |
|---|---|---|
| Onglets, autorisation d'accès, démarrage | K/MainActivity.kt | `Nav`, `Root`, `AccessScreen` |
| Réglages (clés de stockage), favoris | K/data/Prefs.kt | `init`, `toggleFavorite` |
| Liste, copie, déplacement, ZIP, ouverture, partage, tailles | K/data/FileOps.kt | `list`, `transfer`, `zip`, `unzip`, `isRestricted` |
| Base de connaissances des dossiers et fichiers, verdicts, fiche | K/data/Knowledge.kt | `byPath`, `byName`, `knownFile`, `explain`, `quickLabel` |
| Applis installées, nom d'une appli, APK | K/data/Apps.kt | `nameOf`, `matchByName`, `apkPackage` |
| Index des médias d'Android : propriétaires, dossiers fantômes | K/data/MediaIndex.kt | `ownersOfFolder`, `ghosts`, `clean` |
| Analyse complète et catégories de nettoyage | K/data/Scanner.kt | `Category`, `walk`, `leftovers`, `duplicates` |
| Corbeille | K/data/Trash.kt | `remove`, `restore`, `purge` |
| Shizuku (Android/data) | K/shizuku/ShizukuBridge.kt, FileService.kt, aidl/IFileService.aidl | `refresh`, `list` |
| Mises à jour depuis GitHub | K/update/Updater.kt | `API_URL` |
| Explorateur | K/ui/Explorer.kt | `ExplorerScreen`, `ActionSheet`, `RestrictedNotice` |
| Fiche « qu'est-ce que c'est ? » | K/ui/FolderInfo.kt | `InfoSheet` |
| Accueil, stockage, raccourcis | K/ui/Home.kt | `HomeScreen` |
| Nettoyage | K/ui/Cleanup.kt | `CleanupScreen`, `direct` |
| Corbeille (écran) | K/ui/TrashScreen.kt | |
| Réglages, guide intégré, lien GitHub | K/ui/SettingsScreen.kt | `GUIDE`, `REPO_URL` |
| Couleurs, verdicts, types | K/ui/Theme.kt | `verdictColor`, `kindColor` |
| Icônes (4 fonds, premier plan commun) | res/drawable/icon_fond_a..d.xml, icon_pose.xml, icon_mono.xml ; mipmap ic_launcher_a..d | |
| Changement d'icône selon l'heure (plages réglables, moment propice) | K/data/IconSwitcher.kt, K/ui/IconScreen.kt ; alias `IconeA..D` du manifeste | `slots`, `goodMoment`, `schedule` |

## À mettre à jour à chaque changement visible

`GUIDE` dans SettingsScreen.kt, README (fonctions et Nouveautés), cette carte si un fichier change de rôle.

## Pièges

- L'icône active au départ est `IconeB` (midi) dans le manifeste et dans `isEnabled` : changer les deux ensemble. Le lanceur passe par les alias, pas par MainActivity.

- Ne jamais renommer une clé de `Prefs` ni le fichier `corbeille.json` : réglages et corbeille seraient perdus.
- Android/data et Android/obb : `listFiles()` renvoie vide sans Shizuku ; tout passe par `ShizukuBridge` quand il est prêt. Les suppressions y sont définitives.
- La corbeille est sur le stockage partagé (`.EternalPose/Corbeille`, avec `.nomedia`) pour que la mise à la corbeille soit un simple renommage.
- Effacés sans corbeille : catégorie `EMPTY` et éléments `direct = true` (miniatures, corbeille de la galerie). Les dossiers « cache, temp, logs » ordinaires ne sont proposés que dans Android/media. `FileOps.isProtected` bloque suppression, déplacement et renommage de la racine et d'Android/…'.
- Pas de compilation possible dans l'espace de travail de Claude (pas de SDK Android) : passer par une branche `test/...`.

## Compilation et publication

- Branche `test/...` : APK de contrôle non publié (artefact de l'exécution).
- `main` : APK signé (secret `EP_SIGNING_PASSWORD`) et publié automatiquement dans Releases, avec le message du commit comme note.
