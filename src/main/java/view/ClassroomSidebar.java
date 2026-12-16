package view;

/**
 *
 * @author _parall_el
 */

import util.ImageUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.EnumMap;
import java.util.Map;

public final class ClassroomSidebar extends JPanel {
    public static final int PANEL_WIDTH = 230;

    /** The four ways of looking at the seat grid (top group of the menu). */
    public enum Mode { STUDENTS, EMPTY_SEATS, SEAT_LAYOUT, GROUPS }

    /** What the classroom screen has to do when a button is pressed. */
    public interface Actions {
        void close();
        void showMode(Mode mode);
        void editLayout();
        void export();
        void addStudents();
        void sortAZ();
        void studentList();
        void createGroups();
        void resetGroups();
        void clear();
        void home();
    }

    private final Map<Mode, Item> modeItems = new EnumMap<>(Mode.class);

    public ClassroomSidebar(Actions a) {
        setBackground(ColorPalette.BLUE);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(8, 10, 16, 10));

        // ✕ close
        add(row(new CloseButton(a::close), FlowLayout.LEFT));
        add(gap(4));

        // logo + name
        JLabel logo = new JLabel(ImageUtil.icon("/images/logo.svg", 54));
        add(row(logo, FlowLayout.CENTER));
        add(row(ColorPalette.label("CLYA", Font.BOLD, 26, Color.WHITE), FlowLayout.CENTER));
        add(gap(10));
        add(divider());
        add(gap(8));

        // views
        add(row(ColorPalette.label("VIEW", Font.BOLD, 20, Color.WHITE), FlowLayout.CENTER));
        add(gap(6));
        addMode("Students", "students", Mode.STUDENTS, a);
        addMode("Empty Seats", "empty", Mode.EMPTY_SEATS, a);
        addMode("Seat Layout", "seat_layout", Mode.SEAT_LAYOUT, a);
        addMode("Groups", "groups", Mode.GROUPS, a);
        add(gap(8));
        add(divider());
        add(gap(10));

        // tools
        add(row(ColorPalette.label("TOOLS", Font.BOLD, 20, Color.WHITE), FlowLayout.CENTER));
        add(gap(6));
        add(new Item("Edit Layout", "edit_layout", a::editLayout));
        add(new Item("Export / Print", "export", a::export));
        add(new Item("Add Students", "add_students", a::addStudents));
        add(new Item("Sort A-Z", "sort", a::sortAZ));
        add(new Item("Student List", "student_list", a::studentList));
        add(new Item("Create Groups", "create_groups", a::createGroups));
        add(new Item("Reset Groups", "reset", a::resetGroups));
        add(new Item("Clear", "clear", a::clear));

        add(Box.createVerticalGlue());
        add(divider());
        add(gap(6));
        add(new Item("Return Home", "home", a::home));
    }

    /** Highlights the current view in the top group. */
    public void select(Mode mode) {
        modeItems.forEach((m, item) -> item.setSelected(m == mode));
    }

    private void addMode(String text, String icon, Mode mode, Actions a) {
        Item item = new Item(text, icon, () -> { select(mode); a.showMode(mode); });
        modeItems.put(mode, item);
        add(item);
    }

    // ---------- small layout helpers ----------
    private static JComponent row(JComponent c, int align) {
        JPanel p = new JPanel(new FlowLayout(align, 0, 0));
        p.setOpaque(false);
        p.add(c);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        return p;
    }

    private static JComponent gap(int h) {
        JComponent g = (JComponent) Box.createVerticalStrut(h);
        g.setAlignmentX(Component.LEFT_ALIGNMENT);
        return g;
    }

    private static JComponent divider() {
        JComponent d = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(new Color(255, 255, 255, 70));
                g.fillRect(0, 0, getWidth(), 1);
            }
        };
        d.setPreferredSize(new Dimension(1, 1));
        d.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        d.setAlignmentX(Component.LEFT_ALIGNMENT);
        return d;
    }

    // ---------- pieces ----------

    /** One menu line. Lights up under the mouse; the chosen view stays highlighted. */
    private static final class Item extends JComponent {
        private static final int ICON_SIZE = 24;
        private final String text;
        private final Icon icon;
        private boolean hover, selected;

        Item(String text, String iconName, Runnable onClick) {
            this.text = text;
            this.icon = iconName == null ? null
                    : ImageUtil.icon("/images/sidebar/" + iconName + ".svg", ICON_SIZE);
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setPreferredSize(new Dimension(PANEL_WIDTH - 20, 34));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
            });
        }

        void setSelected(boolean on) { selected = on; repaint(); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            ColorPalette.aa(g);
            if (selected || hover) {
                g.setColor(new Color(255, 255, 255, selected ? 45 : 25));
                g.fillRoundRect(0, 2, getWidth(), getHeight() - 4, 10, 10);
            }
            g.setColor(Color.WHITE);
            g.setFont(ColorPalette.font(selected ? Font.BOLD : Font.PLAIN, 14));
            FontMetrics fm = g.getFontMetrics();
            int textX = 16;
            if (icon != null) {
                icon.paintIcon(this, g, 12, (getHeight() - icon.getIconHeight()) / 2);
                textX = 12 + ICON_SIZE + 10;
            }
            g.drawString(text, textX, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            g.dispose();
        }
    }

    /** A white ✕. */
    private static final class CloseButton extends JComponent {
        CloseButton(Runnable onClick) {
            setPreferredSize(new Dimension(40, 40));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("Close menu");
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
            });
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            ColorPalette.aa(g);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(11, 11, 29, 29);
            g.drawLine(29, 11, 11, 29);
            g.dispose();
        }
    }
}
