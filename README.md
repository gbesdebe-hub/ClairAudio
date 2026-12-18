# ClairAudio v0.4 - prototype non compilé

Material 3, onglets Titres / Artistes / Dossiers, lecture aléatoire, bibliothèque MediaStore multi-volumes, sélection de dossier via Android SAF pour mémoire interne et microSD, dossiers Podcasts mémorisés, lecture sans pochettes. Dans les dossiers sélectionnés, les fichiers sont triés par date de modification décroissante.

## Installation GitHub
Remplacer les fichiers correspondants dans le dépôt (ne pas téléverser le dossier ClairAudio_v04 comme sous-dossier), conserver la structure, puis Actions > Compiler APK ClairAudio > Run workflow. Une nouvelle compilation et des tests réels sont indispensables.

## Limites
- Aucun téléchargement de podcast ou extraction YouTube.
- Sélection d'un seul dossier musical supplémentaire à la fois, plus un dossier Podcasts mémorisé.
- MediaStore peut ne pas indexer tous les fichiers de microSD ; l'accès SAF permet de parcourir un dossier explicitement choisi.
- Android Auto utilise toujours le catalogue MediaStore ; les fichiers uniquement accessibles via SAF n'y apparaissent pas encore.
- Pas de tests sur S20, Android Auto ou sur une carte microSD ; code non compilé ici.
