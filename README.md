# ClairAudio - prototype Android (0.1)

Lecteur local **sans affichage ni extraction de pochettes**. Prototype indépendant, non affilié à Pulsar.

## Déjà implémenté
- Bibliothèque musicale MediaStore (mémoire interne et microSD indexées par Android), titres/artistes, lecture locale via Media3 ExoPlayer.
- Lecture/pause, précédent/suivant, rescan manuel, permission audio Android 9+.
- Classement par dossier avec fichiers les plus récemment modifiés en tête, option date d’ajout, podcasts inclus même si IS_MUSIC=0.
- Réception de liens partagés via ACTION_SEND, sans extraction YouTube.
- Service MediaLibraryService/MediaLibrarySession pour découverte par Android Auto, liste plate de titres.
- Aucun accès réseau, aucune publicité, aucune récupération de pochettes.

## NON implémenté dans ce prototype
- Navigation artistes/albums/genres, playlists intelligentes et personnalisées, favoris.
- Égaliseur 5 bandes, presets, bass boost, balance, ReplayGain, crossfade, vitesse.
- Édition tags, paroles LRC, Chromecast, Last.fm, widget, minuterie, thèmes, recherche.
- Sauvegarde persistante de la file, reprise après redémarrage, gestion avancée des erreurs.
- Tests réels Android Auto, Bluetooth, appels, notifications et interruptions audio.

## Compiler
Ouvrir le dossier dans Android Studio (JDK 17), laisser Gradle télécharger les dépendances, puis Build > Build APK(s). Android SDK 35 nécessaire. Pas de wrapper Gradle inclus. Le code est livré non compilé et non testé sur appareil. Certaines API Media3 peuvent nécessiter des ajustements à la compilation.

## Limitations importantes microSD et dates
Le prototype lit les fichiers de la microSD déjà indexés par MediaStore. Une sélection explicite de dossiers via Storage Access Framework sera nécessaire pour les fichiers non indexés. La date de création du système de fichiers n’est pas systématiquement disponible : le tri proposé utilise DATE_MODIFIED ou DATE_ADDED (date d’ajout à l’index Android), pas une date de création garantie. La lecture ne reprend pas encore automatiquement après débranchement. Le tri par dossiers n’est pas encore reproduit dans Android Auto.

## Partage YouTube
Le lien peut être reçu depuis la feuille de partage Android. Aucune extraction MP3 YouTube n’est implémentée. Les fichiers audio directement téléchargés de sources autorisées peuvent être copiés sur microSD puis lus.

## Android Auto
Activer les options développeur Android Auto et l'option sources inconnues si nécessaire pour tester une application installée hors Play Store. L'affichage sur écran de voiture est piloté par Android Auto : le service ne fournit aucune pochette, mais le système peut afficher son propre visuel générique.

## Architecture cible
Pour une version stable : tests instrumentés sur Android 13-16, test Desktop Head Unit, indexation incrémentale, base Room pour playlists, reprise de lecture persistante, et contrôle de performance sur grandes bibliothèques.

## Dossier de destination podcasts
Le bouton « Dossier podcasts : choisir / modifier » ouvre le sélecteur Android de dossiers (SAF). L’URI et son autorisation persistante sont conservées après redémarrage et ne changent que sur demande. Le dossier choisi doit être sur la microSD pour répondre au besoin. Ce prototype ne télécharge pas encore les podcasts et n’écrit pas encore les fichiers dans ce dossier ; le choix persistant prépare cette fonction. Le lecteur continue à afficher les fichiers audio déjà indexés par MediaStore.
