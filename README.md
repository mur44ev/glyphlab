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

### 3. `GlyphLab Кот` (2.5D kitten)
The kitten turns toward a sound, washes its face, stretches and yawns, follows a dust mote or settles down for a nap. Each session varies the sequence and pauses between actions.

- **Telegram / inugram / AyuGram / NekoGram** — the kitten tracks a paper plane, crouches, leaps to bat it away with one paw and cushions the landing.
- **TikTok** — the kitten shifts its weight onto one paw, swats a note with the other and watches it bounce.
- **Other notifications** — the kitten perks up and looks toward a bell. If more notifications arrive during a reaction, the latest one plays next.
- **Phone status** — charging power, battery and unread indicators appear above the ears. During music playback, the kitten sways below a small equalizer. Always-on mode uses a still pose.
- **Glyph Button** — pet the kitten to see it lean into a stroke and knead its paws. A long press shows the battery, charging power or unread status for about three seconds.

On Windows with JDK 17+, run `preview.bat` for the interactive simulator or `preview.bat --check` to test all ten effects, paw contact, notification timing and the always-on frame.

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
