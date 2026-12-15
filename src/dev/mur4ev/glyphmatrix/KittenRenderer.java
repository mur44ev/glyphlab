package dev.mur4ev.glyphmatrix;

import java.util.Arrays;
import static dev.mur4ev.glyphmatrix.MatrixCanvas.lerp;

/**
 * Orthographic 2.5D renderer. The fur pattern and expressions live on a rotating
 * ellipsoid. Articulated limbs are painted in depth order at sub-LED resolution.
 */
final class KittenRenderer {
    private static final int SS = 6;
    private static final int WIDTH = MatrixCanvas.SIZE * SS;
    private static final float HEAD_W = 5.68f, HEAD_H = 3.92f;
    private final float[] light = new float[WIDTH * WIDTH];
    private final KittenMotion.Pose still = new KittenMotion.Pose();

    KittenRenderer() {
        still.headY = 14f;
        still.chestY = 17.1f;
    }

    void draw(MatrixCanvas canvas, KittenMotion motion, boolean aod) {
        KittenMotion.Pose p = aod ? still : motion.pose;
        Arrays.fill(light, 0);
        // Contact shadow on the floor stays behind during the leap.
        oval(12, 22.05f, 4.9f - .43f * p.lift, .59f, .20f - .04f * p.lift);
        tail(p);
        body(p);
        foreleg(p, -1, false);
        foreleg(p, 1, false);
        head(p);
        foreleg(p, -1, true);
        foreleg(p, 1, true);
        if (!aod) props(motion);
        resolve(canvas, aod ? .54f : 1f);
    }

    private void resolve(MatrixCanvas c, float gain) {
        for (int i = 0; i < MatrixCanvas.COUNT; i++) {
            if (!MatrixCanvas.MASK[i]) continue;
            int start = (i / MatrixCanvas.SIZE * WIDTH + i % MatrixCanvas.SIZE) * SS;
            float sum = 0;
            for (int y = start; y < start + SS * WIDTH; y += WIDTH) {
                for (int x = y; x < y + SS; x++) sum += light[x];
            }
            c.buf[i] = Math.max(c.buf[i], gain * sum / (SS * SS));
        }
    }

    private void tail(KittenMotion.Pose p) {
        // Short links turn progressively around the rump. The last third
        // bends independently, so a flick never stretches the tail or moves its root.
        float x = p.hipX + 2.25f, y = p.hipY + .13f;
        for (int i = 0; i < 13; i++) {
            float u = i / 12f;
            float angle = .40f - 2.33f * u + p.curl * (.30f - .96f * u)
                    + p.flick * u * u + p.lift * .055f;
            float nx = x + .711f * cos(angle);
            float ny = Math.min(20.8f - p.lift * .67f, y + .711f * sin(angle));
            float fur = (i >= 11) ? .95f : (i % 5 == 3 || i % 5 == 4) ? .38f : .65f;
            tube(x, y, nx, ny, .96f - .18f * u, fur);
            x = nx;
            y = ny;
        }
    }

    private void body(KittenMotion.Pose p) {
        float width = 1.94f - .45f * p.stretch;
        for (int side = -1; side <= 1; side += 2) {
            float x = p.hipX + side * (2.59f - .62f * p.stretch);
            oval(x, p.hipY, width, 2.21f, .63f);
            // The hind legs trail the shoulders on takeoff and tuck before landing.
            float footX = x + .22f * side - p.trail * (side < 0 ? 1.3f : .45f);
            float footY = 21.16f - p.lift + p.trail * (side < 0 ? 1.16f : .48f);
            tube(x, p.hipY, footX, footY, 1.04f, .63f);
            oval(footX, footY, 1.36f, .84f, .86f);
        }
        tube(p.hipX, p.hipY - .66f, p.chestX, p.chestY, 2.95f + .11f * p.breath, .62f);
        oval(p.chestX, p.chestY + .33f, 2.12f, 2.97f, .95f);
        oval(p.headX, p.headY + 2.51f, 3.94f, 1.96f, .24f);
    }

    private void foreleg(KittenMotion.Pose p, int side, boolean front) {
        float x = side < 0 ? p.leftX : p.rightX;
        float y = side < 0 ? p.leftY : p.rightY;
        // A paw can pass in front of the cheek. The upper arm remains under the chin.
        float sx = p.chestX + side * 1.87f, sy = p.chestY + .12f;
        float dx = x - sx, dy = y - sy;
        float bend = Math.max(0, 1f - (dx * dx + dy * dy) / 22f);
        float elbowX = (sx + x) * .5f + side * (.4f + 1.05f * bend);
        float elbowY = (sy + y) * .5f + 1.62f * bend;
        if (!front) {
            tube(sx, sy, elbowX, elbowY, 1.13f, .57f);
        } else {
            // Separate a raised white paw from the equally bright cheek.
            float raised = MatrixCanvas.clamp01((19.5f - y) / 3);
            tube(elbowX, elbowY, x, y, 1.11f + .27f * raised, .37f - .29f * raised);
            oval(x, y, 1.36f + .45f * raised, 1.12f + .57f * raised, .33f - .24f * raised);
            tube(elbowX, elbowY, x, y, .87f, .80f + .12f * raised);
            oval(x, y - .08f, 1.23f, 1.01f + .15f * raised, 1.12f);
        }
    }

