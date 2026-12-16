package util;

/**
 *
 * @author markjimuel
 */

/** Who is signed in. Set once at login (or at start-up if a teacher was already saved) and read by the screens. */
public final class Session {
    private Session() {}

    private static String teacher = "";

    public static String teacher() { return teacher; }

    public static void setTeacher(String name) { teacher = name == null ? "" : name.trim(); }
}
