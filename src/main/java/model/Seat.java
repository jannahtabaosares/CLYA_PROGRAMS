package model;

/**
 *
 * @author markjimuel
 */

/** One seat of a classroom: its number (1 .. rows*cols, front-left first) and who sits there (null = empty). */
public record Seat(int number, Student student) {

    public boolean isEmpty() {
        return student == null;
    }
}
