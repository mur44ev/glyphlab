package dev.mur4ev.glyphmatrix;

import java.util.Random;

/**
 * 4 Interactive Idle + Glyph Button effects:
 *   0. Рябь и ударная волна (Calm water drops + hold charges core + release/long-press fires shockwave)
 *   1. Реактор (Spinning 3-blade core + hold revs turbine to overload flash & vibration)
 *   2. Плазменный магнит (Drifting sparks + hold pulls into swirling vortex + release explodes outward)
 *   3. Костёр и салют (Crackling embers + hold fans roaring fire + release/long-press launches fireworks)
 */
public final class InteractiveEffects {

    public static GlyphEffect[] createAll() {
        return new GlyphEffect[]{
                new RippleShockwaveEffect(),
                new ReactorEffect(),
                new PlasmaMagnetEffect(),
                new BonfireFireworkEffect()
        };
    }

    public static GlyphEffect create(int index) {
        switch (index) {
            case 1: return new ReactorEffect();
            case 2: return new PlasmaMagnetEffect();
            case 3: return new BonfireFireworkEffect();
            default: return new RippleShockwaveEffect();
        }
    }

    // =========================================================================
    // 1. Рябь и ударная волна
    // =========================================================================
    private static final class RippleShockwaveEffect implements GlyphEffect {
        private static final int MAX_RINGS = 10;
        private final float[] rx = new float[MAX_RINGS];
        private final float[] ry = new float[MAX_RINGS];
        private final float[] rad = new float[MAX_RINGS];
        private final float[] spd = new float[MAX_RINGS];
        private final float[] str = new float[MAX_RINGS];
        private final float[] wid = new float[MAX_RINGS];
        private final boolean[] active = new boolean[MAX_RINGS];

        private boolean holding = false;
        private float charge = 0f;
        private float dropTimer = 0.6f;
        private float flash = 0f;
        private float time = 0f;
        private final Random rng = new Random(501);

        RippleShockwaveEffect() { reset(); }

        @Override public String id() { return "int_ripple"; }
        @Override public String title() { return "Рябь и волна"; }
        @Override public String subtitle() { return "Спокойные капли; удержание копит заряд, отпускание — ударная волна"; }

        @Override
        public void reset() {
            for (int i = 0; i < MAX_RINGS; i++) active[i] = false;
            holding = false;
            charge = 0f;
            flash = 0f;
            dropTimer = 0.4f;
            time = 0f;
            spawnRing(12f, 12f, 5.5f, 0.7f, 1.3f);
        }

        private void spawnRing(float x, float y, float speed, float strength, float width) {
            for (int i = 0; i < MAX_RINGS; i++) {
                if (!active[i]) {
                    rx[i] = x;
                    ry[i] = y;
                    rad[i] = 0.4f;
                    spd[i] = speed;
                    str[i] = strength;
                    wid[i] = width;
                    active[i] = true;
                    return;
                }
            }
            // Overwrite oldest (largest radius)
            int best = 0;
            for (int i = 1; i < MAX_RINGS; i++) {
                if (rad[i] > rad[best]) best = i;
            }
            rx[best] = x; ry[best] = y; rad[best] = 0.4f;
            spd[best] = speed; str[best] = strength; wid[best] = width;
            active[best] = true;
        }

        private void fireShockwave(float power) {
            float p = Math.max(0.45f, power);
            spawnRing(12f, 12f, 11.5f + p * 8f, 1.0f, 1.9f + p * 1.1f);
            spawnRing(12f, 12f, 7.5f + p * 4f, 0.85f, 1.4f);
            flash = Math.min(1f, 0.55f + p * 0.45f);
        }

        @Override
        public void onButtonDown() {
            holding = true;
        }

        @Override
        public void onButtonUp() {
            if (holding) {
                holding = false;
                fireShockwave(charge);
                charge = 0f;
            }
        }

        @Override
        public void onLongPress() {
            fireShockwave(1.0f);
            charge = 0.35f;
        }

