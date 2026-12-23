# Gloom — portage Java

*Read this in [English](README.md).*

Portage en Java de **Gloom** (Black Magic Software, Amiga 1995), le premier clone de Doom sorti
sur Amiga. Le moteur est réécrit **depuis l'assembleur 68020 d'origine**
([earok/GloomAmiga](https://github.com/earok/GloomAmiga)) en Java ordinaire — pas d'émulateur, ni
mémoire ni registres 68k simulés, pas de réinterprétation : chaque routine garde les règles et
l'arithmétique de l'asm, et les sources `.s` restent la référence en cas de doute.

Le moteur d'origine est un rasteriseur logiciel qui « dessine » sa scène dans une **copperlist** :
un poke de registre couleur par pixel, que le copper Amiga rejoue à l'écran. Le portage jette ce
chemin d'affichage — il rend dans un framebuffer RGB classique — et garde ce qui compte :
l'arithmétique, les formats de données et les règles du jeu, prises dans l'assembleur plutôt que
redevinées.

![Écran titre](docs/img/ecran-titre.png)

Porté par **Guillaume Monet**.

---

## Le rendu

Le rasteriseur d'origine, porté, en 320 × 240 interne : la fidélité au pixel. Les données viennent
directement des disquettes de **Gloom Deluxe**, avec son panneau de statut et son arme à l'écran
(vue 320 × 224, panneau 320 × 16 dessous).

![Gloom Classic](docs/img/classic-2d.png)

> La vue 3D temps réel (jMonkeyEngine, éclairage dynamique, mouselook) est un projet séparé,
> **[gloom-rebirth](https://github.com/guillaumemonet/gloom-rebirth)**, qui compile la simulation de ce projet-ci telle quelle.

Le panneau, l'arme, les menus et les écrans d'histoire sont ceux du jeu, décodés depuis ses propres
données (anims Gloom, images IFF, fonte Amiga à 7 plans) et dessinés selon le code de Deluxe :
vie, vies, puissance de l'arme, jauge mega, messages qui défilent dans le panneau ; arme qui se
balance à la marche, flamme de tir propre à chaque arme.

| Tir (panneau + arme Deluxe) | Écran d'histoire |
|---|---|
| ![Tir](docs/img/classic-hud.png) | ![Écran d'histoire](docs/img/ecran-histoire.png) |

Deux variantes du rasteriseur sont portées : `gloom.s` (chunky, `focshft 6`, FOV large) et
`gloom2.s` (planaire/AGA, `focshft 7` + `castrots128`, projection « Deluxe » moins déformée).
Elles partagent le même rasteriseur : seules la focale et la table de rayons changent.

---

## Les choix du portage

### Un moteur natif, fidèle à l'asm

Le moteur (`gloom.engine`) est du Java ordinaire : des objets typés (`Obj`, `Zone`, `Door`,
`Blood`…), des listes et un framebuffer d'`int`. Rien n'émule le 68k : pas de tableau mémoire, pas
de registres, pas d'adresses. Le portage garde en revanche tout ce qui change ce qu'on voit :

- la **virgule fixe 16.16** des positions et des vecteurs, avec l'habitude de l'asm de n'écrire que
  le mot fort d'un long (`Fixed`, `Obj.xw()`…) : la partie fractionnaire reste là où l'original la
  laissait ;
- des **réserves d'objets qui recyclent leurs nœuds sans les effacer**, comme les listes Exec : un
  objet réutilisé garde ses anciens champs, et certains comportements en dépendent ;
- les **champs partagés** des structures d'origine (dans Gloom, `ob_nxvec` et `ob_lives` sont le
  même mot, tout comme `ob_nzvec` et `ob_infra`) restent un seul champ en Java ;
- les **textures et sprites lus dans leur fichier** : quand l'original lit au-delà d'une image, le
  portage lit les mêmes octets ;
- les **deux générateurs aléatoires**, et l'ordre exact dans lequel chaque routine y puise.

Le moteur a d'abord été porté ligne à ligne sur une mémoire 68k émulée, puis réécrit en natif. Les
deux moteurs ont tourné côte à côte sur des traces de référence (voir *Comment c'est vérifié*)
jusqu'à s'accorder sur chaque image ; l'ancien n'a été retiré qu'ensuite.

### Ce qui n'est PAS porté : la couche matérielle

Le copper, le blitter, la C2P, les registres audio Paula et les interruptions CIA n'ont pas
d'équivalent utile ici. À la place, une **couche hôte** mince : l'affichage de la bibliothèque
commune du studio ([amiga-port-kit](https://github.com/guillaumemonet/amiga-port-kit) : fenêtre OpenGL sur PC, vue OpenGL ES et
pad tactile sur Android) et son son (OpenAL sur PC, `AudioTrack` sur Android). Le moteur ne la connaît pas.

Le découplage est réel et mesurable : sur les ~6 200 lignes du portage, seul **un fichier**
dépend de LWJGL (`host/Main`, pour les touches), le pont vers le kit tient en deux fichiers
(`kit/gloom/kit/` : le fil du jeu et la conversion des images), et l'APK
Android compile les **mêmes sources** que le desktop, sans une ligne dupliquée. Une interface
suffit à isoler l'audio : `AudioBackend`, implémentée une seule fois par `KitAudio` sur le kit.

### L'audio refait à la manière de Paula

Le son passe par la Paula du kit (quatre voies, période PAL, gauche et droite comme sur l'Amiga),
la même sur PC et Android (`KitAudio`). Les échantillons sont au format Gloom
(`[période][longueur en mots][PCM 8 bits signé]`) et gardent les règles d'attribution de voie de
`playsfx` (une libre, sinon la première de priorité strictement plus basse, sinon rien). Le son
suit le jeu : chaque pas à 50 Hz donne sa part de son à la sortie.

La musique MED (MMD0 à MMD3) est jouée par le lecteur OctaMED du kit, qui suit le replayer 68000
d'origine de Gloom (`medplay`) instruction par instruction. L'original coupe la musique au début
de la partie ; le portage la garde, les effets ont donc leurs quatre voies à eux.

Les fichiers Crunch-Mania sont dépackés par le décodeur du kit (`kit-amiga`), vérifié octet pour
octet contre l'ancien décodeur du portage sur tous les fichiers du jeu.

### Android : ce que la mesure a appris

Le portage tourne sur téléphone (mesuré sur un Xiaomi : 60 images/s). Un constat non évident,
obtenu en instrumentant plutôt qu'en devinant :

- **La 2D tournait à moitié vitesse** parce que `lockCanvas()` rend un canvas *logiciel* :
  l'agrandissement du framebuffer 320 × 240 vers le plein écran se faisait au processeur.
  `Surface.lockHardwareCanvas()` a suffi (35 → 60 images/s). L'image passe désormais par la vue
  OpenGL ES du kit.

---

## Ce qui marche

- **Panneau HUD et arme à l'écran de Gloom Deluxe** : vue 320×224 et panneau 320×16 dessous
  (vie, vies, puissance de l'arme, jauge mega, messages qui défilent), arme avec balancement de marche
  et flamme de tir selon l'arme — lus dans `smallfont2.bin`/`gun.bin` de la disquette et dessinés
  selon le code de `gloom2` Deluxe.
- Les **niveaux s'enchaînent** : écran-titre, menu, écrans d'histoire, campagne complète pilotée
  par le script d'origine, points de contrôle et reprise (« CONTINUE FROM… »).
- **Déplacement et collision** suivant les règles de l'asm (glissement le long des murs, écrasement),
  tir des cinq armes avec leurs dégâts, cadences et sons.
- **IA par type** : marine, baldy, terra, ghoul, phantom, demon, lizard, troll — chacun a sa logique
  d'origine (charge, tir, esquive). Boss : le dragon (cercles + missiles à tête chercheuse) et la
  deathhead (aspiration d'âme, qui traîne le joueur vers elle).
- **Gore complet** : étincelles d'impact, 24 gouttes de sang *à chaque coup encaissé*, gibs avec
  gravité, décals persistants au sol, éclaboussure sur la vue quand une goutte frôle la caméra.
- Les monstres **bronchent** quand on les touche : sonnés et intouchables un court instant.
- **Powerups** : arme, thermo, invisibilité, invincibilité « hyper », balles rebondissantes, avec
  leurs timers, leurs messages et leurs avertissements d'expiration.
- **Géométrie dynamique** : portes, polygones en rotation, animations de textures, zones-trigger
  (embuscades, téléports, sortie).
- **Audio** : tous les effets, les voix d'ambiance des monstres, et la musique MED.
- **Affichage** (kit du studio) : rendus (net, lissé, scanlines, CRT), plein écran, manettes,
  cadence calée sur l'écran ; sur Android, un pad tactile habillé en Amiga 1200.
- **Android** : APK du moteur 2D, pad tactile, disquettes importées au premier lancement.

## Ce qui manque

- Le **mode 2 joueurs** (lien série modem) et le chat — hors périmètre, comme le reste de `ap.s`.
- Le **mini-jeu Defender** (`combatok`).
- Le fondu du volume de la musique entre les niveaux (`fadevol`).
- Les sons de coup sont fidèles, mais les **voix d'ambiance** de quelques monstres restent à vérifier
  en situation.
- `ob_infra` : vestige de l'original — le bonus « infrarouge » y donne en réalité les lunettes
  thermo, et la variable n'est lue nulle part. Reproduit tel quel.

---

## Lancer le jeu

### Depuis les sources

Les données du jeu sont lues **directement dans les deux disquettes originales de Gloom Deluxe**,
les copies de préservation SPS (`.ipf`, release 1330, ou le zip qui les contient), montées en
mémoire par amiga-port-kit — rien n'est extrait sur le disque. Les fichiers compactés Crunch-Mania sont
décompactés à la lecture. Les seuls fichiers embarqués sont les `incbin` de compilation de
`gloom.s` (tables et sprites intégrés, `src/gloom/data/incbin/`), qui font partie des sources.

```
Gloom/
├── adf/            ← Gloom Deluxe (1996)(Guildhall)[68020][1330].zip (les deux .ipf SPS)
└── gloom-java/     ← ce projet Gradle
```

La recherche et l'import des disquettes passent par la bibliothèque commune des portages
([amiga-port-kit](../../amiga-port-kit), `config_adf.json` à la racine du dépôt) : logo du studio
pendant la recherche, puis, si elles manquent, un écran pour importer sa propre copie. Rien n'est
téléchargé. Dossiers examinés : `-Dport.adf.dir=<dossier>`, `~/.amiga-ports/gloom/adf` (où vont les
imports), `./adf`, `../adf`, puis `-Dgloom.adf=<dossier>` et l'ancien `~/.gloom-java/adf`. Elles sont
reconnues par leur nom de volume (`gloomprog`, `gloomdata`) et vérifiées par sha256 ; les versions
crackées ne sont pas prises en charge. `./gradlew checkDisks` les trouve sans ouvrir de fenêtre.

Puis, depuis `gloom-java/` :

```bash
./gradlew run                        # partie complète (logo → menu titre → campagne)
./gradlew run2                       # variante gloom2.s (focshft 7 + castrots128)
./gradlew run -Dmap=map1_3 -Dtile=1  # un seul niveau (test/visite)
```

Options : `-Dw= -Dh= -Dmap= -Dtile= -Dengine=gloom2 -Dmedspeed= -Dgloom.adf=`, et `-Dgloom.sync=50`
pour une horloge 50 Hz stricte au lieu de suivre l'écran.
Mode développeur : `-Dgloom.assets=../GloomAmiga` lit un dossier (le dépôt GloomAmiga) au lieu des
disquettes.

**Prérequis** : JDK 21 (la toolchain Gradle est figée dessus, et `jpackage` en vient) ; le wrapper
Gradle (`./gradlew`) va chercher le bon Gradle. La bibliothèque commune du studio
[amiga-port-kit](https://github.com/guillaumemonet/amiga-port-kit) doit se trouver à côté des
portages (`ports/amiga-port-kit`) : elle est construite avec le jeu (`includeBuild`). Le kit
apporte les natives LWJGL de la plateforme où il est construit : construisez **sur la plateforme
cible**.

**Contrôles** — `W`/`S` ou `↑`/`↓` avancer/reculer, `A`/`D` pas de côté, `←`/`→` tourner, `Ctrl` /
`Espace` / `Entrée` ou le bouton gauche de la souris tirer et valider, `Échap` quitter. `F11` ou `Alt+Entrée` plein écran, `F12` rendu
suivant (pixels nets, lissé, scanlines, CRT). Les **manettes** marchent dès qu'elles sont branchées :
croix ou stick gauche pour avancer et tourner, A pour tirer, B tenu avec gauche/droite ou les
gâchettes hautes pour le pas de côté, Back/Select recule d'un cran (partie → menu → quitter).

Les **réglages d'affichage** (rendu, agrandissement, proportions, taille de fenêtre, plein écran,
écran, cadence, manettes) sont gardés dans `~/.amiga-ports/gloom/display.properties` ; F11 et F12 y
écrivent aussi. Au démarrage, la carte graphique utilisée est affichée dans la console.

### Android

L'APK contient le moteur 2D (la 3D a son propre APK dans `gloom-rebirth`). Le pad tactile est celui
du kit du studio, habillé en **Amiga 1200** autour de l'image (autres thèmes : **Workbench 1.3**,
**CD32**, **Copper néon**, ou boutons **transparents** sur une image plein écran). **Pouce gauche** :
croix ou stick flottant (bascule en haut à gauche) pour avancer, reculer et tourner. **Pouce
droit** : **FIRE** (valide aussi menus et écrans d'histoire) et les deux pas de côté **< STRAFE** et
**STRAFE >**. **MENU** : recule d'un cran (partie → menu → quitter), comme la touche retour. Le
bouton **OPTIONS** ouvre l'écran des options pendant la partie (rendu, thème, taille, opacité,
vibration…), qui attend ; **Retour** le referme. Une manette marche comme sur PC et cache le pad
tactile.

Android 14 minimum. Au premier lancement, le lanceur du studio propose d'importer les disquettes
(sélecteur de fichiers Android) ; l'appli n'a pas besoin du réseau.

---

## Comment c'est vérifié

Il n'y a pas de tests unitaires au sens habituel : la référence n'est pas une spécification, c'est
un fichier assembleur. Le garde-fou, ce sont des **traces de référence** (`traces/`) : chaque niveau
de la campagne est joué 1 200 images avec des commandes aléatoires reproductibles, et à chaque image
on calcule l'empreinte du framebuffer, des objets, du sang, des gibs, des zones et de l'état du
joueur. Les traces ont été enregistrées avec le portage ligne à ligne ; le moteur natif doit les
reproduire exactement.

```bash
./gradlew trace -Dtrace.check=traces                                          # 21 niveaux × 1200 images
./gradlew trace -Dengine=gloom2 -Dtrace.check=traces/gloom2 -Dtrace.ticks=600  # variante gloom2.s
./gradlew trace -Dtrace.check=traces -Dtrace.only=map1_3 -Dtrace.dump=true      # vide l'image divergente
```

Chacune affiche `TOUT OK`, ou la première image qui diverge avec la partie en cause. Avant le
retrait de l'ancien moteur, les deux se sont aussi accordés sur 6 000 images par niveau avec deux
autres graines ; ces parties passaient par tous les monstres, les deux boss, l'aspiration d'âme, les
portes, les polygones en rotation, les powerups, la mort et la sortie de niveau. `./gradlew medTest`
rend le lecteur MED dans `med1.wav`.

---

## Structure

| dossier | contenu |
|---|---|
| `src/gloom/engine/` | le moteur : `World`, `Actors`, `Players`, `Collision`, `Renderer`, `Sound`… |
| `src/gloom/res/` | les formats de fichiers du jeu : maps, anims, images IFF, tables |
| `src/gloom/` | lecture des données (`Assets`) et audio (`KitAudio`) |
| `src/gloom/host/` | couche hôte : point d'entrée et audio (LWJGL), HUD, menus, séquenceur |
| `kit/gloom/kit/` | le pont vers l'affichage du kit : fil du jeu, conversion des images, pad → commandes |
| `src/gloom/tools/` | l'outil de traces de référence et le test MED |
| `traces/` | les traces de référence |
| `android/` | module Android (compile `../src` et `../kit` tels quels) |
| `src/gloom/boot/` | branchement sur le moteur des disquettes trouvées par amiga-port-kit (`DiskSet` → `Assets`) |
| `src/gloom/data/incbin/` | les `incbin` de compilation de `gloom.s` (tables, sprites intégrés) |

---

## Distribution

```bash
./gradlew releaseZip         # zip de release Windows → build/release/Gloom-<version>-windows-x64.zip
./gradlew jpackage           # app native autonome → build/jpackage/Gloom/Gloom.exe (JRE embarqué)
./gradlew jpackageInstaller  # installeur natif : .msi (WiX requis), .dmg, .deb
./gradlew -p android assembleRelease   # APK Android
```

Le paquet contient l'exécutable, le JRE et les jars — **pas les données** (voir ci-dessous). Au
premier lancement, le lanceur du studio trouve les disquettes (`<appli>/adf`,
`~/.amiga-ports/gloom/adf`…) ou propose de les importer.

Les binaires prêts à l'emploi sont dans les
[releases](https://github.com/guillaumemonet/gloom-java/releases).

---

## Mentions légales et données du jeu

### Implémentation indépendante du moteur

Ce projet est une réimplémentation indépendante du moteur de *Gloom*, conçue pour reproduire le comportement du jeu d'origine sur les plateformes modernes.

Le moteur a été développé à partir du code source d'origine (`.s`/`.bb2`), placé dans le domaine public ([earok/GloomAmiga](https://github.com/earok/GloomAmiga)), par analyse technique et tests de compatibilité. Ce code source n'est pas inclus dans ce dépôt.

### Fichiers du jeu d'origine

Ce projet nécessite des fichiers du jeu d'origine, comme les images de disquettes Amiga (ADF), pour fonctionner.

**Les fichiers du jeu d'origine ne sont pas inclus dans ce projet.**

Chaque utilisateur doit se procurer et fournir ses propres fichiers de jeu auprès d'une source légalement autorisée. Avant de télécharger ou d'utiliser ce moteur, l'utilisateur doit confirmer qu'il possède une copie du jeu d'origine obtenue légalement.

Le jeu lit les deux disquettes originales de **Gloom Deluxe** (copies IPF SPS) fournies par l'utilisateur ; il ne télécharge rien. Ni le dépôt, ni le paquet PC, ni l'APK ne contiennent les données du jeu ; seuls les `incbin` de compilation de `gloom.s` (tables, sprites intégrés), qui font partie des sources, sont versionnés.

Eloane Studio n'héberge, ne distribue ni ne fournit de copies non autorisées de données de jeu protégées par le droit d'auteur.

### Droits d'auteur et marques

Les noms, marques, graphismes, musiques et autres éléments propriétaires de *Gloom* restent la propriété de leurs titulaires respectifs (Black Magic Software).

Ce projet est une implémentation indépendante et non officielle ; il n'est ni affilié, ni approuvé, ni soutenu par les développeurs ou les éditeurs du jeu d'origine.

### Préservation

Ce projet a pour but de préserver le comportement technique et l'expérience de jeu des jeux vidéo classiques, tout en les rendant accessibles sur les systèmes modernes.

Le moteur est fourni à des fins de compatibilité, de préservation et d'éducation.

### Crédits

Moteur d'origine : **Black Magic Software** (1995). Portage Java : **Guillaume Monet**.

Le portage a été mené avec l'assistance d'une IA (Claude, Anthropic) : écriture du code de traduction, harnais de vérification et instrumentation. Les choix d'architecture, la validation contre l'assembleur d'origine et le résultat restent ceux de l'auteur.
