package view;

/**
 *
 * @author _parall_el
 */

import javax.swing.*;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;

public final class ScrollBar extends BasicScrollBarUI {

    public static ComponentUI createUI(JComponent c) {
        return new ScrollBar();
    }

    @Override
    protected JButton createDecreaseButton(int o) {
        return none();
    }

    @Override
    protected JButton createIncreaseButton(int o) {
        return none();
    }

    private static JButton none() {
        JButton b = new JButton();
        b.setPreferredSize(new Dimension(0, 0));
        return b;
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
        Graphics2D g2 = (Graphics2D) g.create();
        ColorPalette.aa(g2);
        g2.setColor(new Color(59, 80, 112, isDragging || isThumbRollover() ? 170 : 90));
        g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 8, 8);
        g2.dispose();
    }

    @Override
    public void installUI(JComponent c) {
        super.installUI(c);
        c.setOpaque(false);
    }
}
