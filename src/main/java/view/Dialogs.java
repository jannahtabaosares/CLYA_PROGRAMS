package view;

/**
 *
 * @author markjimuel
 */

import javax.swing.*;
import java.awt.*;

/**
 * Every small pop-up in CLYA (messages, questions, little forms) in one place, so they all share the
 * look of the classroom pop-ups: rounded card, blue outline, navy header, sand / blue buttons.
 * Use these instead of JOptionPane.
 */
public final class Dialogs {
    private Dialogs() {}

    private static final int TEXT_WIDTH = 320;          // text wraps at this width
    private static final Color RED = new Color(0xC0392B);

    // =====================================================================
    //  messages and questions
    // =====================================================================

    /** Tells the person something. First line is bold; the rest is the small print. */
    public static void message(Component parent, String title, String text) {
        show(parent, title, null, textBody(text, false), new String[]{"OK"}, 0, false, null);
    }

    /** Same as message, but the first line is red. */
    public static void error(Component parent, String title, String text) {
        show(parent, title, null, textBody(text, true), new String[]{"OK"}, 0, false, null);
    }

    /** Yes / no question. danger = the yes button is red (for things that delete or empty something). */
    public static boolean confirm(Component parent, String title, String text, String yes, String no, boolean danger) {
        return show(parent, title, null, textBody(text, false), new String[]{no, yes}, 1, danger, null) == 1;
    }

    /** Three-way question. Returns the number of the button pressed (left = 0), or -1 if it was closed. */
    public static int choose(Component parent, String title, String text, String[] buttons, int primary) {
        return show(parent, title, null, textBody(text, false), buttons, primary, false, null);
    }

    /** A pop-up with your own content and CANCEL / ok buttons. Returns true only if ok was pressed. */
    public static boolean form(Component parent, String title, JComponent content, String ok, JComponent focus) {
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(content);
        return show(parent, title, null, wrap, new String[]{"CANCEL", ok}, 1, false, focus) == 1;
    }

    // =====================================================================
    //  building blocks other windows can use too
    // =====================================================================

    /** Navy header: title, an optional small line under it, and an X button when onClose is given. */
    static JPanel header(String title, String sub, Runnable onClose) {
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(ColorPalette.label(title.toUpperCase(), Font.BOLD, 16, Color.WHITE));
        if (sub != null) titles.add(ColorPalette.label(sub, Font.PLAIN, 11, ColorPalette.SAND));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 12));
        header.add(titles, BorderLayout.WEST);

        if (onClose != null) {
            JButton x = new JButton("✕");
            x.setFocusPainted(false);
            x.setBorderPainted(false);
            x.setContentAreaFilled(false);
            x.setForeground(Color.WHITE);
            x.setFont(ColorPalette.font(Font.BOLD, 14));
            x.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            x.addActionListener(e -> onClose.run());
            JPanel wrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            wrap.setOpaque(false);
            wrap.add(x);
            header.add(wrap, BorderLayout.EAST);
        } else {
            header.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));
        }
        return header;
    }

    /** A vertical stack, for building form content. */
    static JPanel stack() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        return p;
    }

    /** Small blue capitals above a field. */
    static JComponent labeled(String caption, JComponent field) {
        JPanel p = stack();
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = ColorPalette.label(caption.toUpperCase(), Font.BOLD, 11, ColorPalette.BLUE);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(l);
        p.add(Box.createVerticalStrut(4));
        p.add(field);
        return p;
    }

    /** Small grey hint text. */
    static JComponent note(String text) {
        JLabel l = ColorPalette.label("<html><div style='width:" + TEXT_WIDTH + "px'>" + escape(text) + "</div></html>",
                Font.PLAIN, 11, ColorPalette.TAUPE);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    /** A normal line of dark text. */
    static JComponent line(String text) {
        JLabel l = ColorPalette.label("<html><div style='width:" + TEXT_WIDTH + "px'>" + escape(text) + "</div></html>",
                Font.BOLD, 13, ColorPalette.NAVY);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    // =====================================================================
    //  the window itself
    // =====================================================================

    private static int show(Component parent, String title, String sub, JComponent body, String[] labels,
                            int primary, boolean danger, JComponent focus) {
        Window owner = parent instanceof Window w ? w : (parent == null ? null : SwingUtilities.getWindowAncestor(parent));
        JDialog d = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        RoundedDialog.prepare(d);
        int[] result = {-1};

        JPanel content = new JPanel(new BorderLayout());
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        content.add(body);

        JButton[] buttons = new JButton[labels.length];
        JPanel row = labels.length == 1 ? new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0))
                                        : new JPanel(new GridLayout(1, labels.length, 10, 0));
        row.setOpaque(false);
        for (int i = 0; i < labels.length; i++) {
            final int n = i;
            boolean main = i == primary;
            buttons[i] = main && danger ? new DangerButton(labels[i]) : new ColorPalette.Btn(labels[i], main);
            buttons[i].setPreferredSize(new Dimension(labels.length == 1 ? 120 : 100, 38));
            buttons[i].addActionListener(e -> { result[0] = n; d.dispose(); });
            row.add(buttons[i]);
        }
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createEmptyBorder(0, 20, 18, 20));
        footer.add(row);

        d.setContentPane(RoundedDialog.shell(header(title, sub, null), content, footer));
        d.getRootPane().setDefaultButton(buttons[primary]);                      // Enter presses the main button
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        if (focus != null)
            d.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override public void windowOpened(java.awt.event.WindowEvent e) { focus.requestFocusInWindow(); }
            });
        d.pack();
        if (d.getWidth() < 380) d.setSize(380, d.getHeight());
        d.setLocationRelativeTo(parent);
        d.setVisible(true);
        return result[0];
    }

    /** Wrapped text: first line bold, blank lines are gaps, the rest is smaller blue text. */
    private static JComponent textBody(String text, boolean error) {
        JPanel p = stack();
        String[] lines = (text == null || text.isBlank() ? "Something went wrong." : text).split("\n", -1);
        boolean first = true;
        for (String s : lines) {
            if (s.isBlank()) { if (!first) p.add(Box.createVerticalStrut(8)); continue; }
            JLabel l = ColorPalette.label("<html><div style='width:" + TEXT_WIDTH + "px'>" + escape(s) + "</div></html>",
                    first ? Font.BOLD : Font.PLAIN, first ? 14 : 12,
                    first ? (error ? RED : ColorPalette.NAVY) : ColorPalette.BLUE);
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
            if (!first) p.add(Box.createVerticalStrut(4));
            p.add(l);
            first = false;
        }
        return p;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Red button for things that delete or empty something. */
    private static final class DangerButton extends JButton {
        DangerButton(String text) {
            super(text);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setForeground(Color.WHITE);
            setFont(ColorPalette.font(Font.BOLD, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ColorPalette.aa(g2);
            g2.setColor(new Color(getModel().isRollover() ? 0xD9534F : 0xC0392B));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
