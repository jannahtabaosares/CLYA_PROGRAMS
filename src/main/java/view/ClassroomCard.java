package view;

/**
 *
 * @author markjimuel
 */

import model.Classroom;
import util.ImageUtil;
import util.ScheduleUtil;
import util.Session;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A card with a soft shadow on the dashboard. Two kinds:
 *  - the blue card of one classroom (subject, room, teacher, schedule, section and a menu button)
 *  - the plain white card used for "Create classroom" (the dashboard fills it)
 */
public final class ClassroomCard extends JPanel {

    public static final int WIDTH = 300, HEIGHT = 230;     // card size, including its shadow
    private static final int RADIUS = 20;                  // card corner roundness
    private static final int SHADOW = 5;                   // drop-shadow thickness
    // colors of the classroom card
    private static final Color TOP_BLUE = new Color(0x6F86B8);
    private static final Color BOTTOM_BLUE = new Color(0x2F4B85);
    private static final Color EDGE = new Color(0x8FA5D6);
    private static final Color TITLE = new Color(0xEEF2FF);    // big text on the card
    private static final Color TEXT = new Color(0xAFC1EC);     // smaller text on the card

    private final boolean blue;

    /** The plain white card (empty: the caller adds what it needs). */
    public ClassroomCard() {
        this(false);
    }

    /**
     * The blue card of one classroom.
     * @param onOpen called when the card is clicked (not for archived classrooms)
     * @param popup  gives the Edit / Archive / Delete menu shown by the round menu button
     */
    public ClassroomCard(Classroom c, Consumer<Classroom> onOpen, Function<Classroom, JPopupMenu> popup) {
        this(true);

        // top row: subject on the left, room on the right
        JLabel subject = ColorPalette.label(c.subject().toUpperCase(), Font.BOLD, 24, TITLE);
        String roomNo = c.roomNo() == null ? "" : c.roomNo().trim();
        JLabel room = ColorPalette.label(roomNo.isEmpty() ? " " : "ROOM " + roomNo.toUpperCase(), Font.PLAIN, 12, TEXT);
        room.setVerticalAlignment(SwingConstants.TOP);
        room.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        JPanel north = new JPanel(new BorderLayout(8, 0));
        north.setOpaque(false);
        north.add(subject, BorderLayout.CENTER);
        north.add(room, BorderLayout.EAST);

        // middle: teacher and schedule, with lines between
        JPanel middle = new JPanel();
        middle.setOpaque(false);
        middle.setLayout(new BoxLayout(middle, BoxLayout.Y_AXIS));
        middle.add(infoBlock("Teacher", c.teacherOr(Session.teacher())));
        middle.add(divider());
        java.util.List<String> times = ScheduleUtil.lines(c.schedule());
        String shown = times.size() <= 2 ? String.join("<br>", times) : times.get(0) + "<br>+" + (times.size() - 1) + " more (hover to see)";
        JComponent sched = infoBlock("Schedule", times.isEmpty() ? "Not set" : "<html>" + shown + "</html>");
        middle.add(sched);
        middle.add(divider());

        // bottom row: section on the left, round menu button on the right
        MenuIcon menu = new MenuIcon();
        menu.setToolTipText("Edit, archive or delete");
        menu.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { popup.apply(c).show(menu, 0, menu.getHeight()); }
        });
        JPanel menuWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        menuWrap.setOpaque(false);
        menuWrap.add(menu);
        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.add(infoBlock("Section", c.classSection()), BorderLayout.WEST);
        south.add(menuWrap, BorderLayout.EAST);

        JPanel content = new JPanel(new BorderLayout(0, 4));
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 14));
        content.add(north, BorderLayout.NORTH);
        content.add(middle, BorderLayout.CENTER);
        content.add(south, BorderLayout.SOUTH);
        add(content, BorderLayout.CENTER);

        if (times.size() > 2) ((JComponent) sched.getComponent(1)).setToolTipText("<html>" + String.join("<br>", times) + "</html>");

        if (c.archived()) {
            setToolTipText("Restore this classroom to open it");
        } else {
            MouseAdapter open = new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { onOpen.accept(c); }
            };
            addMouseListener(open);
            content.addMouseListener(open);
            north.addMouseListener(open);
            middle.addMouseListener(open);
            south.addMouseListener(open);
            sched.addMouseListener(open);
            for (Component part : sched.getComponents()) part.addMouseListener(open);
        }
    }

    private ClassroomCard(boolean blue) {
        this.blue = blue;
        setOpaque(false);
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(0, 0, SHADOW, SHADOW));   // keep content off the shadow
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    /** A bold title with a smaller line of text underneath (Teacher / Schedule / Section). */
    private static JComponent infoBlock(String title, String value) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel t = ColorPalette.label(title, Font.BOLD, 14, TITLE);
        JLabel v = ColorPalette.label(value == null || value.isBlank() ? "Not set" : value, Font.PLAIN, 11, TEXT);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        v.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(t);
        p.add(v);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    /** A thin light line that stops short of the right edge. */
    private static JComponent divider() {
        JPanel line = new JPanel();
        line.setBackground(new Color(0xE3EAFB));
        line.setPreferredSize(new Dimension(10, 1));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 60));
        wrap.add(line, BorderLayout.CENTER);
        wrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 11));
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        return wrap;
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        smooth(g2);
        int w = getWidth() - SHADOW, h = getHeight() - SHADOW;

        for (int i = SHADOW; i >= 1; i--) {                                 // soft shadow
            g2.setColor(new Color(17, 34, 80, 16));
            g2.fillRoundRect(i, i, w, h, RADIUS + 2, RADIUS + 2);
        }
        RoundRectangle2D shape = new RoundRectangle2D.Float(0, 0, w, h, RADIUS, RADIUS);
        if (blue) {
            g2.setPaint(new GradientPaint(0, 0, TOP_BLUE, 0, h, BOTTOM_BLUE));   // light at the top, dark at the bottom
            g2.fill(shape);
            g2.setPaint(EDGE);
            g2.setStroke(new BasicStroke(3f));
            g2.draw(new RoundRectangle2D.Float(1.5f, 1.5f, w - 3, h - 3, RADIUS, RADIUS));
        } else {
            g2.setColor(Color.WHITE);
            g2.fill(shape);
            g2.setColor(new Color(0xE2DED2));
            g2.draw(shape);
        }
        g2.dispose();
    }

    /** Turns on smooth edges, strokes and text (shared with the other custom-drawn pieces of the dashboard). */
    static void smooth(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    /** Light circle with three lines: the menu button on a classroom card. */
    private static final class MenuIcon extends JComponent {
        private static final Icon MENU = ImageUtil.icon("/images/menu.svg", 30); 
        
        MenuIcon() {
            setPreferredSize(new Dimension(36, 36));
            setMaximumSize(new Dimension(36, 36));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            smooth(g2);
            g2.setColor(TITLE);
            g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
            if (MENU != null) {
                MENU.paintIcon(this, g2, (getWidth() - MENU.getIconWidth()) / 2, (getHeight() - MENU.getIconHeight()) / 2);
            } else {                                                                // no image file: draw three lines instead
                g2.setColor(new Color(0x112250));
                int w = 16, x = (getWidth() - w) / 2, y = getHeight() / 2 - 6;
                for (int i = 0; i < 3; i++) g2.fillRoundRect(x, y + i * 6, w, 2, 2, 2);
            }
            g2.dispose();
        }
    }
}
