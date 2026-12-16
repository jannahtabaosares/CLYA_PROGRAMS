package controller;

/**
 *
 * @author markjimuel
 */

import database.Dao;
import model.Classroom;
import model.Seat;
import model.Student;
import util.Validator;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything the screens do with students, seats and groups.
 * Each method checks the input first, then calls the DAO. Bad input throws IllegalArgumentException
 * (its message is fit to show); database trouble throws SQLException.
 */
public final class StudentController {
    private final Dao dao = new Dao();

    /** What "add many students" did: how many were added, and how many of them got no seat. */
    public record AddResult(int added, int unseated) {}

    // ---------- reading ----------

    /** Seated students first (by seat), then the unseated ones (by name). */
    public List<Student> list(int classroomId) throws SQLException { return dao.listStudents(classroomId); }

    /** Every seat of the classroom, 1 .. rows*cols, with the student sitting there (or none). */
    public List<Seat> seats(Classroom room, List<Student> students) {
        Map<Integer, Student> bySeat = new HashMap<>();
        for (Student s : students) if (s.seated()) bySeat.put(s.seatNo(), s);
        List<Seat> out = new ArrayList<>();
        for (int n = 1; n <= room.capacity(); n++) out.add(new Seat(n, bySeat.get(n)));
        return out;
    }

    // ---------- adding, editing, deleting ----------

    public int add(int classroomId, String first, String last, Integer seatNo) throws SQLException {
        Validator.check(Validator.studentName(first, last));
        return dao.insertStudent(classroomId, first.trim(), last == null ? "" : last.trim(), seatNo);
    }

    /**
     * Adds one student per line ("First Last" or "Last, First"). If seatThem is true they go into the
     * next empty seats; the ones that do not fit stay without a seat. Nothing is added if any line is invalid.
     */
    public AddResult addMany(Classroom room, String text, boolean seatThem) throws SQLException {
        List<String[]> names = new ArrayList<>();
        for (String line : text.split("\\R")) {
            if (line.isBlank()) continue;
            String[] n = Validator.parseName(line);
            Validator.check(Validator.studentName(n[0], n[1]));
            names.add(n);
        }

        Set<Integer> taken = new HashSet<>();
        for (Student s : dao.listStudents(room.id())) if (s.seated()) taken.add(s.seatNo());

        int added = 0, seat = 1, unseated = 0;
        for (String[] n : names) {
            Integer seatNo = null;
            if (seatThem) {
                while (seat <= room.capacity() && taken.contains(seat)) seat++;
                if (seat <= room.capacity()) { seatNo = seat; taken.add(seat); }
            }
            if (seatNo == null) unseated++;
            dao.insertStudent(room.id(), n[0], n[1], seatNo);
            added++;
        }
        return new AddResult(added, unseated);
    }

    public void rename(int studentId, String first, String last) throws SQLException {
        Validator.check(Validator.studentName(first, last));
        dao.updateStudent(studentId, first.trim(), last == null ? "" : last.trim());
    }

    /** photo = null removes the picture. */
    public void setPhoto(int studentId, byte[] photo) throws SQLException { dao.setPhoto(studentId, photo); }

    public void delete(int studentId) throws SQLException { dao.deleteStudent(studentId); }

    // ---------- seats ----------

    /** Takes a student off their seat (they stay in the class). */
    public void unseat(int studentId) throws SQLException { dao.unseat(studentId); }

    /** Moves a student to a seat; if someone is already there, the two swap places. */
    public void moveToSeat(int studentId, int seatNo) throws SQLException { dao.moveToSeat(studentId, seatNo); }

    public void clearSeats(int classroomId) throws SQLException { dao.clearSeats(classroomId); }

    /** Seats everyone in A-Z order by last name. */
    public void sortAZ(int classroomId) throws SQLException { dao.sortAZ(classroomId); }

    /** How many seated students would lose their seat if the classroom became rows x cols. */
    public int countLosingSeats(int classroomId, int rows, int cols) throws SQLException {
        int losing = 0;
        for (Student s : dao.listStudents(classroomId)) if (s.seated() && s.seatNo() > rows * cols) losing++;
        return losing;
    }

    // ---------- groups ----------

    /** Shuffles everyone in the class and deals them into groupCount groups, like cards. */
    public void createGroups(int classroomId, int groupCount) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        for (Student s : dao.listStudents(classroomId)) ids.add(s.id());
        Validator.check(Validator.groupCount(groupCount, ids.size()));
        Collections.shuffle(ids);
        dao.assignGroups(ids, groupCount);
    }

    /** Nobody is in a group any more. */
    public void resetGroups(int classroomId) throws SQLException { dao.resetGroups(classroomId); }

    public void setGroup(int studentId, Integer group) throws SQLException { dao.setGroup(studentId, group); }
}
