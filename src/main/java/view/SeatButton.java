package view;

/**
 *
 * @author markjimuel
 */

import model.Seat;
import model.Student;
import view.ClassroomSidebar.Mode;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** One seat. Click = profile / seat someone. Press, drag and release on another seat = move or swap. */
public final class SeatButton extends JComponent {
    public static final int WIDTH = 78, HEIGHT = 96;

    private final Seat seat;
    private final int seatNo;
    private final Student who;                            // null = empty seat
    private final Icon avatar;
    private final Supplier<Mode> mode;                    // the view the classroom screen is showing right now

    /**
     * @param grid    the panel that holds all the seats (used to find the seat the mouse was released on)
     * @param onClick called when the seat is clicked
     * @param onDrop  called with the dragged student and the seat number they were dropped on
     */
    public SeatButton(Seat seat, Supplier<Mode> mode, Container grid,
                      Consumer<Seat> onClick, BiConsumer<Student, Integer> onDrop) {
        this.seat = seat;
        this.seatNo = seat.number();
        this.who = seat.student();
        this.mode = mode;
        this.avatar = new Avatar(who, 34);
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(who == null ? "Empty seat " + seatNo : who.fullName() + "  (drag to move or swap)");

        addMouseListener(new MouseAdapter() {
            @Override public void mouseReleased(MouseEvent e) {
                // where did the mouse go up? (the event still belongs to the seat we pressed on)
                Point p = SwingUtilities.convertPoint(SeatButton.this, e.getPoint(), grid);
                Component target = grid.getComponentAt(p);
                if (target == SeatButton.this || !(target instanceof SeatButton other)) {
                    if (contains(e.getPoint())) onClick.accept(seat);
                } else if (who != null) {
                    onDrop.accept(who, other.seatNo);     // empty seats can't be dragged
                }
            }
        });
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        ColorPalette.aa(g);
        int w = getWidth() - 1, h = getHeight() - 1;
        switch (mode.get()) {
            case SEAT_LAYOUT -> paintLayout(g, w, h);
            case EMPTY_SEATS -> paintEmptyView(g, w, h);
            case GROUPS -> paintStudent(g, w, h, true);
            default -> paintStudent(g, w, h, false);
        }
        g.dispose();
    }

    /** Students view (and Groups view when groups = true). */
    private void paintStudent(Graphics2D g, int w, int h, boolean groups) {
        boolean empty = who == null;
        Color fill = empty ? ColorPalette.PAPER : ColorPalette.SAND;
        if (groups && !empty && who.groupNo() != null)
            fill = GroupColors.of(who.groupNo());
        g.setColor(fill);
        g.fillRoundRect(0, 0, w, h, 12, 12);
        g.setColor(ColorPalette.TAUPE);
        g.setStroke(new BasicStroke(1.2f));
        g.drawRoundRect(0, 0, w, h, 12, 12);

        g.setColor(ColorPalette.NAVY);
        g.setFont(ColorPalette.font(Font.BOLD, 10));
        centered(g, String.valueOf(seatNo), w, 14);

        if (!empty) avatar.paintIcon(this, g, (w - 34) / 2, 20);
        else {
            g.setColor(ColorPalette.TAUPE);
            g.drawOval((w - 34) / 2, 20, 34, 34);
        }

        g.setColor(empty ? ColorPalette.TAUPE : ColorPalette.NAVY);
        if (empty) {
            g.setFont(ColorPalette.font(Font.BOLD, 9));
            centered(g, "EMPTY", w, 70);
        } else {
            // full name, one fixed size for every card, on at most two lines
            String full = (who.firstName() + " " + who.lastName()).trim().toUpperCase();
            int top = 66;
            g.setFont(ColorPalette.font(Font.BOLD, 8));
            FontMetrics nfm = g.getFontMetrics();
            java.util.List<String> lines = fitTwoLines(full, nfm, w - 8);
            int lineH = g.getFontMetrics().getHeight() - 1;
            for (int i = 0; i < lines.size(); i++) centered(g, lines.get(i), w, top + i * lineH);
        }

        if (groups && !empty) {
            g.setColor(ColorPalette.BLUE);
            g.setFont(ColorPalette.font(Font.BOLD, 8));
            centered(g, who.groupNo() == null ? "NO GROUP" : "GROUP " + who.groupNo(), w, 91);
        }
    }

    /** Seat Layout view: just the plan, big numbers, taken seats a little darker. */
    private void paintLayout(Graphics2D g, int w, int h) {
        g.setColor(who == null ? ColorPalette.PAPER : ColorPalette.SAND);
        g.fillRoundRect(0, 0, w, h, 12, 12);
        g.setColor(ColorPalette.TAUPE);
        g.setStroke(new BasicStroke(1.2f));
        g.drawRoundRect(0, 0, w, h, 12, 12);
        g.setColor(ColorPalette.NAVY);
        g.setFont(ColorPalette.font(Font.BOLD, 22));
        centered(g, String.valueOf(seatNo), w, h / 2 + 8);
    }

