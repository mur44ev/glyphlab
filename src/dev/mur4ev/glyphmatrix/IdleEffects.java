package dev.mur4ev.glyphmatrix;

import java.util.Random;

/**
 * 4 pure Idle effects designed specifically for the circular 25x25 Nothing Phone (3) Glyph Matrix:
 *   0. Сонар (Radar sweep with fading phosphor trail and glowing blips)
 *   1. Лава-лампа (Smooth organic metaballs with specular cores)
 *   2. Космос / Варп (Radial 3D starfield with occasional diagonal shooting meteors)
 *   3. Цифровой дождь (Matrix rain with bright heads and decaying trails)
 */
public final class IdleEffects {

    public static GlyphEffect[] createAll() {
        return new GlyphEffect[]{
                new SonarEffect(),
                new LavaLampEffect(),
                new WarpStarsEffect(),
                new DigitalRainEffect(),
                new Donut3DEffect()
        };
    }

    public static GlyphEffect create(int index) {
        switch (index) {
            case 1: return new LavaLampEffect();
            case 2: return new WarpStarsEffect();
            case 3: return new DigitalRainEffect();
            case 4: return new Donut3DEffect();
            default: return new SonarEffect();
        }
    }

    // =========================================================================
    // 1. Сонар / Радар
    // =========================================================================
    private static final class SonarEffect implements GlyphEffect {
        private float angle = 0f;
        private float time = 0f;
        private final float[] bx = new float[5];
        private final float[] by = new float[5];
        private final float[] bPing = new float[5];
        private final Random rng = new Random(101);

        SonarEffect() {
            reset();
        }

        @Override public String id() { return "idle_sonar"; }
        @Override public String title() { return "Сонар"; }
        @Override public String subtitle() { return "Радарный луч, затухающий след и светящиеся цели"; }

        @Override
        public void reset() {
            angle = 0f;
            time = 0f;
            for (int i = 0; i < bx.length; i++) {
                respawnBlip(i);
                bPing[i] = 0.25f + i * 0.12f;
            }
        }

        private void respawnBlip(int i) {
            float a = rng.nextFloat() * (float) (Math.PI * 2.0);
            float r = 3.2f + rng.nextFloat() * 7.5f;
            bx[i] = MatrixCanvas.CENTER + (float) Math.cos(a) * r;
            by[i] = MatrixCanvas.CENTER + (float) Math.sin(a) * r;
        }

        @Override
        public void step(float dt, long nowMs, PhoneStatus status) {
            time += dt;
            float prev = angle;
            angle += dt * 1.65f; // ~3.8s per full sweep
            if (angle >= (float) (Math.PI * 2.0)) angle -= (float) (Math.PI * 2.0);

            for (int i = 0; i < bx.length; i++) {
                float ba = (float) Math.atan2(by[i] - MatrixCanvas.CENTER, bx[i] - MatrixCanvas.CENTER);
                if (ba < 0f) ba += (float) (Math.PI * 2.0);
                boolean crossed = (prev <= angle)
                        ? (ba >= prev && ba <= angle)
                        : (ba >= prev || ba <= angle);
                if (crossed) {
                    bPing[i] = 1.0f;
                } else {
                    bPing[i] *= (float) Math.exp(-dt * 0.65);
                    if (bPing[i] < 0.04f && rng.nextFloat() < dt * 0.35f) {
                        respawnBlip(i);
                    }
                }
            }
        }