    private void head(KittenMotion.Pose p) {
        float cy = cos(p.yaw), sy = sin(p.yaw);
        float cr = cos(p.roll), sr = sin(p.roll);
        float cp = cos(p.pitch), sp = sin(p.pitch);
        // Ears are mounted behind the brow. The far ear moves in as the head turns.
        for (int side = -1; side <= 1; side += 2) {
            float fold = side < 0 ? p.leftEar : p.rightEar;
            float ax = side * (4.87f + 1.26f * fold) * cy - 1.05f * sy;
            float ay = -6.66f + 2.04f * fold + .91f * sp;
            float bx = side * 3.06f * cy - .52f * sy;
            ear(p, bx, -1.66f, ax, ay, cr, sr, side);
            float x = p.headX + side * 4.76f * cr - .91f * sr;
            float y = p.headY + side * 4.76f * sr + .91f * cr;
            float len = side * (2.53f - side * sy * 1.89f);
            tube(x, y, x + len * cr, y + len * sr - .62f, .32f, .94f);
            tube(x, y + .47f, x + len * cr * .86f, y + len * sr + 1.07f, .30f, .84f);
        }
        // Inverse roll followed by inverse yaw and pitch. Z is the near hemisphere.
        float rx = HEAD_W - .59f * sy * sy;
        for (int iy = bound(p.headY - 5.6f); iy < bound(p.headY + 5.6f); iy++) {
            float dy = pos(iy) - p.headY;
            for (int ix = bound(p.headX - 6); ix < bound(p.headX + 6); ix++) {
                float dx = pos(ix) - p.headX;
                float ny = (dy * cr - dx * sr) / HEAD_H;
                float nx = (dx * cr + dy * sr) / (rx * (1f + .10f * ny));
                float r = nx * nx + ny * ny;
                if (r > 1) continue;
                float nz = (float) Math.sqrt(1 - r);
                float z = nx * sy + nz * cy;
                float x = (nx * cy - nz * sy) * HEAD_W;
                float y = (ny * cp - z * sp) * HEAD_H;
                float shade = .59f + .28f * nz - .08f * nx - .09f * ny;
                if (z * cp + ny * sp > 0) shade = face(p, x, y, shade);
                light[iy * WIDTH + ix] = shade;
            }
        }
    }

    private void ear(KittenMotion.Pose p, float bx, float by, float tx, float ty,
                     float cr, float sr, int side) {
        float h = by - ty;
        for (int iy = bound(p.headY - 9); iy < bound(p.headY + 2); iy++) {
            float dy = pos(iy) - p.headY;
            for (int ix = bound(p.headX - 8); ix < bound(p.headX + 8); ix++) {
                float dx = pos(ix) - p.headX;
                float v = (dy * cr - dx * sr - ty) / h;
                if (v < 0 || v > 1) continue;
                float w = .34f + 2.20f * v;
                float u = (dx * cr + dy * sr - lerp(tx, bx, v)) / w;
                if (Math.abs(u) > 1) continue;
                float inside = v > .22f && Math.abs(u + .06f * side) < .80f * (v - .22f) / v ? .15f : .96f;
                light[iy * WIDTH + ix] = inside;
            }
        }
    }

    private static float face(KittenMotion.Pose p, float x, float y, float fur) {
        float ax = Math.abs(x);
        // Short tabby stripes along the crown, white cheeks and muzzle.
        if (y < -1.52f && (ax < -.23f * y || y < -2.13f && Math.abs(ax - 1.98f) < -.16f * y))
            fur *= .51f;
        if (y > .7f + .095f * x * x) fur = Math.min(1, fur + .17f);
        if (ax > 4f && Math.abs(y - 1.28f + .25f * (ax - 4f)) < .29f) fur *= .54f;

        float ex = Math.abs(x - .13f * p.gazeX) - 2.28f;
        float lid = Math.max(p.blink, p.smile);
        float ey = y - .11f - .22f * p.gazeY - lid * .18f
                - (p.smile - .48f * p.blink) * (.79f * ex * ex - .34f);
        float width = 1.21f + .13f * lid;
        float height = 1.44f - .86f * lid;
        if (ex * ex / (width * width) + ey * ey / (height * height) < 1) {
            if (lid < .6f && sq(ex + .33f) + sq(ey + .57f) < .132f * (1 - lid)) return .95f;
            return .012f;
        }
        // Nose and jaw stay attached to the muzzle during a turn or yawn.
        if (y > .58f - .49f * p.mouth && y < 1.75f - .49f * p.mouth
                && ax < 1.49f - .72f * (y + .49f * p.mouth)) return .04f;
        if (p.mouth > .03f && sq(x / (1.12f * p.mouth)) + sq((y - 2.20f) / (1.22f * p.mouth)) < 1)
            return y > 2.68f ? .38f : .02f;
        if (ax < 1.46f && Math.abs(y - (1.78f + .54f * sin(ax * 2.48f))) < .33f) return .08f;
        return fur;
    }

