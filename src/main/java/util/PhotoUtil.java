package util;

/**
 *
 * @author markjimuel
 */

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/** Turns any picture the teacher chooses into a small square student photo (256 x 256 JPEG, about 20-40 KB). */
public final class PhotoUtil {
    private PhotoUtil() {}

    public static final int SIZE = 256;
    private static final long MAX_INPUT_BYTES = 30L * 1024 * 1024;

    /** Reads, straightens (phone photos), crops to a centred square and shrinks. Message of the exception is fit to show. */
    public static byte[] load(File file) throws IOException {
        if (file.length() > MAX_INPUT_BYTES) throw new IOException("That picture is too large (limit 30 MB).");
        return fromBytes(Files.readAllBytes(file.toPath()));
    }

    public static byte[] fromBytes(byte[] data) throws IOException {
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(data));
        if (img == null) throw new IOException("CLYA cannot read that file as a picture.\nPlease choose a JPG, PNG, GIF or BMP image.");

        img = orient(img, exifOrientation(data));

        int side = Math.min(img.getWidth(), img.getHeight());
        BufferedImage square = img.getSubimage((img.getWidth() - side) / 2, (img.getHeight() - side) / 2, side, side);
        BufferedImage small = ImageUtil.scaleToHeight(square, Math.min(SIZE, side));

        BufferedImage rgb = new BufferedImage(small.getWidth(), small.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setColor(Color.WHITE);                                   // transparent PNGs become white behind the person
        g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
        g.drawImage(small, 0, 0, null);
        g.dispose();

        ImageWriter w = ImageIO.getImageWritersByFormatName("jpeg").next();
        try {
            ImageWriteParam p = w.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(0.88f);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (MemoryCacheImageOutputStream ios = new MemoryCacheImageOutputStream(out)) {
                w.setOutput(ios);
                w.write(null, new IIOImage(rgb, null, null), p);
            }
            return out.toByteArray();
        } finally {
            w.dispose();
        }
    }

    // ---------- phone photos: the camera stores them sideways and writes "turn me" in the EXIF part of the file ----------

    /** EXIF orientation 1..8 of a JPEG (1 = upright; also returned when there is none). */
    static int exifOrientation(byte[] d) {
        try {
            if (d.length < 4 || (d[0] & 0xFF) != 0xFF || (d[1] & 0xFF) != 0xD8) return 1;
            int pos = 2;
            while (pos + 4 <= d.length) {
                if ((d[pos] & 0xFF) != 0xFF) return 1;
                int type = d[pos + 1] & 0xFF;
                if (type == 0xFF) { pos++; continue; }                         // padding
                if (type == 0xDA || type == 0xD9) return 1;                     // picture data starts: no EXIF
                int len = ((d[pos + 2] & 0xFF) << 8) | (d[pos + 3] & 0xFF);
                if (type == 0xE1 && len >= 16 && d[pos + 4] == 'E' && d[pos + 5] == 'x' && d[pos + 6] == 'i' && d[pos + 7] == 'f') {
                    int tiff = pos + 10;
                    boolean le = d[tiff] == 'I';
                    int ifd = tiff + u32(d, tiff + 4, le);
                    int count = u16(d, ifd, le);
                    for (int i = 0; i < count; i++) {
                        int e = ifd + 2 + i * 12;
                        if (u16(d, e, le) == 0x0112) {
                            int o = u16(d, e + 8, le);
                            return o >= 1 && o <= 8 ? o : 1;
                        }
                    }
                    return 1;
                }
                pos += 2 + len;
            }
        } catch (RuntimeException ignored) { /* damaged EXIF: treat as upright */ }
        return 1;
    }

    private static int u16(byte[] d, int p, boolean le) {
        int a = d[p] & 0xFF, b = d[p + 1] & 0xFF;
        return le ? (b << 8) | a : (a << 8) | b;
    }

    private static int u32(byte[] d, int p, boolean le) {
        int a = u16(d, p, le), b = u16(d, p + 2, le);
        return le ? (b << 16) | a : (a << 16) | b;
    }

    static BufferedImage orient(BufferedImage src, int o) {
        if (o <= 1 || o > 8) return src;
        int w = src.getWidth(), h = src.getHeight();
        AffineTransform t = switch (o) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
            default -> new AffineTransform(0, -1, 1, 0, 0, w);       // 8
        };
        boolean swap = o >= 5;
        BufferedImage out = new BufferedImage(swap ? h : w, swap ? w : h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, t, null);
        g.dispose();
        return out;
    }
}