        @Override
        public void render(MatrixCanvas c, PhoneStatus status, boolean aodMode) {
            c.clear();
            if (aodMode) {
                c.ring(12f, 12f, 11.2f, 0.9f, 0.22f, false);
                c.ring(12f, 12f, 6.2f, 0.8f, 0.14f, false);
                float a = (time * 0.7f) % (float) (Math.PI * 2.0);
                c.line(12f, 12f, 12f + (float) Math.cos(a) * 10.5f, 12f + (float) Math.sin(a) * 10.5f, 0.65f, false);
                c.set(12, 12, 0.9f);
                return;
            }

            float twoPi = (float) (Math.PI * 2.0);
            for (int y = 0; y < MatrixCanvas.SIZE; y++) {
                float dy = y - MatrixCanvas.CENTER;
                for (int x = 0; x < MatrixCanvas.SIZE; x++) {
                    if (!MatrixCanvas.inBounds(x, y)) continue;
                    float dx = x - MatrixCanvas.CENTER;
                    float r = (float) Math.sqrt(dx * dx + dy * dy);
                    if (r > 12.2f) continue;

                    float pa = (float) Math.atan2(dy, dx);
                    if (pa < 0f) pa += twoPi;
                    float diff = angle - pa;
                    if (diff < 0f) diff += twoPi;

                    float v = 0f;
                    // Subtle concentric range rings & crosshair
                    float ringOuter = Math.max(0f, 1f - Math.abs(r - 11.4f) * 1.4f) * 0.18f;
                    float ringMid = Math.max(0f, 1f - Math.abs(r - 6.2f) * 1.5f) * 0.14f;
                    v = Math.max(ringOuter, ringMid);

                    // Radar sweep sector (1.35 rad fading tail)
                    if (diff < 1.35f && r > 0.8f) {
                        float trail = 1f - (diff / 1.35f);
                        float sweep = trail * trail * trail * 0.68f;
                        // Bright crisp leading beam
                        if (diff < 0.14f) {
                            sweep = Math.max(sweep, (1f - diff / 0.14f) * 0.95f);
                        }
                        v = Math.max(v, sweep);
                    }
                    c.set(x, y, v);
                }
            }

            // Center emitter pulse
            float pulse = 0.75f + 0.25f * (float) Math.sin(time * 3.5f);
            c.disc(12f, 12f, 1.05f, pulse, false);

            // Pinged blips
            for (int i = 0; i < bx.length; i++) {
                if (bPing[i] > 0.08f) {
                    c.softBlob(bx[i], by[i], 1.7f, bPing[i] * 0.95f, true);
                    c.aaDot(bx[i], by[i], bPing[i], true);
                }
            }
        }
    }

    // =========================================================================
    // 2. Лава-лампа (Метаболы)
    // =========================================================================
    private static final class LavaLampEffect implements GlyphEffect {
        private float t = 0f;

        @Override public String id() { return "idle_lava"; }
        @Override public String title() { return "Лава-лампа"; }
        @Override public String subtitle() { return "Плавные органические метаболы с мягким свечением"; }

        @Override public void reset() { t = 0f; }

        @Override
        public void step(float dt, long nowMs, PhoneStatus status) {
            t += dt;
        }

        @Override
        public void render(MatrixCanvas c, PhoneStatus status, boolean aodMode) {
            c.clear();
            float time = aodMode ? t * 0.5f : t;

            // 5 smoothly drifting blobs inside the circular dish
            float[] cx = {
                    12f + (float) Math.sin(time * 0.61f) * 5.2f,
                    12f + (float) Math.cos(time * 0.47f + 1.2f) * 6.0f,
                    12f + (float) Math.sin(time * 0.83f + 2.4f) * 4.5f,
                    12f + (float) Math.cos(time * 0.38f + 4.1f) * 5.5f,
                    12f + (float) Math.sin(time * 0.53f + 5.0f) * 3.0f
            };
            float[] cy = {
                    12f + (float) Math.cos(time * 0.43f) * 6.2f,
                    12f + (float) Math.sin(time * 0.59f + 0.7f) * 5.4f,
                    12f + (float) Math.cos(time * 0.71f + 3.1f) * 5.8f,
                    12f + (float) Math.sin(time * 0.34f + 2.0f) * 6.0f,
                    12f + (float) Math.cos(time * 0.67f + 1.5f) * 3.8f
            };
            float[] rad = { 13.5f, 11.5f, 9.5f, 12.0f, 8.5f };

            float aodScale = aodMode ? 0.55f : 1.0f;
            for (int y = 0; y < MatrixCanvas.SIZE; y++) {
                for (int x = 0; x < MatrixCanvas.SIZE; x++) {
                    if (!MatrixCanvas.inBounds(x, y)) continue;
                    float field = 0f;
                    for (int i = 0; i < 5; i++) {
                        float dx = x - cx[i];
                        float dy = y - cy[i];
                        field += rad[i] / (dx * dx + dy * dy + 2.2f);
                    }
                    // Smooth metaball threshold with bright inner core
                    if (field > 0.72f) {
                        float v = (field - 0.72f) * 1.15f;
                        // Subtle edge highlight + lush core
                        float smooth = MatrixCanvas.clamp01(v);
                        float shaped = smooth * (0.45f + 0.55f * smooth);
                        c.set(x, y, shaped * aodScale);
                    }
                }
            }
        }
    }

