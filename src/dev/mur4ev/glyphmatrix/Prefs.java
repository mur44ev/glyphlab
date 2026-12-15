package dev.mur4ev.glyphmatrix;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * SharedPreferences wrapper shared between MainActivity and the 3 Glyph Toy Services.
 */
public final class Prefs {
    public static final String NAME = "glyphmatrix";
    public static final String KEY_IDLE = "slot_idle";
    public static final String KEY_INTERACTIVE = "slot_interactive";
    public static final String KEY_CAT = "slot_cat";
    public static final String KEY_BRIGHTNESS = "brightness"; // 20..100 int
    public static final String KEY_NO_TIMEOUT = "no_timeout";

    public static final int SLOT_IDLE = 0;
    public static final int SLOT_INTERACTIVE = 1;
    public static final int SLOT_CAT = 2;

    public static SharedPreferences of(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static int getSelected(Context ctx, int slot) {
        SharedPreferences sp = of(ctx);
        switch (slot) {
            case SLOT_INTERACTIVE: return clampIndex(sp.getInt(KEY_INTERACTIVE, 0), 4);
            case SLOT_CAT: return 0;
            default: return clampIndex(sp.getInt(KEY_IDLE, 0), 5);
        }
    }

    public static void setSelected(Context ctx, int slot, int index) {
        String key;
        switch (slot) {
            case SLOT_INTERACTIVE: key = KEY_INTERACTIVE; break;
            case SLOT_CAT: key = KEY_CAT; break;
            default: key = KEY_IDLE; break;
        }
        int count = (slot == SLOT_CAT) ? 1 : (slot == SLOT_IDLE ? 5 : 4);
        of(ctx).edit().putInt(key, clampIndex(index, count)).apply();
    }

    public static int getBrightnessPct(Context ctx) {
        int v = of(ctx).getInt(KEY_BRIGHTNESS, 85);
        return Math.max(20, Math.min(100, v));
    }

    public static float getBrightnessFloat(Context ctx) {
        return getBrightnessPct(ctx) / 100f;
    }

    public static void setBrightnessPct(Context ctx, int pct) {
        of(ctx).edit().putInt(KEY_BRIGHTNESS, Math.max(20, Math.min(100, pct))).apply();
    }

    public static boolean isNoTimeout(Context ctx) {
        return of(ctx).getBoolean(KEY_NO_TIMEOUT, false);
    }

    public static void setNoTimeout(Context ctx, boolean enable) {
        of(ctx).edit().putBoolean(KEY_NO_TIMEOUT, enable).apply();
    }

    private static int clampIndex(int i, int count) {
        return Math.max(0, Math.min(count - 1, i));
    }
}