    /** Empty Seats view: free seats pop out, taken seats fade back. */
    private void paintEmptyView(Graphics2D g, int w, int h) {
        if (who != null) {
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.3f));
            paintStudent(g, w, h, false);
            g.setComposite(old);
            return;
        }
        g.setColor(Color.WHITE);
        g.fillRoundRect(0, 0, w, h, 12, 12);
        g.setColor(ColorPalette.BLUE);
        g.setStroke(new BasicStroke(2.5f));
        g.drawRoundRect(1, 1, w - 2, h - 2, 12, 12);
        g.setFont(ColorPalette.font(Font.BOLD, 22));
        centered(g, String.valueOf(seatNo), w, h / 2);
        g.setFont(ColorPalette.font(Font.BOLD, 9));
        centered(g, "EMPTY", w, h / 2 + 22);
    }

    /** Two lines max. Too long? Shorten the longest middle word to an initial until it fits; last resort is "…". */
    private static java.util.List<String> fitTwoLines(String name, FontMetrics fm, int width) {
        java.util.List<String> words = new java.util.ArrayList<>(java.util.Arrays.asList(name.split("\\s+")));
        while (true) {
            java.util.List<String> lines = wrap(String.join(" ", words), fm, width, 3);
            if (lines.size() <= 2 && !lines.get(lines.size() - 1).endsWith("…")) return lines;
            int pick = -1;                                    // longest word that is not the first or the last (surname)
            for (int i = 1; i < words.size() - 1; i++)
                if (words.get(i).length() > 2 && (pick < 0 || words.get(i).length() > words.get(pick).length())) pick = i;
            if (pick < 0) break;
            words.set(pick, words.get(pick).charAt(0) + ".");
        }
        return wrap(String.join(" ", words), fm, width, 2);
    }

    /** Word-wrap into at most maxLines lines; over-long words are broken, and the last line gets "…" if text is left over. */
    private static java.util.List<String> wrap(String text, FontMetrics fm, int width, int maxLines) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        StringBuilder cur = new StringBuilder();
        java.util.ArrayDeque<String> words = new java.util.ArrayDeque<>(java.util.Arrays.asList(text.split("\\s+")));
        while (!words.isEmpty()) {
            String word = words.poll();
            String tryLine = cur.length() == 0 ? word : cur + " " + word;
            if (fm.stringWidth(tryLine) <= width) { cur.setLength(0); cur.append(tryLine); continue; }
            if (cur.length() > 0) { lines.add(cur.toString()); cur.setLength(0); words.addFirst(word); }
            else {                                            // a single word wider than the card: break it
                int n = word.length();
                while (n > 1 && fm.stringWidth(word.substring(0, n)) > width) n--;
                lines.add(word.substring(0, n));
                if (n < word.length()) words.addFirst(word.substring(n));
            }
            if (lines.size() == maxLines) break;
        }
        if (lines.size() < maxLines && cur.length() > 0) lines.add(cur.toString());
        else if (lines.size() == maxLines && (cur.length() > 0 || !words.isEmpty())) {
            String last = lines.get(maxLines - 1);
            while (last.length() > 1 && fm.stringWidth(last + "…") > width) last = last.substring(0, last.length() - 1);
            lines.set(maxLines - 1, last + "…");
        }
        return lines;
    }

    private void centered(Graphics2D g, String text, int w, int baselineY) {
        g.drawString(text, (w - g.getFontMetrics().stringWidth(text)) / 2, baselineY);
    }

    /** Round picture: the student's photo if there is one, otherwise their initials. */
    public static final class Avatar implements Icon {
        private final java.awt.image.BufferedImage photo;
        private final String initials;
        private final int size;

        Avatar(Student s, int size) {
            this.size = size;
            java.awt.image.BufferedImage img = null;
            if (s != null && s.photo() != null) {
                try { img = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(s.photo())); } catch (java.io.IOException ignored) { }
                if (img != null) img = util.ImageUtil.scaleToHeight(img, size * 2);      // pre-shrunk, so small seats stay sharp
            }
            this.photo = img;
            String f = s == null || s.firstName().isBlank() ? "" : s.firstName().substring(0, 1);
            String l = s == null || s.lastName().isBlank() ? "" : s.lastName().substring(0, 1);
            this.initials = (f + l).toUpperCase();
        }

        @Override public int getIconWidth() { return size; }
        @Override public int getIconHeight() { return size; }
        @Override public void paintIcon(Component c, Graphics g0, int x, int y) {
            Graphics2D g = (Graphics2D) g0.create();
            ColorPalette.aa(g);
            // inset by 1px so the outline (centred on the edge) is not cut off at the icon's bounds
            Shape circle = new java.awt.geom.Ellipse2D.Float(x + 1, y + 1, size - 2, size - 2);
            if (photo != null) {
                g.setClip(circle);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(photo, x + 1, y + 1, size - 2, size - 2, null);
                g.setClip(null);
            } else {
                g.setColor(Color.WHITE);
                g.fill(circle);
                g.setColor(ColorPalette.NAVY);
                g.setFont(ColorPalette.font(Font.BOLD, size / 3));
                FontMetrics fm = g.getFontMetrics();
                g.drawString(initials, x + (size - fm.stringWidth(initials)) / 2, y + (size + fm.getAscent() - fm.getDescent()) / 2);
            }
            g.setColor(ColorPalette.NAVY);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(circle);
            g.dispose();
        }
    }
}
