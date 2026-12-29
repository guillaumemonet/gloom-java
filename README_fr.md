# Gloom, en Java

*[English version](README.md)*

Le jeu Amiga **Gloom** (Black Magic Software, Guildhall Leisure Services, 1995), dans son édition **Gloom Deluxe**
(1996), en Java, pour **PC et Android**, lancé **à partir des fichiers du jeu d'origine**. Le dépôt ne contient
aucune donnée du jeu. C'est un portage de fan, non officiel et sans but lucratif.

Le moteur est réécrit **à partir de l'assembleur 68020 d'origine**, dont le code source a été placé dans le domaine
public (voir [Origine des sources](#origine-des-sources)), en Java ordinaire : ni émulateur, ni mémoire ou registres
68k simulés. Chaque routine garde l'arithmétique et les règles de l'assembleur, et l'image est dessinée par le
rasteriseur logiciel d'origine en 320 × 240. Toute la campagne se joue, avec sa musique et ses sons. L'image est
affichée par la fenêtre d'[amiga-port-kit](https://github.com/guillaumemonet/amiga-port-kit) (LWJGL), qui lit aussi
le clavier, les manettes et le pad tactile.

Une vue 3D temps réel du même jeu, avec lumières dynamiques et ombres, est un projet à part :
**[gloom-rebirth](https://github.com/guillaumemonet/gloom-rebirth)**. Il compile tel quel le moteur de ce portage.

## Captures d'écran

| | |
|:---:|:---:|
| ![Écran titre](docs/screenshots/ecran-titre.png) | ![Écran d'histoire](docs/screenshots/ecran-histoire.png) |
| L'écran titre | Un écran d'histoire entre deux niveaux |
| ![En jeu](docs/screenshots/classic-2d.png) | ![Android](docs/screenshots/android.png) |
| En jeu, avec le panneau de Gloom Deluxe | Android : la manette tactile Amiga 1200 |

*Ces images sont tirées de ce portage en fonctionnement. Le nom, le titre, les graphismes et tous les éléments
d'origine de Gloom restent la propriété de leurs auteurs et ayants droit respectifs.*

## Jouer

Téléchargez la dernière version depuis la page [Releases](../../releases/latest) :

- **PC (Windows)** : `Gloom-<version>-windows-x64.zip`, à décompresser, puis lancer **`Gloom\Gloom.exe`**. Java est
  inclus, il n'y a rien à installer.
- **Android** (14 ou plus récent) : `Gloom-<version>-android.apk`, à ouvrir sur le téléphone en autorisant
  l'installation depuis cette source.

## Les données du jeu

Le portage a besoin des fichiers de la **version d'origine** du jeu, que vous devez posséder. Il est développé et
testé sur les images **IPF** des disquettes d'origine non modifiées (le format de préservation de la Software
Preservation Society) ; des images ADF tirées des mêmes disquettes d'origine conviennent aussi. Les versions
modifiées ou crackées ne sont pas prises en charge.

Les images de référence sont les images de préservation SPS ci-dessous, identifiées par leur numéro officiel au
catalogue SPS :

| Disquette | Numéro SPS | Fichier IPF | Édition |
|---|---|---|---|
| Disquette programme (volume `gloomprog`) | SPS 1330 | `GloomDeluxe_PROGRAMDISK.ipf` | 1996, Guildhall Leisure Services, Gloom Deluxe |
| Disquette de données (volume `gloomdata`) | SPS 1330 | `GloomDeluxe_DATADISK.ipf` | 1996, Guildhall Leisure Services, Gloom Deluxe |

Les images peuvent aussi être fournies en `.adf`, `.adz` ou `.zip` (le zip des deux images SPS convient tel quel) :
les disquettes sont reconnues à leur contenu (voir `config_adf.json`), quel que soit leur nom.

Au premier lancement, le logo d'Eloane Studio s'affiche pendant leur recherche. S'ils manquent, le programme propose
de les **importer** depuis l'ordinateur ou le téléphone (**Importer des fichiers…**, ou en les déposant sur la
fenêtre) ; vous pouvez aussi les copier dans le dossier de données (`~/.amiga-ports/gloom/adf` sur PC, le dossier
propre à l'application sur Android). **Ouvrir le dossier**, **Réessayer** et **Quitter** sont aussi proposés. Le
portage ne télécharge jamais le jeu.

Rien n'est extrait sur le disque : les disquettes sont lues en mémoire, et les fichiers compactés en Crunch-Mania
sont décompactés à la lecture. Niveaux, graphismes, textes, musique et sons en viennent tous. Les seules données du
dépôt sont les tables et sprites intégrés que `gloom.s` inclut à l'assemblage (`src/gloom/data/incbin/`), qui font
partie du code source publié.

## Construire et lancer

```
./gradlew run                        jouer ; disquettes dans ../adf, ~/.amiga-ports/gloom/adf ou -Dport.adf.dir=<dossier>
./gradlew run2                       la variante gloom2.s du rasteriseur (projection « Deluxe », moins déformée)
./gradlew run -Dmap=map1_3 -Dtile=1  aller directement à un niveau
./gradlew releaseZip                 la version Windows, avec son propre Java, dans build/release
./gradlew -p android assembleRelease la version Android (SDK Android)
```

Autres options : `-Dw= -Dh=` (taille de l'image), `-Dengine=gloom2`, et `-Dgloom.sync=50` pour une horloge stricte à
50 Hz au lieu de suivre l'écran.

Java 21 (JDK) ; le wrapper Gradle est fourni. L'écran de démarrage, la lecture des disquettes, l'import, la fenêtre,
les rendus, les manettes, le pad tactile et le son viennent d'[amiga-port-kit](https://github.com/guillaumemonet/amiga-port-kit),
construit avec le jeu et qui doit se trouver deux dossiers plus haut, comme dans le dossier de travail du studio :

```bash
git clone https://github.com/guillaumemonet/amiga-port-kit.git ports/amiga-port-kit
git clone https://github.com/guillaumemonet/gloom-java.git ports/gloom-java/gloom-java
cd ports/gloom-java/gloom-java
./gradlew run          # Windows : gradlew.bat run
```

## Manuel

### Commandes

| Touche | Effet |
|---|---|
| W, S ou haut, bas | avancer, reculer |
| gauche, droite | tourner |
| A, D | pas de côté |
| Ctrl, Espace, Entrée ou bouton gauche de la souris | tirer ; valider dans les menus et les écrans d'histoire |
| Échap | quitter |
| F11 ou Alt+Entrée | plein écran |
| F12 | rendu suivant : pixels nets, lissé, lignes de balayage, écran cathodique |

Les manettes marchent dès qu'elles sont branchées : croix ou stick gauche pour avancer et tourner, A pour tirer, B
tenu avec gauche ou droite (ou les gâchettes hautes) pour les pas de côté, Back/Select pour revenir en arrière.

Sur Android, le jeu se joue en paysage sur un pad tactile habillé en Amiga 1200 autour de l'image (autres thèmes :
Workbench 1.3, CD32, néon Copper, transparent). Pouce gauche : croix ou stick flottant pour avancer et tourner.
Pouce droit : FIRE, qui valide aussi les menus, et les deux boutons de pas de côté. MENU revient en arrière, comme
le bouton Retour. OPTIONS ouvre les options pendant la partie, qui attend : rendu, thème, taille, opacité et
vibration. Une manette marche comme sur PC et masque le pad tactile.

### À deux

Sur l'Amiga, deux joueurs reliaient leurs machines par un câble série. Ici, le câble est le réseau local
(Wi-Fi de la maison ou Ethernet), sur PC et Android, et les deux sortes de parties sont là : **TWO PLAYER
GAME** (ensemble à travers les niveaux, vies mises en commun entre les niveaux) et **TWO PLAYER COMBAT** (un
duel sur les cartes de combat : séries vaisseau, tombeau gothique ou enfer, de 2 à 9 vies).

Un joueur choisit **HOST GAME - PLAYER 1** et attend ; l'autre choisit **JOIN GAME - PLAYER 2** et le trouve
tout seul. Le joueur 1 choisit alors la partie (et le niveau d'où reprendre, ou la série et les vies du
combat) ; chacun voit la partie par ses propres yeux. Les deux machines doivent avoir la même version du jeu.
La première fois, Windows peut demander sur la machine du joueur 1 s'il laisse Gloom utiliser le réseau :
répondre oui pour les réseaux privés. La liaison n'est pas chiffrée : jouer sur un réseau de confiance.
Select (ou Retour sur Android) quitte la partie pour les deux joueurs.

### Affichage

L'écran **Options** du lanceur (cliquer sur « Options » ou appuyer sur O pendant le logo) choisit fenêtre ou plein
écran, l'écran et sa résolution, la taille de la fenêtre, le rendu, la mise à l'échelle, les proportions et la
cadence. Les choix sont gardés dans `~/.amiga-ports/gloom/display.properties` ; F11 et F12 y écrivent aussi.

Le jeu tourne à 50 pas par seconde, comme sur un Amiga PAL, et suit l'écran : sur un écran à 60 Hz, 5 pas toutes
les 6 images, toujours aux mêmes endroits.

## Organisation du code

| Paquet | Contenu |
|---|---|
| `gloom.engine` | le moteur : monde, objets, monstres, joueurs, collisions, rasteriseur, bruitages |
| `gloom.res` | les formats de fichiers du jeu : cartes, animations, images IFF, tables |
| `gloom` | lecture des fichiers du jeu (`Assets`) et sortie du son (`KitAudio`) |
| `gloom.boot` | branchement des disquettes trouvées par amiga-port-kit sur le moteur |
| `gloom.host` | le déroulement du jeu : menus, écrans d'histoire, panneau, arme, démarrage sur PC |
| `gloom.kit` (`kit/`) | le pont vers l'affichage du kit : fil du jeu, image, pad → commandes |
| `gloom.android` (`android/`) | l'activité Android |

Le moteur est du Java ordinaire : objets typés (`Obj`, `Zone`, `Door`, `Blood`…), listes et une image en `int`. Ce
qui change ce que l'on voit est conservé : la virgule fixe 16.16, avec l'habitude de l'assembleur de n'écrire que le
mot haut d'un long ; les réserves d'objets qui réutilisent leurs nœuds sans les effacer, comme les listes d'Exec ;
les champs partagés des structures d'origine ; les textures et sprites lus dans leur fichier, même au-delà de la fin
d'une image ; et les deux générateurs aléatoires, tirés dans le même ordre.

La couche matérielle n'est pas portée : la copper list (l'original dessine sa scène par une écriture de registre de
couleur par pixel), le blitter, la conversion chunky vers planar, les registres de Paula et les interruptions des
CIA. Le son passe par le Paula du kit (quatre voix, périodes PAL), avec les règles de `playsfx` pour choisir une
voix ; la musique MED est jouée par le lecteur OctaMED du kit, qui suit le lecteur de Gloom. L'APK Android compile
les mêmes sources que la version PC.

Deux variantes du rasteriseur sont portées : `gloom.s` (`focshft 6`, champ de vision large) et `gloom2.s`
(`focshft 7` avec `castrots128`, la projection « Deluxe », moins déformée). Elles ne diffèrent que par la focale et
la table des rayons.

## Fidélité

Le moteur a d'abord été porté ligne à ligne sur une mémoire 68k émulée, puis réécrit en natif. Les deux moteurs ont
tourné côte à côte sur des **traces de référence** : chaque niveau de la campagne est joué pendant 1 200 pas avec
des commandes aléatoires reproductibles, et l'image, les objets, le sang, les débris, les zones et le joueur sont
comparés à chaque pas. Le moteur natif les reproduit exactement, sur les 21 niveaux et dans les deux variantes du
rasteriseur. Avant le retrait du moteur émulé, les deux s'accordaient aussi sur 6 000 pas par niveau avec deux
autres séries de commandes ; ces parties passaient par tous les monstres, les deux boss, l'aspiration d'âme, les
portes, les murs tournants, les bonus, la mort et la sortie.

Les traces et leurs outils sont rangés avec les outils de développement, hors de ce dépôt.

## Différences connues

- à deux, on joue par le réseau local au lieu du câble série (pas d'appel par modem, pas de messagerie), et l'écran partagé à deux sur une seule machine n'est pas repris ;
- le mini-jeu Defender (`combatok`) n'est pas porté ;
- la musique ne s'estompe pas entre deux niveaux (`fadevol`) ;
- l'original coupe la musique au début d'une partie ; le portage la garde, et les bruitages ont leurs propres
  quatre voix ;
- les voix d'ambiance de quelques monstres restent à vérifier en jeu ;
- comme dans l'original, le bonus « infrarouge » donne les lunettes thermiques, et la variable qu'il règle n'est
  jamais lue.

## Origine des sources

Le code source de *Gloom* (assembleur 68020 et Blitz Basic 2, écrit par Mark Sibly chez Black Magic Software) a été
publié en **mai 2017** dans le dépôt [earok/GloomAmiga](https://github.com/earok/GloomAmiga) sur GitHub, et sur
Aminet (`game/shoot/Gloom_src`). Sa licence place « les fichiers `.s` et `.bb2` inclus (le code source) » dans le
domaine public (le texte de l'Unlicense) et précise qu'elle « ne couvre aucun autre élément » : graphismes, sons et
cartes en sont exclus.

C'est cet arbre qui a servi de référence ; le portage suit `gloom.s` et `gloom2.s` et les fichiers qu'ils incluent.
Le code source d'origine n'est pas inclus dans ce dépôt, à part les tables et sprites que `gloom.s` inclut à
l'assemblage.

Là où les sources publiées et le jeu vendu ne concordent pas, le portage suit le jeu vendu, qu'il lit sur la
disquette du joueur.

## Mentions légales et données du jeu

### Implémentation indépendante du moteur

Ce projet est une réimplémentation indépendante du moteur de *Gloom*, conçue pour reproduire le comportement du jeu
d'origine sur les plateformes modernes.

Le moteur a été écrit à partir du code source d'origine placé dans le domaine public (voir
[Origine des sources](#origine-des-sources)). Il n'inclut ni ne redistribue les exécutables du jeu d'origine, ni
aucun émulateur.

### Ayants droit

Une recherche des titulaires des droits a été menée en décembre 2026, à partir de sources publiques seulement (ce
n'est pas un avis juridique) :

- *Gloom* a été développé par **Black Magic Software** (Auckland, Nouvelle-Zélande) : Mark Sibly (programmation),
  Kurt et Hans Butler (graphismes), Kev Stannard (musique). Il a été édité en 1995 par **Guildhall Leisure
  Services**, et *Gloom Deluxe* en 1996. Les termes du contrat d'édition ne sont pas publics.
- Le code source a été placé dans le domaine public en 2017 ; aucune déclaration écrite de Mark Sibly sur cette
  publication n'a été trouvée. Mark Sibly est décédé en décembre 2024.
- Les graphismes, la musique, les cartes et le nom Gloom ne sont pas couverts par cette publication. Ils
  appartiennent très probablement aux membres de Black Magic ou à leurs ayants droit, avec peut-être une part pour
  l'éditeur ; aucune trace d'une cession ultérieure des droits n'a été trouvée.

Si vous détenez les droits, ou savez qui les détient, ouvrez une *issue* ou contactez l'auteur : nous demanderons
volontiers votre autorisation, vous créditerons comme vous le souhaitez, ou retirerons le projet à votre demande.
D'ici là, toute demande de retrait sera suivie sans discussion.

### Fichiers du jeu d'origine

Ce projet nécessite des fichiers du jeu d'origine pour fonctionner.

**Les fichiers du jeu d'origine ne sont pas inclus dans ce projet.**

Chaque utilisateur doit se procurer et fournir ses propres fichiers de jeu auprès d'une source légalement
autorisée. Avant de télécharger ou d'utiliser ce moteur, l'utilisateur doit confirmer qu'il possède une copie du jeu
d'origine obtenue légalement.

Le portage est développé et testé uniquement sur des images de préservation de la version d'origine non modifiée
(images IPF de la Software Preservation Society, avec leur numéro SPS officiel). Il ne repose sur aucune version
crackée ou modifiée du jeu, et ne les prend pas en charge.

Ni le dépôt, ni le paquet PC, ni l'APK ne contiennent de données du jeu, et le portage ne les télécharge jamais.

Eloane Studio n'héberge, ne distribue ni ne fournit de copies non autorisées de données de jeu protégées par le
droit d'auteur.

### Captures d'écran

Les captures d'écran de ce README sont tirées de ce portage en fonctionnement, seulement pour illustrer le projet.
Le nom, le titre, les graphismes et tous les éléments d'origine du jeu qui y figurent restent la propriété de leurs
auteurs et ayants droit respectifs.

### Droits d'auteur et marques

Les noms, marques, graphismes, musiques, niveaux et autres éléments propriétaires de *Gloom* restent la propriété de
leurs titulaires respectifs.

Ce projet est une implémentation indépendante et non officielle ; il n'est ni affilié, ni approuvé, ni soutenu par
les développeurs ou les éditeurs du jeu d'origine.

Ce projet est strictement non commercial. Si un ayant droit souhaite son retrait, il suffit d'ouvrir une *issue* ou
de contacter l'auteur.

### Licence

Le code de ce dépôt est sous [licence MIT](LICENSE). Elle ne couvre ni les données du jeu, que ce dépôt ne contient
pas, ni le nom et le logo d'Eloane Studio : voir
[branding/LICENSE.md](https://github.com/guillaumemonet/amiga-port-kit/blob/main/branding/LICENSE.md) dans
amiga-port-kit.

### Préservation

Ce projet a pour but de préserver le comportement technique et l'expérience de jeu des jeux vidéo classiques, tout
en les rendant accessibles sur les systèmes modernes.

Le moteur est fourni à des fins de compatibilité, de préservation et d'éducation.

## Crédits

Jeu d'origine : **Black Magic Software** (Mark Sibly, Kurt et Hans Butler, Kev Stannard), édité par **Guildhall
Leisure Services** (1995). Version Java : **[Guillaume Monet](https://github.com/guillaumemonet)**,
[Eloane Studio](https://studio.eloane.fr/). Écran de démarrage, lecture des disquettes, affichage et son :
[amiga-port-kit](https://github.com/guillaumemonet/amiga-port-kit).
