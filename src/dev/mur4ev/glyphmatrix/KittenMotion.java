package dev.mur4ev.glyphmatrix;

import java.util.Random;
import static dev.mur4ev.glyphmatrix.MatrixCanvas.lerp;

/** Animation in LED coordinates. Time is in seconds, Y points down, left and right are screen sides. */
final class KittenMotion {
    static final float PLANE_HIT = 2.56f;
    static final float NOTE_HIT = 1.40f;
    private static final float PI = (float) Math.PI;
    private static final float FLOOR = 21.45f;
    private static final float LEFT = 10.55f, RIGHT = 13.45f;
    private static final float LEAP = 2.30f, LAND = 2.90f;

    // The feet have independent targets in world space. Only the spine follows the hips.
    static final class Pose {
        float hipX = 12f, hipY = 19.55f, chestX = 12f, chestY = 16.8f;
        float headX = 12f, headY = 13.05f;
        float leftX = LEFT, leftY = FLOOR, rightX = RIGHT, rightY = FLOOR;
        float yaw, pitch, roll, gazeX, gazeY, blink, smile, mouth;
        float leftEar, rightEar, stretch, lift, trail, curl, flick, breath;
    }

    enum Scene {
        REST(0), LOOK(3.55f), WASH(3.9f), YAWN(3.6f), MOTE(4.5f), NAP(6.6f),
        PLANE(4.32f), NOTE(3.88f), BELL(2.4f);
        final float duration;
        Scene(float duration) { this.duration = duration; }
    }

    private final Random rng = new Random();
    final Pose pose = new Pose();
    private final Pose target = new Pose();
    private Scene pending = Scene.REST, lastIdle = Scene.REST;
    Scene scene;
    float age, time, pet, petTime, propX, propY, propAngle, propAlpha;
    private float idleIn, blinkIn, blinkDuration, twitchIn, twitchSide, direction;
    private float groove, sleepy, full, blink, breathPhase, eyeX, eyeY;
    private long lastStamp;
    private PhoneStatus.NotifApp lastApp;
    private boolean pressed, starting;

    KittenMotion() { reset(); }

    void reset() {
        starting = true;
        pending = lastIdle = scene = Scene.REST;
        lastStamp = Long.MIN_VALUE;
        lastApp = PhoneStatus.NotifApp.NONE;
        age = time = pet = petTime = propAlpha = 0;
        groove = sleepy = full = blink = breathPhase = eyeX = eyeY = 0;
        direction = twitchSide = 1;
        idleIn = 1.65f;
        blinkIn = 1.05f;
        blinkDuration = .27f;
        twitchIn = .48f;
        pressed = false;
        neutral(target);
        follow(1f, 1f, 1f, 1f);
        pose.gazeX = pose.gazeY = 0;
    }

    void touch(boolean down) {
        if (down && !pressed && pet < .1f) petTime = 0;
        pressed = down;
    }

    void step(float dt, long nowMs, PhoneStatus status) {
        if (starting) {
            // A live session gets a new idle sequence. Replays use a fixed start time.
            rng.setSeed(2026L ^ nowMs);
            starting = false;
        }
        if (status.freshNotif && status.notifApp != PhoneStatus.NotifApp.NONE
                && (status.lastNotifElapsedMs != lastStamp || status.notifApp != lastApp)) {
            lastStamp = status.lastNotifElapsedMs;
            lastApp = status.notifApp;
            pending = switch (lastApp) {
                case TELEGRAM -> Scene.PLANE;
                case TIKTOK -> Scene.NOTE;
                default -> Scene.BELL;
            };
        } else if (!status.freshNotif && status.lastNotifElapsedMs == 0) {
            lastApp = PhoneStatus.NotifApp.NONE; // simulated events without timestamps
        }

        // Resolve even a short strike on a slow frame. AOD can advance by half a second at once.
        int n = Math.max(1, (int) Math.ceil(dt * 60));
        for (int i = 0; i < n; i++) advance(dt / n, status);
    }

    private boolean reacting() {
        return scene == Scene.PLANE || scene == Scene.NOTE || scene == Scene.BELL;
    }

