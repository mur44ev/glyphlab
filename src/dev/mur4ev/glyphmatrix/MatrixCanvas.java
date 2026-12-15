package dev.mur4ev.glyphmatrix;

import java.util.Arrays;

/**
 * 25x25 floating-point LED framebuffer with the exact 489-LED circular mask
 * of Nothing Phone (3) and perceptual gamma mapping to 12-bit hardware (0..4095).
 */
public final class MatrixCanvas {
    public static final int SIZE = 25;
    public static final int COUNT = SIZE * SIZE;
    public static final float CENTER = 12.0f;
    public static final int MAX_HW = 4095;

    /** Exact active LED count per row on Nothing Phone (3) = 489 LEDs total. */
    public static final int[] ROW_WIDTHS = {
            7, 11, 15, 17, 19, 21, 21, 23, 23,
            25, 25, 25, 25, 25, 25, 25,
            23, 23, 21, 21, 19, 17, 15, 11, 7
    };

    public static final boolean[] MASK = new boolean[COUNT];
    public static final int LED_COUNT;

    static {
        int count = 0;
        for (int y = 0; y < SIZE; y++) {
            int w = ROW_WIDTHS[y];
            int x0 = (SIZE - w) / 2;
            int x1 = x0 + w;
            for (int x = x0; x < x1; x++) {
                MASK[y * SIZE + x] = true;
                count++;
            }
        }
        LED_COUNT = count;
    }

    public final float[] buf = new float[COUNT];

    public static boolean inBounds(int x, int y) {
        return x >= 0 && x < SIZE && y >= 0 && y < SIZE && MASK[y * SIZE + x];
    }

    public void clear() {
        Arrays.fill(buf, 0f);
    }

    public void fade(float factor) {
        for (int i = 0; i < COUNT; i++) {
            buf[i] *= factor;
        }
    }

