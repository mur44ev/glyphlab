package dev.mur4ev.glyphmatrix;

/** Single kitten toy and the status indicators shared with its always-on frame. */
public final class CatEffects {

    public static GlyphEffect[] createAll() {
        return new GlyphEffect[]{ new KittenMascotEffect() };
    }

    public static GlyphEffect create(int index) {
        return new KittenMascotEffect();
    }

    // --- Crisp detailed top-zone icons ---
    private static final String[] BOLT_3x5 = {
            " ##",
            "## ",
            "###",
            " ##",
            "#  "
    };

    private static final String[] TG_ICON_5x5 = {
            "    #",
            "  ###",
            "##+##",
            "  @##",
            "  # +"
    };

    private static final String[] TT_ICON_5x6 = {
            "  ## ",
            "  #+#",
            "  # +",
            "  #  ",
            "###  ",
            "###  "
    };

    private static final String[] BELL_5x5 = {
            "  #  ",
            " ### ",
            " ### ",
            "#####",
            "  #  "
    };

    private static final String[] HEART_3x3 = {
            "# #",
            "###",
            " # "
    };

    private static final class KittenMascotEffect implements GlyphEffect {
        private final KittenMotion motion = new KittenMotion();
        private final KittenRenderer renderer = new KittenRenderer();
        private final PhoneStatus fallback = new PhoneStatus();
        private float statusOverlayTimer;

        @Override public String id() { return "cat_kitten"; }
        @Override public String title() { return "Котёнок 2.5D"; }
        @Override public String subtitle() {
            return "Следит за самолётиком, ловит ноту и подставляет щёку, когда его гладят";
        }

        @Override public void reset() {
            motion.reset();
            statusOverlayTimer = 0;
        }

        @Override public void onButtonDown() { motion.touch(true); }
        @Override public void onButtonUp() { motion.touch(false); }
        @Override public void onLongPress() { statusOverlayTimer = 3.2f; }

        @Override public void step(float dt, long nowMs, PhoneStatus status) {
            statusOverlayTimer = Math.max(0, statusOverlayTimer - dt);
            if (statusOverlayTimer == 0) motion.step(dt, nowMs, status == null ? fallback : status);
        }

        @Override
        public void render(MatrixCanvas c, PhoneStatus status, boolean aodMode) {
            c.clear();
            PhoneStatus st = (status != null) ? status : fallback;

            if (!aodMode && statusOverlayTimer > 0f) {
                renderStatusOverlay(c, st);
                return;
            }

            PhoneStatus.ChargeTier tier = st.chargeTier;
            boolean turbo = tier == PhoneStatus.ChargeTier.TURBO;
            boolean fast = tier == PhoneStatus.ChargeTier.FAST;
            boolean full = tier == PhoneStatus.ChargeTier.FULL;
            boolean low = tier == PhoneStatus.ChargeTier.LOW;
            boolean charging = st.isCharging && !full;
            boolean music = st.musicPlaying && !aodMode;

            float t = motion.time;
            boolean playingTg = !aodMode && motion.scene == KittenMotion.Scene.PLANE;
            boolean playingTt = !aodMode && motion.scene == KittenMotion.Scene.NOTE;
            boolean playingOther = !aodMode && motion.scene == KittenMotion.Scene.BELL;
            boolean hasUnread = st.unreadCount > 0 || st.notifApp != PhoneStatus.NotifApp.NONE;

            float mul = aodMode ? 0.56f : 1.0f;

            // 1. Edge / Rim charging & music effects
            if (!aodMode) {
                renderRimEffects(c, turbo, fast, full, music);
            }

            // 2. TOP STATUS ZONE (y = 1..6, dead-center on x = 12)
            if (!playingTg && !playingTt && (aodMode || motion.scene != KittenMotion.Scene.MOTE)) {
                if (playingOther) {
                    float pulse = 0.55f + 0.45f * (float) Math.sin(t * 9f);
                    c.drawPattern(BELL_5x5, 10, 2, pulse);
                } else if (!aodMode && motion.pet > 0.15f) {
                    renderTopPetHearts(c);
                } else if (charging) {
                    int w = Math.round(st.chargeWatts);
                    if (w > 0) {
                        c.drawText3x5Centered(Math.min(99, w) + "W", 1, 0.92f * mul);
                    } else {
                        c.drawPattern(BOLT_3x5, 11, 1, 0.90f * mul);
                    }
                } else if (hasUnread) {
                    float blink = aodMode ? 0.72f : (0.35f + 0.65f * (float) Math.sin(t * 3.8f));
                    if (st.notifApp == PhoneStatus.NotifApp.TELEGRAM) {
                        c.drawPattern(TG_ICON_5x5, 10, 1, blink);
                    } else if (st.notifApp == PhoneStatus.NotifApp.TIKTOK) {
                        c.drawPattern(TT_ICON_5x6, 9, 1, blink * 0.32f);
                        c.drawPattern(TT_ICON_5x6, 11, 1, blink * 0.32f);
                        c.drawPattern(TT_ICON_5x6, 10, 1, blink);
                    } else {
                        c.drawPattern(BELL_5x5, 10, 1, blink);
                    }
                } else if (music) {
                    drawTopEqualizer(c, 5, 0.85f);
                } else if (full) {
                    c.rect(9, 2, 7, 3, 0.90f * mul);
                    c.max(16, 3, 0.90f * mul);
                } else if (low) {
                    boolean show = aodMode || (Math.sin(t * 4.5f) > -0.2);
                    if (show) {
                        c.rect(9, 2, 7, 3, 0.85f * mul);
                        c.clearRect(10, 3, 5, 1);
                        c.max(16, 3, 0.85f * mul);
                        c.max(10, 3, 1.0f * mul);
                    }
                }
            }

            renderer.draw(c, motion, aodMode);
            if (!aodMode && motion.scene == KittenMotion.Scene.NAP
                    && motion.age > 1.5f && motion.age < 5.3f) {
                float p = ((motion.age - 1.5f) / 1.9f) % 1;
                c.drawChar3x5('Z', 17, Math.round(8 - 4 * p), (float) Math.sin(p * Math.PI) * .85f);
            }
        }