    // =========================================================================
    // 3. Космос / Варп + падающие метеоры
    // =========================================================================
    private static final class WarpStarsEffect implements GlyphEffect {
        private static final int STAR_COUNT = 34;
        private final float[] sx = new float[STAR_COUNT];
        private final float[] sy = new float[STAR_COUNT];
        private final float[] sz = new float[STAR_COUNT];
        private float meteorT = -1f;
        private float mx0, my0, mdx, mdy;
        private float nextMeteor = 2.0f;
        private final Random rng = new Random(303);

        WarpStarsEffect() {
            reset();
        }

        @Override public String id() { return "idle_warp"; }
        @Override public String title() { return "Космос / Варп"; }
        @Override public String subtitle() { return "Полёт сквозь звёздное поле и редкие метеоры"; }

        @Override
        public void reset() {
            for (int i = 0; i < STAR_COUNT; i++) {
                spawnStar(i, true);
            }
            meteorT = -1f;
            nextMeteor = 2.5f;
        }

        private void spawnStar(int i, boolean randomDepth) {
            float a = rng.nextFloat() * (float) (Math.PI * 2.0);
            float spread = 0.28f + rng.nextFloat() * 0.95f;
            sx[i] = (float) Math.cos(a) * spread;
            sy[i] = (float) Math.sin(a) * spread;
            sz[i] = randomDepth ? (0.15f + rng.nextFloat() * 0.95f) : (0.95f + rng.nextFloat() * 0.25f);
        }

        @Override
        public void step(float dt, long nowMs, PhoneStatus status) {
            float speed = 0.42f;
            for (int i = 0; i < STAR_COUNT; i++) {
                sz[i] -= dt * speed;
                if (sz[i] <= 0.07f) {
                    spawnStar(i, false);
                }
            }

            if (meteorT >= 0f) {
                meteorT += dt * 1.9f;
                if (meteorT > 1.35f) {
                    meteorT = -1f;
                    nextMeteor = 3.2f + rng.nextFloat() * 4.5f;
                }
            } else {
                nextMeteor -= dt;
                if (nextMeteor <= 0f) {
                    meteorT = 0f;
                    float a = rng.nextFloat() * (float) (Math.PI * 2.0);
                    float perp = a + (float) (Math.PI * 0.5);
                    float offset = (rng.nextFloat() - 0.5f) * 9.0f;
                    mx0 = 12f - (float) Math.cos(a) * 12f + (float) Math.cos(perp) * offset;
                    my0 = 12f - (float) Math.sin(a) * 12f + (float) Math.sin(perp) * offset;
                    mdx = (float) Math.cos(a) * 24f;
                    mdy = (float) Math.sin(a) * 24f;
                }
            }
        }

