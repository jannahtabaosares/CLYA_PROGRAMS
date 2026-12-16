package util;

/**
 *
 * @author markjimuel
 */

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.attributes.ViewBox;
import com.github.weisj.jsvg.geometry.size.FloatSize;

import javax.swing.Icon;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/** A Swing Icon that draws an SVG at a fixed height. Vector drawing: crisp on every screen scale. */
final class SvgIcon implements Icon {
    private final SVGDocument doc;
    private final int width, height;

    SvgIcon(SVGDocument doc, int height) {
        FloatSize size = doc.size();
        this.doc = doc;
        this.height = height;
        this.width = Math.max(1, Math.round(size.width * height / size.height));
    }

    static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    @Override public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            quality(g2);
            doc.render(c, g2, new ViewBox(x, y, width, height));
        } finally {
            g2.dispose();
        }
    }

    @Override public int getIconWidth()  { return width; }
    @Override public int getIconHeight() { return height; }
}