    private void start(Scene next) {
        scene = next;
        age = 0;
        propAlpha = 0;
    }

    private void advance(float dt, PhoneStatus st) {
        time += dt;
        if (time > 3600f) time -= 3600f;
        age += dt;
        if (scene != Scene.REST && age >= scene.duration) {
            start(Scene.REST);
            idleIn = 2.1f + 2.8f * rng.nextFloat();
        }

        // Finish a landing or swat even when the notification is dismissed or replaced.
        boolean keepStatus = st.isCharging || st.unreadCount > 0 || st.chargeTier != PhoneStatus.ChargeTier.NONE;
        if (!reacting()) {
            if (pending != Scene.REST) {
                start(pending);
                age = dt;
                pending = Scene.REST;
            } else if (pressed || st.musicPlaying || pet > .15f || (scene == Scene.MOTE && keepStatus)) {
                if (scene != Scene.REST) start(Scene.REST);
                idleIn = 1.9f;
            } else if (scene == Scene.REST && (idleIn -= dt) <= 0f) {
                chooseIdle(st.isNight || st.chargeTier == PhoneStatus.ChargeTier.LOW, keepStatus);
            }
        }

        float attention = reacting() ? 0f : 1f;
        pet += ((pressed ? attention : 0f) - pet) * response(dt, pressed ? 8f : 4.5f);
        if (pet > .001f || pressed) petTime += dt;
        groove += ((st.musicPlaying ? attention * (1f - pet) : 0f) - groove) * response(dt, 5f);
        sleepy += ((st.chargeTier == PhoneStatus.ChargeTier.LOW ? attention : 0f) - sleepy) * response(dt, 3f);
        full += ((st.chargeTier == PhoneStatus.ChargeTier.FULL ? attention : 0f) - full) * response(dt, 3f);
        breathPhase = (breathPhase + dt * (scene == Scene.NAP ? 1.55f : 2.4f)) % (2 * PI);
        updateReflexes(dt);
        Pose p = target;
        neutral(p);
        if (scene == Scene.REST) rest(p);
        else if (scene == Scene.PLANE) plane(p, age);
        else if (scene == Scene.NOTE) note(p, age);
        else if (scene == Scene.BELL) bell(p, age);
        else idle(p, age);
        // Keep ears clear of the status glyph without pinning a breathing or nodding head.
        if ((keepStatus || st.musicPlaying || scene == Scene.BELL)
                && scene != Scene.PLANE && scene != Scene.NOTE) {
            float space = (1 - pet) * (1.04f + 2.64f * Math.abs(p.roll));
            p.headY += space * (1 - curve(p.headY, 13.4f, 16.4f));
            p.chestY += .34f * space;
        }

        // Gaze arrives first. The neck and spine settle later. Use the authored ballistic
        // path directly during flight, so damping never delays the paw relative to the prop.
        float exact = scene == Scene.PLANE ? window(age, 1.98f, 2.16f, 3.2f, 3.5f)
                : scene == Scene.NOTE ? window(age, .88f, 1.12f, 1.86f, 2.18f) : 0f;
        float eyes = response(dt, 48);
        eyeX = lerp(eyeX, p.gazeX, eyes);
        eyeY = lerp(eyeY, p.gazeY, eyes);
        follow(lerp(response(dt, 8), 1f, exact), lerp(response(dt, 13), 1f, exact),
                lerp(response(dt, 18), 1f, exact), response(dt, 9));
        pose.gazeX = eyeX;
        pose.gazeY = eyeY;
    }

