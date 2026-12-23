# Gloom — Java port

*Read this in [French](README_fr.md).*

A Java port of **Gloom** (Black Magic Software, Amiga 1995), the first Doom clone to ship on the
Amiga. The engine is rewritten **from the original 68020 assembly**
([earok/GloomAmiga](https://github.com/earok/GloomAmiga)) as plain Java — no emulator, no simulated
68k memory or registers, no reinterpretation: every routine keeps the asm's rules and arithmetic,
and the `.s` sources stay the reference whenever something is in doubt.

The original engine is a software rasteriser that "draws" its scene into a **copperlist**: one
colour-register poke per pixel, replayed to the screen by the Amiga copper. The port throws that
display path away — it renders into a plain RGB framebuffer — and keeps what matters: the
arithmetic, the data formats and the game rules, taken from the assembly rather than guessed at
again.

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

### A native engine, faithful to the asm

The engine (`gloom.engine`) is ordinary Java: typed objects (`Obj`, `Zone`, `Door`, `Blood`…),
lists, and a framebuffer of `int`s. Nothing emulates the 68k: no memory array, no registers, no
addresses. What the port does keep is everything that changes what you see:

- **16.16 fixed point** for positions and vectors, with the asm's habit of writing only the high
  word of a long (`Fixed`, `Obj.xw()`…): the fraction stays where the original left it.
- **Object pools that reuse their nodes without clearing them**, like Exec lists: a recycled
  object keeps its stale fields, and some behaviours depend on it.
- **Fields shared by the original structs** (in Gloom, `ob_nxvec` and `ob_lives` are the same
  word, as are `ob_nzvec` and `ob_infra`) are one field in Java too.
- **Textures and sprites read inside their file**: when the original reads past the end of a
  picture, the port reads the same bytes.
- The **two random generators** and the exact order in which each routine draws from them.

The engine was first ported line by line on top of an emulated 68k memory, then rewritten natively.
Both engines ran side by side on golden traces (see *How it's verified*) until they agreed on every
frame, and only then was the old one removed.

### What is NOT ported: the hardware layer

The copper, the blitter, C2P, the Paula audio registers and the CIA interrupts have no useful
equivalent here. In their place sits a thin **host layer**: the display of the studio's shared
library ([amiga-port-kit](https://github.com/guillaumemonet/amiga-port-kit): OpenGL window on PC, OpenGL ES view and touch pad on
Android) and its sound (OpenAL on PC, `AudioTrack` on Android). The engine knows nothing about it.

The decoupling is real and measurable: out of the port's ~6,200 lines, only **one file** depends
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
  code.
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
- **Android**: an APK of the 2D engine, touch pad, disks imported on first run.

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

The game data is read **straight from the two original Gloom Deluxe floppy images**, the SPS
preservation dumps (`.ipf`, release 1330, or the zip that holds them), mounted in memory by
amiga-port-kit — nothing is extracted to disk. Crunch-Mania packed files are unpacked on read. The only
files shipped are `gloom.s`'s compile-time `incbin`s (tables and built-in sprites,
`src/gloom/data/incbin/`), which are part of the sources.

```
Gloom/
├── adf/            ← Gloom Deluxe (1996)(Guildhall)[68020][1330].zip (the two SPS .ipf)
└── gloom-java/     ← this Gradle project
```

Finding and importing the disks is the job of the studio's shared library
([amiga-port-kit](../../amiga-port-kit), `config_adf.json` at the root of this repository): the studio
logo while it looks for them, then, if they are missing, a screen to import your own copy. Nothing is
downloaded. Folders searched: `-Dport.adf.dir=<dir>`, `~/.amiga-ports/gloom/adf` (where imports go),
`./adf`, `../adf`, then `-Dgloom.adf=<dir>` and the former `~/.gloom-java/adf`. The disks are
recognised by volume name (`gloomprog`, `gloomdata`) and checked by sha256; cracked releases are not
supported. `./gradlew checkDisks` finds them without opening a window.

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
picker); the app needs no network access.

---

## How it's verified

There are no unit tests in the usual sense: the reference isn't a specification, it's an assembly
file. The safety net is a set of **golden traces** (`traces/`): every level of the campaign is
played for 1,200 frames with scripted random input, and each frame's framebuffer, objects, blood,
gibs, zones and player state are hashed. The traces were recorded with the line-by-line port; the
native engine has to reproduce them exactly.

```bash
./gradlew trace -Dtrace.check=traces                                          # 21 levels × 1200 frames
./gradlew trace -Dengine=gloom2 -Dtrace.check=traces/gloom2 -Dtrace.ticks=600  # the gloom2.s variant
./gradlew trace -Dtrace.check=traces -Dtrace.only=map1_3 -Dtrace.dump=true      # dump the diverging frame
```

Both print `TOUT OK`, or the first diverging frame with the part that differs. Before the old
engine was removed, both engines also agreed over 6,000 frames per level with two other input
seeds; those runs exercised every monster, both bosses, the soul suck, doors, rotating polygons,
powerups, death and the level exit. `./gradlew medTest` renders the MED player to `med1.wav`.

---

## Layout

| directory | contents |
|---|---|
| `src/gloom/engine/` | the engine: `World`, `Actors`, `Players`, `Collision`, `Renderer`, `Sound`… |
| `src/gloom/res/` | the game's file formats: maps, anims, IFF pictures, tables |
| `src/gloom/` | asset reading (`Assets`) and audio (`KitAudio`) |
| `src/gloom/host/` | the host layer: entry point and audio (LWJGL), HUD, menus, sequencer |
| `kit/gloom/kit/` | the bridge to the studio kit's display: game thread, frame conversion, pad → controls |
| `src/gloom/tools/` | the golden-trace tool and the MED test |
| `traces/` | the golden traces |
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
import them.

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

The game reads the two original **Gloom Deluxe** floppy images (SPS IPF dumps) that the user provides; it downloads nothing. Neither the repository, the PC package nor the APK contains the game data; only `gloom.s`'s compile-time `incbin`s (tables, built-in sprites), which are part of the sources, are versioned.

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
