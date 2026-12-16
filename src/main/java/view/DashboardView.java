package view;

/**
 *
 * @author markjimuel
 */

import controller.ClassroomController;
import model.Classroom;
import util.Session;
import util.ImageUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.sql.SQLException;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** "My Classroom" dashboard: create / edit / archive / delete classrooms, and open one. */
public final class DashboardView extends JPanel {  

    private static final int GAP = 20;                     // space between cards

    private final ClassroomController controller = new ClassroomController();
    private final Consumer<Classroom> onOpen;
    private boolean archiveView = false;

    private final JLabel heading = ColorPalette.label("My Classroom", Font.BOLD, 18, ColorPalette.NAVY);
    private final Segmented toggle = new Segmented(i -> { archiveView = (i == 1); refresh(); });
        private final GridLayout gridLayout = new GridLayout(0, 4, GAP, GAP);
    private final JPanel grid = new JPanel(gridLayout);
    private final JPanel gridHolder = new JPanel(new BorderLayout());      // lets the cards stretch to the full width
    private final Page page = new Page();

    public DashboardView(Consumer<Classroom> onOpen) {
        this.onOpen = onOpen;
        setLayout(new BorderLayout());
        setBackground(ColorPalette.PAPER);

        // ---------- navy header: icon on the left, CLYA in the middle ----------
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(ColorPalette.NAVY);
        header.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
        JLabel icon = new JLabel(ImageUtil.icon("/images/logo.svg", 26));
        JLabel title = ColorPalette.label("CLYA", Font.BOLD, 18, Color.WHITE);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        title.setToolTipText("Signed in as " + Session.teacher());
        JLabel balance = new JLabel();                      // keeps CLYA truly centred
        balance.setPreferredSize(icon.getPreferredSize());
        header.add(icon, BorderLayout.WEST);
        header.add(title, BorderLayout.CENTER);
        header.add(balance, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // ---------- title row ----------
        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);
        titleRow.add(heading, BorderLayout.WEST);
        JButton scheduleBtn = new ColorPalette.Btn("SCHEDULE", true);
        scheduleBtn.setPreferredSize(new Dimension(scheduleBtn.getPreferredSize().width + 16, 34));   // same height as the toggle
        scheduleBtn.addActionListener(e -> showSchedule());
        JButton importBtn = new ColorPalette.Btn("IMPORT", false);
        importBtn.setPreferredSize(new Dimension(importBtn.getPreferredSize().width + 16, 34));
        importBtn.setToolTipText("Add a classroom from a CLYA file (.clya) exported on another device");
        importBtn.addActionListener(e -> {
            if (ExportImportDialog.importClassroom(this)) { archiveView = false; refresh(); }
        });
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        tools.setOpaque(false);
        tools.add(importBtn);
        tools.add(scheduleBtn);          
        tools.add(toggle);
        titleRow.add(tools, BorderLayout.EAST);

        // ---------- card area ----------
        grid.setOpaque(false);
        gridHolder.setOpaque(false);
        gridHolder.add(grid, BorderLayout.CENTER);

        JScrollPane scroll = new JScrollPane(page);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(24);

        JPanel body = new JPanel(new BorderLayout(0, 18));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(24, 32, 24, 32));
        body.add(titleRow, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);