    private void props(KittenMotion m) {
        if (m.scene == KittenMotion.Scene.MOTE) {
            oval(m.propX, m.propY, .94f, .94f, 1.24f * m.propAlpha);
            return;
        }
        boolean plane = m.scene == KittenMotion.Scene.PLANE;
        if ((!plane && m.scene != KittenMotion.Scene.NOTE) || m.propAlpha <= 0) return;
        float ca = cos(m.propAngle), sa = sin(m.propAngle);
        float px = m.propX, py = m.propY;
        for (int iy = bound(py - 3.6f); iy < bound(py + 3.6f); iy++) {
            for (int ix = bound(px - 3.6f); ix < bound(px + 3.6f); ix++) {
                float dx = pos(ix) - px, dy = pos(iy) - py;
                float x = dx * ca + dy * sa, y = dy * ca - dx * sa;
                float brightness = 0;
                if (plane) {
                    if (x > -2.35f && Math.abs(y) < (2.56f - x) * .44f && x > -1.38f - Math.abs(y))
                        brightness = y > .08f && y < .38f - .11f * x ? .44f : 1f;
                } else if (sq(x + .56f) + sq(y - 1.18f) < 1.57f
                        || x > -.57f && x < .55f && y > -2.28f && y < 1.19f
                        || x > 0 && x < 1.95f && y > -2.28f + .72f * x && y < -1f + .72f * x) {
                    brightness = 1;
                }
                int i = iy * WIDTH + ix;
                light[i] = Math.max(light[i], m.propAlpha * brightness);
            }
        }
        float hit = m.age - (plane ? KittenMotion.PLANE_HIT : KittenMotion.NOTE_HIT);
        if (hit > 0 && hit < .22f) {
            float u = hit / .22f;
            float x = plane ? 19.8f : 4.38f;
            float y = plane ? 10.36f : 13f;
            for (int i = 0; i < 3; i++) {
                float a = i * 2.094f + .56f;
                float r = 1.07f + 2.1f * u;
                oval(x + r * cos(a), y + r * sin(a), .66f, .66f, 1 - u);
            }
        }
    }

    private void oval(float cx, float cy, float rx, float ry, float value) {
        for (int y = bound(cy - ry); y < bound(cy + ry); y++) {
            float v = (pos(y) - cy) / ry;
            for (int x = bound(cx - rx); x < bound(cx + rx); x++) {
                float u = (pos(x) - cx) / rx;
                float d = u * u + v * v;
                if (d <= 1) light[y * WIDTH + x] = Math.min(1, value * (.96f - .19f * d - .16f * v - .11f * u));
            }
        }
    }

    private void tube(float x0, float y0, float x1, float y1, float r, float value) {
        float dx = x1 - x0, dy = y1 - y0;
        float inv = 1f / Math.max(.001f, dx * dx + dy * dy);
        int right = bound(Math.max(x0, x1) + r);
        int bottom = bound(Math.max(y0, y1) + r);
        for (int y = bound(Math.min(y0, y1) - r); y < bottom; y++) {
            for (int x = bound(Math.min(x0, x1) - r); x < right; x++) {
                float u = pos(x) - x0, v = pos(y) - y0;
                float t = MatrixCanvas.clamp01((u * dx + v * dy) * inv);
                float d = sq(u - dx * t) + sq(v - dy * t);
                if (d <= r * r) light[y * WIDTH + x] = value * (1f - .31f * d / (r * r));
            }
        }
    }

    private static int bound(float x) { return Math.max(0, Math.min(WIDTH, Math.round((x + .5f) * SS))); }
    private static float pos(int i) { return (i + .5f) / SS - .5f; }
    private static float sin(float x) { return (float) Math.sin(x); }
    private static float cos(float x) { return (float) Math.cos(x); }
    private static float sq(float x) { return x * x; }
}
