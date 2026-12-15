package dev.mur4ev.glyphmatrix;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import com.nothing.ketchum.Glyph;
import com.nothing.ketchum.GlyphMatrixManager;

/**
 * Companion app for GlyphLab on Nothing Phone (3):
 *   - Live 25x25 489-LED simulator + tactile virtual Glyph Button (hold & long press)
 *   - Live "На Glyph" preview via setAppMatrixFrame / closeAppMatrix
 *   - 3 Glyph Toy slot tabs (Idle / Интерактив / Коты) with 4 selectable effects each
 *   - Status simulator strip for testing all cat reactions (Slow/Fast/Turbo charging, Low, Telegram/inugram, TikTok, Music, Night)
 *   - Brightness slider, "Без авто-таймаута" toggle, AOD preview toggle, Glyph Toys Manager & Notification Access shortcuts
 */
public final class MainActivity extends Activity {

    private static final int COL_BG = 0xFF09090B;
    private static final int COL_CARD = 0xFF131318;
    private static final int COL_CARD_ACTIVE = 0xFF1E1E26;
    private static final int COL_BORDER = 0xFF26262F;
    private static final int COL_TEXT = 0xFFF4F4F7;
    private static final int COL_MUTED = 0xFF8E8E98;
    private static final int COL_ACCENT = 0xFFD71921; // Nothing red

    private static final int SIM_AUTO = 0;
    private static final int SIM_SLOW = 1;
    private static final int SIM_FAST = 2;
    private static final int SIM_TURBO = 3;
    private static final int SIM_FULL = 4;
    private static final int SIM_LOW = 5;
    private static final int SIM_TG = 6;
    private static final int SIM_TT = 7;
    private static final int SIM_MUSIC = 8;
    private static final int SIM_NIGHT = 9;

