package dev.mur4ev.glyphmatrix.preview;

import dev.mur4ev.glyphmatrix.CatEffects;
import dev.mur4ev.glyphmatrix.GlyphEffect;
import dev.mur4ev.glyphmatrix.IdleEffects;
import dev.mur4ev.glyphmatrix.InteractiveEffects;
import dev.mur4ev.glyphmatrix.KittenCheck;
import dev.mur4ev.glyphmatrix.MatrixCanvas;
import dev.mur4ev.glyphmatrix.PhoneStatus;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Local Windows/Desktop Glyph Matrix 25x25 (489-LED) live preview simulator for GlyphLab.
 * Directly executes the real Java effect classes (IdleEffects, InteractiveEffects, CatEffects).
 *
 * Also supports headless verification & contact-sheet PNG rendering via CLI:
 *   --check               runs pure-Java self-check on all 10 effects
 *   --sheet <path.png>    renders a multi-pose contact sheet of the Cat effect for visual inspection
 */
public final class DesktopPreview {

    private static final Color COL_BG = new Color(0x09090B);
    private static final Color COL_CARD = new Color(0x131318);
    private static final Color COL_CARD_ACTIVE = new Color(0x1E1E28);
    private static final Color COL_BORDER = new Color(0x2A2A34);
    private static final Color COL_TEXT = new Color(0xF4F4F7);
    private static final Color COL_MUTED = new Color(0x8E8E98);
    private static final Color COL_ACCENT = new Color(0xD71921);

    private static final String[] SLOT_NAMES = { "IDLE (5)", "ИНТЕРАКТИВ (4)", "КОТЁНОК" };
    private static final String[] PRESET_NAMES = {
            "Обычный", "Заряд 5W", "Быстр 18W", "Турбо 55W", "100%",
            "Разряд 12%", "TG / inugram", "TikTok", "Музыка", "Ночь"
    };

