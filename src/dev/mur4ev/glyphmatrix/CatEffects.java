package dev.mur4ev.glyphmatrix;

import java.util.Random;

/**
 * Single polished, dead-center bottom-sitting Kitten Mascot (resting center x = 12)
 * for Nothing Phone (3) 25x25 circular 489-LED Glyph Matrix:
 *   - TOP ZONE (y = 1..7, centered on x = 12): steady charging Watts (5W / 18W / 55W),
 *     full/empty battery icon, detailed blinking Telegram / TikTok / Bell unread icons, music EQ, hearts.
 *   - BOTTOM ZONE (y = 10..22): calm sitting kitten with episodic non-looping idle scenes.
 *   - Telegram/inugram one-shot scene: plane orbits kitten -> hunter crouch -> TWO-PAW AIRBORNE POUNCE
 *     striking the plane -> plane zooms away -> soft landing watching it depart.
 *   - TikTok one-shot scene: SINGLE note materializes out of nowhere right beside kitten -> kitten turns
 *     and stares -> crisp ONE-PAW SMACK -> note tumbles to floor, bounces & vanishes -> kitten watches it fall.
 */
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

    // --- Animated scene sprites ---
    private static final String[] PLANE_RIGHT = {
            "  ##",
            "####",
            " ## ",
            " #  "
    };

    private static final String[] PLANE_LEFT = {
            "##  ",
            "####",
            " ## ",
            "  # "
    };

    private static final String[] PLANE_UP = {
            "  # ",
            " ###",
            "##+#",
            " #  "
    };

    private static final String[] PLANE_DOWN = {
            " #  ",
            "##+#",
            " ###",
            "  # "
    };

    private static final String[] MINI_NOTE_3x4 = {
            " ##",
            " # ",
            "## ",
            "## "
    };

    private static final String[] HEART_3x3 = {
            "# #",
            "###",
            " # "
    };

    private enum IdleScene {
        NONE,
        GROOM,
        YAWN,
        CURIOUS,
        MOTE,
        MICRO_NAP
    }

    private static final class KittenMascotEffect implements GlyphEffect {
        private final Random rng = new Random(2026);

        private float t = 0f;
        private float blinkTimer = 2.8f;
        private float blinkPhase = 0f;
        private float tailWagTimer = 4.0f;
        private float tailWagPhase = 0f;

        // Episodic random idle scenes
        private IdleScene idleScene = IdleScene.NONE;
        private float idleSceneT = 0f;
        private float idleSceneDur = 0f;
        private float nextIdleTimer = 3.2f;
        private float moteStartX = 6f;

        // Interaction
        private boolean petting = false;
        private float petEnergy = 0f;
        private float statusOverlayTimer = 0f;

        // One-shot notification choreography
        private long lastSeenNotifStamp = -1L;
        private PhoneStatus.NotifApp activeNotifScene = PhoneStatus.NotifApp.NONE;
        private float notifSceneT = -1f;

        // Dynamic body kinematics (resting: 0,0)
        private float bodyOffsetX = 0f;
        private float bodyOffsetY = 0f; // negative = airborne jump / stretch up, positive = crouch
        private float headOffsetX = 0f;
        private float headOffsetY = 0f;

        // Two-paw pounce state (Telegram)
        private float pounceProg = -1f; // 0..1 during airborne 2-paw jump
        private boolean tgCrouching = false;

        // Single-paw smack state (TikTok)
        private float leftSwatProg = -1f;
        private float leftTargetX = 6.0f, leftTargetY = 11.2f;
        private static final float SWAT_DURATION = 0.72f;

        // Single TikTok note popping in right beside the kitten!
        private float noteX = 6.0f, noteY = 11.2f;
        private float noteVx = 0f, noteVy = 0f;
        private int noteState = 0; // 0=hidden, 1=materializing beside kitten, 2=smacked & falling, 3=floor bounce/fade
        private float noteAlpha = 0f;
        private boolean noteSmacked = false;

        private static final float TG_SCENE_DUR = 5.35f;
        private static final float TT_SCENE_DUR = 4.2f;
        private static final float OTHER_SCENE_DUR = 4.2f;

        KittenMascotEffect() {
            reset();
        }

        @Override public String id() { return "cat_kitten"; }
        @Override public String title() { return "Котёнок"; }
        @Override public String subtitle() {
            return "Прыгает двумя лапами на самолётик Telegram, сбивает ноту TikTok, сверху ватты зарядки";
        }

        @Override
        public void reset() {
            t = 0f;
            blinkTimer = 2.6f;
            blinkPhase = 0f;
            tailWagTimer = 3.5f;
            tailWagPhase = 0f;
            idleScene = IdleScene.NONE;
            idleSceneT = 0f;
            idleSceneDur = 0f;
            nextIdleTimer = 2.8f;
            petting = false;
            petEnergy = 0f;
            statusOverlayTimer = 0f;
            lastSeenNotifStamp = -1L;
            activeNotifScene = PhoneStatus.NotifApp.NONE;
            notifSceneT = -1f;
            bodyOffsetX = 0f;
            bodyOffsetY = 0f;
            headOffsetX = 0f;
            headOffsetY = 0f;
            pounceProg = -1f;
            tgCrouching = false;
            leftSwatProg = -1f;
            noteState = 0;
            noteAlpha = 0f;
            noteSmacked = false;
        }

        @Override public void onButtonDown() { petting = true; }
        @Override public void onButtonUp() { petting = false; }

        @Override
        public void onLongPress() {
            statusOverlayTimer = 3.2f;
            petEnergy = Math.max(petEnergy, 0.7f);
        }

        @Override
        public void step(float dt, long nowMs, PhoneStatus st) {
            t += dt;

            if (petting) petEnergy = Math.min(1f, petEnergy + dt * 2.8f);
            else petEnergy = Math.max(0f, petEnergy - dt * 1.15f);

            if (statusOverlayTimer > 0f) {
                statusOverlayTimer = Math.max(0f, statusOverlayTimer - dt);
            }

            if (leftSwatProg >= 0f) {
                leftSwatProg += dt / SWAT_DURATION;
                if (leftSwatProg >= 1f) leftSwatProg = -1f;
            }

            // Detect new incoming notification -> trigger ONE-SHOT scene
            if (st != null && st.freshNotif && st.notifApp != PhoneStatus.NotifApp.NONE) {
                long stamp = (st.lastNotifElapsedMs != 0L) ? st.lastNotifElapsedMs : (st.notifApp.ordinal() + 1L);
                if (stamp != lastSeenNotifStamp) {
                    lastSeenNotifStamp = stamp;
                    activeNotifScene = st.notifApp;
                    notifSceneT = 0f;
                    idleScene = IdleScene.NONE;
                    pounceProg = -1f;
                    leftSwatProg = -1f;
                    if (activeNotifScene == PhoneStatus.NotifApp.TIKTOK) {
                        initSingleTikTokNote();
                    }
                }
            } else if (st == null || !st.freshNotif) {
                lastSeenNotifStamp = -1L;
                activeNotifScene = PhoneStatus.NotifApp.NONE;
                notifSceneT = -1f;
                pounceProg = -1f;
            }

            // Step active notification scene
            if (notifSceneT >= 0f) {
                notifSceneT += dt;
                if (activeNotifScene == PhoneStatus.NotifApp.TELEGRAM) {
                    // Act 2: hunter crouch + butt wiggle (2.30..3.05s)
                    tgCrouching = (notifSceneT >= 2.30f && notifSceneT < 3.05f);
                    // Act 3: crisp vertical two-paw pounce (3.05..3.95s), peak slap right at t=3.48s!
                    if (notifSceneT >= 3.05f && notifSceneT <= 3.95f) {
                        pounceProg = (notifSceneT - 3.05f) / 0.90f;
                    } else {
                        pounceProg = -1f;
                    }
                } else if (activeNotifScene == PhoneStatus.NotifApp.TIKTOK) {
                    tgCrouching = false;
                    stepSingleTikTokNote(dt);
                } else {
                    tgCrouching = false;
                }

                float limit = (activeNotifScene == PhoneStatus.NotifApp.TELEGRAM) ? TG_SCENE_DUR
                        : (activeNotifScene == PhoneStatus.NotifApp.TIKTOK ? TT_SCENE_DUR : OTHER_SCENE_DUR);
                if (notifSceneT >= limit) {
                    notifSceneT = -1f;
                    activeNotifScene = PhoneStatus.NotifApp.NONE;
                    pounceProg = -1f;
                    tgCrouching = false;
                    noteState = 0;
                    nextIdleTimer = 3.5f + rng.nextFloat() * 3.0f;
                }
            } else {
                tgCrouching = false;
                stepIdleScenes(dt, st);
            }

            updatePosture(dt);

            if (blinkPhase > 0f) {
                blinkPhase = Math.max(0f, blinkPhase - dt * 5.0f);
            } else {
                blinkTimer -= dt;
                if (blinkTimer <= 0f) {
                    blinkPhase = 1f;
                    blinkTimer = 2.4f + rng.nextFloat() * 3.8f;
                }
            }

            if (tailWagPhase > 0f) {
                tailWagPhase = Math.max(0f, tailWagPhase - dt * 0.85f);
            } else {
                tailWagTimer -= dt;
                if (tailWagTimer <= 0f) {
                    tailWagPhase = 1f;
                    tailWagTimer = 3.5f + rng.nextFloat() * 4.5f;
                }
            }
        }

        // =====================================================================
        // Single TikTok Note Choreography:
        //   0.00..0.55s: pops into existence out of nowhere beside kitten at (5.8, 11.2)
        //   0.55..1.15s: hovers slightly while kitten turns head and stares at it!
        //   1.15..1.55s: kitten lifts left paw and SMACKS it!
        //   1.55..3.50s: note flies off-left, drops to floor (y=20), bounces & fades away!
        // =====================================================================
        private void initSingleTikTokNote() {
            noteX = 5.8f;
            noteY = 11.2f;
            noteVx = 0f;
            noteVy = 0f;
            noteState = 1;
            noteAlpha = 0f;
            noteSmacked = false;
        }

        private void stepSingleTikTokNote(float dt) {
            if (noteState == 1) {
                // Smoothly fade/glitch into existence beside kitten + tiny hover bob
                noteAlpha = Math.min(1f, notifSceneT / 0.45f);
                noteY = 11.2f + (float) Math.sin(notifSceneT * 6.5f) * 0.45f;

                // Begin paw wind-up at t=1.10s so impact hits right at t=1.44s!
                if (!noteSmacked && notifSceneT >= 1.10f) {
                    noteSmacked = true;
                    leftSwatProg = 0f;
                    leftTargetX = noteX + 0.4f;
                    leftTargetY = noteY;
                }

                // Right at paw impact apex (t=1.42s), knock the note flying!
                if (notifSceneT >= 1.42f) {
                    noteState = 2;
                    noteAlpha = 1f;
                    noteVx = -3.4f;
                    noteVy = -4.2f;
                }
            } else if (noteState == 2) {
                noteVy += 20.0f * dt;
                noteX = Math.max(3.2f, noteX + noteVx * dt);
                noteY += noteVy * dt;
                if (noteY >= 19.6f) {
                    noteY = 19.6f;
                    noteVy = -3.4f;
                    noteVx *= 0.4f;
                    noteState = 3;
                }
            } else if (noteState == 3) {
                noteVy += 16.0f * dt;
                noteX = Math.max(3.0f, noteX + noteVx * dt);
                noteY = Math.min(20.0f, noteY + noteVy * dt);
                noteAlpha = Math.max(0f, noteAlpha - dt * 0.85f);
                if (noteAlpha <= 0.02f) {
                    noteState = 0;
                }
            }
        }

        private void updatePosture(float dt) {
            float wantBx = 0f, wantBy = 0f;
            float wantHx = 0f, wantHy = 0f;

            boolean playingTg = (notifSceneT >= 0f && activeNotifScene == PhoneStatus.NotifApp.TELEGRAM);
            boolean playingTt = (notifSceneT >= 0f && activeNotifScene == PhoneStatus.NotifApp.TIKTOK);

            if (playingTg) {
                float px = getTgPlaneX(notifSceneT);
                float py = getTgPlaneY(notifSceneT);

                if (tgCrouching) {
                    // Act 2: Low hunter crouch with classic pre-pounce butt wiggle!
                    float wiggle = (float) Math.sin((notifSceneT - 2.30f) * 22.0f) * 0.95f;
                    bodyOffsetX = wiggle;
                    bodyOffsetY = 1.8f;
                    headOffsetX = 0f;
                    headOffsetY = 1.2f;
                    return;
                } else if (pounceProg >= 0f) {
                    // Act 3: Clean high vertical two-paw pounce directly under the plane!
                    float jumpArc = (float) Math.sin(pounceProg * Math.PI); // 0 -> 1 -> 0
                    bodyOffsetX = 0f;
                    bodyOffsetY = -4.2f * jumpArc;
                    headOffsetX = 0f;
                    headOffsetY = -4.2f * jumpArc;
                    return;
                } else if (notifSceneT > 3.95f && notifSceneT < 4.28f) {
                    // Act 4: Soft springy landing cushion
                    float landU = (notifSceneT - 3.95f) / 0.33f;
                    wantBx = 0f;
                    wantBy = (float) Math.sin(landU * Math.PI) * 1.1f;
                    wantHx = clamp((px - 12f) * 0.20f, -1.5f, 1.8f);
                    wantHy = -0.8f;
                } else {
                    // Act 1 & Act 4 exit: smoothly track overhead plane with head & subtle lean
                    wantHx = clamp((px - 12f) * 0.22f, -1.6f, 1.8f);
                    wantHy = -0.8f;
                    wantBx = clamp((px - 12f) * 0.10f, -0.9f, 0.9f);
                }
            } else if (playingTt && noteState != 0) {
                if (noteState == 1) {
                    // Spots the sudden note beside it -> leans left & tenses for smack!
                    wantBx = -1.3f;
                    wantHx = -1.8f;
                    wantHy = -0.4f;
                    if (leftSwatProg >= 0.22f && leftSwatProg <= 0.54f) {
                        wantBx = -2.2f;
                        wantBy = -0.8f;
                        wantHx = -2.4f;
                        wantHy = -0.8f;
                    }
                } else {
                    // Watches the knocked note drop to the floor on the left!
                    wantBx = -1.2f;
                    wantBy = 0.4f;
                    wantHx = -1.8f;
                    wantHy = 1.2f;
                }
            } else if (petEnergy > 0.25f) {
                wantBy = 0.4f;
                wantHy = 0.5f;
            } else if (idleScene == IdleScene.GROOM) {
                wantHx = 0.9f;
                wantHy = 0.7f;
            } else if (idleScene == IdleScene.YAWN) {
                boolean peak = idleSceneT > 0.4f && idleSceneT < 2.0f;
                wantHy = peak ? -0.8f : 0f;
            } else if (idleScene == IdleScene.CURIOUS) {
                wantHx = (idleSceneT < 1.5f) ? -1.1f : 1.1f;
                wantBx = wantHx * 0.4f;
            } else if (idleScene == IdleScene.MOTE) {
                float mx = getMoteX();
                wantHx = clamp((mx - 12f) * 0.22f, -1.3f, 1.3f);
                wantHy = -0.8f;
            } else if (idleScene == IdleScene.MICRO_NAP) {
                wantBy = 0.6f;
                wantHy = 0.9f;
            }

            float k = Math.min(1f, dt * 9.5f);
            bodyOffsetX += (wantBx - bodyOffsetX) * k;
            bodyOffsetY += (wantBy - bodyOffsetY) * k;
            headOffsetX += (wantHx - headOffsetX) * k;
            headOffsetY += (wantHy - headOffsetY) * k;
        }

        private void stepIdleScenes(float dt, PhoneStatus st) {
            if (petEnergy > 0.2f) {
                idleScene = IdleScene.NONE;
                return;
            }
            if (idleScene != IdleScene.NONE) {
                idleSceneT += dt;
                if (idleSceneT >= idleSceneDur) {
                    idleScene = IdleScene.NONE;
                    idleSceneT = 0f;
                    nextIdleTimer = 4.2f + rng.nextFloat() * 4.8f;
                }
            } else {
                nextIdleTimer -= dt;
                if (nextIdleTimer <= 0f) {
                    startRandomIdleScene(st);
                }
            }
        }

        private void startRandomIdleScene(PhoneStatus st) {
            boolean night = (st != null && st.isNight);
            int pick = rng.nextInt(night ? 7 : 5);
            if (night && pick >= 4) {
                idleScene = IdleScene.MICRO_NAP;
                idleSceneDur = 5.2f;
            } else {
                switch (pick) {
                    case 0: idleScene = IdleScene.GROOM; idleSceneDur = 3.6f; break;
                    case 1: idleScene = IdleScene.YAWN; idleSceneDur = 2.6f; break;
                    case 2: idleScene = IdleScene.CURIOUS; idleSceneDur = 3.2f; break;
                    case 3:
                        idleScene = IdleScene.MOTE;
                        idleSceneDur = 4.0f;
                        moteStartX = rng.nextBoolean() ? 5.5f : 18.5f;
                        break;
                    default: idleScene = IdleScene.MICRO_NAP; idleSceneDur = 4.4f; break;
                }
            }
            idleSceneT = 0f;
        }

        @Override
        public void render(MatrixCanvas c, PhoneStatus status, boolean aodMode) {
            c.clear();
            PhoneStatus st = (status != null) ? status : new PhoneStatus();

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

            boolean playingTg = !aodMode && notifSceneT >= 0f && activeNotifScene == PhoneStatus.NotifApp.TELEGRAM;
            boolean playingTt = !aodMode && notifSceneT >= 0f && activeNotifScene == PhoneStatus.NotifApp.TIKTOK;
            boolean playingOther = !aodMode && notifSceneT >= 0f && activeNotifScene == PhoneStatus.NotifApp.OTHER;
            boolean hasUnread = st.unreadCount > 0 || st.notifApp != PhoneStatus.NotifApp.NONE;

            float mul = aodMode ? 0.55f : 1.0f;

            // 1. Edge / Rim charging effects
            if (!aodMode) {
                renderRimEffects(c, turbo, fast, full, music);
            }

            // 2. TOP STATUS ZONE (y = 1..7, dead-center on x = 12!)
            if (!playingTg && !playingTt) {
                if (playingOther) {
                    float pulse = 0.55f + 0.45f * (float) Math.sin(t * 9f);
                    c.drawPattern(BELL_5x5, 10, 2, pulse);
                } else if (!aodMode && petEnergy > 0.25f) {
                    renderTopPetHearts(c);
                } else if (charging) {
                    int w = Math.round(st.chargeWatts);
                    if (w > 0) {
                        c.drawText3x5Centered(Math.min(99, w) + "W", 2, 0.92f * mul);
                    } else {
                        c.drawPattern(BOLT_3x5, 11, 2, 0.90f * mul);
                    }
                } else if (hasUnread) {
                    float blink = aodMode ? 0.72f : (0.35f + 0.65f * (float) Math.sin(t * 3.8f));
                    if (st.notifApp == PhoneStatus.NotifApp.TELEGRAM) {
                        c.drawPattern(TG_ICON_5x5, 10, 2, blink);
                    } else if (st.notifApp == PhoneStatus.NotifApp.TIKTOK) {
                        c.drawPattern(TT_ICON_5x6, 9, 1, blink * 0.32f);
                        c.drawPattern(TT_ICON_5x6, 11, 1, blink * 0.32f);
                        c.drawPattern(TT_ICON_5x6, 10, 1, blink);
                    } else {
                        c.drawPattern(BELL_5x5, 10, 2, blink);
                    }
                } else if (music) {
                    drawTopEqualizer(c, 6, 0.85f);
                } else if (full) {
                    // Full solid battery icon matching the empty low-battery icon
                    c.rect(9, 3, 7, 3, 0.90f * mul);
                    c.max(16, 4, 0.90f * mul);
                } else if (low) {
                    boolean show = aodMode || (Math.sin(t * 4.5f) > -0.2);
                    if (show) {
                        c.rect(9, 3, 7, 3, 0.85f * mul);
                        c.clearRect(10, 4, 5, 1);
                        c.max(16, 4, 0.85f * mul);
                        c.max(10, 4, 1.0f * mul);
                    }
                }
            }

            // 3. DYNAMIC KITTEN (crouches, pounces with BOTH paws on Telegram, smacks single TikTok note!)
            renderDynamicKitten(c, st, low, full, music, playingTg, playingTt, aodMode, mul);

            // 4. Foreground Scenes
            if (playingTg) {
                renderTelegramOrbitScene(c);
            } else if (playingTt) {
                renderSingleTikTokNote(c);
            } else if (!aodMode && idleScene == IdleScene.MOTE) {
                renderFloatingMote(c);
            } else if (!aodMode && idleScene == IdleScene.MICRO_NAP && petEnergy < 0.25f) {
                float p = (idleSceneT * 0.55f) % 1.0f;
                int zx = 16 + Math.round((float) Math.sin(p * Math.PI * 2f));
                int zy = Math.round(9.5f - p * 4.5f);
                c.drawChar3x5('Z', zx, zy, (float) Math.sin(p * Math.PI) * 0.8f);
            }
        }

        // =====================================================================
        // Dynamic Kitten with Two-Paw Airborne Pounce + Articulated Single-Paw Smack
        // =====================================================================
        private void renderDynamicKitten(MatrixCanvas c, PhoneStatus st, boolean low, boolean full, boolean music,
                                         boolean playingTg, boolean playingTt, boolean aodMode, float mul) {
            int bx = aodMode ? 0 : Math.round(bodyOffsetX);
            int by = aodMode ? 0 : Math.round(bodyOffsetY);
            int hx = aodMode ? 0 : Math.round(headOffsetX);
            int hy = aodMode ? 0 : Math.round(headOffsetY);

            boolean airborne = !aodMode && (pounceProg >= 0f && by < 0);
            boolean grooming = !aodMode && idleScene == IdleScene.GROOM;
            boolean leftPawLifted = !aodMode && (airborne || leftSwatProg >= 0f);
            boolean rightPawLifted = !aodMode && (airborne || grooming);

            // Floor shadow shrinks softly when kitten leaps into the air!
            float shadowMul = airborne ? 0.08f : 0.16f;
            int shadowShrink = airborne ? 2 : 0;
            for (int x = 8 + bx + shadowShrink; x <= 16 + bx - shadowShrink; x++) {
                c.max(x, 22, shadowMul * mul);
            }

            if (airborne) {
                // === STRETCHED VERTICAL LEAPING CAT SILHOUETTE (crystal-clear!) ===
                // Head sits cleanly at y = 11+by..14+by, stretched body below, TWO raised paws cleanly above!
                int jumpHeadY = 12 + by; // at peak (by=-4): head y=8..11, ears y=6..7!
                int jumpBodyTop = jumpHeadY + 4; // y=12
                int jumpBodyBot = jumpBodyTop + 4; // y=16

                // Slim vertical stretched torso (x = 10..14)
                for (int y = jumpBodyTop; y <= jumpBodyBot; y++) {
                    for (int x = 10; x <= 14; x++) {
                        boolean edge = (x == 10 || x == 14 || y == jumpBodyBot);
                        c.max(x, y, (edge ? 0.62f : 0.30f) * mul);
                    }
                }
                // Stretched dangling hind legs pointing down-outward!
                c.max(10, jumpBodyBot + 1, 0.78f * mul); c.max(9, jumpBodyBot + 2, 0.85f * mul);
                c.max(14, jumpBodyBot + 1, 0.78f * mul); c.max(15, jumpBodyBot + 2, 0.85f * mul);
                // Trailing vertical balance tail streaming down-right!
                c.max(15, jumpBodyBot, 0.74f * mul);
                c.max(16, jumpBodyBot + 1, 0.80f * mul);
                c.max(17, jumpBodyBot + 2, 0.82f * mul);
                c.max(17, jumpBodyBot + 3, 0.76f * mul);

                // Ears & Head looking straight UP at the plane!
                c.max(9, jumpHeadY - 2, 0.95f * mul); c.max(9, jumpHeadY - 1, 0.82f * mul);
                c.max(15, jumpHeadY - 2, 0.95f * mul); c.max(15, jumpHeadY - 1, 0.82f * mul);
                for (int y = jumpHeadY; y <= jumpHeadY + 3; y++) {
                    for (int x = 9; x <= 15; x++) {
                        boolean edge = (x == 9 || x == 15 || y == jumpHeadY || y == jumpHeadY + 3);
                        c.max(x, y, (edge ? 0.65f : 0.30f) * mul);
                    }
                }
                // Wide focused eyes locked UPWARD onto the plane!
                c.clearRect(10, jumpHeadY + 1, 5, 2);
                c.max(10, jumpHeadY + 1, 1.0f * mul);
                c.max(14, jumpHeadY + 1, 1.0f * mul);
                c.max(12, jumpHeadY + 2, 0.45f * mul);

                // TWO CLEARLY SEPARATED FRONT PAWS reaching up on left & right toward the plane!
                renderTwoPawPounceArms(c, pounceProg, jumpBodyTop, mul);
                return;
            }

            // --- GROUNDED BODY (crouches wider & flatter during Act 2 hunter stance!) ---
            int bodyTop = 16 + by;
            for (int y = bodyTop; y <= 21; y++) {
                boolean lower = (y >= bodyTop + 2);
                int crouchWiden = (tgCrouching && y >= 19) ? 1 : 0;
                int x0 = (lower ? 8 : 9) + bx - crouchWiden;
                int x1 = (lower ? 16 : 15) + bx + crouchWiden;
                int torsoShift = (y <= bodyTop + 1 && hx != bx) ? Integer.signum(hx - bx) : 0;
                x0 += torsoShift;
                x1 += torsoShift;
                for (int x = x0; x <= x1; x++) {
                    boolean edge = (x == x0 || x == x1 || y == 21);
                    c.max(x, y, (edge ? 0.60f : 0.30f) * mul);
                }
            }

            // Resting front paws on floor (ONLY drawn when that paw is NOT lifted!)
            if (!leftPawLifted) {
                c.max(9 + bx, 21, 0.92f * mul); c.max(10 + bx, 21, 0.85f * mul);
            } else {
                c.set(9 + bx, 21, 0.25f * mul); c.set(10 + bx, 21, 0.32f * mul);
            }
            if (!rightPawLifted) {
                c.max(14 + bx, 21, 0.85f * mul); c.max(15 + bx, 21, 0.92f * mul);
            } else {
                c.set(14 + bx, 21, 0.32f * mul); c.set(15 + bx, 21, 0.25f * mul);
            }

            // Chest tuft
            c.max(11 + bx, Math.min(20, bodyTop + 1), 0.48f * mul);
            c.max(12 + bx, Math.min(20, bodyTop + 1), 0.56f * mul);
            c.max(13 + bx, Math.min(20, bodyTop + 1), 0.48f * mul);

            // Dynamic balance tail (swishes quickly during pre-pounce crouch!)
            float wag = 0f;
            if (!aodMode) {
                if (tgCrouching) {
                    wag = (float) Math.sin(t * 18.0f);
                } else if (playingTg || playingTt) {
                    wag = (float) Math.sin(t * 7.0f) - bodyOffsetX * 0.35f;
                } else if (petEnergy > 0.3f) {
                    wag = (float) Math.sin(t * 7.0f);
                } else if (music) {
                    wag = (float) Math.sin(t * 5.0f);
                } else if (tailWagPhase > 0f) {
                    wag = (float) Math.sin((1f - tailWagPhase) * Math.PI * 2.0f);
                }
            }
            int sway = Math.max(-1, Math.min(1, Math.round(wag)));
            int tailBaseX = 17 + bx;
            int tailLift = (playingTg || playingTt) ? -1 : 0;
            c.max(tailBaseX, 20, 0.72f * mul);
            c.max(tailBaseX + 1, 19, 0.78f * mul);
            c.max(tailBaseX + 2, 18 + tailLift, 0.82f * mul);
            c.max(tailBaseX + 2 + Math.max(0, sway), 17 + tailLift, 0.86f * mul);
            c.max(tailBaseX + 2 + sway, 16 + tailLift, 0.88f * mul);
            c.max(tailBaseX + 1 + sway, 15 + tailLift, 0.84f * mul);

            // --- HEAD & EARS (ears flatten slightly outward during hunter crouch!) ---
            int lEar = 0, rEar = 0;
            if (!aodMode && idleScene == IdleScene.CURIOUS) {
                if (idleSceneT > 0.4f && idleSceneT < 1.1f) lEar = -1;
                if (idleSceneT > 1.8f && idleSceneT < 2.5f) rEar = -1;
            } else if (tgCrouching) {
                lEar = 1; rEar = 1; // flattened hunter ears!
            } else if (playingTg || playingTt) {
                lEar = -1; rEar = -1;
            } else if (music && Math.sin(t * 7.5f) > 0.5) {
                lEar = (Math.sin(t * 3.75f) > 0) ? -1 : 0;
                rEar = (Math.sin(t * 3.75f) <= 0) ? -1 : 0;
            }

            int earSpread = tgCrouching ? 1 : 0;
            c.max(8 + hx - earSpread, 10 + hy + lEar, 0.95f * mul);
            c.max(8 + hx, 11 + hy, 0.85f * mul); c.max(9 + hx, 11 + hy, 0.75f * mul);
            c.max(16 + hx + earSpread, 10 + hy + rEar, 0.95f * mul);
            c.max(15 + hx, 11 + hy, 0.75f * mul); c.max(16 + hx, 11 + hy, 0.85f * mul);

            for (int y = 12 + hy; y <= 15 + hy; y++) {
                for (int x = 8 + hx; x <= 16 + hx; x++) {
                    boolean edge = (x == 8 + hx || x == 16 + hx || y == 12 + hy || y == 15 + hy);
                    c.max(x, y, (edge ? 0.64f : 0.32f) * mul);
                }
            }
            c.max(7 + hx, 14 + hy, 0.36f * mul);
            c.max(17 + hx, 14 + hy, 0.36f * mul);

            // --- TARGET-LOCKED EYES ---
            c.clearRect(9 + hx, 13 + hy, 7, 2);
            boolean blinking = !aodMode && blinkPhase > 0.35f;
            boolean yawning = !aodMode && idleScene == IdleScene.YAWN && idleSceneT > 0.4f && idleSceneT < 2.1f;
            boolean napping = !aodMode && idleScene == IdleScene.MICRO_NAP && idleSceneT > 0.3f && idleSceneT < idleSceneDur - 0.3f;

            float headCx = 12f + hx;
            float headCy = 13.5f + hy;
            int gx = 0, gy = 0;

            if (playingTg) {
                float dx = getTgPlaneX(notifSceneT) - headCx;
                float dy = getTgPlaneY(notifSceneT) - headCy;
                gx = (dx < -1.4f) ? -1 : (dx > 1.4f ? 1 : 0);
                gy = (dy > 2.0f) ? 1 : 0;
            } else if (playingTt && noteState != 0) {
                float dx = noteX - headCx;
                float dy = noteY - headCy;
                gx = (dx < -1.0f) ? -1 : (dx > 1.0f ? 1 : 0);
                gy = (dy > 1.8f) ? 1 : 0;
            } else if (!aodMode && idleScene == IdleScene.MOTE) {
                float dx = getMoteX() - headCx;
                gx = (dx < -1.5f) ? -1 : (dx > 1.5f ? 1 : 0);
            } else if (!aodMode && idleScene == IdleScene.CURIOUS) {
                gx = (idleSceneT < 1.5f) ? -1 : 1;
            }

            if (petEnergy > 0.35f || full) {
                c.max(9 + hx, 14 + hy, mul); c.max(10 + hx, 13 + hy, mul); c.max(11 + hx, 14 + hy, mul);
                c.max(13 + hx, 14 + hy, mul); c.max(14 + hx, 13 + hy, mul); c.max(15 + hx, 14 + hy, mul);
            } else if (grooming || yawning || napping || blinking) {
                c.max(9 + hx, 14 + hy, 0.72f * mul); c.max(10 + hx, 14 + hy, 0.72f * mul);
                c.max(14 + hx, 14 + hy, 0.72f * mul); c.max(15 + hx, 14 + hy, 0.72f * mul);
                if (yawning) c.max(12 + hx, 15 + hy, 0.95f * mul);
            } else if (low) {
                c.max(9 + hx, 14 + hy, 0.85f * mul); c.max(10 + hx, 13 + hy, 0.45f * mul);
                c.max(15 + hx, 14 + hy, 0.85f * mul); c.max(14 + hx, 13 + hy, 0.45f * mul);
            } else {
                int lx = 10 + hx + gx;
                int rx = 14 + hx + gx;
                int ey = 13 + hy + gy;
                c.max(lx, ey, 1.0f * mul);
                c.max(rx, ey, 1.0f * mul);
                if (tgCrouching) {
                    // Big dilated hunter pupils staring intensely upward!
                    c.max(lx, ey + 1, 0.7f * mul);
                    c.max(rx, ey + 1, 0.7f * mul);
                }
                c.max(12 + hx + gx, 14 + hy, 0.42f * mul);
            }

            // --- ARTICULATED PAWS ---
            if (leftSwatProg >= 0f && !aodMode) {
                renderArticulatedSwatPaw(c, leftSwatProg, leftTargetX, leftTargetY, bx, by, mul);
            }
            if (grooming && !aodMode) {
                renderArticulatedGroomPaw(c, idleSceneT / Math.max(0.1f, idleSceneDur), bx, by, hx, hy, mul);
            }
        }

        /**
         * Renders BOTH front paws cleanly separated on left & right of the kitten's head,
         * reaching UPWARD to slap the overhead Telegram paper plane with zero silhouette overlap!
         */
        private void renderTwoPawPounceArms(MatrixCanvas c, float prog, int bodyTopY, float mul) {
            float reach = (float) Math.sin(prog * Math.PI); // 0 -> 1 -> 0
            // Left arm: shoulder (9.5, bodyTopY+1) curves cleanly OUTSIDE head -> reaches UP to (9.5, bodyTopY-6)!
            float shLx = 9.5f, shLy = bodyTopY + 0.5f;
            float shRx = 14.5f, shRy = bodyTopY + 0.5f;

            // At apex (reach=1), paws clap inward-upward right at (10.2, 6.2) and (13.8, 6.2) under plane at (12, 4.5)!
            float pawLx = MatrixCanvas.lerp(7.5f, 10.2f, reach);
            float pawLy = MatrixCanvas.lerp(bodyTopY - 1.5f, 6.2f, reach);
            float pawRx = MatrixCanvas.lerp(16.5f, 13.8f, reach);
            float pawRy = MatrixCanvas.lerp(bodyTopY - 1.5f, 6.2f, reach);

            // Curved elbows bowing cleanly OUTSIDE the cheeks so the face stays 100% readable!
            float elLx = 7.4f, elLy = bodyTopY - 2.2f;
            float elRx = 16.6f, elRy = bodyTopY - 2.2f;

            c.line(shLx, shLy, elLx, elLy, 0.62f * mul, false);
            c.line(elLx, elLy, pawLx, pawLy, 0.78f * mul, false);
            c.disc(pawLx, pawLy, 0.90f, 1.0f * mul, false);

            c.line(shRx, shRy, elRx, elRy, 0.62f * mul, false);
            c.line(elRx, elRy, pawRx, pawRy, 0.78f * mul, false);
            c.disc(pawRx, pawRy, 0.90f, 1.0f * mul, false);

            // Crisp star "+" slap impact spark right between paws & plane at pounce apex!
            if (prog > 0.38f && prog < 0.60f) {
                float sp = 1f - Math.abs(prog - 0.49f) / 0.11f;
                c.max(12, 5, sp);
                c.max(11, 5, sp * 0.75f);
                c.max(13, 5, sp * 0.75f);
                c.max(12, 4, sp * 0.75f);
                c.max(12, 6, sp * 0.75f);
            }
        }

        /**
         * Smooth articulated single-paw smack for the sudden TikTok note!
         */
        private void renderArticulatedSwatPaw(MatrixCanvas c, float prog,
                                              float targetX, float targetY, int bx, int by, float mul) {
            float shoulderX = 9.0f + bx;
            float shoulderY = 17.5f + by;
            float floorX = 9.5f + bx;
            float floorY = 20.8f;

            float dx = targetX - shoulderX;
            float dy = targetY - shoulderY;
            float dist = (float) Math.hypot(dx, dy);
            float maxReach = 6.0f;
            float hitX = (dist > maxReach) ? (shoulderX + dx * maxReach / dist) : targetX;
            float hitY = (dist > maxReach) ? (shoulderY + dy * maxReach / dist) : targetY;

            float pawX, pawY;
            if (prog < 0.24f) {
                float u = smoothStep(prog / 0.24f);
                pawX = MatrixCanvas.lerp(floorX, shoulderX - 1.2f, u);
                pawY = MatrixCanvas.lerp(floorY, shoulderY - 1.2f, u);
            } else if (prog < 0.52f) {
                float u = easeOut((prog - 0.24f) / 0.28f);
                float p0x = shoulderX - 1.2f, p0y = shoulderY - 1.2f;
                float p1x = (p0x + hitX) * 0.5f - 1.6f;
                float p1y = (p0y + hitY) * 0.5f - 0.4f;
                pawX = quadBezier(p0x, p1x, hitX, u);
                pawY = quadBezier(p0y, p1y, hitY, u);
            } else {
                float u = smoothStep((prog - 0.52f) / 0.48f);
                float p1x = (hitX + floorX) * 0.5f - 1.0f;
                float p1y = (hitY + floorY) * 0.5f + 0.5f;
                pawX = quadBezier(hitX, p1x, floorX, u);
                pawY = quadBezier(hitY, p1y, floorY, u);
            }

            float elbowX = (shoulderX + pawX) * 0.5f - 0.5f;
            float elbowY = (shoulderY + pawY) * 0.5f + 0.6f;
            c.line(shoulderX, shoulderY, elbowX, elbowY, 0.58f * mul, false);
            c.line(elbowX, elbowY, pawX, pawY, 0.74f * mul, false);
            c.disc(pawX, pawY, 0.92f, 0.98f * mul, false);

            if (prog > 0.36f && prog < 0.56f) {
                float spark = 1f - Math.abs(prog - 0.46f) / 0.10f;
                c.softBlob(pawX, pawY, 1.8f, spark * 0.72f, true);
            }
        }

        private void renderArticulatedGroomPaw(MatrixCanvas c, float u, int bx, int by, int hx, int hy, float mul) {
            float shoulderX = 15.0f + bx, shoulderY = 17.5f + by;
            float floorX = 14.5f + bx, floorY = 20.8f;
            float cheekX = 15.8f + hx, cheekY = 13.8f + hy;
            float pawX, pawY;
            if (u < 0.18f) {
                float p = smoothStep(u / 0.18f);
                pawX = MatrixCanvas.lerp(floorX, cheekX, p);
                pawY = MatrixCanvas.lerp(floorY, cheekY, p);
            } else if (u < 0.82f) {
                float p = (u - 0.18f) / 0.64f;
                float ang = p * (float) (Math.PI * 5.0);
                pawX = cheekX + (float) Math.cos(ang) * 0.75f;
                pawY = cheekY + (float) Math.sin(ang) * 0.85f;
            } else {
                float p = smoothStep((u - 0.82f) / 0.18f);
                pawX = MatrixCanvas.lerp(cheekX, floorX, p);
                pawY = MatrixCanvas.lerp(cheekY, floorY, p);
            }
            c.line(shoulderX, shoulderY, pawX, pawY, 0.65f * mul, false);
            c.disc(pawX, pawY, 0.88f, 0.94f * mul, false);
        }

        // =====================================================================
        // Telegram One-Shot Scene (ZERO overlap with kitten!):
        //   0.00..2.30s: Graceful overhead figure-8 / wide loop ABOVE the kitten (y = 2.8..7.5)
        //   2.30..3.50s: Teasing hover swoop right above kitten at (12, 4.2) while kitten crouches & wiggles!
        //   3.50..5.35s: Slapped by BOTH raised paws -> zips diagonally up-right completely off-screen!
        // =====================================================================
        private float getTgPlaneX(float s) {
            if (s < 1.15f) {
                // Swoops in from top-right across overhead sky to left
                float u = s / 1.15f;
                return MatrixCanvas.lerp(25.5f, 4.2f, easeOut(u));
            } else if (s < 2.30f) {
                // Curves wide back across to right
                float u = (s - 1.15f) / 1.15f;
                return MatrixCanvas.lerp(4.2f, 19.8f, smoothStep(u));
            } else if (s < 3.48f) {
                // Glides teasingly into center-top strike spot (12.0, 4.2) while kitten crouches & launches!
                float u = (s - 2.30f) / 1.18f;
                return MatrixCanvas.lerp(19.8f, 12.0f, smoothStep(u));
            } else {
                // Slapped by BOTH paws at t=3.48s -> rockets up-right completely off-screen!
                float u = Math.min(1f, (s - 3.48f) / 1.85f);
                return MatrixCanvas.lerp(12.0f, 28.0f, u * 0.55f + u * u * 0.45f);
            }
        }

        private float getTgPlaneY(float s) {
            if (s < 1.15f) {
                float u = s / 1.15f;
                return 3.5f + (float) Math.sin(u * Math.PI) * 3.2f;
            } else if (s < 2.30f) {
                float u = (s - 1.15f) / 1.15f;
                return 4.0f + (float) Math.sin(u * Math.PI) * 2.8f;
            } else if (s < 3.48f) {
                float u = (s - 2.30f) / 1.18f;
                return MatrixCanvas.lerp(5.8f, 3.8f, smoothStep(u)) + (float) Math.sin(u * Math.PI * 2f) * 0.6f;
            } else {
                float u = Math.min(1f, (s - 3.48f) / 1.85f);
                return MatrixCanvas.lerp(3.8f, -5.0f, u);
            }
        }

        private void renderTelegramOrbitScene(MatrixCanvas c) {
            float fx = getTgPlaneX(notifSceneT);
            float fy = getTgPlaneY(notifSceneT);
            float prevX = getTgPlaneX(Math.max(0f, notifSceneT - 0.06f));
            float prevY = getTgPlaneY(Math.max(0f, notifSceneT - 0.06f));
            float vx = fx - prevX;
            float vy = fy - prevY;

            String[] sprite;
            if (Math.abs(vx) >= Math.abs(vy) * 0.7f) {
                sprite = (vx >= 0f) ? PLANE_RIGHT : PLANE_LEFT;
            } else {
                sprite = (vy >= 0f) ? PLANE_DOWN : PLANE_UP;
            }

            // Crisp 1px dark contrast halo around the plane so it NEVER muddies into background!
            int ox = Math.round(fx) - 2;
            int oy = Math.round(fy) - 2;
            c.clearRect(ox - 1, oy - 1, 6, 6);
            c.drawPattern(sprite, ox, oy, 1.0f);

            // Delicate curved dotted air trail behind the plane
            for (int k = 1; k <= 4; k++) {
                float bt = notifSceneT - k * 0.085f;
                if (bt < 0f) continue;
                c.aaDot(getTgPlaneX(bt), getTgPlaneY(bt), (1f - k * 0.22f) * 0.52f, true);
            }
        }

        private void renderSingleTikTokNote(MatrixCanvas c) {
            if (noteState == 0 || noteAlpha <= 0.02f) return;
            int ix = Math.round(noteX) - 1;
            int iy = Math.round(noteY) - 2;

            // Pop-in subtle glitch sparkle as the note appears out of nowhere!
            if (noteState == 1 && notifSceneT < 0.45f) {
                float pop = 1f - notifSceneT / 0.45f;
                c.softBlob(noteX, noteY, 2.2f, pop * 0.7f, true);
            }

            c.drawPattern(MINI_NOTE_3x4, ix - 1, iy, noteAlpha * 0.34f);
            c.drawPattern(MINI_NOTE_3x4, ix + 1, iy, noteAlpha * 0.22f);
            c.drawPattern(MINI_NOTE_3x4, ix, iy, noteAlpha);

            if (noteState == 3) {
                c.aaDot(noteX - 1.3f, 20.4f, noteAlpha * 0.75f, true);
                c.aaDot(noteX + 1.3f, 20.4f, noteAlpha * 0.75f, true);
            }
        }

        private float getMoteX() {
            float u = idleSceneT / Math.max(0.1f, idleSceneDur);
            float dir = (moteStartX < 12f) ? 1f : -1f;
            return moteStartX + dir * u * 13.0f;
        }

        private void renderFloatingMote(MatrixCanvas c) {
            float u = idleSceneT / Math.max(0.1f, idleSceneDur);
            float mx = getMoteX();
            float my = 5.2f + (float) Math.sin(u * Math.PI * 2.5f) * 2.0f;
            float alpha = (float) Math.sin(u * Math.PI);
            c.softBlob(mx, my, 1.3f, alpha * 0.65f, true);
            c.aaDot(mx, my, alpha, true);
        }

        private void renderRimEffects(MatrixCanvas c, boolean turbo, boolean fast, boolean full, boolean music) {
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
            float p1 = (t * 0.95f) % 1.0f;
            float p2 = (t * 0.95f + 0.5f) % 1.0f;
            c.drawPattern(HEART_3x3, 11, Math.round(6.5f - p1 * 5.0f), (float) Math.sin(p1 * Math.PI) * petEnergy);
            c.aaDot(7.5f + (float) Math.sin(t * 6f) * 1.2f, 7.0f - p2 * 4.5f,
                    (float) Math.sin(p2 * Math.PI) * petEnergy, true);
            c.aaDot(16.5f - (float) Math.sin(t * 6f) * 1.2f, 7.0f - p2 * 4.5f,
                    (float) Math.sin(p2 * Math.PI) * petEnergy, true);
        }

        private void drawTopEqualizer(MatrixCanvas c, int baseY, float bright) {
            int[] xs = { 8, 10, 12, 14, 16 };
            for (int i = 0; i < xs.length; i++) {
                int h = 1 + (int) Math.round(1.4 + 1.4 * Math.sin(t * 9.5f + i * 1.35f));
                for (int k = 0; k < h; k++) {
                    c.max(xs[i], baseY - k, bright * (1f - k * 0.14f));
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

        private static float clamp(float v, float lo, float hi) {
            return Math.max(lo, Math.min(hi, v));
        }

        private static float quadBezier(float p0, float p1, float p2, float u) {
            float inv = 1f - u;
            return inv * inv * p0 + 2f * inv * u * p1 + u * u * p2;
        }

        private static float smoothStep(float x) {
            float u = MatrixCanvas.clamp01(x);
            return u * u * (3f - 2f * u);
        }

        private static float easeOut(float x) {
            float u = 1f - MatrixCanvas.clamp01(x);
            return 1f - u * u;
        }
    }
}
