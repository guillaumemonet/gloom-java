# Gloom — Java port

*Read this in [French](README_fr.md).*

A Java port of **Gloom** (Black Magic Software, Amiga 1995), the first Doom clone to ship on the
Amiga. The engine is rewritten **line by line from the original 68020 assembly**
([earok/GloomAmiga](https://github.com/earok/GloomAmiga)) — no emulator, no reinterpretation: the
Java code follows the asm instruction by instruction, and the `.s` sources stay the reference
whenever something is in doubt.

The original engine is a software rasteriser that "draws" its scene into a **copperlist**: one
colour-register poke per pixel, replayed to the screen by the Amiga copper. The port throws that
display path away — it renders into a plain RGB framebuffer — and keeps what matters: the memory,
the arithmetic, the data formats and the game rules, taken from the assembly rather than guessed
at again.

![Title screen](docs/img/ecran-titre.png)

Ported by **Guillaume Monet**.

---

## The renderer

The original rasteriser, ported, at 320 × 240 internally: pixel fidelity. The data comes straight
from the **Gloom Deluxe** floppy images, with its status panel and on-screen gun (320 × 224 view,
320 × 16 panel below).

![Gloom Classic](docs/img/classic-2d.png)

> The real-time 3D view (jMonkeyEngine, dynamic lighting, mouselook) is a separate project,
> **[gloom-rebirth](https://github.com/guillaumemonet/gloom-rebirth)**, which compiles this project's simulation as is.

The panel, the gun, the menus and the story screens are the game's own, decoded from its own data
(Gloom anims, IFF images, 7-plane Amiga font) and drawn after Deluxe's code: health, lives, weapon
power, mega gauge, messages scrolling in the panel; a gun that bobs as you walk and a muzzle flash
per weapon.

| Firing (Deluxe panel + gun) | Story screen |
|---|---|
| ![Firing](docs/img/classic-hud.png) | ![Story screen](docs/img/ecran-histoire.png) |

Two variants of the rasteriser are ported: `gloom.s` (chunky, `focshft 6`, wide FOV) and `gloom2.s`
(planar/AGA, `focshft 7` + `castrots128`, the less distorted "Deluxe" projection). They share the
same rasteriser — only the focal length and the ray table differ.

---

## Porting decisions

### 68k RAM as a plain byte array

All of the game's memory is **one flat, big-endian 64 MB `byte[]`** (`gloom.Mem`). Registers
`d0-d7`/`a0-a6` become `int`s, and every access goes through typed helpers (`Mem.b/w/l`, `ub/uw`,
`wb/ww/wl`) that reproduce 68k byte order and arithmetic. `gloom.M68k` covers the rest (`swap`,
`muls/mulu`, `divs/divu`, sign extension, `.w` shifts).

This is what makes the line-by-line port possible: a struct from the asm stays at **the same
address and the same offset** it had originally, quirks included. And there are quirks — in Gloom,
`ob_nxvec` and `ob_lives` are the **same word** (`rs.w 0`), as are `ob_nzvec` and `ob_infra`. A
"clean" port would have split those fields and broken the game silently.

The safety net: `./gradlew checkLayout` checks every struct offset against the `.s` file. It has to
print `TOUT OK`.

### What is NOT ported: the hardware layer

The copper, the blitter, C2P, the Paula audio registers and the CIA interrupts have no useful
equivalent here. In their place sits a thin **host layer**: the display of the studio's shared
library ([amiga-port-kit](https://github.com/guillaumemonet/amiga-port-kit): OpenGL window on PC, OpenGL ES view and touch pad on
Android) and its sound (OpenAL on PC, `AudioTrack` on Android). The engine knows nothing about it.

The decoupling is real and measurable: out of the port's ~13,500 lines, only **one file** depends
on LWJGL (`host/Main`, for the keys), the bridge to the kit is two files (`kit/gloom/kit/`: the
game thread and the frame conversion), and the Android APK
compiles the **same sources** as the desktop build, without a single duplicated line. One
interface isolates the audio: `AudioBackend`, implemented once by `KitAudio` on top of the kit.

### Audio rebuilt the way Paula did it

Sound goes through the kit's Paula (four voices, PAL period, left/right as on the Amiga), the
same on PC and Android (`KitAudio`). The samples are in Gloom's own format
(`[period][length in words][signed 8-bit PCM]`) and keep `playsfx`'s voice-allocation rules (a
free voice, else the first one of strictly lower priority, else nothing). The sound follows the
game: each 50 Hz step hands its share of sound to the output.

The MED music (MMD0 to MMD3) is played by the kit's OctaMED player, which follows Gloom's original
68000 replayer (`medplay`) instruction by instruction. The original stops the music when a game
starts; the port keeps it playing, so the effects get their own four voices.

The Crunch-Mania files are unpacked by the kit's decoder (`kit-amiga`), checked byte for byte
against the former decoder of this port on every file of the game.

### Android: what measuring taught us

The port runs on a phone (measured on a Xiaomi: 60 fps). One non-obvious finding, reached by
instrumenting rather than guessing:

- **The 2D ran at half speed** because `lockCanvas()` hands back a *software* canvas: scaling the
  320 × 240 framebuffer up to fullscreen was happening on the CPU. `Surface.lockHardwareCanvas()`
  was all it took (35 → 60 fps). The picture now goes through the kit's OpenGL ES view.

---

## What works

- **Gloom Deluxe status panel and on-screen gun**: 320×224 view with the 320×16 panel below
  (health, lives, weapon power, mega gauge, scrolling messages), gun with walking bob and per-weapon
  muzzle flash — read from the disk's `smallfont2.bin`/`gun.bin` and drawn after Deluxe's `gloom2`
  code (`./gradlew deluxeHudTest`).
- **Levels chain together**: title screen, menu, story screens, the full campaign driven by the
  original script, checkpoints and resume ("CONTINUE FROM…").
- **Movement and collision** following the asm's rules (sliding along walls, crushing), all five
  weapons firing with their own damage, rates and sounds.
- **AI per type**: marine, baldy, terra, ghoul, phantom, demon, lizard, troll — each with its
  original logic (charge, fire, dodge). Bosses: the dragon (circling plus homing missiles) and the
  deathhead (soul suck, which drags the player towards it).
- **Full gore**: impact sparks, 24 blood drops *on every hit taken*, gibs with gravity, persistent
  floor decals, a splat on the view when a drop grazes the camera.
- Monsters **flinch** when hit: stunned and untouchable for a moment.
- **Powerups**: weapon, thermo, invisibility, "hyper" invincibility, bouncy bullets, with their
  timers, their messages and their expiry warnings.
- **Dynamic geometry**: doors, rotating polygons, texture animations, trigger zones (ambushes,
  teleports, exit).
- **Audio**: every effect, the monsters' ambient voices, and the MED music.
- **Display** (studio kit): renderings (sharp, smooth, scanlines, CRT), full screen, gamepads,
  pace in step with the screen; on Android a touch pad dressed as an Amiga 1200.
- **Android**: an APK of the 2D engine, touch pad, disks fetched on first run.

## What's missing

- **2-player mode** (serial modem link) and the chat — out of scope, like the rest of `ap.s`.
- The **Defender mini-game** (`combatok`).
- The music volume fade between levels (`fadevol`).
- Hit sounds are faithful, but a few monsters' **ambient voices** still need checking in situ.
- `ob_infra`: a leftover from the original — the "infrared" bonus actually hands you the thermo
  goggles, and the variable is never read anywhere. Reproduced as is.

---

## Running the game

### From source

The game data is read **straight from the two Gloom Deluxe floppy images** (`.adf`), mounted in
memory — nothing is extracted to disk. Crunch-Mania packed files are unpacked on read. The only
files shipped are `gloom.s`'s compile-time `incbin`s (tables and built-in sprites,
`src/gloom/data/incbin/`), which are part of the sources.

```
Gloom/
├── adf/            ← Gloom Deluxe (Disk 1 of 2).adf + (Disk 2 of 2).adf
└── gloom-java/     ← this Gradle project
```

Finding, importing and downloading the disks is the job of the studio's shared library
([amiga-port-kit](../../amiga-port-kit), `config_adf.json` at the root of this repository): the studio
logo while it looks for them, then, if they are missing, a screen to import your own `.adf` files or to
download them from [Amiga Museum](https://amigamuseum.emu-france.info) (two archives, ~1.4 MB, checked
by sha256 — Gloom Deluxe has been freeware since 2013) — nothing without a yes. Folders searched:
`-Dport.adf.dir=<dir>`, `~/.amiga-ports/gloom/adf` (where imports and downloads go), `./adf`, `../adf`,
then `-Dgloom.adf=<dir>` and the former `~/.gloom-java/adf`. The disks are recognised by volume name
(`gloomprog`, `gloomdata`): both the "[a]" and the "" releases work. `./gradlew checkDisks`
finds them without opening a window.

Then, from `gloom-java/`:

```bash
./gradlew run                        # full game (logo → title menu → campaign)
./gradlew run2                       # the gloom2.s variant (focshft 7 + castrots128)
./gradlew run -Dmap=map1_3 -Dtile=1  # a single level (testing / sightseeing)
```

Options: `-Dw= -Dh= -Dmap= -Dtile= -Dengine=gloom2 -Dmedspeed= -Dgloom.adf=`, and `-Dgloom.sync=50`
for a strict 50 Hz clock instead of following the screen.
Developer mode: `-Dgloom.assets=../GloomAmiga` reads a directory (the GloomAmiga repository) instead
of the disks.

**Requirements**: JDK 21 (the Gradle toolchain is pinned to it, and `jpackage` comes from it); the
Gradle wrapper (`./gradlew`) fetches the right Gradle. The studio's shared library
[amiga-port-kit](https://github.com/guillaumemonet/amiga-port-kit) must sit next to the ports
(`ports/amiga-port-kit`): it is built along with the game (`includeBuild`) and brings the LWJGL
natives of the platform it is built on; build **on the target platform**.

**Controls** — `W`/`S` or `↑`/`↓` forward/back, `A`/`D` strafe, `←`/`→` turn, `Ctrl` / `Space` /
`Enter` or the left mouse button to fire and confirm, `Esc` to quit. `F11` or `Alt+Enter` full screen, `F12` next rendering
(sharp pixels, smooth, scanlines, CRT). **Gamepads** work as they are plugged in: D-pad or left
stick to move and turn, A to fire, B held with left/right or the shoulder buttons to strafe,
Back/Select steps back one level (game → menu → quit).

**Display settings** (rendering, scaling, aspect, window size, full screen, screen, pace, gamepads)
are kept in `~/.amiga-ports/gloom/display.properties`; F11 and F12 write there too. At startup the
graphics card in use is printed in the console.

### Android

The APK holds the 2D engine (the 3D view has its own APK in `gloom-rebirth`). The touch pad is the
studio kit's, dressed as an **Amiga 1200** around the picture (other themes: **Workbench 1.3**,
**CD32**, **Copper neon**, or **see-through** buttons over a full screen picture). **Left thumb**:
D-pad or floating stick (switch at the top left) to move forward, back and turn. **Right thumb**:
**FIRE** (also confirms menus and story screens) and the two strafe buttons **< STRAFE** and
**STRAFE >**. **MENU**: steps back one level (game → menu → quit), same as the back key. The
**OPTIONS** button opens the options screen during the game (rendering, theme, size, opacity,
vibration…), which waits; **Back** closes it. A gamepad works as on PC and hides the touch pad.

Android 14 minimum. On first run the studio's launcher offers to import the disks (Android file
picker) or to download them (network needed that once only).

---

## How it's verified

There are no unit tests in the usual sense: the reference isn't a specification, it's an assembly
file. So each subsystem has its own **harness**, which replays a scenario and compares the behaviour
to what the asm describes. About thirty in total, all under `src/gloom/tools/`:

```bash
./gradlew checkLayout        # memory layout: every offset against the .s
./gradlew mathTest           # RNG, angles, calcangle
./gradlew mapTest            # map and texture loading
./gradlew goreTest           # blood, gibs, decals, flinch → gore.png
./gradlew monsterTest        # AI per monster type
./gradlew bossTest           # dragon and deathhead
./gradlew powerupTest        # powerups, messages, animated objects, soul suck
./gradlew medTest            # MED player → med1.wav
./gradlew levelRenderTest    # renders one frame of a real level → level.png
```

Each one prints `TOUT OK` or writes a demonstration PNG/WAV. `./gradlew tasks --group verification`
lists them all.

---

## Layout

| directory | contents |
|---|---|
| `src/gloom/` | the engine: `Mem`, `M68k`, `Render`, `Objects`, `Player`, `Map`, `Events`, `Sfx`, `KitAudio`… |
| `src/gloom/host/` | the host layer: entry point and audio (LWJGL), HUD, menus, sequencer |
| `kit/gloom/kit/` | the bridge to the studio kit's display: game thread, frame conversion, pad → controls |
| `src/gloom/data/` | the asm's `.data` sections: precomputed tables, `objinfo` |
| `src/gloom/tools/` | the verification harnesses |
| `android/` | the Android module (compiles `../src` and `../kit` as is) |
| `src/gloom/boot/` | plugging the disks found by amiga-port-kit into the engine (`DiskSet` → `Assets`) |
| `src/gloom/data/incbin/` | `gloom.s`'s compile-time `incbin`s (tables, built-in sprites) |

---

## Distribution

```bash
./gradlew releaseZip         # Windows release zip → build/release/Gloom-<version>-windows-x64.zip
./gradlew jpackage           # self-contained native app → build/jpackage/Gloom/Gloom.exe (bundled JRE)
./gradlew jpackageInstaller  # native installer: .msi (needs WiX), .dmg, .deb
./gradlew -p android assembleRelease   # Android APK
```

The package holds the executable, the JRE and the jars — **not the game data** (see below). On
first run the studio's launcher finds the disks (`<app>/adf`, `~/.amiga-ports/gloom/adf`…) or offers to
import or download them.

Ready-made binaries are on the
[releases page](https://github.com/guillaumemonet/gloom-java/releases).

---

## Legal Notice & Game Assets

### Independent Engine Implementation

This project is an independent reimplementation of the *Gloom* engine, designed to reproduce the original game's behavior on modern platforms.

The engine has been developed from the original source code (`.s`/`.bb2`), released into the public domain ([earok/GloomAmiga](https://github.com/earok/GloomAmiga)), through technical analysis and compatibility testing. That source code is not included in this repository.

### Original Game Files

This project requires original game files, such as Amiga ADF disk images, to run.

**Original game files are not included in this project.**

Users must obtain and provide their own game files from a legally authorized source. Before downloading or using this engine, users are required to confirm that they possess a legally obtained copy of the original game.

The game reads the two **Gloom Deluxe** floppy images and offers to download them from [Amiga Museum](https://amigamuseum.emu-france.info) on first run, doing nothing without the user's consent. Neither the repository, the PC package nor the APK contains the game data; only `gloom.s`'s compile-time `incbin`s (tables, built-in sprites), which are part of the sources, are versioned.

Eloane Studio does not host, distribute, or provide unauthorized copies of copyrighted game assets.

### Copyright & Trademarks

All original game names, trademarks, graphics, music, and other proprietary assets of *Gloom* remain the property of their respective copyright holders (Black Magic Software).

This project is an independent, unofficial implementation and is not affiliated with, endorsed by, or sponsored by the original game's developers or publishers.

### Preservation

The purpose of this project is to preserve the technical behavior and gameplay experience of classic video games while making them accessible on modern systems.

The engine is provided for compatibility, preservation, and educational purposes.

### Credits

Original engine: **Black Magic Software** (1995). Java port: **Guillaume Monet**.

The port was carried out with AI assistance (Claude, Anthropic): writing the translation code, the verification harnesses and the instrumentation. The architectural decisions, the validation against the original assembly and the result remain the author's own.