        @Override
        public void step(float dt, long nowMs, PhoneStatus status) {
            time += dt;
            if (holding) {
                charge = Math.min(1f, charge + dt * 0.95f);
            } else {
                charge = Math.max(0f, charge - dt * 2.5f);
            }
            flash = Math.max(0f, flash - dt * 3.2f);

            // Ambient calm water drops
            dropTimer -= dt;
            if (dropTimer <= 0f && !holding) {
                dropTimer = 1.15f + rng.nextFloat() * 1.4f;
                float a = rng.nextFloat() * (float) (Math.PI * 2.0);
                float r = rng.nextFloat() * 7.2f;
                spawnRing(12f + (float) Math.cos(a) * r, 12f + (float) Math.sin(a) * r,
                        4.8f + rng.nextFloat() * 2.2f, 0.72f, 1.25f);
            }

            for (int i = 0; i < MAX_RINGS; i++) {
                if (!active[i]) continue;
                rad[i] += spd[i] * dt;
                str[i] *= (float) Math.exp(-dt * 0.95);
                if (rad[i] > 20f || str[i] < 0.04f) {
                    active[i] = false;
                }
            }
        }

        @Override
        public void render(MatrixCanvas c, PhoneStatus status, boolean aodMode) {
            c.clear();
            if (aodMode) {
                c.ring(12f, 12f, 8.5f, 1.1f, 0.32f, false);
                c.ring(12f, 12f, 4.0f, 1.0f, 0.45f, false);
                c.disc(12f, 12f, 1.0f, 0.6f, false);
                return;
            }

            for (int i = 0; i < MAX_RINGS; i++) {
                if (!active[i]) continue;
                c.ring(rx[i], ry[i], rad[i], wid[i], str[i], true);
            }

            // Center charging orb while holding button
            if (charge > 0.02f) {
                float jitter = (float) Math.sin(time * 38f) * 0.35f * charge;
                float coreR = 1.2f + charge * 4.4f + jitter;
                c.softBlob(12f, 12f, coreR + 2.0f, 0.45f + charge * 0.55f, true);
                c.disc(12f, 12f, Math.max(1f, coreR * 0.6f), 1.0f, true);
                // Contracting suction ring
                float pullR = 11.5f * (1f - (time * 1.4f % 1f));
                c.ring(12f, 12f, pullR, 1.0f, charge * 0.65f, true);
            } else {
                // Gentle calm breathing dot in center
                float breathe = 0.25f + 0.15f * (float) Math.sin(time * 2.1f);
                c.softBlob(12f, 12f, 1.8f, breathe, true);
            }

            if (flash > 0.01f) {
                c.softBlob(12f, 12f, 7.5f, flash * 0.75f, true);
            }
        }
    }

    // =========================================================================
    // 2. Реактор (турбина с разгоном до перегрузки)
    // =========================================================================
    private static final class ReactorEffect implements GlyphEffect {
        private float angle = 0f;
        private float rpm = 1.4f; // rad/s
        private float heat = 0f;
        private float chargeBoost = 0f; // 0..1 from charging speed
        private float overloadFlash = 0f;
        private boolean holding = false;
        private float time = 0f;

        @Override public String id() { return "int_reactor"; }
        @Override public String title() { return "Реактор"; }
        @Override public String subtitle() { return "Крутится быстрее от мощности зарядки; удержание разгоняет до перегрузки"; }

        @Override
        public void reset() {
            angle = 0f;
            rpm = 1.4f;
            heat = 0f;
            chargeBoost = 0f;
            overloadFlash = 0f;
            holding = false;
            time = 0f;
        }

        @Override public void onButtonDown() { holding = true; }
        @Override public void onButtonUp() { holding = false; }

        @Override
        public void onLongPress() {
            rpm = 22.0f;
            heat = 1.0f;
            overloadFlash = 1.0f;
        }

