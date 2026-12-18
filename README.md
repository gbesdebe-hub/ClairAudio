# ClairAudio v0.6 (code source, compilation GitHub requise)

- Correctif de navigation : historique explicite des dossiers SAF au lieu de `DocumentFile.parentFile` (souvent indisponible pour les arbres SAF), gestion des exceptions de navigation.
- Bouton **Affichage : liste / icônes**. Liste 1 colonne, grille 2 colonnes, sans pochettes, avec symboles dossier / note.
- Police 14sp (pas agrandie), interlignes, hauteur de cellule, troncature des longs titres et contraste explicite.
- Tri par titre, date d'ajout décroissante ou modification décroissante pour fichiers MediaStore. Fichiers SAF triés par modification décroissante.
- Icône musicale v0.5 conservée.

## Limites
Code non compilé ni testé sur appareil ici. Si une erreur survient dans GitHub Actions, transmettre les premières lignes `e:` de compilation. Pour les cartes SD, sélectionner un dossier avec le sélecteur Android. La navigation SAF reste synchrone et pourrait ralentir sur de très gros dossiers ; des tests réels sont nécessaires. Android Auto reste limité au catalogue MediaStore.

Visual in this file was generated with Microsoft Copilot.
