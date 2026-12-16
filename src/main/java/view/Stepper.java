package view;

/**
 *
 * @author markjimuel
 */

import javax.swing.*;
import java.awt.*;

/** A number with a - and a + button on either side (replaces the grey spin box). */
final class Stepper extends JPanel {
    private int value;
    private final int min, max;
    private final JLabel number = new JLabel("", SwingConstants.CENTER) {
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ColorPalette.aa(g2);
            g2.setColor(Color.WHITE);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g2.setColor(ColorPalette.TAUPE);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g2.dispose();
            super.paintComponent(g);
        }
    };
    private final JButton minus = new ColorPalette.Btn("−", false);
    private final JButton plus = new ColorPalette.Btn("+", false);

    Stepper(int value, int min, int max) {
        super(new BorderLayout(8, 0));
        this.min = min;
        this.max = max;
        this.value = Math.max(min, Math.min(max, value));
        setOpaque(false);

        number.setFont(ColorPalette.font(Font.BOLD, 16));
        number.setForeground(ColorPalette.NAVY);
        for (JButton b : new JButton[]{minus, plus}) {
            b.setFont(ColorPalette.font(Font.BOLD, 18));
            b.setMargin(new Insets(0, 0, 0, 0));
            b.setPreferredSize(new Dimension(46, 38));
        }
        minus.addActionListener(e -> set(this.value - 1));
        plus.addActionListener(e -> set(this.value + 1));
        add(minus, BorderLayout.WEST);
        add(number, BorderLayout.CENTER);
        add(plus, BorderLayout.EAST);
        setPreferredSize(new Dimension(280, 38));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        set(this.value);
    }

    int getValue() { return value; }

    private void set(int v) {
        value = Math.max(min, Math.min(max, v));
        number.setText(String.valueOf(value));
        minus.setEnabled(value > min);
        plus.setEnabled(value < max);
    }
}