        @Override
        public void step(float dt, long nowMs, PhoneStatus status) {
            time += dt;

            // Compute base fan RPM from charging speed (Watts / ChargeTier)
            float baseRpm = 1.4f;
            float targetChargeHeat = 0f;
            if (status != null && status.isCharging) {
                if (status.chargeTier == PhoneStatus.ChargeTier.FULL) {
                    baseRpm = 2.2f;
                    targetChargeHeat = 0.12f;
                } else if (status.chargeWatts > 0.5f) {
                    // Smoothly scale fan speed from ~2.6 rad/s (5W) up to ~14.5 rad/s (60W+)
                    float wNorm = MatrixCanvas.clamp01((status.chargeWatts - 3f) / 52f);
                    baseRpm = 2.6f + wNorm * 12.2f;
                    targetChargeHeat = 0.15f + wNorm * 0.55f;
                } else if (status.chargeTier == PhoneStatus.ChargeTier.TURBO) {
                    baseRpm = 13.5f;
                    targetChargeHeat = 0.65f;
                } else if (status.chargeTier == PhoneStatus.ChargeTier.FAST) {
                    baseRpm = 6.8f;
                    targetChargeHeat = 0.35f;
                } else if (status.chargeTier == PhoneStatus.ChargeTier.SLOW) {
                    baseRpm = 3.0f;
                    targetChargeHeat = 0.15f;
                }
            }
            chargeBoost += (targetChargeHeat - chargeBoost) * Math.min(1f, dt * 2.5f);

            if (holding) {
                rpm = Math.min(23.0f, rpm + dt * 10.5f);
                heat = Math.min(1f, heat + dt * 0.82f);
                if (heat >= 0.99f && overloadFlash <= 0.1f) {
                    overloadFlash = 1.0f;
                }
            } else {
                rpm += (baseRpm - rpm) * Math.min(1f, dt * 1.65f);
                heat += (targetChargeHeat - heat) * Math.min(1f, dt * 1.2f);
            }
            overloadFlash = Math.max(0f, overloadFlash - dt * 2.2f);
            angle += rpm * dt;
        }

        @Override
        public void render(MatrixCanvas c, PhoneStatus status, boolean aodMode) {
            c.clear();
            float a0 = aodMode ? (time * 0.5f) : angle;
            float aodMul = aodMode ? 0.5f : 1.0f;

            // Subtle shake near overload
            float sx = (!aodMode && heat > 0.6f) ? (float) Math.sin(time * 55f) * (heat - 0.6f) * 1.1f : 0f;
            float sy = (!aodMode && heat > 0.6f) ? (float) Math.cos(time * 63f) * (heat - 0.6f) * 1.1f : 0f;
            float cx = 12f + sx;
            float cy = 12f + sy;

            // Outer containment ring (brightens with heat)
            c.ring(cx, cy, 11.2f, 1.05f, (0.28f + heat * 0.62f) * aodMul, false);

            // 3 turbine blades / energy arcs
            int blades = 3;
            for (int y = 0; y < MatrixCanvas.SIZE; y++) {
                float dy = y - cy;
                for (int x = 0; x < MatrixCanvas.SIZE; x++) {
                    if (!MatrixCanvas.inBounds(x, y)) continue;
                    float dx = x - cx;
                    float r = (float) Math.sqrt(dx * dx + dy * dy);
                    if (r < 2.3f || r > 10.6f) continue;

                    // Spiral twist proportional to radius
                    float ang = (float) Math.atan2(dy, dx) - a0 + r * (0.09f + heat * 0.08f);
                    float wave = (float) Math.cos(ang * blades);
                    float bladeWidth = 0.58f - heat * 0.28f;
                    if (wave > bladeWidth) {
                        float t = (wave - bladeWidth) / (1f - bladeWidth);
                        float radial = 1f - Math.abs(r - 6.6f) / 4.8f;
                        float v = t * Math.max(0.25f, radial) * (0.68f + heat * 0.32f) * aodMul;
                        c.max(x, y, v);
                    }
                }
            }

            // Inner glowing core
            float corePulse = 0.72f + 0.22f * (float) Math.sin(time * (3.2f + heat * 14f));
            c.softBlob(cx, cy, 3.2f + heat * 2.2f, corePulse * aodMul, true);
            c.disc(cx, cy, 1.6f + heat * 0.9f, 0.95f * aodMul, true);

            // Overload discharge flash
            if (!aodMode && overloadFlash > 0.02f) {
                c.ring(12f, 12f, 2f + (1f - overloadFlash) * 11f, 2.2f, overloadFlash, true);
                c.softBlob(12f, 12f, 9f, overloadFlash * 0.55f, true);
            }

            // Subtle charging energy sparks around rim when charging fast/turbo
            if (!aodMode && chargeBoost > 0.25f) {
                int sparks = chargeBoost > 0.5f ? 4 : 2;
                for (int i = 0; i < sparks; i++) {
                    float a = -angle * 1.4f + i * (float) (Math.PI * 2.0 / sparks);
                    c.aaDot(12f + (float) Math.cos(a) * 11.4f, 12f + (float) Math.sin(a) * 11.4f,
                            0.55f + chargeBoost * 0.45f, true);
                }
            }
        }
    }

