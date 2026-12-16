package util;

/**
 *
 * @author markjimuel
 */

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The CLYA share file (.clya): one classroom with its layout, students, seats and groups.
 * It is plain UTF-8 text (JSON), so it can be e-mailed, put on a USB stick, or sent by chat,
 * and imported by CLYA on any other computer.
 */
public final class ClyaFile {
    private ClyaFile() {}

    public static final String EXTENSION = "clya";
    public static final String FORMAT = "CLYA";
    public static final int VERSION = 1;

    private static final long MAX_FILE_BYTES = 64L * 1024 * 1024;
    private static final int MAX_PHOTO_BYTES = 4 * 1024 * 1024;
    private static final int MAX_STUDENTS = 2000;
    static final int MAX_ROWS = 20, MAX_COLS = 20;           // same limits as Edit Layout

    /** One student as stored in the file. seat and group may be null. */
    public record Entry(String first, String last, Integer seat, Integer group, byte[] photo) {}

    /** One whole classroom as stored in the file. */
    public record Snapshot(String subject, String roomNo, String schedule, String schoolYear, String section, String teacher,
                           int rows, int cols, List<Entry> students) {
        public int capacity() { return rows * cols; }
        public Snapshot withTeacher(String t) {
            return new Snapshot(subject, roomNo, schedule, schoolYear, section, t, rows, cols, students);
        }
        public int seated() { return (int) students.stream().filter(e -> e.seat() != null).count(); }
    }

    /** What reading a file gives back: the Classroom, plus anything that had to be fixed on the way. */
    public record Result(Snapshot snapshot, List<String> warnings) {}

    // ---------- writing ----------

    public static void write(Path file, Snapshot s) throws IOException {
        StringBuilder sb = new StringBuilder(4096);
        sb.append("{\n");
        sb.append("  \"format\": ").append(Json.quote(FORMAT)).append(",\n");
        sb.append("  \"version\": ").append(VERSION).append(",\n");
        sb.append("  \"exported\": ").append(Json.quote(OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))).append(",\n");
        sb.append("  \"classroom\": {\n");
        sb.append("    \"subject\": ").append(Json.quote(nz(s.subject()))).append(",\n");
        sb.append("    \"room\": ").append(Json.quote(nz(s.roomNo()))).append(",\n");
        sb.append("    \"schedule\": ").append(Json.quote(nz(s.schedule()))).append(",\n");
        sb.append("    \"schoolYear\": ").append(Json.quote(nz(s.schoolYear()))).append(",\n");
        sb.append("    \"section\": ").append(Json.quote(nz(s.section()))).append(",\n");
        sb.append("    \"teacher\": ").append(Json.quote(nz(s.teacher()))).append(",\n");
        sb.append("    \"rows\": ").append(s.rows()).append(",\n");
        sb.append("    \"cols\": ").append(s.cols()).append("\n");
        sb.append("  },\n");
        sb.append("  \"students\": [");
        boolean firstRow = true;
        for (Entry e : s.students()) {
            sb.append(firstRow ? "\n" : ",\n");
            firstRow = false;
            sb.append("    {\"first\": ").append(Json.quote(nz(e.first())))
              .append(", \"last\": ").append(Json.quote(nz(e.last())))
              .append(", \"seat\": ").append(e.seat() == null ? "null" : e.seat())
              .append(", \"group\": ").append(e.group() == null ? "null" : e.group());
            if (e.photo() != null && e.photo().length > 0)
                sb.append(", \"photo\": ").append(Json.quote(Base64.getEncoder().encodeToString(e.photo())));
            sb.append('}');
        }
        sb.append(firstRow ? "]\n" : "\n  ]\n");
        sb.append("}\n");

