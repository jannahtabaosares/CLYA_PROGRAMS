package view;

/**
 *
 * @author _parall_el
 */

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.*;
import util.ImageUtil;
        
/** Animated loading screen: logo shrinks and slides left, "C-LYA" is revealed, then a progress bar fills. */
public class LoadingPanel extends JPanel {

    // animation timeline (milliseconds)
    private static final int T_SHRINK_START = 600, T_SHRINK_END = 1100;
    private static final int T_TEXT_START   = 1100, T_TEXT_END  = 1700;
    private static final int T_BAR_IN_END   = 2000;
    private static final int T_BAR_END      = 4500;
    private static final int T_FINISH       = 4900;

    private static final Color NAVY      = new Color(0x112250);
    private static final Color LIGHT     = new Color(0x7C89B5);
    private static final Color BAR_START = new Color(0x6EA8F0);
    private static final Color BAR_END   = new Color(0x1F4E9E);

    private static final int START_H = 220;     // logo height at the start (px)
    private static final int FINAL_H = 96;      // logo height after shrinking (px)

    // ---------- startup steps shown under the bar ----------
    private static final String[] STEPS = {
        "Loading Resources...", "Loading Classrooms...", "Preparing Workspace...", "Ready"
    };
    // the bar may not pass this fraction until that many steps are really finished
    private static final double[] CAPS = {0.30, 0.65, 0.95, 1.0};

    private volatile int stage = 0;             // number of startup steps finished (0..3)
    private double shown = 0;                   // fraction of the bar currently drawn

    private final BufferedImage logo;
    private final double aspect;                // width / height of the logo
    private final Runnable onFinished;
    private final Timer timer;
    private long startTime;
    private boolean finished;

    public LoadingPanel(Runnable onFinished) {
        this.onFinished = onFinished;

        BufferedImage img = ImageUtil.svgImage("/images/logo.svg", START_H * 2);   // drawn from the vector at 2x so it stays sharp
        if (img == null) {
            throw new IllegalStateException("Logo not found. Put logo.svg in src/main/resources/images");
        }
        this.aspect = img.getWidth() / (double) img.getHeight();
        this.logo = img;

        timer = new Timer(16, e -> {
            long t = System.currentTimeMillis() - startTime;

            // the bar follows the clock, but never passes the cap for the steps finished so far

            // step-driven: the bar moves only when a real step finishes
            double target = (t < T_BAR_IN_END) ? 0 : CAPS[stage];       // limits speed so jumps look smooth
            shown = Math.min(target, shown + 0.012);
            
            repaint();
            if (!finished && shown >= 0.999 && t >= T_FINISH) {
                finished = true;
                ((Timer) e.getSource()).stop();
                this.onFinished.run();
            }
        });
    }

    public void start() {
        startTime = System.currentTimeMillis();
        timer.start();
    }

    /** Call once each time a real startup step has finished (safe to call from any thread). */
    public void stepDone() {
        stage = Math.min(STEPS.length - 1, stage + 1);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        long t = System.currentTimeMillis() - startTime;
        int w = getWidth(), h = getHeight();
        int cy = h / 2 - 20;

        // 1. Background: solid navy that becomes a diagonal gradient
        double bgP = ease(progress(t, T_SHRINK_START, T_TEXT_END));
        g2.setPaint(new GradientPaint(w, 0, NAVY, 0, h, mix(NAVY, LIGHT, bgP)));
        g2.fillRect(0, 0, w, h);

        // 2. Logo: shrinks (keeping its proportions), then slides left
        double logoH = lerp(START_H, FINAL_H, ease(progress(t, T_SHRINK_START, T_SHRINK_END)));
        double logoW = logoH * aspect;
        double finalLogoW = FINAL_H * aspect;

        g2.setFont(new Font("SansSerif", Font.BOLD, 56));
        FontMetrics fm = g2.getFontMetrics();
        String text = "C-LYA";
        int gap = 18;
        double groupW = finalLogoW + gap + fm.stringWidth(text);
        double finalX = (w - groupW) / 2.0;

        double slideP = ease(progress(t, T_TEXT_START, T_TEXT_END));
        double logoX = lerp((w - logoW) / 2.0, finalX, slideP);
        g2.drawImage(logo, (int) Math.round(logoX), (int) Math.round(cy - logoH / 2),
                (int) Math.round(logoW), (int) Math.round(logoH), null);

        // 3. Text: revealed left to right with a growing clip
        if (slideP > 0) {
            int textX = (int) (finalX + finalLogoW + gap);
            Shape oldClip = g2.getClip();
            g2.clipRect(textX, 0, (int) (fm.stringWidth(text) * slideP) + 1, h);
            g2.setColor(Color.WHITE);
            g2.drawString(text, textX, cy + (fm.getAscent() - fm.getDescent()) / 2);
            g2.setClip(oldClip);
        }

        // 4. Progress bar + status text
        double barIn = progress(t, T_TEXT_END, T_BAR_IN_END);
        if (barIn > 0) {
            int barW = 320, barH = 8;
            int barX = (w - barW) / 2, barY = cy + FINAL_H / 2 + 40;
            RoundRectangle2D track = new RoundRectangle2D.Double(barX, barY, barW, barH, barH, barH);

            g2.setColor(new Color(255, 255, 255, (int) (230 * barIn)));
            g2.fill(track);

            Shape oldClip = g2.getClip();
            g2.setColor(mix(BAR_START, BAR_END, shown));
            g2.clip(track);
            g2.fillRect(barX, barY, (int) (barW * shown), barH);
            g2.setClip(oldClip);

            // status line: shows the step the bar has reached, but never one that hasn't finished yet
            int byBar = shown < CAPS[0] ? 0 : shown < CAPS[1] ? 1 : shown < CAPS[2] ? 2 : 3;
            String status = STEPS[Math.min(stage, byBar)];
            g2.setFont(new Font("SansSerif", Font.PLAIN, 13));
            FontMetrics sfm = g2.getFontMetrics();
            g2.setColor(new Color(255, 255, 255, (int) (210 * barIn)));
            g2.drawString(status, (w - sfm.stringWidth(status)) / 2, barY + barH + 26);
        }
        g2.dispose();
    }

    // ---------- image helpers ----------
    /** Shrinks an image by halves, then to the exact size: much smoother than one big jump. */
    private static BufferedImage smoothScale(BufferedImage src, int targetH) {
        int targetW = Math.max(1, src.getWidth() * targetH / src.getHeight());
        BufferedImage cur = src;
        int w = src.getWidth(), h = src.getHeight();
        while (w / 2 >= targetW && h / 2 >= targetH) {
            w /= 2; h /= 2;
            cur = resize(cur, w, h);
        }
        return resize(cur, targetW, targetH);
    }

    private static BufferedImage resize(BufferedImage in, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(in, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    // ---------- animation helpers ----------
    /** 0..1 progress of time t between a and b. */
    private static double progress(long t, int a, int b) {
        return Math.max(0, Math.min(1, (t - a) / (double) (b - a)));
    }
    /** Smooth start and stop. */
    private static double ease(double x) { return x * x * (3 - 2 * x); }
    private static double lerp(double a, double b, double p) { return a + (b - a) * p; }
    private static Color mix(Color a, Color b, double p) {
        return new Color(
            (int) lerp(a.getRed(),   b.getRed(),   p),
            (int) lerp(a.getGreen(), b.getGreen(), p),
            (int) lerp(a.getBlue(),  b.getBlue(),  p));
    }
}