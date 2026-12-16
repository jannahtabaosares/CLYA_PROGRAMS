package util;
        
/**
 *
 * @author _parall_el
 */

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;



/** Reads the saved schedule text, for example "Mon,Wed 09:00-10:30;Fri 13:00-15:00". */
public final class ScheduleUtil {
    private ScheduleUtil() {}

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    /** The days in the order a teaching week is shown. */
    public static final List<String> WEEK = List.of("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun");

    /** One meeting day. start and end are null when no time was set. */
    public record Slot(String day, LocalTime start, LocalTime end) {
        public String time() { return start == null ? "" : start.format(TIME) + " – " + end.format(TIME); }
    }

    /** Reads every day in the saved text. Older saves with one shared time still work. */
    public static List<Slot> slots(String saved) {
        List<Slot> out = new ArrayList<>();
        if (saved == null || saved.isBlank()) return out;
        for (String group : saved.split(";")) {
            String[] parts = group.trim().split(" ");
            LocalTime[] t = null;
            if (parts.length > 1) {
                String[] r = parts[1].split("-");
                try {
                    if (r.length == 2) t = new LocalTime[]{LocalTime.parse(r[0]), LocalTime.parse(r[1])};
                } catch (DateTimeParseException ignored) { }
            }
            for (String d : parts[0].split(",")) {
                if (WEEK.contains(d.trim())) out.add(new Slot(d.trim(), t == null ? null : t[0], t == null ? null : t[1]));
            }
        }
        return out;
    }

    /** Saves the slots; days with the same time share one group. */
    public static String build(List<Slot> slots) {
        Map<String, List<String>> groups = new LinkedHashMap<>();
        for (Slot s : slots) {
            String time = s.start() == null ? "" : " " + s.start() + "-" + s.end();
            groups.computeIfAbsent(time, k -> new ArrayList<>()).add(s.day());
        }
        List<String> out = new ArrayList<>();
        groups.forEach((time, days) -> out.add(String.join(",", days) + time));
        return String.join(";", out);
    }

    /** One readable line per group, e.g. "Mon, Wed  ·  9:00 AM – 10:30 AM". */
    public static List<String> lines(String saved) {
        Map<String, List<String>> groups = new LinkedHashMap<>();
        for (Slot s : slots(saved)) groups.computeIfAbsent(s.time(), k -> new ArrayList<>()).add(s.day());
        List<String> out = new ArrayList<>();
        groups.forEach((time, days) -> out.add(String.join(", ", days) + (time.isEmpty() ? "" : "  ·  " + time)));
        return out;
    }

    public static String display(String saved) {
        if (saved == null || saved.isBlank()) return "Not set";
        List<String> l = lines(saved);
        return l.isEmpty() ? saved : String.join("  |  ", l);
    }
}