package util;

/**
 *
 * @author markjimuel
 */

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.attributes.ViewBox;
import com.github.weisj.jsvg.geometry.size.FloatSize;
import com.github.weisj.jsvg.parser.SVGLoader;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;

/** Small image helpers. Icons are SVG (vector), so they stay sharp at any size and on any screen scale. */
public final class ImageUtil {
    private ImageUtil() {}

    /**
     * Loads a classpath icon (e.g. "/images/logo.svg") at the given height; the width follows the picture's shape.
     * SVG files are drawn as vectors. Old .png paths still work. Returns null if the file is missing.
     */
    public static Icon icon(String path, int height) {
        if (path.endsWith(".svg")) {
            SVGDocument doc = loadSvg(path);
            return doc == null ? null : new SvgIcon(doc, height);
        }
        URL url = ImageUtil.class.getResource(path);
        if (url == null) return null;
        try {
            BufferedImage src = ImageIO.read(url);
            return new ImageIcon(scaleToHeight(src, height));
        } catch (IOException e) {
            return null;
        }
    }

    /** Draws a classpath SVG into a BufferedImage of the given height (for window icons, the loading screen, ...). Null if missing. */
    public static BufferedImage svgImage(String path, int height) {
        SVGDocument doc = loadSvg(path);
        if (doc == null) return null;
        FloatSize size = doc.size();
        int w = Math.max(1, Math.round(size.width * height / size.height));
        BufferedImage out = new BufferedImage(w, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        SvgIcon.quality(g);
        doc.render(null, g, new ViewBox(0, 0, w, height));
        g.dispose();
        return out;
    }

    private static SVGDocument loadSvg(String path) {
        URL url = ImageUtil.class.getResource(path);
        if (url == null) return null;
        try {
            return new SVGLoader().load(url);
        } catch (Exception e) {
            return null;
        }
    }

    /** Shrinks by halves, then to the exact size: much smoother than one big jump (used for student photos). */
    public static BufferedImage scaleToHeight(BufferedImage src, int targetH) {
        int targetW = Math.max(1, src.getWidth() * targetH / src.getHeight());
        BufferedImage cur = src;
        int w = src.getWidth(), h = src.getHeight();
        while (w / 2 >= targetW && h / 2 >= targetH) {
            w /= 2; h /= 2;
            cur = resize(cur, w, h);
        }
        return resize(cur, targetW, targetH);
    }

    private static BufferedImage resize(BufferedImage in, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(in, 0, 0, w, h, null);
        g.dispose();
        return out;
    }
}