        // as many columns as fit
        page.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                int cols = Math.max(1, (page.getWidth() + GAP) / (ClassroomCard.WIDTH + GAP));
                if (cols != gridLayout.getColumns()) {
                    gridLayout.setColumns(cols);
                    grid.revalidate();
                    gridHolder.revalidate();
                }
            }
        });
    }

    // ---------- loading data ----------
    public void refresh() {
        try {
            int active = controller.count(false), archived = controller.count(true);
            List<Classroom> rooms = controller.list(archiveView);

            heading.setText(archiveView ? "Classroom Archive" : "My Classroom");
            toggle.set("Active (" + active + ")", "Archive (" + archived + ")", archiveView ? 1 : 0);

            grid.removeAll();
            if (!archiveView) grid.add(createCard());
                for (Classroom c : rooms) grid.add(new ClassroomCard(c, onOpen, this::popup));

            page.removeAll();
            page.add(archiveView && rooms.isEmpty() ? new EmptyArchive() : gridHolder, BorderLayout.NORTH);
        } catch (SQLException e) {
            error(e);
        }
        page.revalidate();
        page.repaint();
    }

    // ---------- cards ----------
    private JComponent createCard() {
        ClassroomCard card = new ClassroomCard();

        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        PlusIcon plus = new PlusIcon();
        plus.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel t = ColorPalette.label("CREATE CLASSROOM", Font.BOLD, 11, ColorPalette.NAVY);
        t.setAlignmentX(Component.CENTER_ALIGNMENT);
        col.add(plus);
        col.add(Box.createVerticalStrut(10));
        col.add(t);

        JPanel in = new JPanel(new GridBagLayout());
        in.setOpaque(false);
        in.add(col);
        card.add(in, BorderLayout.CENTER);

        MouseAdapter click = new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { createClassroom(); }
        };
        card.addMouseListener(click);
        in.addMouseListener(click);
        col.addMouseListener(click);
        plus.addMouseListener(click);
        t.addMouseListener(click);
        return card;
    }

    // ---------- actions ----------
    private JPopupMenu popup(Classroom c) {
        JPopupMenu m = new RoundedPopup();
        m.add(menuItem("Edit", "/images/edit.svg", () -> editClassroom(c)));
        m.add(menuItem(c.archived() ? "Restore" : "Archive", c.archived() ? "/images/unarchive.svg" : "/images/archive.svg",
                () -> run(() -> controller.setArchived(c.id(), !c.archived()))));
        m.add(softLine());
        m.add(menuItem("Delete", "/images/delete.svg", () -> {
            if (RoundedDialog.confirmDelete(SwingUtilities.getWindowAncestor(this), c.subject(), c.classSection()))
                run(() -> controller.delete(c.id()));
        }));
        return m;
    }

    /** Faint line that sets Delete apart from the other actions. */
    private static JComponent softLine() {
        JComponent line = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(new Color(17, 34, 80, 35));
                g.fillRect(10, getHeight() / 2, getWidth() - 20, 1);
            }
        };
        line.setPreferredSize(new Dimension(10, 11));
        return line;
    }

    /** One row of the card menu: icon, bold text, light highlight when the mouse is over it. */
    private static JMenuItem menuItem(String text, String iconPath, Runnable action) {
        JMenuItem item = new JMenuItem(text, ImageUtil.icon(iconPath, 22));    // no icon is shown if the file is missing
        item.setUI(new javax.swing.plaf.basic.BasicMenuItemUI() {
            @Override protected void installDefaults() {
                super.installDefaults();
                selectionBackground = new Color(0xEEF2FF);
                selectionForeground = ColorPalette.NAVY;
            }
        });
        item.setFont(ColorPalette.font(Font.BOLD, 16));
        item.setOpaque(false);                                                // let the white menu show through
        item.setForeground(ColorPalette.BLUE);
        item.setIconTextGap(12);
        item.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 24));
        item.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        item.addActionListener(e -> action.run());
        return item;
    }
    
    private void showSchedule() {
        try {
            ScheduleDialog.show(SwingUtilities.getWindowAncestor(this), controller.list(false));
        } catch (SQLException e) {
            error(e);
        }
    }

    private void createClassroom() {
        Classroom r = ClassroomDialog.show(SwingUtilities.getWindowAncestor(this), null);
        if (r != null) run(() -> controller.create(r));
    }

    private void editClassroom(Classroom c) {
        Classroom r = ClassroomDialog.show(SwingUtilities.getWindowAncestor(this), c);
        if (r != null) run(() -> controller.update(c.id(), r));
    }

    private interface Sql { void run() throws Exception; }

    private void run(Sql s) {
        try { s.run(); } catch (Exception e) { error(e); }
        refresh();
    }

    private void error(Exception e) {
        Dialogs.error(this, "Database error", e.getMessage());
    }

    // =====================================================================
    //  Custom-drawn pieces
    // =====================================================================

    /** Active / Archive switch: one grey pill with a navy highlight on the selected side. */
    private static final class Segmented extends JComponent {
        private final String[] labels = {"Active (0)", "Archive (0)"};
        private int selected = 0;

        Segmented(IntConsumer onSelect) {
            setFont(ColorPalette.font(Font.BOLD, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    int side = e.getX() < getWidth() / 2 ? 0 : 1;
                    if (side != selected) onSelect.accept(side);
                }
            });
        }

        void set(String active, String archive, int selected) {
            labels[0] = active;
            labels[1] = archive;
            this.selected = selected;
            revalidate();
            repaint();
        }

        @Override public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            int seg = Math.max(fm.stringWidth(labels[0]), fm.stringWidth(labels[1])) + 36;
            return new Dimension(seg * 2 + 6, 34);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ClassroomCard.smooth(g2);
            int w = getWidth(), h = getHeight(), pad = 3;
            g2.setColor(new Color(0xE3E3E3));
            g2.fillRoundRect(0, 0, w - 1, h - 1, 14, 14);
            g2.setColor(new Color(0xB4B4B4));
            g2.drawRoundRect(0, 0, w - 1, h - 1, 14, 14);

            int seg = (w - pad * 2) / 2;
            g2.setColor(ColorPalette.NAVY);
            g2.fillRoundRect(pad + selected * seg, pad, seg, h - pad * 2 - 1, 11, 11);

            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            for (int i = 0; i < 2; i++) {
                g2.setColor(i == selected ? Color.WHITE : ColorPalette.NAVY);
                int x = pad + i * seg + (seg - fm.stringWidth(labels[i])) / 2;
                int y = (h - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(labels[i], x, y);
            }
            g2.dispose();
        }
    }

    /** The card menu: white rounded box. */
    private static final class RoundedPopup extends JPopupMenu {
        RoundedPopup() {
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(10, 8, 10, 8));
            addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
                @Override public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) {
                    SwingUtilities.invokeLater(() -> clearCorners());
                }
                @Override public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) { }
                @Override public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) { }
            });
        }
        /** Swing puts the menu on a plain panel; make that panel see-through so the rounded corners show. */
        private void clearCorners() {
            Container p = getParent();
            if (p instanceof JComponent jc) jc.setOpaque(false);
            Window w = SwingUtilities.getWindowAncestor(this);
            Window main = getInvoker() == null ? null : SwingUtilities.getWindowAncestor(getInvoker());
            if (w instanceof JWindow && w != main) {                        // only when the menu got its own window
                try { w.setBackground(new Color(0, 0, 0, 0)); } catch (RuntimeException ignored) { }
            }
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ClassroomCard.smooth(g2);
            g2.setColor(Color.WHITE);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 22, 22);
            g2.setColor(new Color(0xE2DED2));
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 22, 22);
            g2.dispose();
        }
    }

    /** Circle outline with a plus, for the Create Classroom card. */
    private static final class PlusIcon extends JComponent {
        PlusIcon() { setPreferredSize(new Dimension(34, 34)); setMaximumSize(new Dimension(34, 34)); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ClassroomCard.smooth(g2);
            int w = getWidth(), h = getHeight();
            g2.setColor(ColorPalette.NAVY);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawOval(2, 2, w - 5, h - 5);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(w / 2, h / 2 - 6, w / 2, h / 2 + 6);
            g2.drawLine(w / 2 - 6, h / 2, w / 2 + 6, h / 2);
            g2.dispose();
        }
    }

    /** "Your archive is empty": cream box with a dashed outline and an archive-box icon. */
    private static final class EmptyArchive extends JPanel {
        EmptyArchive() {
            setOpaque(false);
            setLayout(new GridBagLayout());
            setPreferredSize(new Dimension(400, 150));

            JPanel col = new JPanel();
            col.setOpaque(false);
            col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
            JLabel ic = new JLabel(ImageUtil.icon("/images/archive_empty.svg", 46));
            JLabel a = ColorPalette.label("Your archive is empty", Font.BOLD, 13, ColorPalette.NAVY);
            JLabel b = ColorPalette.label("Archived classrooms will appear here and can be restored anytime.",
                    Font.PLAIN, 11, new Color(0x7C89B5));
            ic.setAlignmentX(Component.CENTER_ALIGNMENT);
            a.setAlignmentX(Component.CENTER_ALIGNMENT);
            b.setAlignmentX(Component.CENTER_ALIGNMENT);
            col.add(ic);
            col.add(Box.createVerticalStrut(8));
            col.add(a);
            col.add(Box.createVerticalStrut(3));
            col.add(b);
            add(col);
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ClassroomCard.smooth(g2);
            int w = getWidth(), h = getHeight();
            g2.setColor(new Color(0xFFFDF6));
            g2.fillRoundRect(0, 0, w - 1, h - 1, 10, 10);
            g2.setColor(new Color(0x7C89B5));
            g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{3f, 3f}, 0f));
            g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
            g2.dispose();
        }
    }

    /** Scroll content that always matches the viewport width. */
    private static final class Page extends JPanel implements Scrollable {
        Page() { super(new BorderLayout()); setOpaque(false); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 120; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}