    private void follow(float body, float head, float feet, float tail) {
        Pose a = pose, b = target;
        a.hipX = lerp(a.hipX, b.hipX, body);
        a.hipY = lerp(a.hipY, b.hipY, body);
        a.chestX = lerp(a.chestX, b.chestX, body);
        a.chestY = lerp(a.chestY, b.chestY, body);
        a.headX = lerp(a.headX, b.headX, head);
        a.headY = lerp(a.headY, b.headY, head);
        a.leftX = lerp(a.leftX, b.leftX, feet);
        a.leftY = lerp(a.leftY, b.leftY, feet);
        a.rightX = lerp(a.rightX, b.rightX, feet);
        a.rightY = lerp(a.rightY, b.rightY, feet);
        a.yaw = lerp(a.yaw, b.yaw, head);
        a.pitch = lerp(a.pitch, b.pitch, head);
        a.roll = lerp(a.roll, b.roll, head);
        a.smile = lerp(a.smile, b.smile, head);
        a.blink = Math.max(blink, lerp(a.blink, b.blink, feet));
        a.mouth = lerp(a.mouth, b.mouth, head);
        a.leftEar = lerp(a.leftEar, b.leftEar, feet);
        a.rightEar = lerp(a.rightEar, b.rightEar, feet);
        a.stretch = lerp(a.stretch, b.stretch, body);
        a.lift = lerp(a.lift, b.lift, feet);
        a.trail = lerp(a.trail, b.trail, feet);
        a.curl = lerp(a.curl, b.curl, tail);
        a.flick = lerp(a.flick, b.flick, tail);
        a.breath = b.breath;
    }

    private void updateReflexes(float dt) {
        blinkIn -= dt;
        if (blinkIn < -blinkDuration) {
            blinkIn = 2.3f + rng.nextFloat() * 4.8f;
            blinkDuration = .22f + .18f * rng.nextFloat();
        }
        blink = reacting() ? 0 : window(-blinkIn / blinkDuration, 0, .34f, .52f, 1);
        twitchIn -= dt;
        if (twitchIn < -.52f) {
            twitchIn = 3.1f + rng.nextFloat() * 4.2f;
            twitchSide = rng.nextBoolean() ? 1f : -1f;
        }
    }

    private void neutral(Pose p) {
        float b = sin(breathPhase - .45f) + .17f * sin(2 * breathPhase);
        p.breath = b;
        p.hipX = p.chestX = p.headX = 12;
        p.hipY = 19.55f;
        p.chestY = 16.8f - .22f * b;
        p.headY = 13.05f - .14f * b;
        p.leftX = LEFT;
        p.rightX = RIGHT;
        p.leftY = p.rightY = FLOOR;
        p.yaw = p.roll = p.gazeX = p.gazeY = 0;
        p.pitch = -.015f * b;
        p.blink = p.smile = p.mouth = p.stretch = p.lift = p.trail = 0;
        float ear = .64f * pulse(-twitchIn, 0, .09f, .25f) + .27f * pulse(-twitchIn, .23f, .30f, .47f);
        p.leftEar = twitchSide < 0 ? ear : 0;
        p.rightEar = twitchSide > 0 ? ear : 0;
        p.curl = .10f * sin(time * 1.5f);
        p.flick = .20f * sin(time * 1.72f - .6f);
    }

    private void rest(Pose p) {
        float tired = sleepy * (1f - pet) * (1f - groove);
        p.headY += .82f * tired;
        p.chestY += .45f * tired;
        p.pitch += .19f * tired;
        p.blink = .46f * tired;
        p.leftEar += .46f * tired;
        p.rightEar += .39f * tired;
        p.smile = full * .7f;
        p.curl += .38f * tired;

        float sway = sin(time * 3.84f);
        float nod = sin(time * 7.68f - .6f);
        p.chestX += .62f * groove * sway;
        p.headX += .92f * groove * sin(time * 3.84f - .45f);
        p.headY += .44f * groove * nod;
        p.roll += .19f * groove * sin(time * 3.84f - .85f);
        p.pitch += .14f * groove * nod;
        p.yaw += .24f * groove * sway;
        p.curl += .68f * groove * sin(time * 3.84f - 1.2f);

        // Lean cheek-first into a stroke. Alternate paws rather than shaking the whole body.
        float rub = sin(petTime * 2.9f);
        float knead = sin(petTime * 6.4f);
        p.smile = lerp(p.smile, 1, pet);
        p.headX += 1.08f * pet * rub;
        p.headY -= pet * (.50f + .38f * sin(petTime * 5.8f));
        p.chestX += .52f * pet * rub;
        p.yaw += .25f * pet * sin(petTime * 2.9f + .45f);
        p.roll -= .25f * pet * rub;
        p.pitch -= .19f * pet;
        p.leftEar += pet * (.38f - .32f * rub);
        p.rightEar += pet * (.38f + .32f * rub);
        p.leftY -= pet * Math.max(0, knead) * 1.2f;
        p.rightY -= pet * Math.max(0, -knead) * 1.2f;
        p.flick += pet * sin(petTime * 3.2f);
    }