    public float get(int x, int y) {
        if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) return 0f;
        return buf[y * SIZE + x];
    }

    public void set(int x, int y, float v) {
        if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) return;
        int idx = y * SIZE + x;
        if (!MASK[idx]) return;
        buf[idx] = clamp01(v);
    }

    public void max(int x, int y, float v) {
        if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) return;
        int idx = y * SIZE + x;
        if (!MASK[idx]) return;
        float c = clamp01(v);
        if (c > buf[idx]) buf[idx] = c;
    }

    public void add(int x, int y, float v) {
        if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) return;
        int idx = y * SIZE + x;
        if (!MASK[idx]) return;
        buf[idx] = clamp01(buf[idx] + v);
    }

    public void clearPixel(int x, int y) {
        if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) return;
        buf[y * SIZE + x] = 0f;
    }

    /** Sub-pixel bilinear splat for smooth motion. */
    public void aaDot(float fx, float fy, float v, boolean additive) {
        if (v <= 0.001f) return;
        int x0 = (int) Math.floor(fx);
        int y0 = (int) Math.floor(fy);
        float dx = fx - x0;
        float dy = fy - y0;
        put(x0, y0, v * (1f - dx) * (1f - dy), additive);
        put(x0 + 1, y0, v * dx * (1f - dy), additive);
        put(x0, y0 + 1, v * (1f - dx) * dy, additive);
        put(x0 + 1, y0 + 1, v * dx * dy, additive);
    }

    private void put(int x, int y, float v, boolean additive) {
        if (additive) add(x, y, v);
        else max(x, y, v);
    }

    public void disc(float cx, float cy, float r, float v, boolean additive) {
        int minX = Math.max(0, (int) Math.floor(cx - r - 1));
        int maxX = Math.min(SIZE - 1, (int) Math.ceil(cx + r + 1));
        int minY = Math.max(0, (int) Math.floor(cy - r - 1));
        int maxY = Math.min(SIZE - 1, (int) Math.ceil(cy + r + 1));
        for (int y = minY; y <= maxY; y++) {
            float dy = y - cy;
            for (int x = minX; x <= maxX; x++) {
                float dx = x - cx;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float cov = clamp01(r + 0.5f - d);
                if (cov > 0f) {
                    put(x, y, v * cov, additive);
                }
            }
        }
    }

    public void softBlob(float cx, float cy, float radius, float v, boolean additive) {
        int minX = Math.max(0, (int) Math.floor(cx - radius - 1));
        int maxX = Math.min(SIZE - 1, (int) Math.ceil(cx + radius + 1));
        int minY = Math.max(0, (int) Math.floor(cy - radius - 1));
        int maxY = Math.min(SIZE - 1, (int) Math.ceil(cy + radius + 1));
        float invR = 1f / Math.max(0.001f, radius);
        for (int y = minY; y <= maxY; y++) {
            float dy = y - cy;
            for (int x = minX; x <= maxX; x++) {
                float dx = x - cx;
                float t = 1f - (float) Math.sqrt(dx * dx + dy * dy) * invR;
                if (t > 0f) {
                    put(x, y, v * t * t, additive);
                }
            }
        }
    }

    public void ring(float cx, float cy, float r, float halfWidth, float v, boolean additive) {
        float outer = r + halfWidth + 1f;
        int minX = Math.max(0, (int) Math.floor(cx - outer));
        int maxX = Math.min(SIZE - 1, (int) Math.ceil(cx + outer));
        int minY = Math.max(0, (int) Math.floor(cy - outer));
        int maxY = Math.min(SIZE - 1, (int) Math.ceil(cy + outer));
        float invW = 1f / Math.max(0.2f, halfWidth);
        for (int y = minY; y <= maxY; y++) {
            float dy = y - cy;
            for (int x = minX; x <= maxX; x++) {
                float dx = x - cx;
                float dist = Math.abs((float) Math.sqrt(dx * dx + dy * dy) - r);
                float t = 1f - dist * invW;
                if (t > 0f) {
                    put(x, y, v * t, additive);
                }
            }
        }
    }

    public void line(float x0, float y0, float x1, float y1, float v, boolean additive) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(dx, dy) * 2.0));
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            aaDot(x0 + dx * t, y0 + dy * t, v, additive);
        }
    }

    public void rect(int x, int y, int w, int h, float v) {
        for (int yy = y; yy < y + h; yy++) {
            for (int xx = x; xx < x + w; xx++) {
                max(xx, yy, v);
            }
        }
    }

    public void clearRect(int x, int y, int w, int h) {
        for (int yy = y; yy < y + h; yy++) {
            for (int xx = x; xx < x + w; xx++) {
                clearPixel(xx, yy);
            }
        }
    }

    /**
     * Draws an ASCII pattern at (ox, oy):
     * '#' = 1.0, '@' = 0.85, '+' = 0.65, ':' = 0.42, '.' = 0.22, '_' = erase to 0, ' ' = skip.
     */
    public void drawPattern(String[] rows, int ox, int oy, float scale) {
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            for (int c = 0; c < row.length(); c++) {
                char ch = row.charAt(c);
                if (ch == ' ') continue;
                int x = ox + c;
                int y = oy + r;
                if (ch == '_') {
                    clearPixel(x, y);
                } else {
                    float a = 0f;
                    switch (ch) {
                        case '#': a = 1.0f; break;
                        case '@': a = 0.85f; break;
                        case '+': a = 0.65f; break;
                        case ':': a = 0.42f; break;
                        case '.': a = 0.22f; break;
                        default: break;
                    }
                    if (a > 0f) max(x, y, a * scale);
                }
            }
        }
    }

    /** Crisp 3x5 bitmap glyphs for small readouts (battery %, watts, Zzz, etc.). */
    public void drawChar3x5(char ch, int ox, int oy, float v) {
        int[] bits = glyph3x5(ch);
        if (bits == null) return;
        for (int r = 0; r < 5; r++) {
            int row = bits[r];
            for (int c = 0; c < 3; c++) {
                if (((row >> (2 - c)) & 1) != 0) {
                    max(ox + c, oy + r, v);
                }
            }
        }
    }

    public void drawText3x5Centered(String text, int oy, float v) {
        if (text == null || text.isEmpty()) return;
        int totalW = text.length() * 4 - 1;
        int startX = (SIZE - totalW) / 2;
        for (int i = 0; i < text.length(); i++) {
            drawChar3x5(text.charAt(i), startX + i * 4, oy, v);
        }
    }

    private static int[] glyph3x5(char ch) {
        switch (Character.toUpperCase(ch)) {
            case '0': return new int[]{7, 5, 5, 5, 7};
            case '1': return new int[]{2, 6, 2, 2, 7};
            case '2': return new int[]{7, 1, 7, 4, 7};
            case '3': return new int[]{7, 1, 7, 1, 7};
            case '4': return new int[]{5, 5, 7, 1, 1};
            case '5': return new int[]{7, 4, 7, 1, 7};
            case '6': return new int[]{7, 4, 7, 5, 7};
            case '7': return new int[]{7, 1, 2, 2, 2};
            case '8': return new int[]{7, 5, 7, 5, 7};
            case '9': return new int[]{7, 5, 7, 1, 7};
            case '%': return new int[]{5, 1, 2, 4, 5};
            case 'W': return new int[]{5, 5, 5, 7, 5};
            case 'Z': return new int[]{7, 1, 2, 4, 7};
            case '!': return new int[]{2, 2, 2, 0, 2};
            case '+': return new int[]{0, 2, 7, 2, 0};
            case '-': return new int[]{0, 0, 7, 0, 0};
            case ':': return new int[]{0, 2, 0, 2, 0};
            case 'T': return new int[]{7, 2, 2, 2, 2};
            case 'G': return new int[]{7, 4, 5, 5, 7};
            case 'K': return new int[]{5, 5, 6, 5, 5};
            case 'P': return new int[]{7, 5, 7, 4, 4};
            case 'F': return new int[]{7, 4, 6, 4, 4};
            case 'L': return new int[]{4, 4, 4, 4, 7};
            case 'O': return new int[]{7, 5, 5, 5, 7};
            case 'C': return new int[]{7, 4, 4, 4, 7};
            case 'A': return new int[]{2, 5, 7, 5, 5};
            case 'U': return new int[]{5, 5, 5, 5, 7};
            case 'M': return new int[]{5, 7, 5, 5, 5};
            case 'E': return new int[]{7, 4, 6, 4, 7};
            case 'H': return new int[]{5, 5, 7, 5, 5};
            case 'I': return new int[]{7, 2, 2, 2, 7};
            case 'S': return new int[]{7, 4, 7, 1, 7};
            case 'R': return new int[]{6, 5, 6, 5, 5};
            case 'B': return new int[]{6, 5, 6, 5, 6};
            case 'D': return new int[]{6, 5, 5, 5, 6};
            case 'N': return new int[]{5, 7, 7, 5, 5};
            case '<': return new int[]{1, 2, 4, 2, 1};
            case '.': return new int[]{0, 0, 0, 0, 2};
            default: return null;
        }
    }

    /**
     * Converts framebuffer to 12-bit hardware int[625] (0..4095) with circular LED mask
     * and perceptual gamma correction (gamma = 1.45) so gradients look smooth on real LEDs.
     */
    public void toHardwareFrame(int[] out, float masterBrightness) {
        float gain = clamp01(masterBrightness);
        for (int i = 0; i < COUNT; i++) {
            if (!MASK[i]) {
                out[i] = 0;
                continue;
            }
            float v = buf[i];
            if (v <= 0.003f) {
                out[i] = 0;
            } else {
                if (v > 1f) v = 1f;
                float gamma = (float) Math.pow(v, 1.45);
                int hw = Math.round(gamma * gain * MAX_HW);
                if (hw < 0) hw = 0;
                else if (hw > MAX_HW) hw = MAX_HW;
                out[i] = hw;
            }
        }
    }

    public static float clamp01(float v) {
        if (v <= 0f || Float.isNaN(v)) return 0f;
        if (v >= 1f) return 1f;
        return v;
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
