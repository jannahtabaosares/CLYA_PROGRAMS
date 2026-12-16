package model;

/**
 *
 * @author markjimuel
 */

/** One classroom (data only). A record is a short way to write a class that just holds data. */
public record Classroom(int id, String subject, String roomNo, String schedule, String schoolYear,
                        String classSection, int rows, int cols, boolean archived, String teacher) {

    public int capacity() { return rows * cols; }

    /** The teacher shown for this classroom; if none was saved, the given default (the name used at login). */
    public String teacherOr(String fallback) {
        return teacher == null || teacher.isBlank() ? fallback : teacher;
    }
}