    // =========================================================================
    // 3. Плазменный магнит (искры, воронка при удержании, взрыв при отпускании)
    // =========================================================================
    private static final class PlasmaMagnetEffect implements GlyphEffect {
        private static final int N = 28;
        private final float[] px = new float[N];
        private final float[] py = new float[N];
        private final float[] vx = new float[N];
        private final float[] vy = new float[N];
        private final float[] br = new float[N];

        private boolean holding = false;
        private float pullTime = 0f;
        private float burstGlow = 0f;
        private final Random rng = new Random(707);

        PlasmaMagnetEffect() { reset(); }

        @Override public String id() { return "int_magnet"; }
        @Override public String title() { return "Плазменный магнит"; }
        @Override public String subtitle() { return "Блуждающие искры; удержание затягивает в воронку, отпускание — взрыв"; }

        @Override
        public void reset() {
            holding = false;
            pullTime = 0f;
            burstGlow = 0f;
            for (int i = 0; i < N; i++) {
                float a = rng.nextFloat() * (float) (Math.PI * 2.0);
                float r = 2.0f + rng.nextFloat() * 8.5f;
                px[i] = 12f + (float) Math.cos(a) * r;
                py[i] = 12f + (float) Math.sin(a) * r;
                vx[i] = (rng.nextFloat() - 0.5f) * 5.0f;
                vy[i] = (rng.nextFloat() - 0.5f) * 5.0f;
                br[i] = 0.55f + rng.nextFloat() * 0.45f;
            }
        }

        private void explode(float power) {
            float boost = 14.0f + power * 18.0f;
            for (int i = 0; i < N; i++) {
                float dx = px[i] - 12f;
                float dy = py[i] - 12f;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float a = (d > 0.25f) ? (float) Math.atan2(dy, dx) : (rng.nextFloat() * (float) (Math.PI * 2.0));
                float spd = boost * (0.65f + rng.nextFloat() * 0.65f);
                vx[i] = (float) Math.cos(a) * spd;
                vy[i] = (float) Math.sin(a) * spd;
            }
            burstGlow = 1.0f;
        }

        @Override public void onButtonDown() { holding = true; }

        @Override
        public void onButtonUp() {
            if (holding) {
                holding = false;
                explode(Math.min(1f, pullTime * 0.9f));
                pullTime = 0f;
            }
        }

        @Override
        public void onLongPress() {
            explode(1.0f);
            pullTime = 0f;
        }

