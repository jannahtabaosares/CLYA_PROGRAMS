package util;

/**
 *
 * @author markjimuel
 */

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.DeflaterOutputStream;

/** Writes a one-page PDF that holds one picture (lossless). Enough to save a seating chart as a PDF without any library. */
public final class PdfWriter {
    private PdfWriter() {}

    /**
     * @param pageW,pageH page size in points (1 pt = 1/72 inch)
     * @param x,y,w,h     where the picture goes on the page (y counts up from the bottom edge)
     */
    public static void writeImagePage(Path file, BufferedImage img, double pageW, double pageH,
                                      double x, double y, double w, double h, String title) throws IOException {
        int iw = img.getWidth(), ih = img.getHeight();

        // the picture's pixels: plain RGB, compressed with zlib (PDF's FlateDecode)
        ByteArrayOutputStream packed = new ByteArrayOutputStream();
        try (DeflaterOutputStream z = new DeflaterOutputStream(packed)) {
            int[] row = new int[iw];
            byte[] bytes = new byte[iw * 3];
            for (int j = 0; j < ih; j++) {
                img.getRGB(0, j, iw, 1, row, 0, iw);
                for (int i = 0; i < iw; i++) {
                    int p = row[i];
                    bytes[i * 3] = (byte) (p >> 16);
                    bytes[i * 3 + 1] = (byte) (p >> 8);
                    bytes[i * 3 + 2] = (byte) p;
                }
                z.write(bytes);
            }
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();
        out.write("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n".getBytes(StandardCharsets.ISO_8859_1));

        offsets.add(out.size());
        put(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");
        offsets.add(out.size());
        put(out, "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n");
        offsets.add(out.size());
        put(out, String.format(Locale.ROOT,
                "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 %.2f %.2f] /Resources << /XObject << /Im0 5 0 R >> >> /Contents 4 0 R >>\nendobj\n",
                pageW, pageH));
        String content = String.format(Locale.ROOT, "q %.2f 0 0 %.2f %.2f %.2f cm /Im0 Do Q\n", w, h, x, y);
        offsets.add(out.size());
        put(out, "4 0 obj\n<< /Length " + content.length() + " >>\nstream\n" + content + "endstream\nendobj\n");
        offsets.add(out.size());
        put(out, "5 0 obj\n<< /Type /XObject /Subtype /Image /Width " + iw + " /Height " + ih
                + " /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode /Length " + packed.size() + " >>\nstream\n");
        packed.writeTo(out);
        put(out, "\nendstream\nendobj\n");
        offsets.add(out.size());
        put(out, "6 0 obj\n<< /Title " + hexString(title) + " /Producer (CLYA) >>\nendobj\n");

        int xref = out.size();
        StringBuilder sb = new StringBuilder("xref\n0 7\n0000000000 65535 f \n");
        for (int off : offsets) sb.append(String.format(Locale.ROOT, "%010d 00000 n \n", off));
        sb.append("trailer\n<< /Size 7 /Root 1 0 R /Info 6 0 R >>\nstartxref\n").append(xref).append("\n%%EOF\n");
        put(out, sb.toString());

        Path dir = file.toAbsolutePath().getParent();
        Path tmp = Files.createTempFile(dir, "clya", ".tmp");
        try (OutputStream os = Files.newOutputStream(tmp)) {
            out.writeTo(os);
        }
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static void put(ByteArrayOutputStream out, String s) {
        out.writeBytes(s.getBytes(StandardCharsets.ISO_8859_1));
    }

    /** A PDF text string that keeps accents: UTF-16 written as hex. */
    private static String hexString(String s) {
        StringBuilder sb = new StringBuilder("<FEFF");
        for (char c : (s == null ? "" : s).toCharArray()) sb.append(String.format("%04X", (int) c));
        return sb.append('>').toString();
    }
}
