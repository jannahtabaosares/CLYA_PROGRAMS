package database;

/**
 *
 * @author markjimuel
 */

import java.nio.file.*;
import java.sql.*;

/**
 * The CLYA data file (SQLite): where it lives, how to open it, and the table setup.
 * The file lives in the user's app-data folder, so no server is needed.
 */
public final class Database {
    private Database() {}

    private static final Path FILE = locate();

    private static Path locate() {
        String os = System.getProperty("os.name", "").toLowerCase();
        String home = System.getProperty("user.home");
        String appData = System.getenv("APPDATA");

        Path dir;
        if (os.contains("win") && appData != null) {
            dir = Path.of(appData, "CLYA");                                  // C:\Users\<name>\AppData\Roaming\CLYA
        } else if (os.contains("mac")) {
            dir = Path.of(home, "Library", "Application Support", "CLYA");   // macOS
        } else {
            dir = Path.of(home, ".clya");                                    // Linux and others
        }
        try {
            Files.createDirectories(dir);
        } catch (java.io.IOException ignored) {
            // if the folder can't be made, the connection error will say so
        }
        return dir.resolve("clya.db");
    }

    /** Full path of the data file (handy for error messages and backups). */
    public static String location() { return FILE.toString(); }

    static Connection get() throws SQLException {
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + FILE);
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys = ON");     // deleting a classroom also deletes its students
            s.execute("PRAGMA busy_timeout = 3000");   // wait a moment instead of failing if the file is busy
        }
        return c;
    }

    // ---------- setup ----------
    /** Makes sure all tables exist (and adds columns that older versions of CLYA did not have). Call once at start-up. */
    public static void init() throws SQLException {
        try (Connection c = get(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS login (role TEXT PRIMARY KEY, teacherName TEXT NOT NULL)");
            s.execute("""
                CREATE TABLE IF NOT EXISTS classrooms (
                  id INTEGER PRIMARY KEY AUTOINCREMENT,
                  subject TEXT NOT NULL,
                  room_no TEXT,
                  schedule TEXT NOT NULL,
                  school_year TEXT NOT NULL,
                  class_section TEXT NOT NULL DEFAULT '',
                  rows_count INTEGER NOT NULL DEFAULT 5,
                  cols_count INTEGER NOT NULL DEFAULT 10,
                  archived INTEGER NOT NULL DEFAULT 0,
                  teacher_name TEXT NOT NULL DEFAULT '',
                  created_at TEXT DEFAULT CURRENT_TIMESTAMP)""");
            // databases made by older versions of CLYA don't have the teacher column yet: add it
            boolean hasTeacher = false;
            try (ResultSet rs = s.executeQuery("PRAGMA table_info(classrooms)")) {
                while (rs.next()) if ("teacher_name".equalsIgnoreCase(rs.getString("name"))) hasTeacher = true;
            }
            if (!hasTeacher) s.execute("ALTER TABLE classrooms ADD COLUMN teacher_name TEXT NOT NULL DEFAULT ''");
            s.execute("""
                CREATE TABLE IF NOT EXISTS students (
                  id INTEGER PRIMARY KEY AUTOINCREMENT,
                  classroom_id INTEGER NOT NULL REFERENCES classrooms(id) ON DELETE CASCADE,
                  first_name TEXT NOT NULL,
                  last_name TEXT NOT NULL DEFAULT '',
                  seat_no INTEGER,
                  group_no INTEGER,
                  photo BLOB,
                  UNIQUE (classroom_id, seat_no))""");
        }
    }
}
