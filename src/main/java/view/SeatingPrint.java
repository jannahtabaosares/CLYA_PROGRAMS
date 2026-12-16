package view;

/**
 *
 * @author markjimuel
 */

import util.ClyaFile;
import util.ScheduleUtil;
import view.ClassroomSidebar.Mode;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws the seating layout the way it looks on the classroom screen (same seats, aisle, colours and view),
 * on a clean white page. The same drawing is used for the printer, the PDF and the PNG picture.
 */
public final class SeatingPrint {
    private SeatingPrint() {}

    // same sizes as the classroom screen
    private static final int SEAT_W = 78, SEAT_H = 96, GAP = 12, AISLE = 40, MARGIN = 28;

    /** A drawing of one classroom in one view. Build it once, then print / save it. */
    public static final class Chart {
        private final ClyaFile.Snapshot snap;
        private final String teacher;
        private final Mode mode;
        private final Map<Integer, ClyaFile.Entry> bySeat = new HashMap<>();
        private final Map<ClyaFile.Entry, BufferedImage> photos = new HashMap<>();
        private final List<ClyaFile.Entry> unseated = new ArrayList<>();
        private final int groupCount;
        private final int gridW;
        private final int aisleAfter;
        private final int width, height;

        public Chart(ClyaFile.Snapshot snap, String teacher, Mode mode) {
            this.snap = snap;
            this.teacher = teacher == null ? "" : teacher;
            this.mode = mode == null ? Mode.STUDENTS : mode;

            java.util.Set<Integer> groups = new java.util.HashSet<>();
            for (ClyaFile.Entry e : snap.students()) {
                if (e.seat() != null) bySeat.put(e.seat(), e); else unseated.add(e);
                if (e.group() != null) groups.add(e.group());
                if (e.photo() != null) {
                    try {
                        BufferedImage img = ImageIO.read(new ByteArrayInputStream(e.photo()));
                        if (img != null) photos.put(e, util.ImageUtil.scaleToHeight(img, 136));      // shrink once, smoothly
                    } catch (IOException ignored) { }
                }
            }
            groupCount = groups.size();

            aisleAfter = snap.cols() / 2;
            gridW = colX(snap.cols() - 1) + SEAT_W;

            // measure: draw once on a throw-away image to find how tall the page content is
            BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = scratch.createGraphics();
            ColorPalette.aa(g);
            int w = Math.max(gridW + 2 * MARGIN, 560);
            g.setFont(ColorPalette.font(Font.BOLD, 22));
            w = Math.max(w, g.getFontMetrics().stringWidth(title()) + 2 * MARGIN);
            this.width = w;
            this.height = draw(g) + MARGIN;
            g.dispose();
        }

        public int width() { return width; }
        public int height() { return height; }
        public boolean landscape() { return width >= height; }

        private int colX(int col) {      // left edge of a seat column, relative to the grid's left edge
            int x = col * (SEAT_W + GAP);
            if (aisleAfter > 0 && col >= aisleAfter) x += AISLE - GAP / 2;     // the walkway down the middle
            return x;
        }

        private String title() {
            String sec = snap.section().isBlank() ? "" : "  —  " + snap.section();
            return (snap.subject() + sec).toUpperCase();
        }

