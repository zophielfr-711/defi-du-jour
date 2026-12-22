# Défi du jour

Petite appli Android : des missions de sport à la maison, et la salle le lundi, mercredi et vendredi.

- **Chaque jour**, à la première ouverture, tu choisis : **Salle** ou **Défis du jour**.
- **Salle** : tu choisis bras, tronc ou jambes, sans exercice imposé. Roulement des groupes qui continue d'une semaine à l'autre (tu ne repasses pas devant les autres groupes), jamais le même deux jours de suite. Entre 3 et 5 séances par semaine (−30 XP par séance manquante sous le minimum).
- **Défis du jour** : 2 missions adaptées à ta dernière séance (pas de jambes le lendemain d'une séance jambes, par exemple).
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