        @Override
        public void step(float dt, long nowMs, PhoneStatus status) {
            if (holding) pullTime = Math.min(2f, pullTime + dt);
            burstGlow = Math.max(0f, burstGlow - dt * 2.8f);

            for (int i = 0; i < N; i++) {
                float dx = 12f - px[i];
                float dy = 12f - py[i];
                float d = (float) Math.sqrt(dx * dx + dy * dy) + 0.001f;

                if (holding) {
                    // Strong inward pull + tangential swirl
                    float pull = 36f + pullTime * 22f;
                    float swirl = 18f;
                    vx[i] += (dx / d * pull - dy / d * swirl) * dt;
                    vy[i] += (dy / d * pull + dx / d * swirl) * dt;
                    vx[i] *= (float) Math.exp(-dt * 2.4);
                    vy[i] *= (float) Math.exp(-dt * 2.4);
                } else {
                    // Gentle idle wandering inside the circle
                    vx[i] += (rng.nextFloat() - 0.5f) * 14f * dt;
                    vy[i] += (rng.nextFloat() - 0.5f) * 14f * dt;
                    // Soft damping back to calm cruise speed
                    float spd = (float) Math.sqrt(vx[i] * vx[i] + vy[i] * vy[i]);
                    if (spd > 4.2f) {
                        float damp = (float) Math.exp(-dt * 2.1);
                        vx[i] *= damp;
                        vy[i] *= damp;
                    }
                }

                px[i] += vx[i] * dt;
                py[i] += vy[i] * dt;

                // Bounce off circular boundary (radius 11.2)
                float bx = px[i] - 12f;
                float by = py[i] - 12f;
                float brDist = (float) Math.sqrt(bx * bx + by * by);
                if (brDist > 11.1f) {
                    float nx = bx / brDist;
                    float ny = by / brDist;
                    px[i] = 12f + nx * 11.0f;
                    py[i] = 12f + ny * 11.0f;
                    float dot = vx[i] * nx + vy[i] * ny;
                    if (dot > 0f) {
                        vx[i] -= 1.75f * dot * nx;
                        vy[i] -= 1.75f * dot * ny;
                    }
                }
            }
        }

        @Override
        public void render(MatrixCanvas c, PhoneStatus status, boolean aodMode) {
            c.clear();
            float aodMul = aodMode ? 0.55f : 1.0f;
            for (int i = 0; i < N; i++) {
                float speed = (float) Math.sqrt(vx[i] * vx[i] + vy[i] * vy[i]);
                if (!aodMode && speed > 5.0f) {
                    c.line(px[i] - vx[i] * 0.08f, py[i] - vy[i] * 0.08f, px[i], py[i], br[i] * 0.45f, true);
                }
                c.aaDot(px[i], py[i], br[i] * aodMul, true);
                if (!aodMode && (holding || speed > 8f)) {
                    c.softBlob(px[i], py[i], 1.3f, br[i] * 0.35f, true);
                }
            }

            if (!aodMode && holding) {
                float core = Math.min(1f, 0.35f + pullTime * 0.6f);
                c.softBlob(12f, 12f, 2.5f + core * 2.5f, core, true);
            }
            if (!aodMode && burstGlow > 0.02f) {
                c.ring(12f, 12f, (1f - burstGlow) * 12f, 1.8f, burstGlow * 0.9f, true);
            }
        }
    }

    // =========================================================================
    // 4. Костёр и салют (тлеющие угли + раздувание пламени + запуск фейерверка)
    // =========================================================================
    private static final class BonfireFireworkEffect implements GlyphEffect {
        private static final int MAX_SPARKS = 44;
        private final float[] sx = new float[MAX_SPARKS];
        private final float[] sy = new float[MAX_SPARKS];
        private final float[] svx = new float[MAX_SPARKS];
        private final float[] svy = new float[MAX_SPARKS];
        private final float[] life = new float[MAX_SPARKS];
        private final float[] maxLife = new float[MAX_SPARKS];

        private boolean holding = false;
        private float stoke = 0f;
        private float time = 0f;
        private float emberTimer = 0f;
        private final Random rng = new Random(808);

        BonfireFireworkEffect() { reset(); }

        @Override public String id() { return "int_fire"; }
        @Override public String title() { return "Костёр и салют"; }
        @Override public String subtitle() { return "Тлеющие угли; удержание раздувает пламя и запускает фейерверк"; }

        @Override
        public void reset() {
            for (int i = 0; i < MAX_SPARKS; i++) life[i] = 0f;
            holding = false;
            stoke = 0f;
            time = 0f;
            emberTimer = 0f;
        }

        private void spawnSpark(float x, float y, float vx, float vy, float duration) {
            for (int i = 0; i < MAX_SPARKS; i++) {
                if (life[i] <= 0f) {
                    sx[i] = x; sy[i] = y; svx[i] = vx; svy[i] = vy;
                    life[i] = duration; maxLife[i] = duration;
                    return;
                }
            }
        }

