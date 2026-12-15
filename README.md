# GlyphLab — Glyph Matrix Toys for Nothing Phone (3)

Custom **Glyph Matrix** toys and interactive effects for **Nothing Phone (3)** (`DEVICE_23112`, 25×25 circular 489-LED matrix with 12-bit gamma-corrected grayscale `0..4095`).

No Gradle required — builds cleanly in ~2 seconds directly with Android SDK `aapt2`, `javac`, `d8`, `zipalign`, and `apksigner`.

## Features

3 unified **Glyph Toys** (all with Always-On Glyph Toy `aod_support=1`) + a monochrome dark companion app with a live 25×25 circular simulator, virtual Glyph Button, status simulator, and live hardware mirror (`setAppMatrixFrame`).

### 1. `GlyphLab Idle` (5 effects)
- **Сонар (Sonar)** — rotating radar sweep with fading phosphor trail and glowing blips.
- **Лава-лампа (Lava Lamp)** — smooth organic metaballs.
- **Космос / Варп (Warp Stars)** — radial 3D starfield with diagonal shooting meteors.
- **Цифровой дождь (Digital Rain)** — falling matrix columns with bright heads and flickering trails.
- **3D-пончик (3D Donut)** — FurMark-style spinning 3D shaded torus with Z-buffer, directional lighting, specular highlight, and subtle spiral fur texture.

### 2. `GlyphLab Пульс` (4 interactive Idle + Glyph Button effects)
- **Рябь и волна (Ripple & Shockwave)** — calm water drops; holding Glyph Button charges the center orb, releasing fires a dual-ring shockwave.
- **Реактор (Reactor)** — 3-blade spinning core whose RPM scales smoothly with real charging wattage (`5W` → `18W` → `55W+`); holding Glyph Button revs it to overload flash.
- **Плазменный магнит (Plasma Magnet)** — drifting sparks pulled into a swirling center vortex on hold, exploding outward on release.
- **Костёр и салют (Bonfire & Fireworks)** — flickering campfire; holding fans flames and launches pixel fireworks.

### 3. `GlyphLab Кот` (Status Kitten Mascot)
- Calm compact kitten sitting in the lower half of the circular matrix (`x = 8..16`, dead-center `x = 12`) with episodic non-looping idle scenes (paw grooming, yawning, curious look + ear twitch, floating dust mote, micro-nap with `Z`).
- Consistent top status zone:
  - **Charging wattage:** steady non-blinking real Watts (`5W`, `18W` + side streaks, `55W` + dual spinning rim arcs), full battery icon at `100%`, blinking empty battery `< 20%`.
  - **Telegram / inugram / AyuGram / NekoGram:** paper plane swoops overhead → kitten crouches & wiggles → stretched two-paw airborne pounce slaps the plane away → soft landing watching it depart; leaves a detailed blinking 5×5 paper plane icon while unread.
  - **TikTok:** single note materializes beside the kitten → kitten turns and smacks it with one paw → watches it drop, bounce on the floor, and vanish; leaves a detailed blinking 5×6 TikTok note icon while unread.
  - **Music playback:** top mini-equalizer + ear/tail groove.
- **Glyph Button:** hold to pet (happy squint + floating hearts), long press for a 3-second circular battery `%` / `W` / unread readout.

## Installation

1. Download `glyphmatrix.apk` from [Releases](https://github.com/mur44ev/glyphlab/releases) and install on your Nothing Phone (3).
2. Open **GlyphLab** → tap **«Открыть Glyph Toys Manager»** and enable `GlyphLab Idle`, `GlyphLab Пульс`, and `GlyphLab Кот`.
3. Tap **«Доступ к уведомлениям»** and enable **GlyphLab Уведомления** for Telegram / inugram / TikTok notification animations.

## Building from Source

Requirements: JDK 17+, Python 3, Android SDK `android-36`, `build-tools/36.1.0`, and `~/.android/debug.keystore` (`android`/`android`).

```bash
./build.sh          # compiles, runs host SelfCheck (489 LEDs / 10 effects), signs glyphmatrix.apk
./build.sh install  # builds, installs via adb, and launches MainActivity
```

Built with the official [Nothing GlyphMatrix Developer Kit](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit) (`glyph-matrix-sdk-2.0.aar`).