    // The first look is a short introduction, then leave irregular quiet intervals between actions.
    private void chooseIdle(boolean night, boolean keepStatus) {
        Scene next;
        if (lastIdle == Scene.REST) next = night ? Scene.NAP : Scene.LOOK;
        else {
            do {
                next = switch (rng.nextInt(night ? 8 : 5)) {
                    case 0 -> Scene.WASH;
                    case 1 -> Scene.YAWN;
                    case 2 -> Scene.MOTE;
                    case 3 -> Scene.LOOK;
                    default -> Scene.NAP;
                };
            } while (next == lastIdle || (next == Scene.MOTE && keepStatus));
        }
        lastIdle = next;
        direction = rng.nextBoolean() ? 1 : -1;
        start(next);
    }

    private void look(Pose p, float x, float y) {
        p.gazeX = x;
        p.gazeY = y;
        p.yaw = .38f * x;
        p.pitch = .27f * y;
        p.headX += .94f * x;
        p.chestX += .48f * x;
        p.headY += .46f * y;
    }

    private void idle(Pose p, float s) {
        switch (scene) {
            case LOOK -> {
                float turn = window(s, .10f, .52f, 2.48f, 3.22f);
                float tilt = window(s, .65f, 1.14f, 1.94f, 2.32f);
                look(p, direction * turn, -.54f * tilt);
                p.roll = direction * (.31f * tilt - .09f * pulse(s, 1.96f, 2.34f, 2.86f));
                float ear = .86f * pulse(s, 0, .13f, .44f) + .58f * pulse(s, 1.31f, 1.4f, 1.62f);
                if (direction > 0) p.rightEar += ear;
                else p.leftEar += ear;
                p.flick += 1.35f * pulse(s, .55f, 1.05f, 2.02f);
            }
            case WASH -> {
                float up = window(s, .18f, .81f, 2.98f, 3.54f);
                float lick = pulse(s, .46f, .88f, 1.24f) + pulse(s, 1.75f, 2.05f, 2.39f);
                float wipe = pulse(s, 1.00f, 1.38f, 1.96f) + pulse(s, 2.21f, 2.56f, 3.16f);
                p.chestX -= .75f * up;
                p.headX -= .6f * wipe;
                p.headY += 1.27f * up + .48f * lick;
                p.pitch = .25f * up + .12f * lick;
                p.roll = -.24f * wipe + .12f * lick;
                p.yaw = .25f * up;
                p.rightX += up * (.37f + 1.65f * wipe);
                p.rightY -= up * (4.38f + 3.48f * wipe);
                p.blink = Math.min(1, .32f * up + 1.4f * wipe + .66f * lick);
                p.rightEar += .85f * wipe;
                p.curl += up * .62f;
            }
            case YAWN -> {
                float reach = window(s, .10f, 1f, 1.98f, 3.32f);
                float open = window(s, .62f, 1.51f, 1.75f, 2.44f);
                p.mouth = open;
                p.blink = window(s, .18f, .81f, 2.39f, 3.12f);
                p.pitch = -.33f * open;
                p.headY -= .84f * open - .78f * pulse(s, 2.10f, 2.57f, 3.37f);
                p.leftX -= .94f * reach;
                p.rightX += .87f * reach;
                p.leftY += .55f * reach;
                p.rightY += .50f * reach;
                p.stretch = .7f * reach;
                p.chestY -= .62f * reach;
                p.leftEar += .48f * open;
                p.rightEar += .48f * open;
            }
            case MOTE -> {
                float u = s / scene.duration;
                propX = 12f + direction * (6.8f * cos(PI * u) + .9f * sin(10f * u));
                propY = 4.65f + 1.52f * sin(2.9f * PI * u);
                propAlpha = window(s, 0, .48f, 3.62f, 4.29f);
                float focus = window(s, .16f, .66f, 3.92f, 4.5f);
                look(p, (propX - 12) * .14f * focus, (propY - 11f) * .12f * focus);
                p.roll = -.18f * p.gazeX;
            }
            case NAP -> {
                float down = window(s, .32f, 1.77f, 5.29f, 6.46f);
                p.chestY += 1.65f * down;
                p.headY += (3.4f - .17f * p.breath) * down;
                p.headX -= .92f * down;
                p.pitch += .20f * down;
                p.yaw = -.31f * down;
                p.roll = -.23f * down;
                p.blink = window(s, .10f, 1.1f, 5.25f, 6.35f);
                p.leftEar += .54f * down;
                p.rightEar += .42f * down;
                p.leftX -= .53f * down;
                p.rightX += .45f * down;
                p.curl += 1.1f * down;
                p.hipX += .69f * down;
            }
            default -> { }
        }
    }

