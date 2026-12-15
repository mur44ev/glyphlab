package dev.mur4ev.glyphmatrix;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.os.BatteryManager;
import java.util.Calendar;

/**
 * Reads live device status:
 *  - Battery percentage, charging state, real charging power in Watts -> ChargeTier (SLOW/FAST/TURBO/FULL/LOW)
 *  - Active audio/music playback
 *  - Local time of day (night: 23:00..06:59)
 *  - Active / fresh notifications from GlyphNotifListener
 */
public final class StatusTracker {
    private final Context appCtx;
    private final BatteryManager batteryManager;
    private final AudioManager audioManager;
    private float smoothedWatts = 0f;

    public StatusTracker(Context ctx) {
        this.appCtx = ctx.getApplicationContext();
        this.batteryManager = (BatteryManager) appCtx.getSystemService(Context.BATTERY_SERVICE);
        this.audioManager = (AudioManager) appCtx.getSystemService(Context.AUDIO_SERVICE);
    }

    public PhoneStatus sample() {
        PhoneStatus st = new PhoneStatus();

        // 1. Battery & charging speed
        Intent bat = null;
        try {
            bat = appCtx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        } catch (Throwable ignored) {}

        int level = -1;
        int scale = 100;
        int status = BatteryManager.BATTERY_STATUS_UNKNOWN;
        int plugged = 0;
        int voltageMv = 4000;

        if (bat != null) {
            level = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            scale = Math.max(1, bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
            status = bat.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN);
            plugged = bat.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            int v = bat.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            if (v > 2000) voltageMv = v;
        }

        if (level >= 0) {
            st.batteryPct = Math.max(0, Math.min(100, Math.round(level * 100f / scale)));
        } else if (batteryManager != null) {
            int cap = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            if (cap >= 0 && cap <= 100) st.batteryPct = cap;
        }

        boolean charging = (status == BatteryManager.BATTERY_STATUS_CHARGING)
                || (status == BatteryManager.BATTERY_STATUS_FULL)
                || (plugged != 0);
        st.isCharging = charging;

        if (charging) {
            float watts = estimateChargeWatts(voltageMv, plugged);
            if (smoothedWatts <= 0.1f) smoothedWatts = watts;
            else smoothedWatts = smoothedWatts * 0.7f + watts * 0.3f;
            st.chargeWatts = smoothedWatts;

            if (status == BatteryManager.BATTERY_STATUS_FULL || st.batteryPct >= 100) {
                st.chargeTier = PhoneStatus.ChargeTier.FULL;
            } else if (st.chargeWatts >= 22.0f) {
                st.chargeTier = PhoneStatus.ChargeTier.TURBO;
            } else if (st.chargeWatts >= 9.5f) {
                st.chargeTier = PhoneStatus.ChargeTier.FAST;
            } else {
                st.chargeTier = PhoneStatus.ChargeTier.SLOW;
            }
        } else {
            smoothedWatts = 0f;
            st.chargeWatts = 0f;
            st.chargeTier = (st.batteryPct < 20)
                    ? PhoneStatus.ChargeTier.LOW
                    : PhoneStatus.ChargeTier.NONE;
        }

        // 2. Music / media playback
        try {
            st.musicPlaying = (audioManager != null && audioManager.isMusicActive());
        } catch (Throwable ignored) {
            st.musicPlaying = false;
        }

        // 3. Night time (23:00 .. 06:59)
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        st.isNight = (hour >= 23 || hour < 7);

        // 4. Notifications (Telegram/inugram, TikTok, general)
        GlyphNotifListener.fillStatus(st);

        return st;
    }

    private float estimateChargeWatts(int voltageMv, int plugged) {
        if (batteryManager != null) {
            try {
                int raw = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                if (raw != Integer.MIN_VALUE && raw != 0) {
                    // Android API 34+ / Nothing Phone (3) reports microamperes (uA)
                    float amps = Math.abs((float) raw) / 1_000_000f;
                    float volts = voltageMv / 1000f;
                    float w = amps * volts;
                    if (w >= 0.5f && w < 150f) {
                        return w;
                    }
                }
            } catch (Throwable ignored) {}
        }
        // Fallback by plug type if current sensor is unavailable
        if (plugged == BatteryManager.BATTERY_PLUGGED_AC) return 15f;
        if (plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS) return 10f;
        return 5f;
    }
}
