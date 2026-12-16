package controller;

/**
 *
 * @author markjimuel
 */

import database.Dao;
import database.Database;
import model.Classroom;
import model.Teacher;
import util.ClyaFile;
import util.Session;
import util.Validator;

import java.sql.SQLException;
import java.util.List;

/**
 * Everything the screens do with the teacher and with classrooms.
 * Each method checks the input first, then calls the DAO. Bad input throws IllegalArgumentException
 * (its message is fit to show); database trouble throws SQLException.
 */
public final class ClassroomController {
    private final Dao dao = new Dao();

    // ---------- start-up and login ----------

    /** Connects to the data file and makes sure the tables exist. */
    public void init() throws SQLException { Database.init(); }

    /** Where the data file is (for error messages). */
    public String dataFile() { return Database.location(); }

    /** The name saved by an earlier login, or null if nobody has signed in yet. */
    public String savedTeacher() throws SQLException {
        Teacher t = dao.findTeacher();
        return t == null ? null : t.name();
    }

    /** Saves the teacher's name and remembers it for this session. */
    public void login(String name) throws SQLException {
        Validator.check(Validator.teacherName(name));
        dao.saveTeacher(name.trim());
        Session.setTeacher(name);
    }

    // ---------- classrooms ----------

    public int count(boolean archived) throws SQLException { return dao.countClassrooms(archived); }

    public List<Classroom> list(boolean archived) throws SQLException { return dao.listClassrooms(archived); }

    public Classroom get(int id) throws SQLException { return dao.findClassroom(id); }

    public void create(Classroom c) throws SQLException {
        check(c);
        dao.insertClassroom(c.subject().trim(), trim(c.roomNo()), trim(c.schedule()), trim(c.schoolYear()),
                c.classSection().trim(), teacherOrLogin(c.teacher()));
    }

    public void update(int id, Classroom c) throws SQLException {
        check(c);
        dao.updateClassroom(id, c.subject().trim(), trim(c.roomNo()), trim(c.schedule()), trim(c.schoolYear()),
                c.classSection().trim(), teacherOrLogin(c.teacher()));
    }

    /** Changes the teacher name shown on one classroom. Empty = go back to the name used at login. */
    public void setTeacherName(int classroomId, String name) throws SQLException {
        String n = name == null ? "" : name.trim();
        if (!n.isEmpty()) Validator.check(Validator.teacherName(n));
        dao.updateTeacherName(classroomId, n.isEmpty() ? Session.teacher() : n);
    }

    public void setArchived(int id, boolean archived) throws SQLException { dao.setArchived(id, archived); }

    public void delete(int id) throws SQLException { dao.deleteClassroom(id); }

    public void setLayout(int classroomId, int rows, int cols) throws SQLException {
        Validator.check(Validator.layout(rows, cols));
        dao.setLayout(classroomId, rows, cols);
    }

    // ---------- share file (export / import) ----------

    public ClyaFile.Snapshot snapshot(int classroomId) throws SQLException { return dao.snapshot(classroomId); }

    public boolean exists(ClyaFile.Snapshot s) throws SQLException { return dao.classroomExists(s); }

    /** Adds the classroom from a .clya file as a NEW classroom. Returns its id. */
    public int importClassroom(ClyaFile.Snapshot s) throws SQLException {
        Validator.check(Validator.classroom(s.subject(), s.section(), s.schoolYear(), s.roomNo(), s.teacher()));
        Validator.check(Validator.layout(s.rows(), s.cols()));
        return dao.importClassroom(s);
    }

    // ---------- helpers ----------

    private static void check(Classroom c) {
        Validator.check(Validator.classroom(c.subject(), c.classSection(), c.schoolYear(), c.roomNo(), c.teacher()));
    }

    private static String trim(String s) { return s == null ? "" : s.trim(); }

    private static String teacherOrLogin(String teacher) {
        return Validator.blank(teacher) ? Session.teacher() : teacher.trim();
    }
}