        // write to a temporary file first, so a failed save never leaves a half-written file behind
        Path dir = file.toAbsolutePath().getParent();
        Path tmp = Files.createTempFile(dir, "clya", ".tmp");
        try {
            Files.writeString(tmp, sb, StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    // ---------- reading ----------

    /** Thrown with a message that is fine to show to the teacher. */
    public static final class BadFile extends Exception {
        public BadFile(String message) { super(message); }
    }

    public static Result read(Path file) throws IOException, BadFile {
        if (Files.size(file) > MAX_FILE_BYTES) throw new BadFile("This file is too large to be a CLYA classroom file.");
        String text = Files.readString(file, StandardCharsets.UTF_8);
        return parse(text);
    }

    @SuppressWarnings("unchecked")
    public static Result parse(String text) throws BadFile {
        Object root;
        try {
            root = Json.parse(text);
        } catch (Json.JsonException e) {
            throw new BadFile("This is not a CLYA classroom file (or it is damaged).\n" + e.getMessage());
        }
        if (!(root instanceof Map<?, ?> top) || !FORMAT.equals(top.get("format")))
            throw new BadFile("This is not a CLYA classroom file.");

        Object ver = top.get("version");
        if (!(ver instanceof Long v) || v < 1)
            throw new BadFile("This file has no valid version number.");
        if (v > VERSION)
            throw new BadFile("This file was made by a newer version of CLYA.\nPlease update CLYA on this device and try again.");

        if (!(top.get("classroom") instanceof Map<?, ?> room))
            throw new BadFile("The classroom details are missing from this file.");

        List<String> warnings = new ArrayList<>();
        String subject = text(room.get("subject"), 200);
        if (subject.isBlank()) throw new BadFile("The classroom in this file has no subject.");
        String roomNo = text(room.get("room"), 100);
        String schedule = text(room.get("schedule"), 200);
        String schoolYear = text(room.get("schoolYear"), 100);
        String section = text(room.get("section"), 200);
        String teacher = text(room.get("teacher"), 100);

        int rows = intIn(room.get("rows"), 1, MAX_ROWS, "rows");
        int cols = intIn(room.get("cols"), 1, MAX_COLS, "seats per row");
        int capacity = rows * cols;

        List<Entry> students = new ArrayList<>();
        Set<Integer> taken = new HashSet<>();
        int skipped = 0, moved = 0;

        Object list = top.get("students");
        if (list != null && !(list instanceof List<?>)) throw new BadFile("The student list in this file is damaged.");
        if (list != null) {
            List<Object> raw = (List<Object>) list;
            if (raw.size() > MAX_STUDENTS) throw new BadFile("This file lists more than " + MAX_STUDENTS + " students.");
            for (Object o : raw) {
                if (!(o instanceof Map<?, ?> m)) { skipped++; continue; }
                String first = text(m.get("first"), 100), last = text(m.get("last"), 100);
                if (first.isBlank() && last.isBlank()) { skipped++; continue; }
                if (first.isBlank()) { first = last; last = ""; }      // first name is required by the database

                Integer seat = optInt(m.get("seat"));
                if (seat != null && (seat < 1 || seat > capacity || !taken.add(seat))) { seat = null; moved++; }

                Integer group = optInt(m.get("group"));
                if (group != null && (group < 1 || group > 999)) group = null;

                byte[] photo = null;
                if (m.get("photo") instanceof String b64 && !b64.isEmpty()) {
                    try {
                        byte[] bytes = Base64.getDecoder().decode(b64);
                        if (bytes.length <= MAX_PHOTO_BYTES) photo = bytes;
                    } catch (IllegalArgumentException ignored) { /* bad picture: keep the student without it */ }
                }
                students.add(new Entry(first, last, seat, group, photo));
            }
        }
        if (skipped > 0) warnings.add(skipped + " empty or unreadable student entr" + (skipped == 1 ? "y was" : "ies were") + " skipped.");
        if (moved > 0) warnings.add(moved + " student(s) had a duplicate or out-of-range seat and were left without a seat.");

        return new Result(new Snapshot(subject, roomNo, schedule, schoolYear, section, teacher, rows, cols, students), warnings);
    }

    // ---------- small helpers ----------
    private static String nz(String s) { return s == null ? "" : s; }

    private static String text(Object o, int max) {
        if (!(o instanceof String s)) return "";
        s = s.strip();
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static Integer optInt(Object o) {
        if (o instanceof Long l && l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) return l.intValue();
        return null;
    }

    private static int intIn(Object o, int lo, int hi, String what) throws BadFile {
        Integer n = optInt(o);
        if (n == null || n < lo || n > hi)
            throw new BadFile("The number of " + what + " in this file must be between " + lo + " and " + hi + ".");
        return n;
    }
}
