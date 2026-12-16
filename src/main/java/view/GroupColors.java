package view;

/**
 *
 * @author markjimuel
 */

import java.awt.Color;

/**
 * The colour of each group, shared by the classroom screen and the print / PDF / picture export.
 * There are {@value util.Validator#MAX_GROUPS} different colours, one per possible group, and they are
 * ordered so that groups with neighbouring numbers look clearly different from each other.
 */
public final class GroupColors {
    private GroupColors() {}

    private static final Color[] COLORS = {
        new Color(0xF8B4AE),   //  1  coral
        new Color(0xA9CCF5),   //  2  blue
        new Color(0xFFF1A8),   //  3  yellow
        new Color(0xD5B3F0),   //  4  purple
        new Color(0xA8E0B0),   //  5  green
        new Color(0xFFD0A0),   //  6  orange
        new Color(0xA6E3F0),   //  7  cyan
        new Color(0xF5A8C4),   //  8  pink
        new Color(0xD4E8A0),   //  9  lime
        new Color(0xB8B8F2),   // 10  indigo
        new Color(0xE0C3A0),   // 11  tan
        new Color(0x9EE3D0),   // 12  mint
        new Color(0xF2937C),   // 13  salmon
        new Color(0x6FC7E8),   // 14  sky
        new Color(0xF7C948),   // 15  gold
        new Color(0xC48FD9),   // 16  orchid
        new Color(0x8FD694),   // 17  fresh green
        new Color(0xF0B3E3),   // 18  magenta
        new Color(0x9A9AE0),   // 19  periwinkle
        new Color(0xC9C9C9)    // 20  grey
    };

    /** Colour for group 1, 2, 3 ... */
    public static Color of(int groupNo) {
        return COLORS[Math.floorMod(groupNo - 1, COLORS.length)];
    }
}
