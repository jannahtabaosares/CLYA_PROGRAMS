package database;

/**
 *
 * @author markjimuel
 */

import model.Classroom;
import model.Student;
import model.Teacher;
import util.ClyaFile;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.sql.Types;

/**
 * All the queries of CLYA live in this one class (teachers, classrooms, students and seats).
 * It only reads and writes data: the tables are made by Database.init(), and checking the input is the controllers' job.
 */
public final class Dao {

    /** The saved teacher, or null if nobody has signed in yet. */
    public Teacher findTeacher() throws SQLException {
        try (Connection c = Database.get();
             PreparedStatement ps = c.prepareStatement("SELECT teacherName FROM login WHERE role='Teacher'");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? new Teacher(rs.getString(1)) : null;
        }
    }

    public void saveTeacher(String name) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO login(role,teacherName) VALUES('Teacher',?) ON CONFLICT(role) DO UPDATE SET teacherName=excluded.teacherName")) {
            ps.setString(1, name);
            ps.executeUpdate();
        }
    }

    // ---------- classrooms ----------
    private static Classroom toClassroom(ResultSet rs) throws SQLException {
        return new Classroom(rs.getInt("id"), rs.getString("subject"), rs.getString("room_no"),
                rs.getString("schedule"), rs.getString("school_year"), rs.getString("class_section"), 
                rs.getInt("rows_count"), rs.getInt("cols_count"), rs.getInt("archived") == 1,
                rs.getString("teacher_name"));
    }

    public List<Classroom> listClassrooms(boolean archived) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(
                "SELECT * FROM classrooms WHERE archived=? ORDER BY id DESC")) {
            ps.setInt(1, archived ? 1 : 0);
            try (ResultSet rs = ps.executeQuery()) {
                List<Classroom> out = new ArrayList<>();
                while (rs.next()) out.add(toClassroom(rs));
                return out;
            }
        }
    }

    public int countClassrooms(boolean archived) throws SQLException {
        try (Connection c = Database.get();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM classrooms WHERE archived=?")) {
            ps.setInt(1, archived ? 1 : 0);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }

    public Classroom findClassroom(int id) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement("SELECT * FROM classrooms WHERE id=?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("No such classroom: " + id);
                return toClassroom(rs);
            }
        }
    }

    public void insertClassroom(String subject, String roomNo, String schedule, String schoolYear, String classSection, String teacher) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO classrooms(subject, room_no, schedule, school_year, class_section, teacher_name) VALUES(?,?,?,?,?,?)")) {
            ps.setString(6, teacher == null ? "" : teacher);
            ps.setString(1, subject);
            ps.setString(2, roomNo);
            ps.setString(3, schedule);
            ps.setString(4, schoolYear);
            ps.setString(5, classSection);
            ps.executeUpdate();
        }
    }

    public void updateClassroom(int id, String subject, String roomNo, String schedule, String schoolYear, String classSection, String teacher) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(
                "UPDATE classrooms SET subject=?, room_no=?, schedule=?, school_year=?, class_section=?, teacher_name=? WHERE id=?")) {
            ps.setString(1, subject);
            ps.setString(2, roomNo);
            ps.setString(3, schedule);
            ps.setString(4, schoolYear);
            ps.setString(5, classSection);
            ps.setString(6, teacher == null ? "" : teacher);
            ps.setInt(7, id);
            ps.executeUpdate();
        }
    }

    /** Changes only the teacher name shown on this classroom (used by the teacher's desk). */
    public void updateTeacherName(int id, String name) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement("UPDATE classrooms SET teacher_name=? WHERE id=?")) {
            ps.setString(1, name);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    public void setArchived(int id, boolean archived) throws SQLException {
        try (Connection c = Database.get();
             PreparedStatement ps = c.prepareStatement("UPDATE classrooms SET archived=? WHERE id=?")) {
            ps.setInt(1, archived ? 1 : 0);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    public void deleteClassroom(int id) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement("DELETE FROM classrooms WHERE id=?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }
    
    // ---------- students and seats ----------
    // seat_no is the seat's number, counted row by row from the front-left: 1 .. rows*cols.
    // A student with seat_no NULL is in the class but not seated yet.

    private static Student toStudent(ResultSet rs) throws SQLException {
        int seat = rs.getInt("seat_no");
        Integer seatNo = rs.wasNull() ? null : seat;          // wasNull() must be asked right after the getInt
        int group = rs.getInt("group_no");
        Integer groupNo = rs.wasNull() ? null : group;
        return new Student(rs.getInt("id"), rs.getInt("classroom_id"), rs.getString("first_name"),
                rs.getString("last_name"), seatNo, groupNo, rs.getBytes("photo"));
    }

    // Everyone in a classroom: seated students first (by seat), then the unseated ones (by name)
    public List<Student> listStudents(int classroomId) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(
                "SELECT * FROM students WHERE classroom_id=? " +
                "ORDER BY seat_no IS NULL, seat_no, last_name COLLATE NOCASE, first_name COLLATE NOCASE")) {
            ps.setInt(1, classroomId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Student> out = new ArrayList<>();
                while (rs.next()) out.add(toStudent(rs));
                return out;
            }
        }
    }

    //Adds a student. seatNo may be null (no seat yet). Fails if that seat is already taken
    public int insertStudent(int classroomId, String first, String last, Integer seatNo) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO students(classroom_id, first_name, last_name, seat_no) VALUES(?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, classroomId);
            ps.setString(2, first);
            ps.setString(3, last);
            if (seatNo == null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, seatNo);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) { keys.next(); return keys.getInt(1); }
        }
    }

    public void updateStudent(int id, String first, String last) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(
                "UPDATE students SET first_name=?, last_name=? WHERE id=?")) {
            ps.setString(1, first);
            ps.setString(2, last);
            ps.setInt(3, id);
            ps.executeUpdate();
        }
    }

    public void setPhoto(int id, byte[] photo) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(
                "UPDATE students SET photo=? WHERE id=?")) {
            if (photo == null) ps.setNull(1, Types.BLOB); else ps.setBytes(1, photo);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    public void deleteStudent(int id) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement("DELETE FROM students WHERE id=?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    // Takes a student off their seat (they stay in the class)
    public void unseat(int studentId) throws SQLException {
        try (Connection c = Database.get()) { putInSeat(c, studentId, null); }
    }

    /**
     * Moves a student to a seat. If someone is already there, the two students swap places.
     * Runs as ONE transaction: either the whole move happens or none of it does.
     */
    public void moveToSeat(int studentId, int seatNo) throws SQLException {
        inTransaction(c -> {
            int roomId;
            Integer from;
            try (PreparedStatement ps = c.prepareStatement("SELECT classroom_id, seat_no FROM students WHERE id=?")) {
                ps.setInt(1, studentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new IllegalArgumentException("No such student: " + studentId);
                    roomId = rs.getInt(1);
                    int f = rs.getInt(2);
                    from = rs.wasNull() ? null : f;
                }
            }
            int capacity;
            try (PreparedStatement ps = c.prepareStatement("SELECT rows_count * cols_count FROM classrooms WHERE id=?")) {
                ps.setInt(1, roomId);
                try (ResultSet rs = ps.executeQuery()) { rs.next(); capacity = rs.getInt(1); }
            }
            if (seatNo < 1 || seatNo > capacity)
                throw new IllegalArgumentException("Seat " + seatNo + " is outside 1.." + capacity);

            Integer occupant = null;
            try (PreparedStatement ps = c.prepareStatement("SELECT id FROM students WHERE classroom_id=? AND seat_no=?")) {
                ps.setInt(1, roomId);
                ps.setInt(2, seatNo);
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) occupant = rs.getInt(1); }
            }
            if (occupant != null && occupant == studentId) return;      // dropped on their own seat

            // UNIQUE(classroom_id, seat_no) is checked after EVERY update, so a swap can't be done in two steps.
            // Free the mover's seat first, then the other student takes it, then the mover sits down.
            putInSeat(c, studentId, null);
            if (occupant != null) putInSeat(c, occupant, from);          // 'from' may be null: occupant becomes unseated
            putInSeat(c, studentId, seatNo);
        });
    }

    // Empties every seat in the classroom (students stay in the class)
    public void clearSeats(int classroomId) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(
                "UPDATE students SET seat_no=NULL WHERE classroom_id=?")) {
            ps.setInt(1, classroomId);
            ps.executeUpdate();
        }
    }

    // Sort A-Z 
    public void sortAZ(int classroomId) throws SQLException {
        inTransaction(c -> {
            List<Integer> ids = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id FROM students WHERE classroom_id=? ORDER BY last_name COLLATE NOCASE, first_name COLLATE NOCASE")) {
                ps.setInt(1, classroomId);
                try (ResultSet rs = ps.executeQuery()) { while (rs.next()) ids.add(rs.getInt(1)); }
            }
            int capacity;
            try (PreparedStatement ps = c.prepareStatement("SELECT rows_count * cols_count FROM classrooms WHERE id=?")) {
                ps.setInt(1, classroomId);
                try (ResultSet rs = ps.executeQuery()) { rs.next(); capacity = rs.getInt(1); }
            }
            try (PreparedStatement ps = c.prepareStatement("UPDATE students SET seat_no=NULL WHERE classroom_id=?")) {
                ps.setInt(1, classroomId);
                ps.executeUpdate();                                      // clear first so no seat is taken while we fill
            }
            for (int i = 0; i < ids.size() && i < capacity; i++) putInSeat(c, ids.get(i), i + 1);
        });
    }

    // Edit Layout
    public void setLayout(int classroomId, int rows, int cols) throws SQLException {
        if (rows < 1 || cols < 1) throw new IllegalArgumentException("Rows and columns must be at least 1");
        inTransaction(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE students SET seat_no=NULL WHERE classroom_id=? AND seat_no > ?")) {
                ps.setInt(1, classroomId);
                ps.setInt(2, rows * cols);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement("UPDATE classrooms SET rows_count=?, cols_count=? WHERE id=?")) {
                ps.setInt(1, rows);
                ps.setInt(2, cols);
                ps.setInt(3, classroomId);
                ps.executeUpdate();
            }
        });
    }
    
    // ---------- share file (export / import) ----------

    /** Everything about one classroom, ready to be saved as a .clya file or drawn for printing. */
    public ClyaFile.Snapshot snapshot(int classroomId) throws SQLException {
        Classroom r = findClassroom(classroomId);
        List<ClyaFile.Entry> list = new ArrayList<>();
        for (Student s : listStudents(classroomId))
            list.add(new ClyaFile.Entry(s.firstName(), s.lastName(), s.seatNo(), s.groupNo(), s.photo()));
        return new ClyaFile.Snapshot(r.subject(), r.roomNo(), r.schedule(), r.schoolYear(), r.classSection(),
                r.teacher() == null ? "" : r.teacher(), r.rows(), r.cols(), list);
    }

    /** True if an active or archived classroom with the same subject, section and school year already exists. */
    public boolean classroomExists(ClyaFile.Snapshot s) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(
                "SELECT COUNT(*) FROM classrooms WHERE subject=? AND class_section=? AND school_year=? COLLATE NOCASE")) {
            ps.setString(1, s.subject());
            ps.setString(2, s.section());
            ps.setString(3, s.schoolYear());
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1) > 0; }
        }
    }

    /**
     * Creates a NEW classroom from an imported file: its layout, students, seats and groups.
     * One transaction: either the whole classroom is imported or nothing is. Returns the new classroom's id.
     */
    public int importClassroom(ClyaFile.Snapshot s) throws SQLException {
        int[] newId = new int[1];
        inTransaction(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO classrooms(subject, room_no, schedule, school_year, class_section, rows_count, cols_count, teacher_name) VALUES(?,?,?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(8, s.teacher());
                ps.setString(1, s.subject());
                ps.setString(2, s.roomNo());
                ps.setString(3, s.schedule());
                ps.setString(4, s.schoolYear());
                ps.setString(5, s.section());
                ps.setInt(6, s.rows());
                ps.setInt(7, s.cols());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) { keys.next(); newId[0] = keys.getInt(1); }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO students(classroom_id, first_name, last_name, seat_no, group_no, photo) VALUES(?,?,?,?,?,?)")) {
                for (ClyaFile.Entry e : s.students()) {
                    ps.setInt(1, newId[0]);
                    ps.setString(2, e.first());
                    ps.setString(3, e.last());
                    if (e.seat() == null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, e.seat());
                    if (e.group() == null) ps.setNull(5, Types.INTEGER); else ps.setInt(5, e.group());
                    if (e.photo() == null) ps.setNull(6, Types.BLOB); else ps.setBytes(6, e.photo());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        });
        return newId[0];
    }

    // ---------- groups ----------
    // group_no is 1, 2, 3 ... or NULL (no group).

    public void setGroup(int studentId, Integer group) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(
                "UPDATE students SET group_no=? WHERE id=?")) {
            if (group == null) ps.setNull(1, Types.INTEGER); else ps.setInt(1, group);
            ps.setInt(2, studentId);
            ps.executeUpdate();
        }
    }

    /** Puts the students into groups 1..groupCount, dealing them out in the order given (1,2,3,1,2,3 ...). */
    public void assignGroups(List<Integer> studentIds, int groupCount) throws SQLException {
        inTransaction(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE students SET group_no=? WHERE id=?")) {
                for (int i = 0; i < studentIds.size(); i++) {
                    ps.setInt(1, i % groupCount + 1);
                    ps.setInt(2, studentIds.get(i));
                    ps.executeUpdate();
                }
            }
        });
    }

    /** Nobody is in a group any more. */
    public void resetGroups(int classroomId) throws SQLException {
        try (Connection c = Database.get(); PreparedStatement ps = c.prepareStatement(
                "UPDATE students SET group_no=NULL WHERE classroom_id=?")) {
            ps.setInt(1, classroomId);
            ps.executeUpdate();
        }
    }

    // helper
    private static void putInSeat(Connection c, int studentId, Integer seatNo) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE students SET seat_no=? WHERE id=?")) {
            if (seatNo == null) ps.setNull(1, Types.INTEGER); else ps.setInt(1, seatNo);
            ps.setInt(2, studentId);
            ps.executeUpdate();
        }
    }

    @FunctionalInterface
    private interface Work { void run(Connection c) throws SQLException; }

    /** Runs the work on one connection; commits if it finishes, rolls everything back if anything throws. */
    private static void inTransaction(Work work) throws SQLException {
        try (Connection c = Database.get()) {
            c.setAutoCommit(false);
            try {
                work.run(c);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }
}