        /** Draws everything at (0,0)..(width,height) and returns the y where the content ended. */
        public int draw(Graphics2D g) {
            ColorPalette.aa(g);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            int cx = width / 2;
            int x0 = (width - gridW) / 2;
            int y = MARGIN;

            // ----- title and class details -----
            g.setColor(ColorPalette.NAVY);
            g.setFont(ColorPalette.font(Font.BOLD, 22));
            y += g.getFontMetrics().getAscent();
            centered(g, title(), cx, y);

            List<String> parts = new ArrayList<>();
            if (!snap.roomNo().isBlank()) parts.add("Room " + snap.roomNo());
            if (!snap.schedule().isBlank()) parts.add(ScheduleUtil.display(snap.schedule()));
            if (!snap.schoolYear().isBlank()) parts.add("S.Y. " + snap.schoolYear());
            if (!teacher.isBlank()) parts.add("Teacher: " + teacher);
            if (!parts.isEmpty()) {
                g.setColor(ColorPalette.BLUE);
                g.setFont(ColorPalette.font(Font.PLAIN, 12));
                y += 20;
                centered(g, String.join("  ·  ", parts), cx, y);
            }
            y += 16;

            // ----- FRONT bar and the teacher's desk -----
            g.setColor(ColorPalette.BLUE);
            g.fillRoundRect(x0, y, gridW, 30, 10, 10);
            g.setColor(Color.WHITE);
            g.setFont(ColorPalette.font(Font.BOLD, 14));
            centered(g, "FRONT", cx, y + 20);
            y += 30 + 10;

            g.setColor(ColorPalette.SAND);
            g.fillRoundRect(cx - 55, y, 110, 56, 12, 12);
            g.setColor(ColorPalette.TAUPE);
            g.drawRoundRect(cx - 55, y, 110, 56, 12, 12);
            if (!teacher.isBlank()) {
                g.setColor(ColorPalette.NAVY);
                g.setFont(ColorPalette.font(Font.BOLD, 10));
                FontMetrics dfm = g.getFontMetrics();
                String name = teacher.toUpperCase();
                if (dfm.stringWidth(name) <= 100) {
                    fitCentered(g, name, Font.BOLD, 10, 6, 100, cx, y + 32);
                } else {                                         // long name: break it into two lines at a space
                    int cut = name.length() / 2;
                    for (int d = 0; d < name.length(); d++) {    // the space closest to the middle
                        int a = cut - d, b = cut + d;
                        if (a > 0 && name.charAt(a) == ' ') { cut = a; break; }
                        if (b < name.length() && name.charAt(b) == ' ') { cut = b; break; }
                    }
                    fitCentered(g, name.substring(0, cut).strip(), Font.BOLD, 10, 6, 100, cx, y + 26);
                    fitCentered(g, name.substring(cut).strip(), Font.BOLD, 10, 6, 100, cx, y + 40);
                }
            }
            y += 56 + 10;

            // ----- the screen's info line for this view -----
            int seats = snap.capacity(), seated = bySeat.size();
            String info = switch (mode) {
                case EMPTY_SEATS -> (seats - seated) + " of " + seats + " seats are empty";
                case GROUPS -> groupCount == 0 ? "No groups yet" : groupCount + " groups · colour = group";
                default -> seated + " of " + snap.students().size() + " students seated · " + seats + " seats";
            };
            g.setColor(ColorPalette.BLUE);
            g.setFont(ColorPalette.font(Font.PLAIN, 12));
            y += 12;
            centered(g, info, cx, y);
            y += 12;

            // ----- the seats -----
            for (int r = 0; r < snap.rows(); r++) {
                for (int c = 0; c < snap.cols(); c++) {
                    int seatNo = r * snap.cols() + c + 1;
                    Graphics2D sg = (Graphics2D) g.create(x0 + colX(c), y + r * (SEAT_H + GAP) + GAP / 2, SEAT_W + 1, SEAT_H + 1);
                    seat(sg, seatNo, bySeat.get(seatNo));
                    sg.dispose();
                }
            }
            y += snap.rows() * (SEAT_H + GAP) + 6;

            // ----- groups legend -----
            if (mode == Mode.GROUPS && groupCount > 0) {
                g.setFont(ColorPalette.font(Font.PLAIN, 11));
                FontMetrics fm = g.getFontMetrics();
                java.util.TreeSet<Integer> ids = new java.util.TreeSet<>();
                for (ClyaFile.Entry e : snap.students()) if (e.group() != null) ids.add(e.group());
                int x = x0;
                y += 6;
                for (int id : ids) {
                    String t = "Group " + id;
                    int w = 16 + fm.stringWidth(t) + 18;
                    if (x + w > x0 + gridW && x > x0) { x = x0; y += 20; }
                    g.setColor(GroupColors.of(id));
                    g.fillRoundRect(x, y, 12, 12, 4, 4);
                    g.setColor(ColorPalette.TAUPE);
                    g.drawRoundRect(x, y, 12, 12, 4, 4);
                    g.setColor(ColorPalette.NAVY);
                    g.drawString(t, x + 16, y + 11);
                    x += w;
                }
                y += 24;
            }

            // ----- students without a seat -----
            if (!unseated.isEmpty()) {
                g.setFont(ColorPalette.font(Font.PLAIN, 11));
                FontMetrics fm = g.getFontMetrics();
                List<String> names = new ArrayList<>();
                for (ClyaFile.Entry e : unseated) names.add((e.first() + " " + e.last()).trim());
                List<String> lines = wrap("Not seated (" + names.size() + "): ", names, fm, gridW);
                y += 6;
                g.setColor(ColorPalette.NAVY);
                int shown = 0;
                for (String line : lines) {
                    if (shown == 6) { g.drawString("…", x0, y + 11); y += 15; break; }
                    g.drawString(line, x0, y + 11);
                    y += 15;
                    shown++;
                }
            }

            // ----- footer -----
            g.setColor(ColorPalette.TAUPE.darker());
            g.setFont(ColorPalette.font(Font.PLAIN, 9));
            y += 10;
            centered(g, "Printed from CLYA · " + LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)), cx, y);
            return y;
        }

        // ---------- one seat (same look as the screen, but with the full name for paper) ----------
        private void seat(Graphics2D g, int seatNo, ClyaFile.Entry who) {
            int w = SEAT_W - 1, h = SEAT_H - 1;
            switch (mode) {
                case SEAT_LAYOUT -> {
                    g.setColor(who == null ? ColorPalette.PAPER : ColorPalette.SAND);
                    g.fillRoundRect(0, 0, w, h, 12, 12);
                    g.setColor(ColorPalette.TAUPE);
                    g.setStroke(new BasicStroke(1.2f));
                    g.drawRoundRect(0, 0, w, h, 12, 12);
                    g.setColor(ColorPalette.NAVY);
                    g.setFont(ColorPalette.font(Font.BOLD, 22));
                    centered(g, String.valueOf(seatNo), w / 2, h / 2 + 8);
                }
                case EMPTY_SEATS -> {
                    if (who != null) {
                        Composite old = g.getComposite();
                        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.3f));
                        student(g, seatNo, who, w, h, false);
                        g.setComposite(old);
                    } else {
                        g.setColor(Color.WHITE);
                        g.fillRoundRect(0, 0, w, h, 12, 12);
                        g.setColor(ColorPalette.BLUE);
                        g.setStroke(new BasicStroke(2.5f));
                        g.drawRoundRect(1, 1, w - 2, h - 2, 12, 12);
                        g.setFont(ColorPalette.font(Font.BOLD, 22));
                        centered(g, String.valueOf(seatNo), w / 2, h / 2);
                        g.setFont(ColorPalette.font(Font.BOLD, 9));
                        centered(g, "EMPTY", w / 2, h / 2 + 22);
                    }
                }
                case GROUPS -> student(g, seatNo, who, w, h, true);
                default -> student(g, seatNo, who, w, h, false);
            }
        }

        private void student(Graphics2D g, int seatNo, ClyaFile.Entry who, int w, int h, boolean groups) {
            boolean empty = who == null;
            Color fill = empty ? ColorPalette.PAPER : ColorPalette.SAND;
            if (groups && !empty && who.group() != null) fill = GroupColors.of(who.group());
            g.setColor(fill);
            g.fillRoundRect(0, 0, w, h, 12, 12);
            g.setColor(ColorPalette.TAUPE);
            g.setStroke(new BasicStroke(1.2f));
            g.drawRoundRect(0, 0, w, h, 12, 12);

            g.setColor(ColorPalette.NAVY);
            g.setFont(ColorPalette.font(Font.BOLD, 10));
            centered(g, String.valueOf(seatNo), w / 2, 14);

            int ax = (w - 34) / 2;
            if (empty) {
                g.setColor(ColorPalette.TAUPE);
                g.drawOval(ax, 20, 34, 34);
                g.setFont(ColorPalette.font(Font.BOLD, 9));
                centered(g, "EMPTY", w / 2, 72);
                return;
            }
            avatar(g, who, ax, 20, 34);

            g.setColor(ColorPalette.NAVY);
            String first = who.first().toUpperCase(), last = who.last().toUpperCase();
            if (last.isBlank()) {
                fitCentered(g, first, Font.BOLD, 9, 6, w - 8, w / 2, 72);
            } else {
                fitCentered(g, first, Font.BOLD, 9, 6, w - 8, w / 2, 68);
                fitCentered(g, last, Font.BOLD, 9, 6, w - 8, w / 2, 79);
            }
            if (groups) {
                g.setColor(ColorPalette.BLUE);
                g.setFont(ColorPalette.font(Font.BOLD, 8));
                centered(g, who.group() == null ? "NO GROUP" : "GROUP " + who.group(), w / 2, 90);
            }
        }

        private void avatar(Graphics2D g, ClyaFile.Entry who, int x, int y, int size) {
            Shape circle = new Ellipse2D.Float(x, y, size, size);
            BufferedImage photo = photos.get(who);
            if (photo != null) {
                Shape oldClip = g.getClip();
                g.clip(circle);
                g.drawImage(photo, x, y, size, size, null);
                g.setClip(oldClip);
            } else {
                g.setColor(Color.WHITE);
                g.fill(circle);
                String initials = ((who.first().isBlank() ? "" : who.first().substring(0, 1))
                        + (who.last().isBlank() ? "" : who.last().substring(0, 1))).toUpperCase();
                g.setColor(ColorPalette.NAVY);
                g.setFont(ColorPalette.font(Font.BOLD, size / 3));
                FontMetrics fm = g.getFontMetrics();
                g.drawString(initials, x + (size - fm.stringWidth(initials)) / 2, y + (size + fm.getAscent() - fm.getDescent()) / 2);
            }
            g.setColor(ColorPalette.NAVY);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(circle);
        }

        // ---------- drawing helpers ----------
        private static void centered(Graphics2D g, String text, int centerX, int baselineY) {
            g.drawString(text, centerX - g.getFontMetrics().stringWidth(text) / 2, baselineY);
        }

        /** Draws text centred, shrinking the font (down to minSize) and then cutting with … until it fits. */
        private static void fitCentered(Graphics2D g, String text, int style, int size, int minSize, int maxW, int centerX, int baselineY) {
            int s = size;
            g.setFont(ColorPalette.font(style, s));
            while (g.getFontMetrics().stringWidth(text) > maxW && s > minSize) g.setFont(ColorPalette.font(style, --s));
            FontMetrics fm = g.getFontMetrics();
            while (fm.stringWidth(text) > maxW && text.length() > 2) text = text.substring(0, text.length() - 2) + "…";
            centered(g, text, centerX, baselineY);
        }

        private static List<String> wrap(String lead, List<String> items, FontMetrics fm, int maxW) {
            List<String> lines = new ArrayList<>();
            StringBuilder cur = new StringBuilder(lead);
            boolean fresh = true;
            for (int i = 0; i < items.size(); i++) {
                String piece = items.get(i) + (i < items.size() - 1 ? ", " : "");
                if (!fresh && fm.stringWidth(cur + piece) > maxW) {
                    lines.add(cur.toString().stripTrailing());
                    cur = new StringBuilder();
                }
                cur.append(piece);
                fresh = false;
            }
            lines.add(cur.toString().stripTrailing());
            return lines;
        }

        /** The whole drawing as a picture. scale 2 = twice the on-screen size. */
        public BufferedImage toImage(double scale) {
            int w = (int) Math.ceil(width * scale), h = (int) Math.ceil(height * scale);
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, w, h);
            g.scale(scale, scale);
            draw(g);
            g.dispose();
            return img;
        }
    }

    // ---------- picture ----------
    public static void savePng(Chart chart, Path file) throws IOException {
        if (!ImageIO.write(chart.toImage(2.5), "png", file.toFile())) throw new IOException("This computer cannot write PNG pictures.");
    }

    // ---------- PDF ----------
    /** Saves the layout as a one-page A4 PDF (landscape or portrait, whichever fits the layout better). */
    public static void savePdf(Chart chart, Path file, String title) throws IOException {
        double pageW = 595.28, pageH = 841.89, margin = 28;
        if (chart.landscape()) { double t = pageW; pageW = pageH; pageH = t; }
        double availW = pageW - 2 * margin, availH = pageH - 2 * margin;
        double fit = Math.min(availW / chart.width(), availH / chart.height());       // points per drawing unit
        fit = Math.min(fit, 2.0);                                                      // don't blow small classes up too far
        double placedW = chart.width() * fit, placedH = chart.height() * fit;
        double scale = fit * 250.0 / 72.0;                                             // draw at ~250 dpi so print is sharp
        BufferedImage img = chart.toImage(scale);
        double x = (pageW - placedW) / 2, y = pageH - margin - placedH;               // top of the page, centred
        util.PdfWriter.writeImagePage(file, img, pageW, pageH, x, y, placedW, placedH, title);
    }

    // ---------- printer ----------
    /** Opens the system print window. (On Windows/macOS the printer list includes "Save as PDF".) Returns false if cancelled. */
    public static boolean print(Component parent, Chart chart, String jobName) {
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName(jobName);

        PageFormat pf = job.defaultPage();
        Paper paper = pf.getPaper();
        double m = 28;                                                  // 28 pt = about 1 cm margin
        paper.setImageableArea(m, m, paper.getWidth() - 2 * m, paper.getHeight() - 2 * m);
        pf.setPaper(paper);
        pf.setOrientation(chart.landscape() ? PageFormat.LANDSCAPE : PageFormat.PORTRAIT);

        job.setPrintable((Graphics g0, PageFormat fmt, int page) -> {
            if (page > 0) return Printable.NO_SUCH_PAGE;
            Graphics2D g = (Graphics2D) g0.create();
            g.translate(fmt.getImageableX(), fmt.getImageableY());
            double s = Math.min(fmt.getImageableWidth() / chart.width(), fmt.getImageableHeight() / chart.height());
            s = Math.min(s, 2.0);
            g.translate((fmt.getImageableWidth() - chart.width() * s) / 2, 0);
            g.scale(s, s);
            chart.draw(g);
            g.dispose();
            return Printable.PAGE_EXISTS;
        }, pf);

        if (!job.printDialog()) return false;
        Thread t = new Thread(() -> {
            try {
                job.print();
            } catch (PrinterException ex) {
                SwingUtilities.invokeLater(() -> Dialogs.error(parent, "Print",
                        "Could not print:\n" + ex.getMessage()));
            }
        }, "CLYA-print");
        t.setDaemon(true);
        t.start();
        return true;
    }
}