    private static final String[] SIM_LABELS = {
            "Авто", "Заряд 5W", "Быстр 18W", "Турбо 55W", "100%",
            "Разряд 12%", "TG / inugram", "TikTok", "Музыка", "Ночь"
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final MatrixCanvas canvas = new MatrixCanvas();
    private final int[] hwFrame = new int[MatrixCanvas.COUNT];

    private GlyphEffect[][] allEffects;
    private int activeSlot = Prefs.SLOT_CAT;
    private GlyphEffect previewEffect;
    private StatusTracker statusTracker;
    private PhoneStatus liveStatus = new PhoneStatus();
    private long lastStatusPollMs = 0L;
    private long lastTickMs = 0L;
    private boolean previewAod = false;
    private int simPreset = SIM_AUTO;
    private long simTriggerStamp = 100L;

    // Live hardware mirror via setAppMatrixFrame
    private boolean hwMirrorWanted = false;
    private boolean hwConnected = false;
    private GlyphMatrixManager gm;

    // UI references
    private MatrixPreviewView previewView;
    private TextView previewCaption;
    private TextView hwMirrorBtn;
    private TextView aodPreviewBtn;
    private TextView virtualGlyphBtn;
    private TextView[] tabBtns = new TextView[3];
    private LinearLayout effectsContainer;
    private LinearLayout catSimSection;
    private TextView[] simChips = new TextView[SIM_LABELS.length];
    private TextView brightnessLabel;
    private TextView notifStatusText;
    private TextView liveInfoLine;

    private boolean virtualBtnDown = false;
    private final Runnable virtualLongPress = () -> {
        if (virtualBtnDown && previewEffect != null) {
            virtualGlyphBtn.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            previewEffect.onLongPress();
        }
    };

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            stepAndRender();
            handler.postDelayed(this, 33L); // ~30 FPS smooth UI preview
        }
    };

    private final GlyphMatrixManager.Callback gmCallback = new GlyphMatrixManager.Callback() {
        @Override
        public void onServiceConnected(ComponentName name) {
            if (gm == null) return;
            try {
                gm.register(Glyph.DEVICE_23112);
                hwConnected = true;
                updateHwMirrorButton();
            } catch (Throwable t) {
                hwConnected = false;
                hwMirrorWanted = false;
                updateHwMirrorButton();
                Toast.makeText(MainActivity.this, "Glyph Matrix сервис недоступен", Toast.LENGTH_SHORT).show();
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            hwConnected = false;
            updateHwMirrorButton();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(COL_BG);
        getWindow().setNavigationBarColor(COL_BG);

        statusTracker = new StatusTracker(this);
        allEffects = new GlyphEffect[][]{
                IdleEffects.createAll(),
                InteractiveEffects.createAll(),
                CatEffects.createAll()
        };

        setContentView(buildUi());
        selectSlot(Prefs.SLOT_CAT);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateNotifStatus();
        lastTickMs = SystemClock.uptimeMillis();
        handler.removeCallbacks(tickRunnable);
        handler.post(tickRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tickRunnable);
        handler.removeCallbacks(virtualLongPress);
        virtualBtnDown = false;
        stopHardwareMirror();
    }

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COL_BG);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(14), dp(16), dp(28));
        scroll.addView(root);

        // --- Header ---
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(header, lpMatchWrap(0, 0, 0, dp(12)));

        View redDot = new View(this);
        redDot.setBackground(roundBg(COL_ACCENT, dp(5), 0));
        header.addView(redDot, new LinearLayout.LayoutParams(dp(10), dp(10)));

        TextView brand = new TextView(this);
        brand.setText("  GLYPHLAB");
        brand.setTextColor(COL_TEXT);
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        brand.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        header.addView(brand, lpWeightWrap(1f));

        TextView badge = new TextView(this);
        badge.setText("PHONE (3) · 25×25");
        badge.setTextColor(COL_MUTED);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        badge.setTypeface(Typeface.MONOSPACE);
        header.addView(badge);

        // --- Live Simulator Card ---
        LinearLayout simCard = cardLayout();
        simCard.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(simCard, lpMatchWrap(0, 0, 0, dp(12)));

        previewView = new MatrixPreviewView(this);
        simCard.addView(previewView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        previewCaption = new TextView(this);
        previewCaption.setTextColor(COL_TEXT);
        previewCaption.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        previewCaption.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        previewCaption.setGravity(Gravity.CENTER);
        simCard.addView(previewCaption, lpMatchWrap(0, dp(8), 0, dp(2)));

        liveInfoLine = new TextView(this);
        liveInfoLine.setTextColor(COL_MUTED);
        liveInfoLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        liveInfoLine.setTypeface(Typeface.MONOSPACE);
        liveInfoLine.setGravity(Gravity.CENTER);
        simCard.addView(liveInfoLine, lpMatchWrap(0, 0, 0, dp(10)));

        // Action bar under simulator: Virtual Glyph Button + AOD + Live Hardware Mirror
        LinearLayout simControls = new LinearLayout(this);
        simControls.setOrientation(LinearLayout.HORIZONTAL);
        simControls.setGravity(Gravity.CENTER_VERTICAL);
        simCard.addView(simControls, lpMatchWrap(0, 0, 0, 0));

        virtualGlyphBtn = makePillButton("GLYPH BUTTON (удерж.)", true);
        virtualGlyphBtn.setOnTouchListener((v, ev) -> {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    virtualBtnDown = true;
                    v.setAlpha(0.7f);
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    if (previewEffect != null) previewEffect.onButtonDown();
                    handler.removeCallbacks(virtualLongPress);
                    handler.postDelayed(virtualLongPress, 550L);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.setAlpha(1f);
                    handler.removeCallbacks(virtualLongPress);
                    if (virtualBtnDown) {
                        virtualBtnDown = false;
                        if (previewEffect != null) previewEffect.onButtonUp();
                    }
                    return true;
            }
            return false;
        });
        LinearLayout.LayoutParams lpBtn = lpWeightWrap(1.45f);
        lpBtn.setMarginEnd(dp(8));
        simControls.addView(virtualGlyphBtn, lpBtn);

        aodPreviewBtn = makePillButton("AOD", false);
        aodPreviewBtn.setOnClickListener(v -> {
            previewAod = !previewAod;
            styleTogglePill(aodPreviewBtn, previewAod);
        });
        LinearLayout.LayoutParams lpAod = lpWeightWrap(0.65f);
        lpAod.setMarginEnd(dp(8));
        simControls.addView(aodPreviewBtn, lpAod);

        hwMirrorBtn = makePillButton("На Glyph", false);
        hwMirrorBtn.setOnClickListener(v -> toggleHardwareMirror());
        simControls.addView(hwMirrorBtn, lpWeightWrap(0.95f));

        // --- 3 Slot Tabs ---
        LinearLayout tabsRow = new LinearLayout(this);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(tabsRow, lpMatchWrap(0, 0, 0, dp(10)));

        String[] tabNames = { "IDLE", "ИНТЕРАКТИВ", "КОТЁНОК" };
        for (int i = 0; i < 3; i++) {
            final int slotIdx = i;
            TextView tb = new TextView(this);
            tb.setText(tabNames[i]);
            tb.setGravity(Gravity.CENTER);
            tb.setPadding(dp(8), dp(11), dp(8), dp(11));
            tb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tb.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            tb.setOnClickListener(v -> selectSlot(slotIdx));
            LinearLayout.LayoutParams lp = lpWeightWrap(1f);
            if (i < 2) lp.setMarginEnd(dp(8));
            tabsRow.addView(tb, lp);
            tabBtns[i] = tb;
        }

        // --- Cat Status Simulator Strip (visible only on Cat tab) ---
        catSimSection = new LinearLayout(this);
        catSimSection.setOrientation(LinearLayout.VERTICAL);
        root.addView(catSimSection, lpMatchWrap(0, 0, 0, dp(10)));

        TextView simTitle = new TextView(this);
        simTitle.setText("ТЕСТ СТАТУСА (ЗАРЯДКА / УВЕДОМЛЕНИЯ)");
        simTitle.setTextColor(COL_MUTED);
        simTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        simTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        catSimSection.addView(simTitle, lpMatchWrap(dp(2), 0, 0, dp(6)));

        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipScroll.addView(chipRow);
        catSimSection.addView(chipScroll);

        for (int i = 0; i < SIM_LABELS.length; i++) {
            final int preset = i;
            TextView chip = new TextView(this);
            chip.setText(SIM_LABELS[i]);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            chip.setTypeface(Typeface.MONOSPACE);
            chip.setPadding(dp(11), dp(7), dp(11), dp(7));
            chip.setOnClickListener(v -> {
                simPreset = preset;
                simTriggerStamp++; // replays one-shot Telegram/TikTok choreography from start!
                updateSimChips();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(6));
            chipRow.addView(chip, lp);
            simChips[i] = chip;
        }
        updateSimChips();

        // --- 4 Effect Cards Container ---
        effectsContainer = new LinearLayout(this);
        effectsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(effectsContainer, lpMatchWrap(0, 0, 0, dp(12)));

        // --- Settings & System Integration Card ---
        LinearLayout setCard = cardLayout();
        root.addView(setCard, lpMatchWrap(0, 0, 0, dp(10)));

        TextView setHeader = new TextView(this);
        setHeader.setText("НАСТРОЙКИ И СИСТЕМА");
        setHeader.setTextColor(COL_MUTED);
        setHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        setHeader.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        setCard.addView(setHeader, lpMatchWrap(0, 0, 0, dp(10)));

        // Brightness slider
        brightnessLabel = new TextView(this);
        int initBright = Prefs.getBrightnessPct(this);
        brightnessLabel.setText("Яркость матрицы: " + initBright + "%");
        brightnessLabel.setTextColor(COL_TEXT);
        brightnessLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        setCard.addView(brightnessLabel, lpMatchWrap(0, 0, 0, dp(4)));

        SeekBar brightSeek = new SeekBar(this);
        brightSeek.setMax(80); // 20..100
        brightSeek.setProgress(initBright - 20);
        brightSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                int pct = p + 20;
                brightnessLabel.setText("Яркость матрицы: " + pct + "%");
                if (fromUser) Prefs.setBrightnessPct(MainActivity.this, pct);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        setCard.addView(brightSeek, lpMatchWrap(0, 0, 0, dp(10)));

        // No auto-timeout switch
        LinearLayout timeoutRow = new LinearLayout(this);
        timeoutRow.setOrientation(LinearLayout.HORIZONTAL);
        timeoutRow.setGravity(Gravity.CENTER_VERTICAL);
        setCard.addView(timeoutRow, lpMatchWrap(0, 0, 0, dp(12)));

        LinearLayout timeoutLabels = new LinearLayout(this);
        timeoutLabels.setOrientation(LinearLayout.VERTICAL);
        TextView toTitle = new TextView(this);
        toTitle.setText("Без авто-таймаута");
        toTitle.setTextColor(COL_TEXT);
        toTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        TextView toSub = new TextView(this);
        toSub.setText("Удерживать активный той дольше (вышe расход батареи)");
        toSub.setTextColor(COL_MUTED);
        toSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        timeoutLabels.addView(toTitle);
        timeoutLabels.addView(toSub);
        timeoutRow.addView(timeoutLabels, lpWeightWrap(1f));

        Switch toSwitch = new Switch(this);
        toSwitch.setChecked(Prefs.isNoTimeout(this));
        toSwitch.setOnCheckedChangeListener((b, checked) -> Prefs.setNoTimeout(MainActivity.this, checked));
        timeoutRow.addView(toSwitch);

        // Open Nothing Glyph Toys Manager button
        TextView toysBtn = makeActionRowButton("Открыть Glyph Toys Manager →", true);
        toysBtn.setOnClickListener(v -> openGlyphToysManager());
        setCard.addView(toysBtn, lpMatchWrap(0, 0, 0, dp(8)));

        // Notification Listener permission button
        TextView notifBtn = makeActionRowButton("Доступ к уведомлениям (Telegram / TikTok) →", false);
        notifBtn.setOnClickListener(v -> openNotificationAccess());
        setCard.addView(notifBtn, lpMatchWrap(0, 0, 0, dp(6)));

        notifStatusText = new TextView(this);
        notifStatusText.setTextColor(COL_MUTED);
        notifStatusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        notifStatusText.setTypeface(Typeface.MONOSPACE);
        setCard.addView(notifStatusText);

        return scroll;
    }

    private void selectSlot(int slot) {
        activeSlot = slot;
        for (int i = 0; i < 3; i++) {
            boolean sel = (i == slot);
            tabBtns[i].setBackground(roundBg(sel ? COL_TEXT : COL_CARD, dp(10), sel ? 0 : COL_BORDER));
            tabBtns[i].setTextColor(sel ? COL_BG : COL_MUTED);
        }
        catSimSection.setVisibility(
                (slot == Prefs.SLOT_CAT || slot == Prefs.SLOT_INTERACTIVE) ? View.VISIBLE : View.GONE);
        rebuildEffectCards();
        bindPreviewEffect();
    }

    private void rebuildEffectCards() {
        effectsContainer.removeAllViews();
        GlyphEffect[] list = allEffects[activeSlot];
        int selectedIdx = Math.min(Prefs.getSelected(this, activeSlot), list.length - 1);

        for (int i = 0; i < list.length; i++) {
            final int idx = i;
            GlyphEffect ef = list[i];
            boolean selected = (i == selectedIdx);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            card.setBackground(roundBg(selected ? COL_CARD_ACTIVE : COL_CARD, dp(14),
                    selected ? COL_ACCENT : COL_BORDER));
            card.setOnClickListener(v -> {
                Prefs.setSelected(MainActivity.this, activeSlot, idx);
                rebuildEffectCards();
                bindPreviewEffect();
            });

            View dot = new View(this);
            dot.setBackground(roundBg(selected ? COL_ACCENT : 0xFF33333D, dp(4), 0));
            LinearLayout.LayoutParams lpDot = new LinearLayout.LayoutParams(dp(8), dp(8));
            lpDot.setMarginEnd(dp(12));
            card.addView(dot, lpDot);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);

            TextView title = new TextView(this);
            title.setText((idx + 1) + ". " + ef.title());
            title.setTextColor(COL_TEXT);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            textCol.addView(title);

            TextView sub = new TextView(this);
            sub.setText(ef.subtitle());
            sub.setTextColor(COL_MUTED);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            textCol.addView(sub);

            card.addView(textCol, lpWeightWrap(1f));

            if (selected) {
                TextView activeTag = new TextView(this);
                activeTag.setText("АКТИВЕН");
                activeTag.setTextColor(COL_ACCENT);
                activeTag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                activeTag.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                card.addView(activeTag);
            }

            effectsContainer.addView(card, lpMatchWrap(0, 0, 0, dp(8)));
        }
    }

    private void bindPreviewEffect() {
        GlyphEffect[] list = allEffects[activeSlot];
        int idx = Math.min(Prefs.getSelected(this, activeSlot), list.length - 1);
        previewEffect = list[idx];
        previewEffect.reset();
        String slotLabel = (activeSlot == Prefs.SLOT_IDLE) ? "IDLE"
                : (activeSlot == Prefs.SLOT_INTERACTIVE ? "ИНТЕРАКТИВ" : "КОТЁНОК");
        previewCaption.setText(slotLabel + " · " + previewEffect.title().toUpperCase());
    }

    private void stepAndRender() {
        if (previewEffect == null) return;
        long now = SystemClock.uptimeMillis();
        float dt = (lastTickMs > 0L) ? ((now - lastTickMs) / 1000f) : 0.033f;
        if (dt < 0.005f) dt = 0.005f;
        if (dt > 0.1f) dt = 0.1f;
        lastTickMs = now;

        if (now - lastStatusPollMs >= 600L) {
            liveStatus = statusTracker.sample();
            lastStatusPollMs = now;
            updateInfoLine();
        }

        PhoneStatus st = buildEffectiveStatus();
        previewEffect.step(dt, now, st);
        previewEffect.render(canvas, st, previewAod);

        float bright = Prefs.getBrightnessFloat(this);
        previewView.setFrame(canvas.buf, bright);

        if (hwMirrorWanted && hwConnected && gm != null) {
            canvas.toHardwareFrame(hwFrame, bright);
            try {
                gm.setAppMatrixFrame(hwFrame);
            } catch (Throwable ignored) {}
        }
    }

    private PhoneStatus buildEffectiveStatus() {
        if ((activeSlot != Prefs.SLOT_CAT && activeSlot != Prefs.SLOT_INTERACTIVE) || simPreset == SIM_AUTO) {
            return liveStatus;
        }
        PhoneStatus s = new PhoneStatus();
        s.batteryPct = 74;
        switch (simPreset) {
            case SIM_SLOW:
                s.isCharging = true; s.chargeWatts = 5.0f; s.chargeTier = PhoneStatus.ChargeTier.SLOW; s.batteryPct = 52;
                break;
            case SIM_FAST:
                s.isCharging = true; s.chargeWatts = 18.0f; s.chargeTier = PhoneStatus.ChargeTier.FAST; s.batteryPct = 64;
                break;
            case SIM_TURBO:
                s.isCharging = true; s.chargeWatts = 55.0f; s.chargeTier = PhoneStatus.ChargeTier.TURBO; s.batteryPct = 48;
                break;
            case SIM_FULL:
                s.isCharging = true; s.chargeWatts = 0f; s.chargeTier = PhoneStatus.ChargeTier.FULL; s.batteryPct = 100;
                break;
            case SIM_LOW:
                s.isCharging = false; s.chargeTier = PhoneStatus.ChargeTier.LOW; s.batteryPct = 12;
                break;
            case SIM_TG:
                s.unreadCount = 2; s.notifApp = PhoneStatus.NotifApp.TELEGRAM; s.freshNotif = true;
                s.lastNotifElapsedMs = simTriggerStamp; s.lastNotifPkg = "desu.inugram";
                break;
            case SIM_TT:
                s.unreadCount = 1; s.notifApp = PhoneStatus.NotifApp.TIKTOK; s.freshNotif = true;
                s.lastNotifElapsedMs = simTriggerStamp; s.lastNotifPkg = "com.zhiliaoapp.musically";
                break;
            case SIM_MUSIC:
                s.musicPlaying = true;
                break;
            case SIM_NIGHT:
                s.isNight = true;
                break;
            default:
                break;
        }
        return s;
    }

    private void updateInfoLine() {
        PhoneStatus st = buildEffectiveStatus();
        StringBuilder sb = new StringBuilder();
        sb.append("BAT ").append(st.batteryPct).append("%");
        if (st.isCharging) {
            sb.append(" · ").append(st.chargeTier.name());
            if (st.chargeWatts > 0.5f) sb.append(" ").append(Math.round(st.chargeWatts)).append("W");
        }
        if (st.notifApp != PhoneStatus.NotifApp.NONE) {
            sb.append(" · ").append(st.notifApp.name());
        }
        if (st.musicPlaying) sb.append(" · MUSIC");
        if (st.isNight) sb.append(" · NIGHT");
        if (previewAod) sb.append(" · AOD");
        liveInfoLine.setText(sb.toString());
    }

    private void updateSimChips() {
        for (int i = 0; i < simChips.length; i++) {
            boolean sel = (i == simPreset);
            simChips[i].setBackground(roundBg(sel ? COL_ACCENT : COL_CARD, dp(16), sel ? 0 : COL_BORDER));
            simChips[i].setTextColor(sel ? COL_TEXT : COL_MUTED);
        }
        updateInfoLine();
    }

    private void toggleHardwareMirror() {
        if (hwMirrorWanted) {
            stopHardwareMirror();
        } else {
            hwMirrorWanted = true;
            updateHwMirrorButton();
            try {
                gm = GlyphMatrixManager.getInstance(getApplicationContext());
                if (gm != null) {
                    gm.init(gmCallback);
                }
            } catch (Throwable t) {
                hwMirrorWanted = false;
                updateHwMirrorButton();
                Toast.makeText(this, "Не удалось подключиться к Glyph Matrix", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void stopHardwareMirror() {
        hwMirrorWanted = false;
        if (gm != null) {
            if (hwConnected) {
                try { gm.closeAppMatrix(); } catch (Throwable ignored) {}
            }
            try { gm.unInit(); } catch (Throwable ignored) {}
            gm = null;
        }
        hwConnected = false;
        updateHwMirrorButton();
    }

    private void updateHwMirrorButton() {
        if (hwMirrorBtn == null) return;
        styleTogglePill(hwMirrorBtn, hwMirrorWanted);
        hwMirrorBtn.setText(hwConnected ? "Glyph ON" : (hwMirrorWanted ? "Связь..." : "На Glyph"));
    }

    private void updateNotifStatus() {
        if (notifStatusText == null) return;
        boolean granted = GlyphNotifListener.isAccessGranted(this);
        String pkg = liveStatus.lastNotifPkg;
        String extra = (pkg != null && !pkg.isEmpty()) ? (" · последний: " + pkg) : "";
        notifStatusText.setText(granted
                ? ("Доступ к уведомлениям: АКТИВЕН" + extra)
                : "Доступ к уведомлениям: НЕ ВЫДАН (нужен для Telegram/inugram и TikTok)");
        notifStatusText.setTextColor(granted ? 0xFF7AD97A : 0xFFE57373);
    }

    private void openGlyphToysManager() {
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName(
                    "com.nothing.thirdparty",
                    "com.nothing.thirdparty.matrix.toys.manager.ToysManagerActivity"));
            startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(this, "Открой Настройки → Glyph Interface → Glyph Toys", Toast.LENGTH_LONG).show();
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Throwable ignored) {}
        }
    }

    private void openNotificationAccess() {
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } catch (Throwable t) {
            Toast.makeText(this, "Открой Настройки → Уведомления → Доступ к уведомлениям", Toast.LENGTH_LONG).show();
        }
    }

    // --- UI helper factories ---
    private LinearLayout cardLayout() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(14), dp(14), dp(14));
        box.setBackground(roundBg(COL_CARD, dp(16), COL_BORDER));
        return box;
    }

    private TextView makePillButton(String text, boolean primary) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setPadding(dp(10), dp(11), dp(10), dp(11));
        tv.setBackground(roundBg(primary ? COL_TEXT : COL_CARD_ACTIVE, dp(12), primary ? 0 : COL_BORDER));
        tv.setTextColor(primary ? COL_BG : COL_TEXT);
        return tv;
    }

    private void styleTogglePill(TextView tv, boolean on) {
        tv.setBackground(roundBg(on ? COL_ACCENT : COL_CARD_ACTIVE, dp(12), on ? 0 : COL_BORDER));
        tv.setTextColor(COL_TEXT);
    }

    private TextView makeActionRowButton(String text, boolean accent) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setPadding(dp(14), dp(12), dp(14), dp(12));
        tv.setBackground(roundBg(accent ? COL_ACCENT : COL_CARD_ACTIVE, dp(12), accent ? 0 : COL_BORDER));
        tv.setTextColor(COL_TEXT);
        return tv;
    }

    private GradientDrawable roundBg(int fill, int radiusPx, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusPx);
        if (stroke != 0) d.setStroke(Math.max(1, dp(1)), stroke);
        return d;
    }

    private LinearLayout.LayoutParams lpMatchWrap(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(l, t, r, b);
        return lp;
    }

    private LinearLayout.LayoutParams lpWeightWrap(float w) {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, w);
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