        @Override
        public void render(MatrixCanvas c, PhoneStatus status, boolean aodMode) {
            c.clear();
            float aodMul = aodMode ? 0.55f : 1.0f;
            for (int i = 0; i < STAR_COUNT; i++) {
                float invZ = 1f / sz[i];
                float px = MatrixCanvas.CENTER + sx[i] * invZ * 4.2f;
                float py = MatrixCanvas.CENTER + sy[i] * invZ * 4.2f;
                float prevInvZ = 1f / (sz[i] + 0.085f);
                float ox = MatrixCanvas.CENTER + sx[i] * prevInvZ * 4.2f;
                float oy = MatrixCanvas.CENTER + sy[i] * prevInvZ * 4.2f;

                float bright = MatrixCanvas.clamp01((1.1f - sz[i]) * 1.15f) * aodMul;
                if (!aodMode && sz[i] < 0.55f) {
                    c.line(ox, oy, px, py, bright * 0.45f, true);
                }
                c.aaDot(px, py, bright, true);
            }

            // Shooting meteor
            if (!aodMode && meteorT >= 0f && meteorT <= 1.25f) {
                float hx = mx0 + mdx * meteorT;
                float hy = my0 + mdy * meteorT;
                for (int k = 0; k < 7; k++) {
                    float bt = meteorT - k * 0.032f;
                    if (bt < 0f) continue;
                    float tx = mx0 + mdx * bt;
                    float ty = my0 + mdy * bt;
                    float v = (1f - k / 7f);
                    c.aaDot(tx, ty, v * v, true);
                }
                c.softBlob(hx, hy, 1.4f, 1.0f, true);
            }
        }
    }

    // =========================================================================
    // 4. Цифровой дождь (Matrix)
    // =========================================================================
    private static final class DigitalRainEffect implements GlyphEffect {
        private final float[] headY = new float[MatrixCanvas.SIZE];
        private final float[] speed = new float[MatrixCanvas.SIZE];
        private final int[] tailLen = new int[MatrixCanvas.SIZE];
        private final float[] flicker = new float[MatrixCanvas.COUNT];
        private float flickerClock = 0f;
        private final Random rng = new Random(404);

        DigitalRainEffect() {
            reset();
        }

        @Override public String id() { return "idle_rain"; }
        @Override public String title() { return "Цифровой дождь"; }
        @Override public String subtitle() { return "Каскад падающих потоков с яркими искрами"; }

        @Override
        public void reset() {
            for (int x = 0; x < MatrixCanvas.SIZE; x++) {
                headY[x] = -rng.nextFloat() * 24f;
                speed[x] = 6.5f + rng.nextFloat() * 9.5f;
                tailLen[x] = 5 + rng.nextInt(8);
            }
            for (int i = 0; i < flicker.length; i++) {
                flicker[i] = 0.72f + rng.nextFloat() * 0.28f;
            }
        }

        @Override
        public void step(float dt, long nowMs, PhoneStatus status) {
            for (int x = 0; x < MatrixCanvas.SIZE; x++) {
                headY[x] += speed[x] * dt;
                if (headY[x] - tailLen[x] > MatrixCanvas.SIZE + 2) {
                    headY[x] = -2f - rng.nextFloat() * 12f;
                    speed[x] = 6.0f + rng.nextFloat() * 10.0f;
                    tailLen[x] = 5 + rng.nextInt(9);
                }
            }
            flickerClock += dt;
            if (flickerClock > 0.08f) {
                flickerClock = 0f;
                for (int k = 0; k < 20; k++) {
                    int idx = rng.nextInt(MatrixCanvas.COUNT);
                    flicker[idx] = 0.55f + rng.nextFloat() * 0.45f;
                }
            }
        }

        @Override
        public void render(MatrixCanvas c, PhoneStatus status, boolean aodMode) {
            c.clear();
            float aodMul = aodMode ? 0.55f : 1.0f;
            for (int x = 0; x < MatrixCanvas.SIZE; x++) {
                float hy = headY[x];
                int len = tailLen[x];
                for (int y = 0; y < MatrixCanvas.SIZE; y++) {
                    if (!MatrixCanvas.inBounds(x, y)) continue;
                    float dist = hy - y;
                    if (dist >= -0.5f && dist <= len) {
                        float v;
                        if (dist < 0.8f) {
                            v = 1.0f - Math.max(0f, -dist) * 0.8f; // bright head
                        } else {
                            float t = 1f - (dist / len);
                            v = t * t * 0.68f * flicker[y * MatrixCanvas.SIZE + x];
                        }
                        c.set(x, y, v * aodMul);
                    }
                }
            }
        }
    }

