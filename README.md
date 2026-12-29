# Gloom, in Java

*[Version française](README_fr.md)*

The Amiga game **Gloom** (Black Magic Software, Guildhall Leisure Services, 1995), in its **Gloom Deluxe** release
(1996), in Java, for **PC and Android**, running **from the original game files**. The repository contains no game
data. This is an unofficial, non-profit fan port.

The engine is rewritten **from the original 68020 assembly**, whose source code was released into the public
domain (see [Origin of the sources](#origin-of-the-sources)), as plain Java: no emulator, no simulated 68k memory
or registers. Every routine keeps the arithmetic and the rules of the assembly, and the picture is drawn by the
original software rasteriser at 320 × 240. The whole campaign can be played, with its music and sounds. The picture
is shown by the [amiga-port-kit](https://github.com/guillaumemonet/amiga-port-kit) window (LWJGL), which also reads
the keyboard, gamepads and the touch pad.

A real-time 3D view of the same game, with dynamic lights and shadows, is a separate project:
**[gloom-rebirth](https://github.com/guillaumemonet/gloom-rebirth)**. It compiles this port's engine as it is.

## Screenshots

| | |
|:---:|:---:|
| ![Title screen](docs/screenshots/ecran-titre.png) | ![Story screen](docs/screenshots/ecran-histoire.png) |
| The title screen | A story screen between two levels |
| ![In game](docs/screenshots/classic-2d.png) | ![Android](docs/screenshots/android.png) |
| In game, with the Gloom Deluxe panel | Android: the Amiga 1200 touch pad |

*These pictures are taken from this port running. The Gloom name, title, graphics and all original assets remain
the property of their respective authors and rights holders.*

## Playing

Download the latest version from the [Releases](../../releases/latest) page:

- **PC (Windows)**: `Gloom-<version>-windows-x64.zip`, unzip it and run **`Gloom\Gloom.exe`**. Java is included,
  there is nothing to install.
- **Android** (14 or newer): `Gloom-<version>-android.apk`, open it on the phone and allow installation from that
  source.

## The game data

The port needs the files of the **original release** of the game, which you must own. It is developed and tested
on the **IPF** images of the original, unmodified disks (the preservation format of the Software Preservation
Society); ADF images made from the same original disks work too. Modified or cracked versions are not supported.

The reference images are the SPS preservation images listed below, identified by their official SPS catalogue
number:

| Disk | SPS number | IPF file | Release |
|---|---|---|---|
| Program disk (volume `gloomprog`) | SPS 1330 | `GloomDeluxe_PROGRAMDISK.ipf` | 1996, Guildhall Leisure Services, Gloom Deluxe |
| Data disk (volume `gloomdata`) | SPS 1330 | `GloomDeluxe_DATADISK.ipf` | 1996, Guildhall Leisure Services, Gloom Deluxe |

You can also give the port the disk images in `.adf`, `.adz` or `.zip` form (the zip of the two SPS images works as
it is): the disks are recognised by their content (see `config_adf.json`), whatever their names.

On first launch, the Eloane Studio logo is shown while the program looks for them. If they are missing, it offers
to **import** them from your computer or phone (**Import files…**, or drop them on the window), or you can copy
them into the data folder (`~/.amiga-ports/gloom/adf` on PC, the application's own folder on Android); **Open
folder**, **Retry** and **Quit** are offered too. The port never downloads the game.

Nothing is extracted to disk: the disks are read in memory, and the Crunch-Mania packed files are unpacked as they
are read. Levels, graphics, texts, music and sounds all come from them. The only data in the repository are the
tables and built-in sprites that `gloom.s` includes when it is assembled (`src/gloom/data/incbin/`), which are part
of the released source code.

## Build and run

```
./gradlew run                        play; disks in ../adf, ~/.amiga-ports/gloom/adf or -Dport.adf.dir=<folder>
./gradlew run2                       the gloom2.s variant of the rasteriser (less distorted "Deluxe" projection)
./gradlew run -Dmap=map1_3 -Dtile=1  go straight to one level
./gradlew releaseZip                 the Windows version, with its own Java, in build/release
./gradlew -p android assembleRelease the Android version (Android SDK)
```

Other options: `-Dw= -Dh=` (size of the picture), `-Dengine=gloom2`, and `-Dgloom.sync=50` for a strict 50 Hz clock
instead of following the screen.

Java 21 (JDK); the Gradle wrapper is provided. The start-up screen, disk reading, import, window, renderings,
gamepads, touch pad and sound come from [amiga-port-kit](https://github.com/guillaumemonet/amiga-port-kit), which is
built with the game and must sit two folders up, as in the studio's working folder:

```bash
git clone https://github.com/guillaumemonet/amiga-port-kit.git ports/amiga-port-kit
git clone https://github.com/guillaumemonet/gloom-java.git ports/gloom-java/gloom-java
cd ports/gloom-java/gloom-java
./gradlew run          # Windows: gradlew.bat run
```

## Manual

### Controls

| Key | Effect |
|---|---|
| W, S or up, down | forward, back |
| left, right | turn |
| A, D | strafe |
| Ctrl, Space, Enter or left mouse button | fire; confirm in the menus and story screens |
| Escape | quit |
| F11 or Alt+Enter | full screen |
| F12 | next rendering: sharp pixels, smooth, scanlines, CRT screen |

Gamepads work as they are plugged in: D-pad or left stick to move and turn, A to fire, B held with left or right (or
the shoulder buttons) to strafe, Back/Select to step back.

On Android the game is played in landscape on a touch pad dressed as an Amiga 1200 around the picture (other
themes: Workbench 1.3, CD32, Copper neon, see-through). Left thumb: D-pad or floating stick to move and turn. Right
thumb: FIRE, which also confirms the menus, and the two strafe buttons. MENU steps back, like the back button.
OPTIONS opens the options during the game, which waits: rendering, theme, size, opacity and vibration. A gamepad
works as on PC and hides the touch pad.

### Two players

On the Amiga, two players linked their machines with a serial cable. Here the cable is the local network
(home Wi-Fi or Ethernet), on PC and Android, and the two kinds of game are there: **TWO PLAYER GAME**
(together through the levels, lives shared between levels) and **TWO PLAYER COMBAT** (a duel on the combat
maps: space hulk, gothic tomb or hell series, from 2 to 9 lives).

One player chooses **HOST GAME - PLAYER 1** and waits; the other chooses **JOIN GAME - PLAYER 2** and finds
them by themselves. Player 1 then chooses the game (and the level to continue from, or the combat series and
lives); each player sees the game through their own eyes. Both machines need the same version of the game.
The first time, Windows may ask on player 1's machine whether to let Gloom use the network: say yes for
private networks. The link is not encrypted: play on a network you trust. Select (or Back on Android) leaves
the game for both players.

### Display

The **Options** screen of the launcher (click "Options" or press O while the logo is shown) chooses window or full
screen, the screen and its resolution, the window size, the rendering, the scaling, the aspect and the pace. The
choices are kept in `~/.amiga-ports/gloom/display.properties`; F11 and F12 write there too.

The game runs at 50 steps a second, as on a PAL Amiga, and follows the screen: on a screen at 60 Hz, 5 steps every
6 pictures, always in the same places.

## How the code is organised

| Package | Contents |
|---|---|
| `gloom.engine` | the engine: world, objects, monsters, players, collisions, rasteriser, sound effects |
| `gloom.res` | the game's file formats: maps, animations, IFF pictures, tables |
| `gloom` | reading the game files (`Assets`) and the sound output (`KitAudio`) |
| `gloom.boot` | plugging the disks found by amiga-port-kit into the engine |
| `gloom.host` | the course of the game: menus, story screens, panel, gun, start-up on PC |
| `gloom.kit` (`kit/`) | the bridge to the kit's display: game thread, picture, pad → controls |
| `gloom.android` (`android/`) | the Android activity |

The engine is ordinary Java: typed objects (`Obj`, `Zone`, `Door`, `Blood`…), lists and a framebuffer of `int`s.
What changes what you see is kept: 16.16 fixed point, with the assembly's habit of writing only the high word of a
long; object pools that reuse their nodes without clearing them, like Exec lists; fields shared by the original
structures; textures and sprites read inside their file, even past the end of a picture; and the two random
generators, drawn in the same order.

What is not ported is the hardware layer: the copper list (the original draws its scene as one colour register
write per pixel), the blitter, chunky-to-planar conversion, the Paula registers and the CIA interrupts. The sound
goes through the kit's Paula (four voices, PAL periods), with `playsfx`'s rules for choosing a voice; the MED music
is played by the kit's OctaMED player, which follows Gloom's own replayer. The Android APK compiles the same
sources as the PC version.

Two variants of the rasteriser are ported: `gloom.s` (`focshft 6`, wide field of view) and `gloom2.s`
(`focshft 7` with `castrots128`, the less distorted "Deluxe" projection). They differ only by the focal length and
the ray table.

## Faithfulness

The engine was first ported line by line on top of an emulated 68k memory, then rewritten natively. The two engines
ran side by side on **golden traces**: every level of the campaign is played for 1,200 steps with reproducible
random controls, and the picture, the objects, the blood, the gibs, the zones and the player are compared at every
step. The native engine reproduces them exactly, on the 21 levels and in both variants of the rasteriser. Before the
emulated engine was removed, both also agreed over 6,000 steps per level with two other series of controls; those
games went through every monster, both bosses, the soul suck, doors, rotating walls, powerups, death and the exit.

The traces and their tools are kept with the development tools, outside this repository.

## Known differences

- two players play over the local network instead of the serial cable (no modem dialling, no chat), and the split screen for two players on one machine is not ported;
- the Defender mini-game (`combatok`) is not ported;
- the music does not fade out between levels (`fadevol`);
- the original stops the music when a game starts; the port keeps it playing, and the sound effects get their own
  four voices;
- a few monsters' ambient voices still have to be checked in the game;
- as in the original, the "infrared" bonus gives the thermal goggles, and the variable it sets is never read.

## Origin of the sources

The source code of *Gloom* (68020 assembly and Blitz Basic 2, written by Mark Sibly at Black Magic Software) was
published in **May 2017** in the [earok/GloomAmiga](https://github.com/earok/GloomAmiga) repository on GitHub, and
on Aminet (`game/shoot/Gloom_src`). Its licence places "the included `.s` files and `.bb2` files (the source code)"
in the public domain (the text of the Unlicense) and states that it "does not cover any other asset": graphics,
sounds and maps are excluded.

That tree was the reference; the port follows `gloom.s` and `gloom2.s` and the files they include. The original
source code is not included in this repository, apart from the tables and sprites that `gloom.s` includes when it
is assembled.

Where the released sources and the game as sold disagree, the port follows the game as sold, which it reads from the
player's disk.

## Legal Notice & Game Assets

### Independent Engine Implementation

This project is an independent reimplementation of the *Gloom* engine, designed to reproduce the original game's
behaviour on modern platforms.

The engine was written from the original source code released into the public domain (see
[Origin of the sources](#origin-of-the-sources)). It does not include or redistribute the original game's
executables, and no emulator.

### Rights holders

The holders of the rights were researched in December 2026, from public sources only (this is not legal advice):

- *Gloom* was developed by **Black Magic Software** (Auckland, New Zealand): Mark Sibly (programming), Kurt and Hans
  Butler (graphics), Kev Stannard (music). It was published in 1995 by **Guildhall Leisure Services**, and *Gloom
  Deluxe* in 1996. The terms of the publishing contract are not public.
- The source code was released into the public domain in 2017; no written statement by Mark Sibly about that
  release was found. Mark Sibly passed away in December 2024.
- The graphics, music, maps and the Gloom name are not covered by that release. They most likely belong to the
  members of Black Magic or their heirs, perhaps with a share for the publisher; no trace of a later sale of the
  rights was found.

If you hold the rights, or know who does, please open an issue or contact the author: we will gladly ask for your
permission, credit you as you wish, or take the project down at your request. Until then, any request for removal
will be honoured without argument.

### Original Game Files

This project requires original game files to run.

**Original game files are not included in this project.**

Users must obtain and provide their own game files from a legally authorized source. Before downloading or using
this engine, users are required to confirm that they possess a legally obtained copy of the original game.

The port is developed and tested only on preservation images of the original, unmodified release (IPF images of
the Software Preservation Society, with their official SPS numbers). It does not rely on, and does not support,
cracked or otherwise modified versions of the game.

Neither the repository, the PC package nor the APK contains the game data, and the port never downloads it.

Eloane Studio does not host, distribute, or provide unauthorized copies of copyrighted game assets.

### Screenshots

The screenshots in this README are taken from this port running, only to illustrate the project. The game's name,
title, graphics and all original assets shown remain the property of their respective authors and rights holders.

### Copyright & Trademarks

All original game names, trademarks, graphics, music, levels and other proprietary assets of *Gloom* remain the
property of their respective copyright holders.

This project is an independent, unofficial implementation and is not affiliated with, endorsed by, or sponsored
by the original game's developers or publishers.

This project is strictly non-commercial; if a rights holder wishes it to be taken down, just open an issue or
contact the author.

### License

The code of this repository is under the [MIT license](LICENSE). It covers neither the game data, which this
repository does not contain, nor the Eloane Studio name and logo: see
[branding/LICENSE.md](https://github.com/guillaumemonet/amiga-port-kit/blob/main/branding/LICENSE.md) in
amiga-port-kit.

### Preservation

The purpose of this project is to preserve the technical behavior and gameplay experience of classic video games
while making them accessible on modern systems.

The engine is provided for compatibility, preservation, and educational purposes.

## Credits

Original game: **Black Magic Software** (Mark Sibly, Kurt and Hans Butler, Kev Stannard), published by **Guildhall
Leisure Services** (1995). Java version: **[Guillaume Monet](https://github.com/guillaumemonet)**,
[Eloane Studio](https://studio.eloane.fr/en/). Start-up screen, disk reading, display and sound:
[amiga-port-kit](https://github.com/guillaumemonet/amiga-port-kit).
