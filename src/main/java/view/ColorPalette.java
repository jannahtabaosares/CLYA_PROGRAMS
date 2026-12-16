package view;

/**
 *
 * @author markjimuel
 */

import javax.swing.*;
import java.awt.*;

/** Shared colours, fonts and small styled components (palette from your mockup). */
public final class ColorPalette {
    private ColorPalette() {}

    public static final Color NAVY  = new Color(0x112250);
    public static final Color BLUE  = new Color(0x3B5070);
    public static final Color TAUPE = new Color(0xBEB7A7);
    public static final Color SAND  = new Color(0xE7E2CE);
    public static final Color PAPER = new Color(0xF5F4F0);

    public static Font font(int style, int size) { return new Font("SansSerif", style, size); }

    /** Turns on smooth edges for shapes and text. */
    public static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    public static JLabel label(String text, int style, int size, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font(style, size));
        l.setForeground(color);
        return l;
    }

    /** Flat rounded button. primary = filled blue, otherwise sand. */
    public static final class Btn extends JButton {
        private final boolean primary;

        Btn(String text, boolean primary) {
            super(text);
            this.primary = primary;
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setForeground(primary ? Color.WHITE : NAVY);
            setFont(font(Font.BOLD, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMargin(new Insets(8, 16, 8, 16));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            aa(g2);
            Color base = primary ? BLUE : SAND;
            if (getModel().isRollover()) base = primary ? base.brighter() : base.darker();
            g2.setColor(base);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            g2.dispose();
            super.paintComponent(g);   // draws the text on top
        }
    }
/** Text box with rounded corners; the outline turns blue while you're typing in it. */
    static final class Field extends JTextField {
        Field(int columns) {
            super(columns);
            setOpaque(false);                                   // we paint the background ourselves
            setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));   // inner padding
            setFont(font(Font.PLAIN, 15));
            setForeground(NAVY);
            setCaretColor(NAVY);
            addFocusListener(new java.awt.event.FocusAdapter() {
                @Override public void focusGained(java.awt.event.FocusEvent e) { repaint(); }
                @Override public void focusLost(java.awt.event.FocusEvent e) { repaint(); }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            aa(g2);
            g2.setColor(Color.WHITE);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g2.setColor(hasFocus() ? BLUE : TAUPE);
            g2.setStroke(new BasicStroke(hasFocus() ? 2f : 1f));
            g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 14, 14);
            g2.dispose();
            super.paintComponent(g);                            // draws the text and cursor
        }
    }
        /** Panel with rounded corners and a fill colour. */
        public static class Round extends JPanel {
            private final Color fill;
            private final int arc;

            Round(Color fill, int arc) {
                this.fill = fill;
                this.arc = arc;
                setOpaque(false);   // we paint the background ourselves
            }

            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                aa(g2);
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
                g2.dispose();
                super.paintComponent(g);
            }
        }
        /** Drop-down that looks like Field: white, rounded, thin border (blue while open or focused), flat arrow. */
        static final class Combo extends JComboBox<String> {
            Combo(String[] items) {
                super(items);
                setOpaque(false);                                   // we paint the background ourselves
                setFont(font(Font.PLAIN, 15));
                setForeground(NAVY);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 0));
                setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
                    @Override protected JButton createArrowButton() {          // small flat chevron instead of the grey button
                        JButton b = new JButton() {
                            @Override public void paint(Graphics g) {
                                Graphics2D g2 = (Graphics2D) g.create();
                                aa(g2);
                                g2.setColor(BLUE);
                                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                                int cx = getWidth() / 2, cy = getHeight() / 2;
                                g2.drawLine(cx - 5, cy - 2, cx, cy + 3);
                                g2.drawLine(cx, cy + 3, cx + 5, cy - 2);
                                g2.dispose();
                            }
                        };
                        b.setBorder(BorderFactory.createEmptyBorder());
                        b.setContentAreaFilled(false);
                        b.setFocusPainted(false);
                        b.setOpaque(false);
                        return b;
                    }
                    @Override protected javax.swing.plaf.basic.ComboPopup createPopup() {   // rounded drop-down menu
                        javax.swing.plaf.basic.BasicComboPopup p = new javax.swing.plaf.basic.BasicComboPopup(comboBox) {
                            @Override protected void configurePopup() {
                                super.configurePopup();
                                setOpaque(false);
                                setBorder(BorderFactory.createEmptyBorder(8, 6, 8, 6));
                            }
                            @Override protected void paintComponent(Graphics g) {
                                Graphics2D g2 = (Graphics2D) g.create();
                                aa(g2);
                                g2.setColor(Color.WHITE);
                                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 20, 20);
                                g2.setColor(TAUPE);
                                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 20, 20);
                                g2.dispose();
                            }
                            @Override public void show() {
                                super.show();
                                Window w = SwingUtilities.getWindowAncestor(this);
                                if (w instanceof JWindow) w.setBackground(new Color(0, 0, 0, 0));   // see-through corners
                            }
                        };
                        p.getAccessibleContext().setAccessibleParent(comboBox);
                        return p;
                    }
                    @Override public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) { }   // no grey box
                });
                setRenderer(new DefaultListCellRenderer() {
                    @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                             boolean selected, boolean focus) {
                        super.getListCellRendererComponent(list, value, index, selected, focus);
                        setFont(font(Font.PLAIN, 14));
                        setForeground(NAVY);
                        setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
                        if (index == -1) {
                            setOpaque(false);                              // the value shown inside the box
                        } else {
                            setOpaque(true);                               // the rows in the open list
                            setBackground(selected ? SAND : Color.WHITE);
                        }
                        return this;
                    }
                });
                addFocusListener(new java.awt.event.FocusAdapter() {
                    @Override public void focusGained(java.awt.event.FocusEvent e) { repaint(); }
                    @Override public void focusLost(java.awt.event.FocusEvent e) { repaint(); }
                });
                addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
                    @Override public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) { repaint(); }
                    @Override public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) { repaint(); }
                    @Override public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) { repaint(); }
                });
            }

            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                aa(g2);
                boolean active = hasFocus() || isPopupVisible();
                g2.setColor(Color.WHITE);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                g2.setColor(active ? BLUE : TAUPE);
                g2.setStroke(new BasicStroke(active ? 2f : 1f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 14, 14);
                g2.dispose();
                super.paintComponent(g);                            // draws the shown value and the arrow
            }
        }

        /** A day button that looks like Field: white rounded box, turns blue with white text when ticked. */
        static final class Chip extends JCheckBox {
            Chip(String text) {
                super(text);
                setOpaque(false);
                setFocusPainted(false);
                setFont(font(Font.BOLD, 13));
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setRolloverEnabled(true);
            }

            @Override public Dimension getPreferredSize() {
                FontMetrics fm = getFontMetrics(getFont());
                return new Dimension(fm.stringWidth(getText()) + 24, 40);   // same height as the text boxes
            }

            @Override protected void paintComponent(Graphics g) {           // we draw everything, so no tick box shows
                Graphics2D g2 = (Graphics2D) g.create();
                aa(g2);
                int w = getWidth(), h = getHeight();
                boolean on = isSelected();
                g2.setColor(on ? BLUE : Color.WHITE);
                g2.fillRoundRect(0, 0, w - 1, h - 1, 14, 14);
                g2.setColor(on || getModel().isRollover() ? BLUE : TAUPE);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, w - 1, h - 1, 14, 14);
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                g2.setColor(on ? Color.WHITE : NAVY);
                g2.drawString(getText(), (w - fm.stringWidth(getText())) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        }
    }
  
