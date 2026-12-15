package dev.mur4ev.glyphmatrix;

import java.util.Arrays;
import java.util.EnumSet;
import static dev.mur4ev.glyphmatrix.KittenMotion.Scene;
import static dev.mur4ev.glyphmatrix.PhoneStatus.NotifApp;

/** Desktop-only checks for timing and contacts that a nonblank-frame test cannot detect. */
public final class KittenCheck {
    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError("Kitten: " + message);
    }

    private static PhoneStatus event(NotifApp app, long stamp) {
        PhoneStatus s = new PhoneStatus();
        s.notifApp = app;
        s.freshNotif = true;
        s.lastNotifElapsedMs = stamp;
        s.unreadCount = 1;
        return s;
    }

    public static void run() {
        for (int fps : new int[]{15, 25, 30, 60}) {
            strike(fps, true);
            strike(fps, false);
        }
        KittenMotion m = new KittenMotion();
        PhoneStatus tg = event(NotifApp.TELEGRAM, 1);
        PhoneStatus tt = event(NotifApp.TIKTOK, 2);
        for (int i = 0; i < 63; i++) m.step(.04f, 0, tg);
        m.step(.04f, 0, tt);
        check(m.scene == Scene.PLANE && m.pose.lift > 3, "new event cut the leap short");
        for (int i = 0; i < 48; i++) m.step(.04f, 0, tt);
        check(m.scene == Scene.NOTE && m.pose.lift == 0, "queued event missing after landing");
        for (int i = 0; i < 105; i++) m.step(.04f, 0, tt);
        check(m.scene == Scene.REST, "same event replayed");
        m.step(.04f, 0, event(NotifApp.TIKTOK, 3));
        check(m.scene == Scene.NOTE, "new event from the same app was lost");

        PhoneStatus idle = new PhoneStatus();
        m.reset();
        EnumSet<Scene> seen = EnumSet.noneOf(Scene.class);
        MatrixCanvas canvas = new MatrixCanvas();
        KittenRenderer renderer = new KittenRenderer();
        for (int i = 0; i < 4500; i++) {
            m.step(.04f, 0, idle);
            seen.add(m.scene);
            if (i % 5 == 0) {
                canvas.clear();
                renderer.draw(canvas, m, false);
                for (float v : canvas.buf) check(v >= 0 && v <= 1, "invalid brightness");
            }
        }
        check(seen.containsAll(EnumSet.of(Scene.LOOK, Scene.WASH, Scene.YAWN, Scene.MOTE, Scene.NAP)),
                "idle scenes missing");
        GlyphEffect cat = CatEffects.create(0);
        cat.step(.04f, tg.lastNotifElapsedMs, tg);
        cat.render(canvas, tg, true);
        float[] still = canvas.buf.clone();
        cat.onButtonDown();
        for (int i = 0; i < 63; i++) cat.step(.04f, (i + 1) * 40L, tg);
        cat.render(canvas, tg, true);
        check(Arrays.equals(still, canvas.buf), "AOD follows the moving pose");
        System.out.println("Kitten OK: contact at 15/25/30/60 FPS, event queue, idle scenes, stable AOD.");
    }

    private static void strike(int fps, boolean plane) {
        KittenMotion m = new KittenMotion();
        PhoneStatus s = event(plane ? NotifApp.TELEGRAM : NotifApp.TIKTOK, 42);
        float hit = plane ? KittenMotion.PLANE_HIT : KittenMotion.NOTE_HIT;
        int frames = Math.round(fps * hit);
        for (int i = 0; i < frames; i++) {
            if (i == fps) s.freshNotif = false;
            m.step(1f / fps, 0, s);
            if (!plane) check(m.pose.rightX == 13.45f && m.pose.rightY == 21.45f, "support paw slid");
        }
        KittenMotion.Pose p = m.pose;
        float dx = m.propX - (plane ? p.rightX : p.leftX);
        float dy = m.propY - (plane ? p.rightY : p.leftY);
        check(m.propAlpha > .95f && Math.hypot(dx, dy) < 2.2, "miss at " + fps + " FPS");
        if (plane) {
            check(p.lift > 3.5f, "jump missing");
            for (int i = frames; i < 3 * fps; i++) m.step(1f / fps, 0, s);
            check(p.lift == 0 && p.leftY == 21.45f && p.rightY == 21.45f, "unsettled feet");
        }
    }
}
