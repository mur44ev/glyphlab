package dev.mur4ev.glyphmatrix;

/**
 * Snapshot of phone status used by Cat Mascots (and simulator overrides in MainActivity).
 */
public final class PhoneStatus {

    public enum ChargeTier {
        NONE,
        LOW,     // < 20% and not charging
        SLOW,    // charging < 10W (e.g. USB / slow pad)
        FAST,    // charging 10W..24W
        TURBO,   // charging >= 24W (fast/super-fast PPS)
        FULL     // >= 100% or BATTERY_STATUS_FULL while plugged
    }

    public enum NotifApp {
        NONE,
        TELEGRAM, // Telegram, inugram, AyuGram, NekoGram, etc.
        TIKTOK,   // TikTok / musically / trill
        OTHER
    }

    public int batteryPct = 78;
    public boolean isCharging = false;
    public float chargeWatts = 0f;
    public ChargeTier chargeTier = ChargeTier.NONE;

    public boolean musicPlaying = false;
    public boolean isNight = false;

    public int unreadCount = 0;
    public NotifApp notifApp = NotifApp.NONE;
    public long lastNotifElapsedMs = 0L; // monotonic ms when last notification arrived
    public boolean freshNotif = false;   // true during first ~14s after new notification arrives
    public String lastNotifPkg = "";

    public PhoneStatus copy() {
        PhoneStatus s = new PhoneStatus();
        s.batteryPct = batteryPct;
        s.isCharging = isCharging;
        s.chargeWatts = chargeWatts;
        s.chargeTier = chargeTier;
        s.musicPlaying = musicPlaying;
        s.isNight = isNight;
        s.unreadCount = unreadCount;
        s.notifApp = notifApp;
        s.lastNotifElapsedMs = lastNotifElapsedMs;
        s.freshNotif = freshNotif;
        s.lastNotifPkg = lastNotifPkg;
        return s;
    }
}