        private void renderRimEffects(MatrixCanvas c, boolean turbo, boolean fast, boolean full, boolean music) {
            float t = motion.time;
            if (turbo) {
                float a1 = t * 6.5f;
                float a2 = a1 + (float) Math.PI;
                for (int k = 0; k < 14; k++) {
                    float f = 1f - k / 14f;
                    c.aaDot(12f + (float) Math.cos(a1 - k * 0.12f) * 11.5f,
                            12f + (float) Math.sin(a1 - k * 0.12f) * 11.5f, f * 0.95f, true);
                    c.aaDot(12f + (float) Math.cos(a2 - k * 0.12f) * 11.5f,
                            12f + (float) Math.sin(a2 - k * 0.12f) * 11.5f, f * 0.95f, true);
                }
            } else if (fast) {
                for (int i = 0; i < 4; i++) {
                    float p = (t * 1.45f + i * 0.25f) % 1.0f;
                    float y = 20.5f - p * 15.5f;
                    float v = (float) Math.sin(p * Math.PI) * 0.72f;
                    c.aaDot(1.4f, y, v, true);
                    c.aaDot(1.4f, y + 1.1f, v * 0.45f, true);
                    c.aaDot(23.6f, y, v, true);
                    c.aaDot(23.6f, y + 1.1f, v * 0.45f, true);
                }
            } else if (full) {
                c.ring(12f, 12f, 11.6f, 0.7f, 0.26f, false);
            }

            if (music && !turbo) {
                float beat = (float) Math.pow(0.5f + 0.5f * Math.sin(t * 8.0f), 3.0);
                c.ring(12f, 12f, 11.6f, 0.7f, beat * 0.30f, true);
            }
        }

        private void renderTopPetHearts(MatrixCanvas c) {
            float t = motion.petTime;
            float p1 = (t * 0.85f) % 1.0f;
            float p2 = (t * 0.85f + 0.5f) % 1.0f;
            float a1 = (0.30f + 0.70f * (float) Math.sin(p1 * Math.PI)) * motion.pet;
            c.drawPattern(HEART_3x3, 11, Math.round(5.0f - p1 * 3.5f), a1);
            c.aaDot(7.5f + (float) Math.sin(t * 6f) * 1.2f, 5.8f - p2 * 3.8f,
                    (float) Math.sin(p2 * Math.PI) * motion.pet * 0.85f, true);
            c.aaDot(16.5f - (float) Math.sin(t * 6f) * 1.2f, 5.8f - p2 * 3.8f,
                    (float) Math.sin(p2 * Math.PI) * motion.pet * 0.85f, true);
        }

        private void drawTopEqualizer(MatrixCanvas c, int baseY, float bright) {
            float t = motion.time;
            for (int i = 0; i < 5; i++) {
                int h = 1 + (int) Math.round(1.4 + 1.4 * Math.sin(t * 9.5f + i * 1.35f));
                for (int k = 0; k < h; k++) {
                    c.max(8 + 2 * i, baseY - k, bright * (1f - k * 0.14f));
                }
            }
        }

        private void renderStatusOverlay(MatrixCanvas c, PhoneStatus st) {
            float pct = Math.max(0f, Math.min(100f, st.batteryPct)) / 100f;
            float maxAng = pct * (float) (Math.PI * 2.0);
            for (int i = 0; i < 64; i++) {
                float rel = (i / 64f) * (float) (Math.PI * 2.0);
                float a = -((float) Math.PI * 0.5f) + rel;
                c.aaDot(12f + (float) Math.cos(a) * 11.1f, 12f + (float) Math.sin(a) * 11.1f,
                        rel <= maxAng ? 0.9f : 0.14f, false);
            }
            c.drawText3x5Centered(st.batteryPct + "%", 7, 1.0f);
            if (st.isCharging) {
                int w = Math.round(st.chargeWatts);
                String lbl = (w > 0) ? (w + "W") : (st.chargeTier == PhoneStatus.ChargeTier.TURBO ? "MAX" : "CHG");
                c.drawText3x5Centered(lbl, 14, 0.85f);
            } else if (st.notifApp == PhoneStatus.NotifApp.TELEGRAM) {
                c.drawText3x5Centered("TG", 14, 0.95f);
            } else if (st.notifApp == PhoneStatus.NotifApp.TIKTOK) {
                c.drawText3x5Centered("TT", 14, 0.95f);
            } else if (st.unreadCount > 0) {
                c.drawText3x5Centered("+" + Math.min(99, st.unreadCount), 14, 0.9f);
            } else if (st.musicPlaying) {
                c.drawText3x5Centered("PLAY", 14, 0.85f);
            } else {
                c.set(10, 16, 0.8f); c.set(11, 17, 0.8f); c.set(12, 16, 0.8f);
                c.set(13, 17, 0.8f); c.set(14, 16, 0.8f);
            }
        }
    }
}
