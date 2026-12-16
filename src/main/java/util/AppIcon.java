package util;

/**
 *
 * @author markjimuel
 */

import java.awt.Image;
import java.awt.Taskbar;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Gives windows the CLYA icon instead of Java's coffee cup (Windows/Linux window icon, macOS Dock icon). */
public final class AppIcon {
    private AppIcon() {}

    private static final int[] SIZES = {16, 32, 48, 64, 128, 256};   // the OS picks the one that fits best
    private static boolean dockDone;

    public static void apply(Window w) {
        List<Image> icons = new ArrayList<>();
        for (int s : SIZES) {
            BufferedImage img = ImageUtil.svgImage("/images/logo.svg", s);
            if (img != null) icons.add(img);
        }
        if (icons.isEmpty()) return;
        w.setIconImages(icons);                               // Windows / Linux title bar and taskbar
        if (!dockDone) {                                      // macOS Dock (also the taskbar on some Linux desktops)
            dockDone = true;
            try {
                if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
                    BufferedImage big = ImageUtil.svgImage("/images/logo.svg", 512);
                    if (big != null) Taskbar.getTaskbar().setIconImage(big);
                }
            } catch (UnsupportedOperationException | SecurityException ignored) {
                // no Dock / taskbar to talk to: the window icon above is enough
            }
        }
    }
}