        private void launchFirework(float cx, float cy) {
            int rays = 14;
            float baseAng = rng.nextFloat() * 0.6f;
            for (int i = 0; i < rays; i++) {
                float a = baseAng + (float) (i * Math.PI * 2.0 / rays);
                float spd = 8.5f + rng.nextFloat() * 4.5f;
                spawnSpark(cx, cy, (float) Math.cos(a) * spd, (float) Math.sin(a) * spd,
                        0.75f + rng.nextFloat() * 0.45f);
            }
        }

        @Override public void onButtonDown() { holding = true; }

        @Override
        public void onButtonUp() {
            if (holding) {
                holding = false;
                launchFirework(12f + (rng.nextFloat() - 0.5f) * 6f, 8.5f + (rng.nextFloat() - 0.5f) * 4f);
            }
        }

        @Override
        public void onLongPress() {
            launchFirework(9f, 8f);
            launchFirework(15.5f, 10f);
        }

        @Override
        public void step(float dt, long nowMs, PhoneStatus status) {
            time += dt;
            if (holding) {
                stoke = Math.min(1f, stoke + dt * 1.4f);
            } else {
                stoke = Math.max(0f, stoke - dt * 0.9f);
            }

            // Rising embers from the campfire
            emberTimer -= dt;
            float rate = holding ? 0.055f : 0.22f;
            if (emberTimer <= 0f) {
                emberTimer = rate;
                float ex = 12f + (rng.nextFloat() - 0.5f) * (5.5f + stoke * 4f);
                float ey = 20.5f - rng.nextFloat() * 2f;
                spawnSpark(ex, ey, (rng.nextFloat() - 0.5f) * 2.6f, -(5.5f + stoke * 6.5f),
                        0.9f + rng.nextFloat() * 0.6f);
            }

            for (int i = 0; i < MAX_SPARKS; i++) {
                if (life[i] <= 0f) continue;
                life[i] -= dt;
                sx[i] += svx[i] * dt;
                sy[i] += svy[i] * dt;
                // Gentle gravity for fireworks / drag for embers
                svy[i] += 4.2f * dt;
                svx[i] *= (float) Math.exp(-dt * 1.3);
            }
        }

        @Override
        public void render(MatrixCanvas c, PhoneStatus status, boolean aodMode) {
            c.clear();
            float aodMul = aodMode ? 0.5f : 1.0f;

            // Procedural flickering flame at bottom of circle
            float flameH = (7.2f + stoke * 7.8f) * (aodMode ? 0.7f : 1.0f);
            for (int y = 6; y < MatrixCanvas.SIZE; y++) {
                float hNorm = (23.5f - y) / flameH;
                if (hNorm < 0f || hNorm > 1.25f) continue;
                for (int x = 3; x < MatrixCanvas.SIZE - 3; x++) {
                    if (!MatrixCanvas.inBounds(x, y)) continue;
                    float sway = (float) Math.sin(time * (4.2f + stoke * 4f) - y * 0.42f + x * 0.15f)
                            * (1.1f + hNorm * 1.6f);
                    float dx = Math.abs((x - 12f) + sway);
                    float halfW = (1f - hNorm * 0.78f) * (5.4f + stoke * 2.2f);
                    if (dx < halfW) {
                        float edge = 1f - dx / Math.max(0.5f, halfW);
                        float flick = 0.82f + 0.18f * (float) Math.sin(time * 13f + x * 1.7f + y * 2.3f);
                        float v = edge * (1f - hNorm * 0.62f) * flick * (0.72f + stoke * 0.28f);
                        c.max(x, y, v * aodMul);
                    }
                }
            }

            // Sparks & firework bursts
            if (!aodMode) {
                for (int i = 0; i < MAX_SPARKS; i++) {
                    if (life[i] <= 0f) continue;
                    float t = MatrixCanvas.clamp01(life[i] / maxLife[i]);
                    float twinkle = 0.75f + 0.25f * (float) Math.sin(time * 32f + i * 3.1f);
                    c.aaDot(sx[i], sy[i], t * twinkle, true);
                }
            }
        }
    }
}
