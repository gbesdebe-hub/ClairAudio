# ClairAudio v0.8 : reprise de lecture

Le service Media3 sauvegarde la file de lecture, l'identifiant du titre, la position en millisecondes, le mode aléatoire et la répétition dans SharedPreferences. Sauvegarde toutes les 5 secondes, aux transitions/pause et à l'arrêt normal du service. Au redémarrage du processus, la file est reconstruite à partir des URI content:// ; le titre est préparé à la dernière position mais ne se lance pas tout seul. Appuyer sur Lecture pour reprendre. La reprise est conçue aussi pour les podcasts et les fichiers SAF dont les autorisations persistent.

Limites : si un fichier est supprimé ou la carte SD retirée, la lecture peut échouer ; l'app n'a pas encore de mécanisme avancé de récupération. En cas de fermeture brutale, jusqu'à 5 secondes de progression peuvent être perdues. Cette version n'est pas compilée ni testée sur S20 ; tests GitHub Actions et téléphone requis. Les réglages de v0.7, l'icône et l'interface sont conservés.

Visual in this file was generated with Microsoft Copilot.
