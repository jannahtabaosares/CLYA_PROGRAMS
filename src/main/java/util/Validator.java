package util;

/**
 *
 * @author markjimuel
 */

/**
 * Input rules for the whole app. Each check returns an error message that is fit to show to the teacher,
 * or null when the input is fine. Screens use it to show a message right away; controllers use it again
 * (through {@link #check}) before anything reaches the database.
 */
public final class Validator {
    private Validator() {}

    public static final int MAX_TEXT = 100;     // longest allowed name, subject, section ...
    public static final int MAX_GRID = 20;      // most rows (or seats per row) in a classroom
    public static final int MAX_GROUPS = 20;    // most groups a class can be split into

    /** Throws IllegalArgumentException with the message if there is one. */
    public static void check(String error) {
        if (error != null) throw new IllegalArgumentException(error);
    }

    public static boolean blank(String s) { return s == null || s.isBlank(); }

    // ---------- teacher ----------

    public static String teacherName(String name) {
        if (blank(name)) return "Please enter your name.";
        if (name.trim().length() > MAX_TEXT) return "Maximum " + MAX_TEXT + " characters.";
        return null;
    }

    // ---------- classroom ----------

    /** Only subject and class section are required; the rest may stay blank. */
    public static String classroom(String subject, String section, String schoolYear, String roomNo, String teacher) {
        if (blank(subject) || blank(section)) return "Subject and class section are required.";
        for (String v : new String[]{subject, section, schoolYear, roomNo, teacher})
            if (v != null && v.trim().length() > MAX_TEXT) return "Maximum " + MAX_TEXT + " characters per field.";
        return null;
    }

    /** startIndex / endIndex are the time drop-down positions (0 = not set). */
    public static String schedule(int startIndex, int endIndex, boolean anyDay) {
        if ((startIndex == 0) != (endIndex == 0)) return "Choose both a start time and an end time.";
        if (startIndex > 0 && endIndex <= startIndex) return "The end time must be after the start time.";
        if (startIndex > 0 && !anyDay) return "Tick at least one day for the class time.";
        return null;
    }

    public static String layout(int rows, int cols) {
        if (rows < 1 || cols < 1) return "Rows and columns must be at least 1.";
        if (rows > MAX_GRID || cols > MAX_GRID) return "Rows and columns can be at most " + MAX_GRID + ".";
        return null;
    }

    // ---------- students ----------

    public static String studentName(String first, String last) {
        if (blank(first)) return "First name is required.";
        if (first.trim().length() > MAX_TEXT || (last != null && last.trim().length() > MAX_TEXT))
            return "Maximum " + MAX_TEXT + " characters per name.";
        return null;
    }

    public static String seat(int seatNo, int capacity) {
        if (seatNo < 1 || seatNo > capacity) return "Seat " + seatNo + " is outside 1.." + capacity + ".";
        return null;
    }

    public static String groupCount(int groups, int students) {
        if (groups < 1) return "Need at least 1 group.";
        if (groups > MAX_GROUPS) return "A class can have at most " + MAX_GROUPS + " groups.";
        if (groups > students) return "There are more groups than students.";
        return null;
    }

    /** "Juan Dela Cruz" -> [Juan Dela, Cruz]   "Cruz, Juan Dela" -> [Juan Dela, Cruz]   "Juan" -> [Juan, ""] */
    public static String[] parseName(String line) {
        String s = line.trim().replaceAll("\\s+", " ");
        int comma = s.indexOf(',');
        if (comma >= 0) return new String[]{s.substring(comma + 1).trim(), s.substring(0, comma).trim()};
        int space = s.lastIndexOf(' ');
        if (space < 0) return new String[]{s, ""};
        return new String[]{s.substring(0, space), s.substring(space + 1)};
    }
}
