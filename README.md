# Défi du jour

Petite appli Android : des missions de sport à la maison, et la salle le lundi, mercredi et vendredi.

- **Choix en haut de l'écran** : mode Salle ou mode Défis du jour.
- **Salle** (à partir du 21 décembre 2026) : tu choisis bras, tronc ou jambes, sans exercice imposé. Jamais deux fois le même groupe dans la semaine.
- **Autres jours** : 2 missions qui complètent la salle (pas le groupe fait la veille à la salle).
- XP, niveaux, séries, rappels.
- Tout reste sur le téléphone. Le seul accès internet sert à vérifier les mises à jour.

## Installer

Télécharge `DefiDuJour.apk` dans les [Releases](https://github.com/zophielfr-711/defi-du-jour/releases/latest).
Ensuite l'appli affiche « Nouvelle version disponible » quand il y en a une.

## Publier une nouvelle version

Le numéro augmente de 1 à chaque fois :

```bash
./build.sh 3
git tag v3 && git push origin main v3
gh release create v3 build/DefiDuJour.apk --title "Version 3" --notes "Ce qui change"
```

La clé de signature est dans `~/.android/` (`defi-du-jour.jks` et `.pass`). Garde-en une copie :
sans elle, plus de mise à jour possible sans désinstaller. Elle ne va jamais dans le dépôt.
