package view;

/**
 *
 * @author markjimuel
 */

import util.Validator;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.function.Consumer;

/** "Welcome Teacher!" screen: gradient background with a rounded card in the middle. */
/** Login screen: oval glow background, logo centred above a rounded card. */
public final class LoginView extends JPanel {

    public LoginView(Consumer<String> onSubmit) {
        setLayout(new GridBagLayout());   // centres the column below
        setOpaque(false);                 // the window corners must stay see-through

        // ---------- the card ----------
        ColorPalette.Round card = new ColorPalette.Round(ColorPalette.PAPER, 40);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(30, 40, 34, 40));

        JLabel title = ColorPalette.label("Welcome to CLYA!", Font.BOLD, 24, ColorPalette.BLUE);
        JLabel prompt = ColorPalette.label("Enter your name:", Font.PLAIN, 12, ColorPalette.BLUE);

        JTextField name = new ColorPalette.Field(22);
        name.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

        JButton go = new ColorPalette.Btn("GET STARTED", true);
        go.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));   // same width as the text box

        Runnable submit = () -> {
            String n = name.getText().trim();
            if (Validator.teacherName(n) != null) {
                Toolkit.getDefaultToolkit().beep();
                name.requestFocusInWindow();
                return;
            }
            onSubmit.accept(n);
        };
        go.addActionListener(e -> submit.run());
        name.addActionListener(e -> submit.run());

        // every item stretches the full card width; the title is centred inside its row
        for (JComponent c : new JComponent[]{title, prompt, name, go}) c.setAlignmentX(LEFT_ALIGNMENT);
        title.setMaximumSize(new Dimension(Integer.MAX_VALUE, title.getPreferredSize().height));
        prompt.setMaximumSize(new Dimension(Integer.MAX_VALUE, prompt.getPreferredSize().height));
        title.setHorizontalAlignment(SwingConstants.CENTER);
        prompt.setHorizontalAlignment(SwingConstants.LEFT);

        card.add(title);
        card.add(Box.createVerticalStrut(6));
        card.add(prompt);
        card.add(Box.createVerticalStrut(8));
        card.add(name);
        card.add(Box.createVerticalStrut(16));
        card.add(go);

        // ---------- logo above the card ----------
        JLabel logo = loadIcon(80);                 // logo height in pixels

        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        logo.setAlignmentX(CENTER_ALIGNMENT);
        card.setAlignmentX(CENTER_ALIGNMENT);
        column.add(logo);
        column.add(Box.createVerticalStrut(20));     // gap between logo and card
        column.add(card);
        card.setMaximumSize(card.getPreferredSize());

        add(column);
    }

    /** Loads the app logo (SVG) at the given height; an empty label if it is missing. */
    private static JLabel loadIcon(int height) {
        Icon icon = util.ImageUtil.icon("/images/logo.svg", height);
        return icon == null ? new JLabel() : new JLabel(icon);
    }

    // ---------- background glow, rounded corners and outline ----------
private static final int CORNER = 36;     // corner radius of the whole window
private static final int OUTLINE = 2;     // outline thickness in pixels

@Override protected void paintComponent(Graphics g) {
    Graphics2D g2 = (Graphics2D) g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

    int w = getWidth(), h = getHeight();
    float half = OUTLINE / 2f;
    Shape window = new RoundRectangle2D.Float(half, half, w - OUTLINE, h - OUTLINE, CORNER, CORNER);

    // 1. solid navy base
    g2.setColor(ColorPalette.NAVY);
    g2.fill(window);

    // 2. oval glow, squashed with a gradient transform so the edges stay smooth
    float cx = w / 2f, cy = h * 0.40f;
    AffineTransform squash = new AffineTransform();
    squash.translate(cx, cy);
    squash.scale(1.0, 0.75);
    squash.translate(-cx, -cy);
    g2.setPaint(new RadialGradientPaint(
            new Point2D.Float(cx, cy), Math.max(w, h) * 0.65f, new Point2D.Float(cx, cy),
            new float[]{0f, 0.45f, 1f},
            new Color[]{new Color(0x8C9BD0), new Color(0x3F55A0), ColorPalette.NAVY},
            MultipleGradientPaint.CycleMethod.NO_CYCLE,
            MultipleGradientPaint.ColorSpaceType.SRGB, squash));
    g2.fill(window);

    // 3. outline
    g2.setStroke(new BasicStroke(OUTLINE));
    g2.setColor(ColorPalette.NAVY);
    g2.draw(window);

    g2.dispose();
}
}