    public static void main(String[] args) throws Exception {
        for (int i = 0; i < args.length; i++) {
            if ("--check".equals(args[i])) {
                runSelfCheck();
                return;
            }
            if ("--sheet".equals(args[i]) && i + 1 < args.length) {
                renderContactSheet(new File(args[i + 1]));
                return;
            }
            if ("--tg-strip".equals(args[i]) && i + 1 < args.length) {
                renderActionStrip(new File(args[i + 1]), PhoneStatus.NotifApp.TELEGRAM,
                        new float[]{0.60f, 1.50f, 2.12f, 2.36f, 2.56f, 2.72f, 3.04f, 3.65f});
                return;
            }
            if ("--tt-strip".equals(args[i]) && i + 1 < args.length) {
                renderActionStrip(new File(args[i + 1]), PhoneStatus.NotifApp.TIKTOK,
                        new float[]{0.36f, 0.84f, 1.16f, 1.40f, 1.68f, 2.0f, 2.32f, 2.56f});
                return;
            }
            if ("--turn-strip".equals(args[i]) && i + 1 < args.length) {
                renderTurnStrip(new File(args[i + 1]));
                return;
            }
        }

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            } catch (Exception ignored) {}
            new PreviewWindow().setVisible(true);
        });
    }

    // =========================================================================
    // Pure-Java Self-Check (works without Android SDK on desktop)
    // =========================================================================
    private static void runSelfCheck() {
        if (MatrixCanvas.LED_COUNT != 489) {
            throw new AssertionError("Expected 489 LEDs, got " + MatrixCanvas.LED_COUNT);
        }
        MatrixCanvas canvas = new MatrixCanvas();
        int[] hw = new int[MatrixCanvas.COUNT];

        GlyphEffect[][] groups = {
                IdleEffects.createAll(),
                InteractiveEffects.createAll(),
                CatEffects.createAll()
        };
        if (groups[0].length != 5 || groups[1].length != 4 || groups[2].length != 1) {
            throw new AssertionError("Unexpected effect counts");
        }

        PhoneStatus[] statuses = new PhoneStatus[PRESET_NAMES.length];
        for (int i = 0; i < statuses.length; i++) statuses[i] = buildStatusForPreset(i, 100L + i);

        int totalFrames = 0;
        for (int g = 0; g < groups.length; g++) {
            for (GlyphEffect ef : groups[g]) {
                ef.reset();
                int loops = (g == 2) ? statuses.length : 1;
                for (int s = 0; s < loops; s++) {
                    PhoneStatus st = statuses[s];
                    int litFrames = 0;
                    for (int f = 0; f < 60; f++) {
                        if (f == 8) ef.onButtonDown();
                        if (f == 22) ef.onLongPress();
                        if (f == 32) ef.onButtonUp();
                        ef.step(0.04f, f * 40L, st);
                        boolean aod = (f == 59);
                        ef.render(canvas, st, aod);
                        canvas.toHardwareFrame(hw, 0.9f);
                        totalFrames++;
                        int lit = 0;
                        for (int idx = 0; idx < MatrixCanvas.COUNT; idx++) {
                            float v = canvas.buf[idx];
                            if (Float.isNaN(v) || Float.isInfinite(v)) {
                                throw new AssertionError(ef.id() + " produced NaN/Inf");
                            }
                            if (hw[idx] < 0 || hw[idx] > MatrixCanvas.MAX_HW) {
                                throw new AssertionError(ef.id() + " hw OOB: " + hw[idx]);
                            }
                            if (!MatrixCanvas.MASK[idx] && hw[idx] != 0) {
                                throw new AssertionError(ef.id() + " lit outside mask at " + idx);
                            }
                            if (hw[idx] > 0) lit++;
                        }
                        if (lit > 0) litFrames++;
                    }
                    if (litFrames <= 40) {
                        throw new AssertionError(ef.id() + " mostly blank (" + litFrames + "/60)");
                    }
                }
            }
        }
        System.out.println("Desktop SelfCheck OK: 489 LEDs, 10 effects, " + totalFrames + " frames verified.");
        KittenCheck.run();
        // Benchmark 2.5D Kitten frame time
        GlyphEffect benchCat = CatEffects.create(0);
        PhoneStatus benchSt = buildStatusForPreset(0, 1L);
        for (int i = 0; i < 30; i++) { benchCat.step(0.04f, i * 40L, benchSt); benchCat.render(canvas, benchSt, false); }
        long t0 = System.nanoTime();
        int n = 120;
        for (int i = 0; i < n; i++) { benchCat.step(0.04f, i * 40L, benchSt); benchCat.render(canvas, benchSt, false); }
        double ms = (System.nanoTime() - t0) / 1_000_000.0 / n;
        System.out.printf("2.5D Kitten avg frame time: %.2f ms/frame (budget: 40.00 ms @ 25 FPS)%n", ms);
    }

    // =========================================================================
    // Headless Contact Sheet & Strip Renderer for Visual Verification
    // =========================================================================
    private static void renderContactSheet(File outFile) throws Exception {
        int cols = 4;
        int rows = 3;
        int tile = 260;
        int labelH = 26;
        int pad = 12;
        int imgW = cols * tile + (cols + 1) * pad;
        int imgH = rows * (tile + labelH) + (rows + 1) * pad;

        BufferedImage img = new BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(COL_BG);
        g.fillRect(0, 0, imgW, imgH);

        String[] titles = {
                "1. Idle", "2. Curious", "3. Charge 5W", "4. Fast 18W",
                "5. Turbo 55W", "6. Full 100%", "7. Low 12%", "8. TG Pounce Peak",
                "9. TikTok Smack", "10. Petting (Hold)", "11. Music Groove", "12. AOD Mode"
        };

        MatrixCanvas canvas = new MatrixCanvas();
        for (int i = 0; i < titles.length; i++) {
            GlyphEffect cat = CatEffects.create(0);
            cat.reset();
            boolean aod = false;
            PhoneStatus st = buildStatusForPreset(0, 1L);

            switch (i) {
                case 0: // Idle resting
                    advance(cat, st, 1.0f);
                    break;
                case 1: // Idle later (scene/look)
                    advance(cat, st, 3.1f);
                    break;
                case 2:
                    st = buildStatusForPreset(1, 2L);
                    advance(cat, st, 0.8f);
                    break;
                case 3:
                    st = buildStatusForPreset(2, 3L);
                    advance(cat, st, 0.8f);
                    break;
                case 4:
                    st = buildStatusForPreset(3, 4L);
                    advance(cat, st, 0.8f);
                    break;
                case 5:
                    st = buildStatusForPreset(4, 5L);
                    advance(cat, st, 1.2f);
                    break;
                case 6:
                    st = buildStatusForPreset(5, 6L);
                    advance(cat, st, 0.4f);
                    break;
                case 7: // TG swat peak
                    st = buildStatusForPreset(6, 77L);
                    advance(cat, st, 2.56f);
                    break;
                case 8: // TikTok smack
                    st = buildStatusForPreset(7, 88L);
                    advance(cat, st, 1.40f);
                    break;
                case 9: // Petting
                    cat.onButtonDown();
                    advance(cat, st, 0.48f);
                    break;
                case 10: // Music
                    st = buildStatusForPreset(8, 10L);
                    advance(cat, st, 1.0f);
                    break;
                case 11: // AOD
                    advance(cat, st, 0.8f);
                    aod = true;
                    break;
            }

            cat.render(canvas, st, aod);
            int col = i % cols;
            int row = i / cols;
            int x = pad + col * (tile + pad);
            int y = pad + row * (tile + labelH + pad);

            drawMatrixDisc(g, x, y, tile, canvas.buf, 0.92f, true);
            g.setColor(COL_TEXT);
            g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
            g.drawString(titles[i], x + 8, y + tile + 18);
        }

        g.dispose();
        if (outFile.getParentFile() != null) outFile.getParentFile().mkdirs();
        ImageIO.write(img, "PNG", outFile);
        System.out.println("Wrote contact sheet: " + outFile.getAbsolutePath());
    }

    private static void renderActionStrip(File outFile, PhoneStatus.NotifApp app, float[] times) throws Exception {
        int cols = 4;
        int rows = (times.length + cols - 1) / cols;
        int tile = 240;
        int labelH = 24;
        int pad = 10;
        int imgW = cols * tile + (cols + 1) * pad;
        int imgH = rows * (tile + labelH) + (rows + 1) * pad;

        BufferedImage img = new BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(COL_BG);
        g.fillRect(0, 0, imgW, imgH);

        int preset = (app == PhoneStatus.NotifApp.TELEGRAM) ? 6 : 7;
        MatrixCanvas canvas = new MatrixCanvas();
        for (int i = 0; i < times.length; i++) {
            GlyphEffect cat = CatEffects.create(0);
            cat.reset();
            PhoneStatus st = buildStatusForPreset(preset, 500L + i);
            advance(cat, st, times[i]);
            cat.render(canvas, st, false);

            int col = i % cols;
            int row = i / cols;
            int x = pad + col * (tile + pad);
            int y = pad + row * (tile + labelH + pad);
            drawMatrixDisc(g, x, y, tile, canvas.buf, 0.92f, true);
            g.setColor(COL_TEXT);
            g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
            g.drawString(String.format("%s t=%.2fs", app.name(), times[i]), x + 8, y + tile + 17);
        }

        g.dispose();
        if (outFile.getParentFile() != null) outFile.getParentFile().mkdirs();
        ImageIO.write(img, "PNG", outFile);
        System.out.println("Wrote action strip: " + outFile.getAbsolutePath());
    }

    private static void renderTurnStrip(File outFile) throws Exception {
        // Sample frames across idle, TikTok left-turn, Telegram tracking left/right, and music head-sway
        int cols = 4, rows = 2, tile = 240, labelH = 24, pad = 10;
        int imgW = cols * tile + (cols + 1) * pad;
        int imgH = rows * (tile + labelH) + (rows + 1) * pad;
        BufferedImage img = new BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(COL_BG);
        g.fillRect(0, 0, imgW, imgH);

        String[] labels = {
                "Idle t=0.4s", "Idle t=2.2s", "TG Track Left t=1.0s", "TG Track Right t=1.8s",
                "TT Look Left t=0.8s", "TT Look Down t=2.2s", "Music Sway L", "Music Sway R"
        };
        MatrixCanvas canvas = new MatrixCanvas();
        for (int i = 0; i < labels.length; i++) {
            GlyphEffect cat = CatEffects.create(0);
            cat.reset();
            PhoneStatus st = buildStatusForPreset(0, 1L);
            switch (i) {
                case 0: advance(cat, st, 0.4f); break;
                case 1: advance(cat, st, 2.2f); break;
                case 2: st = buildStatusForPreset(6, 20L); advance(cat, st, 1.0f); break;
                case 3: st = buildStatusForPreset(6, 21L); advance(cat, st, 1.8f); break;
                case 4: st = buildStatusForPreset(7, 22L); advance(cat, st, 0.8f); break;
                case 5: st = buildStatusForPreset(7, 23L); advance(cat, st, 2.2f); break;
                case 6: st = buildStatusForPreset(8, 24L); advance(cat, st, 0.4f); break;
                case 7: st = buildStatusForPreset(8, 25L); advance(cat, st, 1.18f); break;
            }
            cat.render(canvas, st, false);
            int col = i % cols;
            int row = i / cols;
            int x = pad + col * (tile + pad);
            int y = pad + row * (tile + labelH + pad);
            drawMatrixDisc(g, x, y, tile, canvas.buf, 0.92f, true);
            g.setColor(COL_TEXT);
            g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
            g.drawString(labels[i], x + 8, y + tile + 17);
        }
        g.dispose();
        if (outFile.getParentFile() != null) outFile.getParentFile().mkdirs();
        ImageIO.write(img, "PNG", outFile);
        System.out.println("Wrote turn strip: " + outFile.getAbsolutePath());
    }

    private static void advance(GlyphEffect ef, PhoneStatus st, float seconds) {
        int steps = Math.max(1, Math.round(seconds / 0.04f));
        for (int i = 0; i < steps; i++) {
            ef.step(0.04f, i * 40L, st);
        }
    }

    static PhoneStatus buildStatusForPreset(int preset, long stamp) {
        PhoneStatus s = new PhoneStatus();
        s.batteryPct = 78;
        switch (preset) {
            case 1:
                s.isCharging = true; s.chargeWatts = 5f; s.chargeTier = PhoneStatus.ChargeTier.SLOW; s.batteryPct = 52;
                break;
            case 2:
                s.isCharging = true; s.chargeWatts = 18f; s.chargeTier = PhoneStatus.ChargeTier.FAST; s.batteryPct = 64;
                break;
            case 3:
                s.isCharging = true; s.chargeWatts = 55f; s.chargeTier = PhoneStatus.ChargeTier.TURBO; s.batteryPct = 48;
                break;
            case 4:
                s.isCharging = true; s.chargeWatts = 0f; s.chargeTier = PhoneStatus.ChargeTier.FULL; s.batteryPct = 100;
                break;
            case 5:
                s.isCharging = false; s.chargeTier = PhoneStatus.ChargeTier.LOW; s.batteryPct = 12;
                break;
            case 6:
                s.unreadCount = 2; s.notifApp = PhoneStatus.NotifApp.TELEGRAM; s.freshNotif = true;
                s.lastNotifElapsedMs = stamp; s.lastNotifPkg = "desu.inugram";
                break;
            case 7:
                s.unreadCount = 1; s.notifApp = PhoneStatus.NotifApp.TIKTOK; s.freshNotif = true;
                s.lastNotifElapsedMs = stamp; s.lastNotifPkg = "com.zhiliaoapp.musically";
                break;
            case 8:
                s.musicPlaying = true;
                break;
            case 9:
                s.isNight = true;
                break;
            default:
                break;
        }
        return s;
    }

    /**
     * Renders the 25x25 circular 489-LED Nothing Phone (3) Glyph Matrix onto Graphics2D.
     * Uses gamma matching hardware perception so 2.5D shading matches real LEDs.
     */
    static void drawMatrixDisc(Graphics2D g, int ox, int oy, int size,
                               float[] pixels, float masterBrightness, boolean hwGamma) {
        float cx = ox + size * 0.5f;
        float cy = oy + size * 0.5f;
        float radius = size * 0.482f;

        // Outer bezel
        g.setColor(new Color(0x0B0B0F));
        g.fillOval(Math.round(cx - radius), Math.round(cy - radius),
                Math.round(radius * 2f), Math.round(radius * 2f));
        g.setColor(new Color(0x2B2B35));
        g.setStroke(new BasicStroke(Math.max(1.2f, size * 0.006f)));
        g.drawOval(Math.round(cx - radius), Math.round(cy - radius),
                Math.round(radius * 2f), Math.round(radius * 2f));

        float gridSpan = radius * 1.78f;
        float step = gridSpan / MatrixCanvas.SIZE;
        float startX = cx - gridSpan * 0.5f + step * 0.5f;
        float startY = cy - gridSpan * 0.5f + step * 0.5f;
        float dotR = step * 0.35f;
        float glowR = step * 0.78f;

        Color offCol = new Color(0x18181F);
        for (int y = 0; y < MatrixCanvas.SIZE; y++) {
            float py = startY + y * step;
            int rowOff = y * MatrixCanvas.SIZE;
            for (int x = 0; x < MatrixCanvas.SIZE; x++) {
                int idx = rowOff + x;
                if (!MatrixCanvas.MASK[idx]) continue;
                float px = startX + x * step;
                float v = pixels[idx];

                if (v <= 0.008f) {
                    g.setColor(offCol);
                    float r = dotR * 0.84f;
                    g.fillOval(Math.round(px - r), Math.round(py - r), Math.round(r * 2f), Math.round(r * 2f));
                } else {
                    float clamped = Math.min(1f, v);
                    float gamma = hwGamma ? (float) Math.pow(clamped, 1.35) : clamped;
                    float eff = MatrixCanvas.clamp01(gamma * (0.28f + 0.72f * masterBrightness));

                    if (eff > 0.14f) {
                        int alpha = Math.min(105, Math.round(eff * 98f));
                        g.setColor(new Color(255, 255, 255, alpha));
                        g.fillOval(Math.round(px - glowR), Math.round(py - glowR),
                                Math.round(glowR * 2f), Math.round(glowR * 2f));
                    }
                    int lum = Math.min(255, Math.max(28, Math.round(24 + eff * 231)));
                    g.setColor(new Color(lum, lum, Math.min(255, lum + 3)));
                    float r = dotR * (0.90f + eff * 0.16f);
                    g.fillOval(Math.round(px - r), Math.round(py - r), Math.round(r * 2f), Math.round(r * 2f));
                }
            }
        }
    }

    // =========================================================================
    // Interactive Swing Desktop Window
    // =========================================================================
    private static final class PreviewWindow extends JFrame {
        private final MatrixCanvas canvas = new MatrixCanvas();
        private final GlyphEffect[][] allEffects = {
                IdleEffects.createAll(),
                InteractiveEffects.createAll(),
                CatEffects.createAll()
        };

        private int activeSlot = 2; // Start on Kitten
        private final int[] selectedIdx = { 0, 0, 0 };
        private GlyphEffect activeEffect;

        private int preset = 0;
        private long notifStamp = 100L;
        private boolean aodMode = false;
        private boolean paused = false;
        private boolean hwGamma = true;
        private float brightness = 0.90f;
        private float speedMul = 1.0f;
        private long lastNano = System.nanoTime();
        private boolean spaceHeld = false;

        private final MatrixPanel matrixPanel = new MatrixPanel();
        private final JLabel captionLabel = new JLabel("", SwingConstants.CENTER);
        private final JLabel subtitleLabel = new JLabel("", SwingConstants.CENTER);
        private final JLabel hoverLabel = new JLabel("LED: —", SwingConstants.CENTER);

        private final JButton[] slotBtns = new JButton[3];
        private final JPanel effectListPanel = new JPanel();
        private final JButton[] presetBtns = new JButton[PRESET_NAMES.length];
        private final JButton glyphBtn = new JButton("GLYPH BUTTON  [Space / Удерживай]");
        private final JToggleButton aodBtn = new JToggleButton("AOD");
        private final JToggleButton pauseBtn = new JToggleButton("Пауза");
        private final JToggleButton gammaBtn = new JToggleButton("LED-гамма", true);

        private final Timer longPressTimer;

        PreviewWindow() {
            super("GlyphLab · Nothing Phone (3) 25×25 Simulator");
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            getContentPane().setBackground(COL_BG);
            setLayout(new BorderLayout(12, 12));

            longPressTimer = new Timer(550, e -> {
                if (activeEffect != null) activeEffect.onLongPress();
            });
            longPressTimer.setRepeats(false);

            add(buildLeftPreviewColumn(), BorderLayout.CENTER);
            add(buildRightControlColumn(), BorderLayout.EAST);

            installKeyboardShortcuts();
            selectSlot(2);

            Timer loop = new Timer(33, e -> tick(false));
            loop.start();

            pack();
            setMinimumSize(new Dimension(880, 620));
            setLocationRelativeTo(null);
        }

        private JPanel buildLeftPreviewColumn() {
            JPanel left = new JPanel(new BorderLayout(8, 8));
            left.setBackground(COL_BG);
            left.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 6));

            JPanel top = new JPanel();
            top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
            top.setBackground(COL_BG);

            JLabel brand = new JLabel("● GLYPHLAB  ·  NOTHING PHONE (3)  ·  489 LEDs");
            brand.setForeground(COL_TEXT);
            brand.setFont(new Font(Font.MONOSPACED, Font.BOLD, 14));
            brand.setAlignmentX(Component.CENTER_ALIGNMENT);
            top.add(brand);
            top.add(Box.createVerticalStrut(4));

            captionLabel.setForeground(COL_TEXT);
            captionLabel.setFont(new Font(Font.MONOSPACED, Font.BOLD, 16));
            captionLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            top.add(captionLabel);

            subtitleLabel.setForeground(COL_MUTED);
            subtitleLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            subtitleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            top.add(subtitleLabel);

            left.add(top, BorderLayout.NORTH);
            left.add(matrixPanel, BorderLayout.CENTER);

            JPanel bottom = new JPanel();
            bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
            bottom.setBackground(COL_BG);

            hoverLabel.setForeground(COL_MUTED);
            hoverLabel.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
            hoverLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            bottom.add(hoverLabel);
            bottom.add(Box.createVerticalStrut(8));

            styleButton(glyphBtn, true);
            glyphBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
            glyphBtn.setMaximumSize(new Dimension(420, 42));
            glyphBtn.setPreferredSize(new Dimension(360, 42));
            glyphBtn.addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { pressGlyphButton(); }
                @Override public void mouseReleased(MouseEvent e) { releaseGlyphButton(); }
            });
            bottom.add(glyphBtn);
            bottom.add(Box.createVerticalStrut(8));

            JPanel quickRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
            quickRow.setBackground(COL_BG);

            styleToggle(aodBtn);
            aodBtn.addActionListener(e -> { aodMode = aodBtn.isSelected(); styleToggle(aodBtn); });

            styleToggle(pauseBtn);
            pauseBtn.addActionListener(e -> { paused = pauseBtn.isSelected(); styleToggle(pauseBtn); });

            JButton stepBtn = new JButton("+1 кадр");
            styleButton(stepBtn, false);
            stepBtn.addActionListener(e -> tick(true));

            JButton resetBtn = new JButton("Сброс");
            styleButton(resetBtn, false);
            resetBtn.addActionListener(e -> { if (activeEffect != null) activeEffect.reset(); });

            styleToggle(gammaBtn);
            gammaBtn.addActionListener(e -> { hwGamma = gammaBtn.isSelected(); styleToggle(gammaBtn); });

            quickRow.add(aodBtn);
            quickRow.add(pauseBtn);
            quickRow.add(stepBtn);
            quickRow.add(resetBtn);
            quickRow.add(gammaBtn);
            bottom.add(quickRow);

            left.add(bottom, BorderLayout.SOUTH);
            return left;
        }

        private JPanel buildRightControlColumn() {
            JPanel right = new JPanel();
            right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
            right.setBackground(COL_CARD);
            right.setPreferredSize(new Dimension(360, 600));
            right.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 1, 0, 0, COL_BORDER),
                    BorderFactory.createEmptyBorder(14, 14, 14, 14)
            ));

            // Slot tabs
            right.add(sectionTitle("СЛОТ TOY"));
            JPanel tabs = new JPanel(new GridLayout(1, 3, 6, 0));
            tabs.setBackground(COL_CARD);
            tabs.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            for (int i = 0; i < 3; i++) {
                final int slot = i;
                JButton b = new JButton(SLOT_NAMES[i]);
                b.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
                b.addActionListener(e -> selectSlot(slot));
                slotBtns[i] = b;
                tabs.add(b);
            }
            right.add(tabs);
            right.add(Box.createVerticalStrut(12));

            // Effects list
            right.add(sectionTitle("ЭФФЕКТЫ"));
            effectListPanel.setLayout(new BoxLayout(effectListPanel, BoxLayout.Y_AXIS));
            effectListPanel.setBackground(COL_CARD);
            right.add(effectListPanel);
            right.add(Box.createVerticalStrut(12));

            // Status simulator
            right.add(sectionTitle("СИМУЛЯТОР СТАТУСА (КЛИК = ПОВТОР СЦЕНКИ)"));
            JPanel presetGrid = new JPanel(new GridLayout(5, 2, 6, 6));
            presetGrid.setBackground(COL_CARD);
            presetGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 175));
            for (int i = 0; i < PRESET_NAMES.length; i++) {
                final int idx = i;
                JButton b = new JButton(PRESET_NAMES[i]);
                b.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
                b.addActionListener(e -> {
                    preset = idx;
                    notifStamp++;
                    updatePresetButtons();
                });
                presetBtns[i] = b;
                presetGrid.add(b);
            }
            right.add(presetGrid);
            updatePresetButtons();
            right.add(Box.createVerticalStrut(14));

            // Sliders
            JLabel brightLbl = sectionTitle("ЯРКОСТЬ МАТРИЦЫ: 90%");
            right.add(brightLbl);
            JSlider brightSlider = new JSlider(20, 100, 90);
            brightSlider.setBackground(COL_CARD);
            brightSlider.setForeground(COL_TEXT);
            brightSlider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
            brightSlider.addChangeListener(e -> {
                brightness = brightSlider.getValue() / 100f;
                brightLbl.setText("ЯРКОСТЬ МАТРИЦЫ: " + brightSlider.getValue() + "%");
            });
            right.add(brightSlider);
            right.add(Box.createVerticalStrut(8));

            JLabel speedLbl = sectionTitle("СКОРОСТЬ АНИМАЦИИ: 1.00×");
            right.add(speedLbl);
            JSlider speedSlider = new JSlider(25, 200, 100);
            speedSlider.setBackground(COL_CARD);
            speedSlider.setForeground(COL_TEXT);
            speedSlider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
            speedSlider.addChangeListener(e -> {
                speedMul = speedSlider.getValue() / 100f;
                speedLbl.setText(String.format("СКОРОСТЬ АНИМАЦИИ: %.2f×", speedMul));
            });
            right.add(speedSlider);

            right.add(Box.createVerticalGlue());

            JLabel hint = new JLabel("<html><font color='#8E8E98'>Space: удержание Glyph Button (&gt;0.55s = Long Press)<br>R: сброс · P: пауза · A: AOD</font></html>");
            hint.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 10));
            hint.setAlignmentX(Component.LEFT_ALIGNMENT);
            right.add(hint);

            return right;
        }

        private void installKeyboardShortcuts() {
            KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(new KeyEventDispatcher() {
                @Override
                public boolean dispatchKeyEvent(KeyEvent e) {
                    if (e.getID() == KeyEvent.KEY_PRESSED) {
                        if (e.getKeyCode() == KeyEvent.VK_SPACE && !spaceHeld) {
                            spaceHeld = true;
                            pressGlyphButton();
                            return true;
                        } else if (e.getKeyCode() == KeyEvent.VK_R) {
                            if (activeEffect != null) activeEffect.reset();
                        } else if (e.getKeyCode() == KeyEvent.VK_P) {
                            paused = !paused;
                            pauseBtn.setSelected(paused);
                            styleToggle(pauseBtn);
                        } else if (e.getKeyCode() == KeyEvent.VK_A) {
                            aodMode = !aodMode;
                            aodBtn.setSelected(aodMode);
                            styleToggle(aodBtn);
                        }
                    } else if (e.getID() == KeyEvent.KEY_RELEASED) {
                        if (e.getKeyCode() == KeyEvent.VK_SPACE && spaceHeld) {
                            spaceHeld = false;
                            releaseGlyphButton();
                            return true;
                        }
                    }
                    return false;
                }
            });
        }

        private void pressGlyphButton() {
            glyphBtn.setBackground(COL_ACCENT);
            glyphBtn.setForeground(COL_TEXT);
            if (activeEffect != null) activeEffect.onButtonDown();
            longPressTimer.restart();
        }

        private void releaseGlyphButton() {
            longPressTimer.stop();
            styleButton(glyphBtn, true);
            if (activeEffect != null) activeEffect.onButtonUp();
        }

        private void selectSlot(int slot) {
            activeSlot = slot;
            for (int i = 0; i < 3; i++) {
                boolean sel = (i == slot);
                slotBtns[i].setBackground(sel ? COL_TEXT : COL_CARD_ACTIVE);
                slotBtns[i].setForeground(sel ? COL_BG : COL_MUTED);
                slotBtns[i].setFocusPainted(false);
                slotBtns[i].setBorder(BorderFactory.createLineBorder(sel ? COL_TEXT : COL_BORDER));
                slotBtns[i].setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            }
            rebuildEffectList();
            bindEffect();
        }

        private void rebuildEffectList() {
            effectListPanel.removeAll();
            GlyphEffect[] list = allEffects[activeSlot];
            int sel = selectedIdx[activeSlot];
            for (int i = 0; i < list.length; i++) {
                final int idx = i;
                GlyphEffect ef = list[i];
                JButton b = new JButton((i + 1) + ". " + ef.title());
                b.setHorizontalAlignment(SwingConstants.LEFT);
                b.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
                b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
                b.setFocusPainted(false);
                b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                boolean isSel = (i == sel);
                b.setBackground(isSel ? COL_CARD_ACTIVE : COL_BG);
                b.setForeground(isSel ? COL_TEXT : COL_MUTED);
                b.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(isSel ? COL_ACCENT : COL_BORDER),
                        BorderFactory.createEmptyBorder(4, 10, 4, 10)
                ));
                b.addActionListener(e -> {
                    selectedIdx[activeSlot] = idx;
                    rebuildEffectList();
                    bindEffect();
                });
                effectListPanel.add(b);
                if (i < list.length - 1) effectListPanel.add(Box.createVerticalStrut(5));
            }
            effectListPanel.revalidate();
            effectListPanel.repaint();
        }

        private void bindEffect() {
            activeEffect = allEffects[activeSlot][selectedIdx[activeSlot]];
            activeEffect.reset();
            captionLabel.setText(SLOT_NAMES[activeSlot] + "  ·  " + activeEffect.title().toUpperCase());
            subtitleLabel.setText(activeEffect.subtitle());
            lastNano = System.nanoTime();
        }

        private void updatePresetButtons() {
            for (int i = 0; i < presetBtns.length; i++) {
                boolean sel = (i == preset);
                presetBtns[i].setBackground(sel ? COL_ACCENT : COL_BG);
                presetBtns[i].setForeground(sel ? COL_TEXT : COL_MUTED);
                presetBtns[i].setFocusPainted(false);
                presetBtns[i].setBorder(BorderFactory.createLineBorder(sel ? COL_ACCENT : COL_BORDER));
                presetBtns[i].setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            }
        }

        private void tick(boolean forceStep) {
            if (activeEffect == null) return;
            long nowNano = System.nanoTime();
            float dt = (nowNano - lastNano) / 1_000_000_000f;
            lastNano = nowNano;
            if (forceStep) dt = 0.04f;
            else {
                if (dt < 0.005f) dt = 0.005f;
                if (dt > 0.08f) dt = 0.08f;
            }

            PhoneStatus st = buildStatusForPreset(preset, notifStamp);
            if (!paused || forceStep) {
                activeEffect.step(dt * speedMul, nowNano / 1_000_000L, st);
            }
            activeEffect.render(canvas, st, aodMode);
            matrixPanel.repaint();
        }

        private JLabel sectionTitle(String text) {
            JLabel l = new JLabel(text);
            l.setForeground(COL_MUTED);
            l.setFont(new Font(Font.MONOSPACED, Font.BOLD, 10));
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
            l.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
            return l;
        }

        private void styleButton(JButton b, boolean primary) {
            b.setFocusPainted(false);
            b.setFont(new Font(Font.MONOSPACED, Font.BOLD, 12));
            b.setBackground(primary ? COL_TEXT : COL_CARD_ACTIVE);
            b.setForeground(primary ? COL_BG : COL_TEXT);
            b.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(primary ? COL_TEXT : COL_BORDER),
                    BorderFactory.createEmptyBorder(7, 12, 7, 12)
            ));
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        private void styleToggle(JToggleButton b) {
            boolean on = b.isSelected();
            b.setFocusPainted(false);
            b.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
            b.setBackground(on ? COL_ACCENT : COL_CARD_ACTIVE);
            b.setForeground(COL_TEXT);
            b.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(on ? COL_ACCENT : COL_BORDER),
                    BorderFactory.createEmptyBorder(7, 11, 7, 11)
            ));
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        private final class MatrixPanel extends JPanel {
            MatrixPanel() {
                setBackground(COL_BG);
                setPreferredSize(new Dimension(440, 440));
                addMouseMotionListener(new MouseMotionAdapter() {
                    @Override
                    public void mouseMoved(MouseEvent e) {
                        int size = Math.min(getWidth(), getHeight()) - 16;
                        if (size <= 0) return;
                        float cx = getWidth() * 0.5f;
                        float cy = getHeight() * 0.5f;
                        float gridSpan = (size * 0.482f) * 1.78f;
                        float step = gridSpan / MatrixCanvas.SIZE;
                        int gx = (int) Math.floor((e.getX() - (cx - gridSpan * 0.5f)) / step);
                        int gy = (int) Math.floor((e.getY() - (cy - gridSpan * 0.5f)) / step);
                        if (MatrixCanvas.inBounds(gx, gy)) {
                            float v = canvas.get(gx, gy);
                            int hw = Math.round((float) Math.pow(MatrixCanvas.clamp01(v), 1.45) * brightness * MatrixCanvas.MAX_HW);
                            hoverLabel.setText(String.format("LED (%d, %d)  ·  val=%.2f  ·  12-bit=%d/4095", gx, gy, v, hw));
                        } else {
                            hoverLabel.setText("LED: вне круглой матрицы");
                        }
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int size = Math.min(getWidth(), getHeight()) - 16;
                if (size > 32) {
                    int ox = (getWidth() - size) / 2;
                    int oy = (getHeight() - size) / 2;
                    drawMatrixDisc(g, ox, oy, size, canvas.buf, brightness, hwGamma);
                }
                g.dispose();
            }
        }
    }
}