    private void plane(Pose p, float s) {
        // The glider banks around the left rim, dips into paw range and deflects on contact.
        float bank = curve(s, .83f, 1.18f);
        if (s < .96f) {
            float u = 1 - s / .96f;
            propX = 4.35f + 17.4f * u * u;
            propY = 6.5f - 3.5f * sin(PI * u);
        } else if (s < PLANE_HIT) {
            float u = (s - .96f) / (PLANE_HIT - .96f);
            propX = lerp(4.35f, 20.25f, smooth(u)) + 1.21f * pulse(u, .52f, .84f, 1);
            propY = 6.5f - 3.6f * sin(PI * u) + 3.65f * u * u - 1.26f * pulse(u, .66f, .86f, 1);
        } else {
            float d = s - PLANE_HIT;
            propX = 20.25f + 8.5f * d;
            propY = 10.15f - 19f * d + 6f * d * d;
        }
        propAngle = PI * (1f - bank) + .88f * curve(s, 1.75f, 2.51f) - 1.95f * curve(s, PLANE_HIT, 2.72f);
        propAlpha = window(s, 0, .15f, 2.79f, 3.1f);
        float focus = window(s, .08f, .38f, 3.49f, 4.23f);
        float crouch = window(s, 1.56f, 2.14f, 2.16f, LEAP);
        float rebound = pulse(s, LAND, 3.04f, 3.52f);
        float extend = window(s, 2.17f, 2.38f, 2.58f, LAND);
        float u = clamp((s - LEAP) / (LAND - LEAP), 0, 1);
        float flight = 4f * u * (1 - u);
        float reach = window(s, 2.21f, PLANE_HIT, 2.59f, LAND);
        float tuck = window(s, 2.20f, 2.49f, 2.59f, 2.84f);
        float shift = window(s, 2.14f, 2.87f, 3.15f, 4.21f);
        float wiggle = sin((s - 1.6f) * 21) * crouch;
        look(p, clamp((propX - 12) / 8f, -1, 1) * focus, -.84f * focus + .66f * flight);
        p.lift = 3.92f * flight;
        p.trail = window(s, 2.28f, 2.47f, 2.57f, 2.93f);
        p.stretch = extend;
        p.hipX += .89f * shift - .59f * crouch + .46f * wiggle - .74f * p.trail;
        p.hipY += .34f * crouch - p.lift + .48f * rebound;
        p.chestX += .90f * shift - .78f * crouch + .58f * extend;
        p.chestY += 1.72f * crouch - p.lift - .94f * extend + 1.36f * rebound;
        p.headX += .79f * shift - .89f * crouch - 1.40f * extend;
        p.headY += 2.37f * crouch - p.lift - .17f * extend + 2.05f * rebound;
        p.roll = -.11f * p.gazeX + .13f * flight;
        p.blink = .22f * crouch + .83f * pulse(s, 2.86f, 2.98f, 3.17f);
        p.leftEar += .72f * crouch + .42f * rebound;
        p.rightEar += .65f * crouch + .48f * rebound;
        p.curl -= .8f * crouch + 1.1f * flight;
        p.flick += 1.25f * wiggle + .27f * extend;

        // A leading foreleg and a second tucked paw. Both reach the floor before the chest.
        p.rightX = lerp(RIGHT + shift, 19.03f, reach) + .91f * sin(PI * reach);
        p.rightY = lerp(FLOOR, 11.24f, reach);
        p.leftX = lerp(LEFT + shift, 14.45f, tuck);
        p.leftY = lerp(FLOOR, 14.04f, tuck) - (1 - tuck) * p.lift;
    }