    // =========================================================================
    // 5. 3D-пончик (FurMark-style spinning shaded 3D torus with Z-buffer)
    // =========================================================================
    private static final class Donut3DEffect implements GlyphEffect {
        private float angleA = 0.65f;
        private float angleB = 0.35f;
        private float time = 0f;
        private final float[] zBuf = new float[MatrixCanvas.COUNT];

        @Override public String id() { return "idle_donut3d"; }
        @Override public String title() { return "3D-пончик"; }
        @Override public String subtitle() { return "Вращающийся 3D-тор с освещением и фактурой в стиле FurMark"; }

        @Override
        public void reset() {
            angleA = 0.65f;
            angleB = 0.35f;
            time = 0f;
        }

        @Override
        public void step(float dt, long nowMs, PhoneStatus status) {
            time += dt;
            angleA += dt * 1.35f;
            angleB += dt * 0.82f;
        }

        @Override
        public void render(MatrixCanvas c, PhoneStatus status, boolean aodMode) {
            c.clear();
            java.util.Arrays.fill(zBuf, 0f);

            float sinA = (float) Math.sin(angleA);
            float cosA = (float) Math.cos(angleA);
            float sinB = (float) Math.sin(angleB);
            float cosB = (float) Math.cos(angleB);

            final float r1 = 0.98f;   // tube radius
            final float r2 = 1.98f;   // major radius
            final float k2 = 5.6f;    // camera distance
            final float k1 = 12.6f;   // compact scale so full 3D torus floats cleanly inside circle
            final float aodMul = aodMode ? 0.58f : 1.0f;

            // Fine parametric sampling over torus angles (theta = tube, phi = ring)
            for (float theta = 0f; theta < 6.2832f; theta += 0.085f) {
                float cosT = (float) Math.cos(theta);
                float sinT = (float) Math.sin(theta);

                for (float phi = 0f; phi < 6.2832f; phi += 0.036f) {
                    float cosP = (float) Math.cos(phi);
                    float sinP = (float) Math.sin(phi);

                    float circleX = r2 + r1 * cosT;
                    float circleY = r1 * sinT;

                    // 3D rotated coordinates
                    float x = circleX * (cosB * cosP + sinA * sinB * sinP) - circleY * cosA * sinB;
                    float y = circleX * (sinB * cosP - sinA * cosB * sinP) + circleY * cosA * cosB;
                    float z = k2 + cosA * circleX * sinP + circleY * sinA;
                    float ooz = 1f / z;

                    int xp = Math.round(MatrixCanvas.CENTER + k1 * ooz * x);
                    int yp = Math.round(MatrixCanvas.CENTER - k1 * ooz * y);
                    if (xp < 0 || xp >= MatrixCanvas.SIZE || yp < 0 || yp >= MatrixCanvas.SIZE) continue;
                    int idx = yp * MatrixCanvas.SIZE + xp;
                    if (!MatrixCanvas.MASK[idx]) continue;

                    if (ooz > zBuf[idx]) {
                        zBuf[idx] = ooz;

                        // Surface normal components rotated into view space
                        float nx = cosT * (cosB * cosP + sinA * sinB * sinP) - sinT * cosA * sinB;
                        float ny = cosT * (sinB * cosP - sinA * cosB * sinP) + sinT * cosA * cosB;
                        float nz = cosA * cosT * sinP + sinT * sinA;

                        // Directional key light from top-left-front (-0.35, 0.72, -0.60)
                        float lum = -0.35f * nx + 0.72f * ny - 0.60f * nz;
                        // Subtle FurMark-style furry spiral texture along the torus surface
                        float fur = 0.88f + 0.12f * (float) Math.sin(phi * 9f + theta * 5f + time * 1.5f);
                        // Rim light + specular highlight for crisp 3D depth on monochrome LEDs
                        float diffuse = Math.max(0f, lum);
                        float spec = (float) Math.pow(diffuse, 4.0) * 0.42f;
                        float rim = (1f - Math.abs(nz)) * 0.14f;

                        float shade = MatrixCanvas.clamp01((0.12f + diffuse * 0.78f + spec + rim) * fur);
                        c.buf[idx] = shade * aodMul;
                    }
                }
            }
        }
    }
}
