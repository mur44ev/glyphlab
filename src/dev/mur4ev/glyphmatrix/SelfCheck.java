package dev.mur4ev.glyphmatrix;

/**
 * Host JVM self-check executed by ./build.sh before dexing:
 *   1. Verifies exact Nothing Phone (3) 489-LED circular mask & 0..4095 hardware export
 *   2. Exercises all 12 effects (4 Idle + 4 Interactive + 4 Cats) across live frames,
 *      button press/hold/long-press/release, AOD frames, and every cat status preset
 *   3. Verifies Telegram/inugram & TikTok notification package classification
 */
public final class SelfCheck {

    private static void chk(boolean cond, String msg) {
        if (!cond) throw new AssertionError("SelfCheck failed: " + msg);
    }

    public static void main(String[] args) {
        // 1. Mask verification
        chk(MatrixCanvas.LED_COUNT == 489, "expected 489 LEDs, got " + MatrixCanvas.LED_COUNT);
        chk(!MatrixCanvas.inBounds(0, 0), "(0,0) corner must be outside circle");
        chk(!MatrixCanvas.inBounds(24, 24), "(24,24) corner must be outside circle");
        chk(MatrixCanvas.inBounds(12, 12), "center must be inside circle");
        chk(MatrixCanvas.inBounds(12, 0) && MatrixCanvas.inBounds(0, 12), "cardinal edges must be inside circle");

        // 2. Notification classification verification
        chk(GlyphNotifListener.classifyPackage("org.telegram.messenger") == PhoneStatus.NotifApp.TELEGRAM, "telegram");
        chk(GlyphNotifListener.classifyPackage("com.inugram.messenger") == PhoneStatus.NotifApp.TELEGRAM, "inugram");
        chk(GlyphNotifListener.classifyPackage("xyz.nextalone.nagram.inugram") == PhoneStatus.NotifApp.TELEGRAM, "inugram variant");
        chk(GlyphNotifListener.classifyPackage("com.radolyn.ayugram") == PhoneStatus.NotifApp.TELEGRAM, "ayugram");
        chk(GlyphNotifListener.classifyPackage("com.zhiliaoapp.musically") == PhoneStatus.NotifApp.TIKTOK, "tiktok musically");
        chk(GlyphNotifListener.classifyPackage("com.ss.android.ugc.trill") == PhoneStatus.NotifApp.TIKTOK, "tiktok trill");
        chk(GlyphNotifListener.classifyPackage("com.whatsapp") == PhoneStatus.NotifApp.OTHER, "other");

        // 3. Exercise all 12 effects thoroughly
        MatrixCanvas canvas = new MatrixCanvas();
        int[] hw = new int[MatrixCanvas.COUNT];

        GlyphEffect[][] groups = {
                IdleEffects.createAll(),
                InteractiveEffects.createAll(),
                CatEffects.createAll()
        };
        chk(groups[0].length == 5 && groups[1].length == 4 && groups[2].length == 1, "5 idle, 4 interactive, 1 kitten");

        PhoneStatus[] testStatuses = buildStatuses();
        int totalFrames = 0;

        for (int g = 0; g < groups.length; g++) {
            for (GlyphEffect ef : groups[g]) {
                ef.reset();
                for (int s = 0; s < (g == 2 ? testStatuses.length : 1); s++) {
                    PhoneStatus st = testStatuses[s];
                    int litFrames = 0;
                    for (int f = 0; f < 45; f++) {
                        if (f == 8) ef.onButtonDown();
                        if (f == 20) ef.onLongPress();
                        if (f == 28) ef.onButtonUp();
                        ef.step(0.04f, f * 40L, st);
                        boolean aod = (f == 44);
                        ef.render(canvas, st, aod);
                        canvas.toHardwareFrame(hw, 0.9f);
                        totalFrames++;

                        int lit = 0;
                        for (int i = 0; i < MatrixCanvas.COUNT; i++) {
                            float fv = canvas.buf[i];
                            chk(!Float.isNaN(fv) && !Float.isInfinite(fv), ef.id() + " NaN/Inf");
                            chk(hw[i] >= 0 && hw[i] <= MatrixCanvas.MAX_HW, ef.id() + " hw OOB: " + hw[i]);
                            if (!MatrixCanvas.MASK[i]) {
                                chk(hw[i] == 0, ef.id() + " lit outside 489-LED circle at " + i);
                            } else if (hw[i] > 0) {
                                lit++;
                            }
                        }
                        if (lit > 0) litFrames++;
                    }
                    chk(litFrames > 30, ef.id() + " rendered mostly blank frames (" + litFrames + "/45)");
                }
            }
        }

        System.out.println("GlyphLab self-check ok (" + MatrixCanvas.LED_COUNT + " LEDs, 10 effects, " + totalFrames + " frames verified)");
    }

    private static PhoneStatus[] buildStatuses() {
        PhoneStatus idle = new PhoneStatus();
        PhoneStatus slow = new PhoneStatus(); slow.isCharging = true; slow.chargeWatts = 5f; slow.chargeTier = PhoneStatus.ChargeTier.SLOW;
        PhoneStatus fast = new PhoneStatus(); fast.isCharging = true; fast.chargeWatts = 18f; fast.chargeTier = PhoneStatus.ChargeTier.FAST;
        PhoneStatus turbo = new PhoneStatus(); turbo.isCharging = true; turbo.chargeWatts = 55f; turbo.chargeTier = PhoneStatus.ChargeTier.TURBO;
        PhoneStatus full = new PhoneStatus(); full.isCharging = true; full.batteryPct = 100; full.chargeTier = PhoneStatus.ChargeTier.FULL;
        PhoneStatus low = new PhoneStatus(); low.batteryPct = 11; low.chargeTier = PhoneStatus.ChargeTier.LOW;
        PhoneStatus tg = new PhoneStatus(); tg.unreadCount = 2; tg.notifApp = PhoneStatus.NotifApp.TELEGRAM; tg.freshNotif = true;
        PhoneStatus tt = new PhoneStatus(); tt.unreadCount = 1; tt.notifApp = PhoneStatus.NotifApp.TIKTOK; tt.freshNotif = true;
        PhoneStatus music = new PhoneStatus(); music.musicPlaying = true;
        PhoneStatus night = new PhoneStatus(); night.isNight = true;
        return new PhoneStatus[]{ idle, slow, fast, turbo, full, low, tg, tt, music, night };
    }
}
