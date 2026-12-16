package model;

/**
 *
 * @author markjimuel
 */

/** One student in a classroom (data only). seatNo and groupNo are null when the student has no seat / group. */
public record Student(int id, int classroomId, String firstName, String lastName,
                      Integer seatNo, Integer groupNo, byte[] photo) {

    public String fullName() {
        return (firstName + " " + lastName).trim();
    }

    public boolean seated() {
        return seatNo != null;
    }
}
