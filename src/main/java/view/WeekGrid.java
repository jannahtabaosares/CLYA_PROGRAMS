package view;

/**
 *
 * @author _parall_el
 */

import model.Classroom;
import util.ScheduleUtil;
import util.ScheduleUtil.Slot;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.List;

final class WeekGrid extends JPanel {
    private static final int TIME_W = 72, HOUR_H = 60, TOP = 10;
    private static final int[] ACCENT = {0x7C4DDB, 0xE39B1F, 0x159A7A, 0x3B6FD4, 0xD1537A};
    private static final int[] TINT = {0xEFE8FC, 0xFDF0DA, 0xDCF3EC, 0xE3ECFB, 0xFBE6ED};

    /** lane / lanes place overlapping classes side by side. */
    private static final class Block {
        Classroom c; Slot s; int day, color, lane, lanes = 1;
        int from() { return s.start().toSecondOfDay() / 60; }
        int to() { return s.end().toSecondOfDay() / 60; }
    }

    private final List<Block> blocks = new ArrayList<>();
    private final Map<Block, Rectangle> areas = new LinkedHashMap<>();
    final List<String> unscheduled = new ArrayList<>();
    private int days = 5, firstHour = 7, lastHour = 18;

    WeekGrid(List<Classroom> rooms) {
        int color = 0;
        for (Classroom c : rooms) {
            boolean placed = false;
            for (Slot s : ScheduleUtil.slots(c.schedule())) {
                if (s.start() == null || !s.end().isAfter(s.start())) { unscheduled.add(c.subject() + " (" + s.day() + ")"); placed = true; continue; }
                Block b = new Block();
                b.c = c; b.s = s; b.day = ScheduleUtil.WEEK.indexOf(s.day()); b.color = color % ACCENT.length;
                blocks.add(b);
                placed = true;
                days = Math.max(days, b.day + 1);
                firstHour = Math.min(firstHour, b.from() / 60);
                lastHour = Math.max(lastHour, (b.to() + 59) / 60);
            }
            if (!placed) unscheduled.add(c.subject());
            color++;
        }
        blocks.sort(Comparator.<Block>comparingInt(b -> b.day).thenComparingInt(Block::from));
        List<Block> cluster = new ArrayList<>();
        int day = -1, end = 0;
        for (Block b : blocks) {
            if (b.day != day || b.from() >= end) { cluster.clear(); day = b.day; end = 0; }
            int lane = 0;
            for (boolean taken = true; taken; ) {
                taken = false;
                for (Block o : cluster) if (o.lane == lane && o.to() > b.from()) { taken = true; lane++; break; }
            }
            b.lane = lane;
            cluster.add(b);
            end = Math.max(end, b.to());
            int lanes = 0;
            for (Block o : cluster) lanes = Math.max(lanes, o.lane + 1);
            for (Block o : cluster) o.lanes = lanes;
        }
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(TIME_W + days * 130, (lastHour - firstHour) * HOUR_H + TOP * 2));
        ToolTipManager.sharedInstance().registerComponent(this);
    }

    /** Day names with this week's dates; today is circled. */
    JComponent header() {
        JComponent h = new JComponent() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                ColorPalette.aa(g);
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, getWidth(), getHeight());
                LocalDate today = LocalDate.now(), monday = today.with(DayOfWeek.MONDAY);
                double w = (getWidth() - TIME_W) / (double) days;
                for (int i = 0; i < days; i++) {
                    LocalDate date = monday.plusDays(i);
                    int mid = TIME_W + (int) (i * w + w / 2);
                    center(g, ScheduleUtil.WEEK.get(i).toUpperCase(), mid, 18, 11, ColorPalette.BLUE);
                    if (date.equals(today)) { g.setColor(new Color(ACCENT[0])); g.fillOval(mid - 13, 23, 26, 26); }
                    center(g, String.valueOf(date.getDayOfMonth()), mid, 41, 15, date.equals(today) ? Color.WHITE : ColorPalette.NAVY);
                }
                g.setColor(new Color(0xE2DED2));
                g.fillRect(0, getHeight() - 1, getWidth(), 1);
                g.dispose();
            }
        };
        h.setPreferredSize(new Dimension(10, 56));
        return h;
    }

    private static void center(Graphics2D g, String text, int x, int y, int size, Color color) {
        g.setFont(ColorPalette.font(Font.BOLD, size));
        g.setColor(color);
        g.drawString(text, x - g.getFontMetrics().stringWidth(text) / 2, y);
    }

    private int y(int minutes) { return TOP + (minutes - firstHour * 60) * HOUR_H / 60; }

    @Override protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        ColorPalette.aa(g);
        double w = (getWidth() - TIME_W) / (double) days;
        int today = LocalDate.now().getDayOfWeek().getValue() - 1;
        if (today < days) {
            g.setColor(new Color(0xF8F6FE));
            g.fillRect(TIME_W + (int) (today * w), 0, (int) w, getHeight());
        }
        g.setFont(ColorPalette.font(Font.PLAIN, 11));
        for (int h = firstHour; h <= lastHour; h++) {
            int y = y(h * 60);
            g.setColor(new Color(0xE9E6DD));
            g.drawLine(TIME_W, y, getWidth(), y);
            g.setColor(ColorPalette.BLUE);
            g.drawString(((h + 11) % 12 + 1) + ":00 " + (h < 12 ? "AM" : "PM"), 12, y + 4);
        }
        g.setColor(new Color(0xE9E6DD));
        for (int i = 0; i < days; i++) g.drawLine(TIME_W + (int) (i * w), 0, TIME_W + (int) (i * w), getHeight());

        areas.clear();
        for (Block b : blocks) {
            int bw = (int) ((w - 8) / b.lanes);
            Rectangle r = new Rectangle(TIME_W + (int) (b.day * w) + 4 + b.lane * bw, y(b.from()) + 1, bw - 2, y(b.to()) - y(b.from()) - 2);
            areas.put(b, r);
            Graphics2D c = (Graphics2D) g.create(r.x, r.y, r.width, r.height);
            c.setColor(new Color(TINT[b.color]));
            c.fillRoundRect(0, 0, r.width, r.height, 12, 12);
            c.setColor(new Color(ACCENT[b.color]));
            c.fillRoundRect(0, 0, 4, r.height, 4, 4);
            c.setFont(ColorPalette.font(Font.BOLD, 12));
            c.drawString(b.c.subject(), 10, 15);
            c.setColor(ColorPalette.NAVY);
            c.setFont(ColorPalette.font(Font.PLAIN, 10));
            c.drawString(b.s.time(), 10, 28);
            String room = b.c.roomNo() == null || b.c.roomNo().isBlank() ? "" : "  ·  Room " + b.c.roomNo();
            c.drawString(b.c.classSection() + room, 10, 41);
            c.dispose();
        }
        LocalTime now = LocalTime.now();
        int minute = now.toSecondOfDay() / 60;
        if (today < days && minute >= firstHour * 60 && minute <= lastHour * 60) {
            g.setColor(new Color(0xE39B1F));
            int x = TIME_W + (int) (today * w);
            g.fillRect(x, y(minute), (int) w, 2);
            g.fillOval(x - 4, y(minute) - 3, 8, 8);
        }
        g.dispose();
    }

    @Override public String getToolTipText(MouseEvent e) {
        for (Map.Entry<Block, Rectangle> a : areas.entrySet())
            if (a.getValue().contains(e.getPoint()))
                return a.getKey().c.subject() + " " + a.getKey().c.classSection() + ", " + a.getKey().s.time();
        return null;
    }
}
