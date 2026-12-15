package dev.mur4ev.glyphmatrix;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.os.SystemClock;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.Locale;

/**
 * Tracks active notifications and detects Telegram family (including inugram!),
 * TikTok family, and general unread notifications for the Cat Mascots.
 */
public final class GlyphNotifListener extends NotificationListenerService {

    public static final long FRESH_WINDOW_MS = 14_000L;

    private static final Object LOCK = new Object();
    private static int sUnreadCount = 0;
    private static PhoneStatus.NotifApp sActiveApp = PhoneStatus.NotifApp.NONE;
    private static PhoneStatus.NotifApp sFreshApp = PhoneStatus.NotifApp.NONE;
    private static long sLastPostMs = 0L;
    private static String sLastPkg = "";
    private static boolean sConnected = false;

    private static final String[] TG_TOKENS = {
            "inugram", "telegram", "ayugram", "nekogram", "nekox",
            "exteragram", "octogram", "forkgram", "cherrygram",
            "graphmessenger", "challegram", "tmessages", "plus.messenger"
    };

    private static final String[] TT_TOKENS = {
            "musically", "tiktok", "ss.android.ugc.trill", "trill"
    };

    public static PhoneStatus.NotifApp classifyPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return PhoneStatus.NotifApp.NONE;
        String lower = pkg.toLowerCase(Locale.ROOT);
        for (String tok : TG_TOKENS) {
            if (lower.contains(tok)) return PhoneStatus.NotifApp.TELEGRAM;
        }
        for (String tok : TT_TOKENS) {
            if (lower.contains(tok)) return PhoneStatus.NotifApp.TIKTOK;
        }
        return PhoneStatus.NotifApp.OTHER;
    }

    public static boolean isAccessGranted(Context ctx) {
        try {
            String flat = Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
            if (flat == null || flat.isEmpty()) return false;
            ComponentName cn = new ComponentName(ctx, GlyphNotifListener.class);
            return flat.contains(cn.flattenToString()) || flat.contains(cn.flattenToShortString());
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isConnected() {
        synchronized (LOCK) {
            return sConnected;
        }
    }

    public static void fillStatus(PhoneStatus out) {
        long now = SystemClock.elapsedRealtime();
        synchronized (LOCK) {
            out.unreadCount = sUnreadCount;
            out.lastNotifElapsedMs = sLastPostMs;
            out.lastNotifPkg = sLastPkg;
            boolean fresh = (sLastPostMs > 0L) && ((now - sLastPostMs) <= FRESH_WINDOW_MS)
                    && (sFreshApp != PhoneStatus.NotifApp.NONE);
            out.freshNotif = fresh;
            if (fresh) {
                out.notifApp = sFreshApp;
            } else {
                out.notifApp = sActiveApp;
            }
        }
    }

    @Override
    public void onListenerConnected() {
        synchronized (LOCK) {
            sConnected = true;
        }
        refreshActive();
    }

    @Override
    public void onListenerDisconnected() {
        synchronized (LOCK) {
            sConnected = false;
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn != null && isUserNotification(sbn)) {
            String pkg = sbn.getPackageName();
            PhoneStatus.NotifApp app = classifyPackage(pkg);
            synchronized (LOCK) {
                sLastPkg = (pkg != null) ? pkg : "";
                sFreshApp = app;
                sLastPostMs = SystemClock.elapsedRealtime();
            }
        }
        refreshActive();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        refreshActive();
    }

    private void refreshActive() {
        StatusBarNotification[] list;
        try {
            list = getActiveNotifications();
        } catch (Throwable t) {
            return;
        }
        if (list == null) return;

        int count = 0;
        PhoneStatus.NotifApp best = PhoneStatus.NotifApp.NONE;
        for (StatusBarNotification sbn : list) {
            if (!isUserNotification(sbn)) continue;
            count++;
            PhoneStatus.NotifApp app = classifyPackage(sbn.getPackageName());
            if (app == PhoneStatus.NotifApp.TELEGRAM) {
                best = PhoneStatus.NotifApp.TELEGRAM;
            } else if (app == PhoneStatus.NotifApp.TIKTOK && best != PhoneStatus.NotifApp.TELEGRAM) {
                best = PhoneStatus.NotifApp.TIKTOK;
            } else if (best == PhoneStatus.NotifApp.NONE) {
                best = PhoneStatus.NotifApp.OTHER;
            }
        }

        synchronized (LOCK) {
            sUnreadCount = count;
            sActiveApp = best;
            if (count == 0) {
                sFreshApp = PhoneStatus.NotifApp.NONE;
            }
        }
    }

    private boolean isUserNotification(StatusBarNotification sbn) {
        if (sbn == null || sbn.isOngoing()) return false;
        String pkg = sbn.getPackageName();
        if (pkg == null) return false;
        if (pkg.equals(getPackageName())) return false;
        if (pkg.equals("android") || pkg.equals("com.android.systemui")) return false;
        Notification n = sbn.getNotification();
        if (n == null) return false;
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return false;
        if ((n.flags & Notification.FLAG_FOREGROUND_SERVICE) != 0) return false;
        return true;
    }
}
