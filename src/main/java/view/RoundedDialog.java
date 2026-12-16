package view;

/**
 *
 * @author _parall_el
 */

import javax.swing.*;
import java.awt.*;

final class RoundedDialog {

    private RoundedDialog() {
    }

    private static final int ARC = 20;     // 10 px radius, the same as the classroom cards

    /**
     * Call before the dialog is shown.
     */
    static void prepare(JDialog d) {
        d.setUndecorated(true);
        try {
            d.setBackground(new Color(0, 0, 0, 0));
        } catch (RuntimeException ignored) {
        }  // no transparency: square corners
    }

    static JPanel shell(JPanel header, JComponent body, JComponent footer) {
        header.setOpaque(false);
        JPanel top = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                ColorPalette.aa(g2);
                g2.setColor(ColorPalette.NAVY);
                g2.fillRoundRect(0, 0, getWidth(), getHeight() + ARC, ARC, ARC);   // only the top is rounded
                g2.dispose();
            }
        };
        top.setOpaque(false);
        top.add(header);
        JPanel root = new ColorPalette.Round(ColorPalette.PAPER, ARC) {
            @Override
            protected void paintChildren(Graphics g) {
                super.paintChildren(g);
                Graphics2D g2 = (Graphics2D) g.create();       // outline drawn last so it sits over the navy header too
                ColorPalette.aa(g2);
                g2.setColor(ColorPalette.BLUE);
                g2.setStroke(new BasicStroke(2f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, ARC, ARC);
                g2.dispose();
            }
        };
        root.setLayout(new BorderLayout());
        root.add(top, BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);
        return root;
    }

    /**
     * "Delete classroom?" pop-up. Returns true only if DELETE was pressed.
     */
    static boolean confirmDelete(Window owner, String subject, String section) {
        JDialog d = new JDialog(owner, "Delete classroom", Dialog.ModalityType.APPLICATION_MODAL);
        prepare(d);
        boolean[] yes = {false};

        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));
        header.add(ColorPalette.label("DELETE CLASSROOM", Font.BOLD, 16, Color.WHITE));

        JPanel body = new JPanel(new GridLayout(0, 1, 0, 6));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        body.add(ColorPalette.label("Delete " + subject + " (" + section + ") permanently?", Font.BOLD, 14, ColorPalette.NAVY));
        body.add(ColorPalette.label("Its students and seating will be removed. This cannot be undone.", Font.PLAIN, 12, ColorPalette.BLUE));

        JButton cancel = new ColorPalette.Btn("CANCEL", false);
        JButton delete = new JButton("DELETE") {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                ColorPalette.aa(g2);
                g2.setColor(new Color(getModel().isRollover() ? 0xD9534F : 0xC0392B));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        delete.setContentAreaFilled(false);
        delete.setBorderPainted(false);
        delete.setFocusPainted(false);
        delete.setForeground(Color.WHITE);
        delete.setFont(ColorPalette.font(Font.BOLD, 12));
        cancel.addActionListener(e -> d.dispose());
        delete.addActionListener(e -> {
            yes[0] = true;
            d.dispose();
        });

        JPanel buttons = new JPanel(new GridLayout(1, 2, 10, 0));
        buttons.setOpaque(false);
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 20, 18, 20));
        buttons.setPreferredSize(new Dimension(420, 58));
        buttons.add(cancel);
        buttons.add(delete);

        d.setContentPane(shell(header, body, buttons));
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.pack();
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
        return yes[0];
    }
}
