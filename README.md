<div align="center">

# 🎰 La Papeterie — Casino

**Des jetons de casino et une caisse de change : les euros de La Papeterie - Économie deviennent la seule mise acceptée par MineVegas Casino.**

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A)
![Forge](https://img.shields.io/badge/Forge-47.x-E04E14)
![Java](https://img.shields.io/badge/Java-17-007396)
![Version](https://img.shields.io/badge/version-1.0.0-6C5CE7)
![Licence](https://img.shields.io/badge/licence-All%20Rights%20Reserved-lightgrey)

</div>

---

## Sommaire

- [Fonctionnalités](#-fonctionnalités)
- [Installation](#-installation)
- [Utiliser la caisse](#-utiliser-la-caisse)
- [Jetons](#-jetons)
- [Données et compatibilité](#-données-et-compatibilité)
- [Compiler depuis les sources](#-compiler-depuis-les-sources)
- [La suite La Papeterie](#-mods-de-la-suite--la-papeterie-)

## ✨ Fonctionnalités

- Huit jetons de casino, de **1 €** à **1000 €**, avec leur valeur affichée dans l’infobulle.
- **Caisse du casino** : un bloc qui échange l’argent contre des jetons, et inversement.
- Achat de jetons **en liquide** ou **par carte bancaire avec code**.
- Revente de tous ses jetons, versés **sur le compte bancaire** ou rendus **en liquide**.
- MineVegas Casino n’accepte plus que les jetons comme mise : minerais, lingots, diamants et émeraudes sont refusés.
- Les gains des machines sont payés en jetons.

## 📦 Installation

1. Préparez **Minecraft 1.20.1 avec Forge 47.x**.
2. Téléchargez [`lapapeterie_casino-1.0.0.jar`](../../releases/latest) depuis les [Releases](../../releases).
3. Placez le JAR dans `mods/` sur le serveur **et** les clients.
4. Installez aussi [MineVegas Casino](https://modrinth.com/mod/minevegas-casino) 1.1.x et [La Papeterie - Économie](https://github.com/Yahiito/LaPapeterie-Economie).

## 🎮 Utiliser la caisse

1. Fabriquez la caisse : `or / redstone / or`, `planche / coffre / planche`, `planche ×3`.
2. Posez-la et faites un clic droit dessus : le solde du compte, le liquide et la valeur des jetons portés s’affichent.
3. Choisissez un jeton et une quantité (jusqu’à 576), puis **Payer en liquide** ou saisissez votre code et **Payer par carte**.
4. Pour récupérer votre argent, **Revendre → compte** ou **Revendre → liquide** convertit tous les jetons de l’inventaire.

## 🪙 Jetons

| Jeton | Valeur |
|---|---:|
| Blanc | 1 € |
| Rouge | 5 € |
| Bleu | 10 € |
| Vert | 25 € |
| Orange | 50 € |
| Noir | 100 € |
| Violet | 500 € |
| Or | 1000 € |

## 💾 Données et compatibilité

- Le mod ne modifie pas le jar de MineVegas : un mixin remplace la règle de mise de `CasinoBets`.
- L’Économie est appelée par réflexion : sans elle, les jetons existent mais la caisse refuse les échanges.
- Sans MineVegas, les jetons restent de simples objets.
- Les paiements et reventes apparaissent dans l’historique bancaire (« Casino : … »).

## 🛠️ Compiler depuis les sources

Prérequis : **JDK 17**.

```bash
# Windows
./gradlew.bat build

# Linux / macOS
./gradlew build
```

Le JAR est généré dans `build/libs/`.

## 🧩 Mods de la suite « La Papeterie »

La Papeterie est une suite de mods développée par **Bready**, en collaboration avec **Yahiito**. Les projets restent indépendants : leurs dépendances sont indiquées dans chaque dépôt.

| Mod | Auteur | Description |
|---|---|---|
| [Économie](https://github.com/Yahiito/LaPapeterie-Economie) | Yahiito | Euros, comptes bancaires, cartes bancaires et distributeurs. |
| [Véhicules](https://github.com/Yahiito/LaPapeterie-Vehicules) | Yahiito | Addon Immersive Vehicles : stations-service, radars, amendes et cartes grises. |
| [NoCraft](https://github.com/Yahiito/LaPapeterie-NoCraft) | Yahiito | Désactivation des recettes de craft en jeu, par recette ou par mod. |
| [EssentialsX](https://github.com/Yahiito/LaPapeterie-EssentialsX) | Yahiito | Commandes essentielles (téléportation, admin, chat, modération) avec rôles et permissions. |
| [ArchitectureCraft](https://github.com/Bready214/LaPapeterie-ArchitectureCraft) | Bready | Formes et éléments de construction architecturale. |
| [Casino](https://github.com/Bready214/LaPapeterie-Casino) | Bready | Jetons de casino et caisse de change pour MineVegas Casino. |
| [CinemaTV](https://github.com/Bready214/LaPapeterie-CinemaTV) | Bready | Écrans, médias et équipements de cinéma. |
| [ColonyLife](https://github.com/Bready214/LaPapeterie-ColonyLife) | Bready | Des citoyens MineColonies avec mémoire et interactions. |
| [Electricity Age](https://github.com/Bready214/LaPapeterie-Electricity) | Bready | Réseaux et machines électriques pour Create. |
| [FlenixRoads](https://github.com/Bready214/LaPapeterie-FlenixRoads) | Bready | Routes et marquages routiers. |
| [Malisis’ Doors](https://github.com/Bready214/LaPapeterie-MalisisDoors) | Bready | Portage 1.20.1 de portes et mécanismes animés. |
| [MinePhone](https://github.com/Bready214/LaPapeterie-MinePhone) | Bready | Téléphone, applications et services en jeu. |
| [PersoManager](https://github.com/Bready214/LaPapeterie-PersoManager) | Bready | Création et personnalisation du personnage. |
| [EarthHudFix](https://github.com/Bready214/LaPapeterie-EarthHudFix) | Bready | Correctif client des lignes de debug d’Earth Platform. |

## 📄 Licence

Tous droits réservés.
