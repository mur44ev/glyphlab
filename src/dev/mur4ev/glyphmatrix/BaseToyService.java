package dev.mur4ev.glyphmatrix;

import android.app.Service;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.SystemClock;
import android.util.Log;
import com.nothing.ketchum.Glyph;
import com.nothing.ketchum.GlyphMatrixManager;
import com.nothing.ketchum.GlyphToy;

/**
 * Base Glyph Toy Service for Nothing Phone (3) (DEVICE_23112).
 * Handles:
 *   - GlyphMatrixManager init/register/turnOff/unInit lifecycle
 *   - 25 FPS smooth rendering loop
 *   - Glyph Button events (ACTION_DOWN, ACTION_UP, EVENT_CHANGE)
 *   - Always-on Glyph Toy mode (EVENT_AOD pauses 25 FPS loop and pushes clean low-power AOD frames)
 *   - Live SharedPreferences updates & optional setGlyphMatrixTimeout(false)
 */
public abstract class BaseToyService extends Service implements SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String TAG = "GlyphLab";
    private static final long FRAME_INTERVAL_MS = 40L; // 25 FPS

    private final int slot;
    private final MatrixCanvas canvas = new MatrixCanvas();
    private final int[] hwFrame = new int[MatrixCanvas.COUNT];

    private GlyphMatrixManager gm;
    private boolean connected = false;
    private boolean running = false;
    private boolean aodMode = false;
    private boolean timeoutDisabled = false;

    private GlyphEffect effect;
    private int currentEffectIdx = -1;
    private StatusTracker statusTracker;
    private PhoneStatus cachedStatus = new PhoneStatus();
    private long lastStatusPollMs = 0L;
    private long lastFrameMs = 0L;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Handler toyMsgHandler = new Handler(Looper.getMainLooper()) {
        @Override
        public void handleMessage(Message msg) {
            if (msg.what == GlyphToy.MSG_GLYPH_TOY) {
                Bundle data = msg.getData();
                if (data != null) {
                    String event = data.getString(GlyphToy.MSG_GLYPH_TOY_DATA);
                    if (event != null) {
                        handleToyEvent(event);
                    }
                }
            } else {
                super.handleMessage(msg);
            }
        }
    };

    private final Messenger messenger = new Messenger(toyMsgHandler);

    private final Runnable frameLoop = new Runnable() {
        @Override
        public void run() {
            if (!running || !connected || aodMode) return;
            renderAndPush(false);
            handler.postDelayed(this, FRAME_INTERVAL_MS);
        }
    };

    private final GlyphMatrixManager.Callback gmCallback = new GlyphMatrixManager.Callback() {
        @Override
        public void onServiceConnected(ComponentName componentName) {
            if (gm == null) return;
            try {
                gm.register(Glyph.DEVICE_23112);
                connected = true;
                applyTimeoutPref();
                lastFrameMs = SystemClock.uptimeMillis();
                if (aodMode) {
                    renderAndPush(true);
                } else {
                    startLoop();
                }
            } catch (Throwable t) {
                Log.e(TAG, "onServiceConnected failed", t);
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName componentName) {
            connected = false;
            stopLoop();
        }
    };

    protected BaseToyService(int slot) {
        this.slot = slot;
    }

    protected abstract GlyphEffect createEffect(int index);

    @Override
    public IBinder onBind(Intent intent) {
        statusTracker = new StatusTracker(this);
        Prefs.of(this).registerOnSharedPreferenceChangeListener(this);
        reloadEffectIfNeeded();
        aodMode = false;
        running = true;

        try {
            gm = GlyphMatrixManager.getInstance(getApplicationContext());
            if (gm != null) {
                gm.init(gmCallback);
            }
        } catch (Throwable t) {
            Log.e(TAG, "GlyphMatrixManager init error", t);
        }
        return messenger.getBinder();
    }

    @Override
    public boolean onUnbind(Intent intent) {
        cleanup();
        return false;
    }

    @Override
    public void onDestroy() {
        cleanup();
        super.onDestroy();
    }

    private void cleanup() {
        running = false;
        stopLoop();
        try {
            Prefs.of(this).unregisterOnSharedPreferenceChangeListener(this);
        } catch (Throwable ignored) {}

        if (gm != null) {
            if (timeoutDisabled && connected) {
                try {
                    gm.setGlyphMatrixTimeout(true);
                } catch (Throwable ignored) {}
                timeoutDisabled = false;
            }
            try {
                gm.turnOff();
            } catch (Throwable ignored) {}
            try {
                gm.unInit();
            } catch (Throwable ignored) {}
            gm = null;
        }
        connected = false;
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
        if (!running) return;
        reloadEffectIfNeeded();
        if (Prefs.KEY_NO_TIMEOUT.equals(key) && connected) {
            applyTimeoutPref();
        }
        if (aodMode && connected) {
            renderAndPush(true);
        }
    }

    private void reloadEffectIfNeeded() {
        int idx = Prefs.getSelected(this, slot);
        if (idx != currentEffectIdx || effect == null) {
            currentEffectIdx = idx;
            effect = createEffect(idx);
            effect.reset();
        }
    }

    private void applyTimeoutPref() {
        if (gm == null || !connected) return;
        boolean wantNoTimeout = Prefs.isNoTimeout(this);
        if (wantNoTimeout != timeoutDisabled) {
            try {
                gm.setGlyphMatrixTimeout(!wantNoTimeout);
                timeoutDisabled = wantNoTimeout;
            } catch (Throwable t) {
                Log.w(TAG, "setGlyphMatrixTimeout unsupported: " + t.getMessage());
            }
        }
    }

    private void handleToyEvent(String event) {
        if (effect == null) reloadEffectIfNeeded();
        if (GlyphToy.EVENT_AOD.equals(event)) {
            aodMode = true;
            stopLoop();
            if (connected) {
                renderAndPush(true);
            }
            return;
        }

        // User interacted with Glyph Button -> resume live animation if we were in AOD
        if (aodMode) {
            aodMode = false;
            if (connected && running) {
                lastFrameMs = SystemClock.uptimeMillis();
                startLoop();
            }
        }

        if (GlyphToy.EVENT_ACTION_DOWN.equals(event)) {
            effect.onButtonDown();
        } else if (GlyphToy.EVENT_ACTION_UP.equals(event)) {
            effect.onButtonUp();
        } else if (GlyphToy.EVENT_CHANGE.equals(event)) {
            effect.onLongPress();
        }
    }

    private void startLoop() {
        handler.removeCallbacks(frameLoop);
        handler.post(frameLoop);
    }

    private void stopLoop() {
        handler.removeCallbacks(frameLoop);
    }

    private void renderAndPush(boolean isAod) {
        if (gm == null || !connected || effect == null) return;

        long now = SystemClock.uptimeMillis();
        float dt;
        if (isAod) {
            dt = 0.5f;
        } else {
            dt = (lastFrameMs > 0L) ? ((now - lastFrameMs) / 1000f) : 0.04f;
            if (dt < 0.005f) dt = 0.005f;
            if (dt > 0.12f) dt = 0.12f;
        }
        lastFrameMs = now;

        // Refresh phone status every 600ms (for Cat Mascots and charging-reactive Reactor)
        if ((slot == Prefs.SLOT_CAT || slot == Prefs.SLOT_INTERACTIVE)
                && statusTracker != null && (isAod || (now - lastStatusPollMs) >= 600L)) {
            cachedStatus = statusTracker.sample();
            lastStatusPollMs = now;
        }

        effect.step(dt, now, cachedStatus);
        effect.render(canvas, cachedStatus, isAod);
        canvas.toHardwareFrame(hwFrame, Prefs.getBrightnessFloat(this));

        try {
            gm.setMatrixFrame(hwFrame);
        } catch (Throwable t) {
            Log.e(TAG, "setMatrixFrame error", t);
        }
    }
}