    private void note(Pose p, float s) {
        float d = s - NOTE_HIT;
        // First flight and a much smaller bounce. Keep the note inside the circular bezel.
        if (d < 0) {
            propX = 3.48f + .37f * cos(4.49f * d);
            propY = 12.85f + .63f * sin(5.2f * d);
        } else if (d < .90f) {
            propX = 3.85f - 4.4f * d + 6.3f * d * d;
            propY = 12.85f - 5f * d + 14f * d * d;
        } else {
            float u = clamp(d - .90f, 0, .47f);
            propX = 4.993f + 3f * u;
            propY = 19.69f - 9.4f * u + 20f * u * u;
        }
        propAngle = d < 0 ? .12f * sin(4.6f * d) : -4.85f * Math.min(d, 1.37f);
        propAlpha = window(s, .04f, .35f, 2.72f, 3.17f);
        float focus = window(s, .12f, .58f, 3.18f, 3.82f);
        float load = window(s, .54f, 1.06f, 1.13f, NOTE_HIT);
        float swat = window(s, 1.13f, NOTE_HIT, 1.46f, 1.98f);
        float wind = window(s, .72f, 1.08f, 1.18f, 1.57f);
        float down = window(s, 1.75f, 2.4f, 3.10f, 3.78f);
        look(p, -.96f * focus, clamp((propY - 13f) * .15f, -.4f, 1f) * focus);
        p.hipX += .68f * load;
        p.headX += .80f * load + .9f * swat - .34f * down;
        p.headY += .54f * load - .94f * swat + 1.14f * down;
        p.roll = -.26f * load + .17f * swat - .2f * down;
        p.chestX += .61f * load - 1.05f * swat;
        p.chestY -= .76f * swat;
        p.leftX = lerp(LEFT - 1.7f * wind, 4.96f, swat);
        p.leftY = lerp(FLOOR - 4.3f * wind, 13.46f, swat) + .87f * pulse(s, 1.4f, 1.6f, 1.93f);
        p.leftEar += .75f * pulse(s, .16f, .27f, .49f);
        p.flick += 1.4f * load - 1.1f * swat;
    }

    private void bell(Pose p, float s) {
        float listen = window(s, .08f, .42f, 1.62f, 2.34f);
        look(p, -.28f * listen, -listen);
        p.roll = -.3f * window(s, .36f, .78f, 1.34f, 2.07f);
        p.leftEar += .8f * pulse(s, 0, .12f, .32f);
        p.rightEar += .65f * pulse(s, .23f, .33f, .54f);
        p.chestY -= .4f * listen;
    }

    private static float response(float dt, float rate) { return 1f - (float) Math.exp(-dt * rate); }
    private static float sin(float a) { return (float) Math.sin(a); }
    private static float cos(float a) { return (float) Math.cos(a); }
    private static float clamp(float x, float min, float max) { return Math.min(max, Math.max(min, x)); }
    private static float smooth(float u) { return u * u * (3 - 2 * u); }
    private static float curve(float t, float a, float b) { return smooth(clamp((t - a) / (b - a), 0, 1)); }
    private static float pulse(float t, float a, float peak, float b) { return window(t, a, peak, peak, b); }
    private static float window(float t, float a, float b, float c, float d) {
        return curve(t, a, b) * (1 - curve(t, c, d));
    }
}
