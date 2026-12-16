package view;

/**
 *
 * @author markjimuel
 */

import model.Classroom;
import util.ScheduleUtil;
import util.Session;
import util.Validator;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** The "Create Classroom" / "Edit Classroom" pop-up. */
public final class ClassroomDialog {
    private ClassroomDialog() {}
    
    // schedule, e.g: Mon,Wed 09:00-10:30
    private static final String[] DAY_NAMES = {"Sun","Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
    private static final LocalTime FIRST_SLOT = LocalTime.of(7, 0);   // earliest time: 7:00
    private static final int SLOT_COUNT = 29;                         

    /**
     * Returns the filled-in Classroom, or null if cancelled. Pass existing = null to create a new classroom.
     * The teacher box starts with the name typed at the login screen (Session); it can be changed.
     */
    public static Classroom show(Window owner, Classroom existing) {
        boolean edit = existing != null;
        final String defaultTeacher = Session.teacher();
        JDialog d = new JDialog(owner, edit ? "Edit Classroom" : "Create Classroom", Dialog.ModalityType.APPLICATION_MODAL);
        RoundedDialog.prepare(d);
        final Classroom[] result = {null};

        // ---------- navy header ----------
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(ColorPalette.label(edit ? "EDIT CLASSROOM" : "CREATE CLASSROOM", Font.BOLD, 16, Color.WHITE));
        titles.add(ColorPalette.label(edit ? "Update the classroom details" : "Add a new classroom to your dashboard",
                Font.PLAIN, 11, ColorPalette.SAND));

        JButton x = new JButton("✕");
        x.setFocusPainted(false);
        x.setBorderPainted(false);
        x.setContentAreaFilled(false);
        x.setForeground(Color.WHITE);
        x.setFont(ColorPalette.font(Font.BOLD, 14));
        x.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        x.addActionListener(e -> d.dispose());
        JPanel xWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        xWrap.setOpaque(false);
        xWrap.add(x);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(ColorPalette.NAVY);
        header.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 12));
        header.add(titles, BorderLayout.WEST);
        header.add(xWrap, BorderLayout.EAST);

        // ---------- inputs ----------
        JTextField subject = textField();
        JTextField class_section = textField();
        JTextField school_year = textField();
        JTextField room_no = textField();
        JTextField teacher = textField();

        JCheckBox[] days = new JCheckBox[DAY_NAMES.length];
        JPanel daysRow = new JPanel(new GridLayout(1, DAY_NAMES.length, 6, 0));
        daysRow.setOpaque(false);
        for (int i = 0; i < days.length; i++) {
            days[i] = new ColorPalette.Chip(DAY_NAMES[i]);
            daysRow.add(days[i]);
//            days[i] = new JCheckBox(DAY_NAMES[i]);
//            days[i].setOpaque(false);
//            days[i].setFocusPainted(false);
//            days[i].setFont(ColorPalette.font(Font.PLAIN, 12));
//            days[i].setForeground(ColorPalette.NAVY);
//            daysRow.add(days[i]);
        }
        // one start/end row for each ticked day
        JComboBox<String>[][] times = new JComboBox[days.length][2];
        JPanel[] timeRows = new JPanel[days.length];
        JPanel timeList = new JPanel();
        timeList.setBackground(ColorPalette.PAPER);
        timeList.setLayout(new BoxLayout(timeList, BoxLayout.Y_AXIS));
        for (int i = 0; i < days.length; i++) {
            times[i][0] = combo(timeItems());
            times[i][1] = combo(timeItems());
            JPanel both = new JPanel(new GridLayout(1, 2, 10, 0));
            both.setOpaque(false);
            both.add(times[i][0]);
            both.add(times[i][1]);
            JLabel name = ColorPalette.label(DAY_NAMES[i], Font.BOLD, 13, ColorPalette.NAVY);
            name.setPreferredSize(new Dimension(40, 34));
            timeRows[i] = new JPanel(new BorderLayout(10, 0));
            timeRows[i].setOpaque(false);
            timeRows[i].setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 8));
            timeRows[i].add(name, BorderLayout.WEST);
            timeRows[i].add(both, BorderLayout.CENTER);
            timeRows[i].setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            timeRows[i].setVisible(false);
            timeList.add(left(timeRows[i]));
        }
        JScrollPane timeScroll = new JScrollPane(timeList);
        timeScroll.setBorder(null);
        timeScroll.getViewport().setBackground(ColorPalette.PAPER);
        timeScroll.getVerticalScrollBar().setUnitIncrement(16);
        timeScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        timeScroll.setPreferredSize(new Dimension(300, 38));          // height follows the ticked days (see fitTimes)
        timeScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        // the whole CLASS TIME section stays hidden until at least one day is ticked
        JPanel timeSection = new JPanel();
        timeSection.setOpaque(false);
        timeSection.setLayout(new BoxLayout(timeSection, BoxLayout.Y_AXIS));
        timeSection.setAlignmentX(Component.LEFT_ALIGNMENT);
        timeSection.add(Box.createVerticalStrut(4));
        timeSection.add(left(block("CLASS TIME  (start and end for each day)", timeScroll, null)));
        timeSection.setVisible(false);
        Runnable fitTimes = () -> {
            int n = 0;
            for (JCheckBox c : days) if (c.isSelected()) n++;
            int h = Math.max(1, Math.min(n, 2)) * 38;                 // up to two rows, then scroll
            timeScroll.setPreferredSize(new Dimension(300, h));
            timeScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
            timeSection.setVisible(n > 0);
            timeList.revalidate();
            timeSection.revalidate();
        };

        if (edit) {
            subject.setText(nz(existing.subject()));
            class_section.setText(nz(existing.classSection()));
            school_year.setText(nz(existing.schoolYear()));
            room_no.setText(nz(existing.roomNo()));
            teacher.setText(existing.teacherOr(nz(defaultTeacher)));
            for (ScheduleUtil.Slot sl : ScheduleUtil.slots(existing.schedule())) {
                int i = java.util.Arrays.asList(DAY_NAMES).indexOf(sl.day());
                days[i].setSelected(true);
                timeRows[i].setVisible(true);
                if (sl.start() != null) {
                    times[i][0].setSelectedIndex(indexOf(sl.start()));
                    times[i][1].setSelectedIndex(indexOf(sl.end()));
                }
            }
            fitTimes.run();
        } else {
            teacher.setText(nz(defaultTeacher));           // starts as the login name, but can be changed
        }
        for (int i = 0; i < days.length; i++) {
            final int day = i;
            days[i].addActionListener(e -> {
                if (days[day].isSelected()) {              // start from another day's time; still editable
                    for (int j = 0; j < days.length; j++)
                        if (j != day && days[j].isSelected() && times[j][0].getSelectedIndex() > 0) {
                            times[day][0].setSelectedIndex(times[j][0].getSelectedIndex());
                            times[day][1].setSelectedIndex(times[j][1].getSelectedIndex());
                            break;
                        }
                }
                timeRows[day].setVisible(days[day].isSelected());
                fitTimes.run();
                timeList.repaint();
            });
        }

        JLabel err = ColorPalette.label(" ", Font.PLAIN, 11, new Color(0xC0392B));
        err.setVisible(false);                                      // takes no space until there is a message

        JButton cancel = new ColorPalette.Btn("CANCEL", false);
        JButton ok = new ColorPalette.Btn(edit ? "SAVE" : "CREATE", true);
        cancel.addActionListener(e -> d.dispose());

        // ---------- check the inputs and build the classroom ----------
        Runnable submit = () -> {
            String s = subject.getText().trim();
            String sec = class_section.getText().trim();
            String sy = school_year.getText().trim();
            String r = room_no.getText().trim();
            String t = teacher.getText().trim();
            if (t.isEmpty()) t = nz(defaultTeacher);        // left empty: use the login name

            // only subject and class section are required; everything else may stay blank
            String problem = Validator.classroom(s, sec, sy, r, t);
            java.util.List<ScheduleUtil.Slot> slots = new java.util.ArrayList<>();
            for (int i = 0; i < days.length && problem == null; i++) {
                if (!days[i].isSelected()) continue;
                int a = times[i][0].getSelectedIndex(), b = times[i][1].getSelectedIndex();   // 0 = not set
                String bad = Validator.schedule(a, b, true);
                if (bad != null) problem = DAY_NAMES[i] + ": " + bad;
                else slots.add(new ScheduleUtil.Slot(DAY_NAMES[i], a > 0 ? slot(a) : null, b > 0 ? slot(b) : null));
            }
            if (problem != null) { err.setText(problem); err.setVisible(true); return; }

            result[0] = new Classroom(
                    edit ? existing.id() : 0,
                    s, r, ScheduleUtil.build(slots), sy, sec,
                    edit ? existing.rows() : 5,                  // layout size is not edited here
                    edit ? existing.cols() : 10,
                    edit && existing.archived(),
                    t);
            d.dispose();
        };
        ok.addActionListener(e -> submit.run());
        subject.addActionListener(e -> class_section.requestFocusInWindow());
        class_section.addActionListener(e -> teacher.requestFocusInWindow());
        teacher.addActionListener(e -> school_year.requestFocusInWindow());
        school_year.addActionListener(e -> room_no.requestFocusInWindow());
        room_no.addActionListener(e -> submit.run());

        JPanel buttons = new JPanel(new GridLayout(1, 2, 10, 0));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(ok);
        buttons.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));

        // ---------- body ----------
        JPanel body = new FormPanel();
        body.setBackground(ColorPalette.PAPER);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(12, 20, 6, 20));
        body.add(left(block("SUBJECT*", subject, "e.g. INTE 201")));
        body.add(Box.createVerticalStrut(4));
        body.add(left(block("CLASS SECTION*", class_section, "year and section, e.g. DIT 2-3")));
        body.add(Box.createVerticalStrut(4));
        body.add(left(block("TEACHER", teacher, "starts as the name you signed in with; change it if another teacher handles this class")));
        body.add(Box.createVerticalStrut(4));
        body.add(pair(block("SCHOOL YEAR", school_year, "optional, e.g. 2026-2027"),
                      block("ROOM NO.", room_no, "optional, e.g. 301")));
        body.add(Box.createVerticalStrut(4));
                body.add(left(block("DAYS", daysRow, "optional, tick the days this class meets")));
        body.add(timeSection);
        JScrollPane bodyScroll = new JScrollPane(body);
        bodyScroll.setBorder(null);
        bodyScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        bodyScroll.setOpaque(false);
        bodyScroll.getViewport().setOpaque(false);
        bodyScroll.getVerticalScrollBar().setUnitIncrement(16);
        body.setOpaque(false);

        JPanel footer = new JPanel(new BorderLayout(0, 8));   // always visible, even on small screens
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createEmptyBorder(0, 20, 14, 20));
        footer.add(err, BorderLayout.NORTH);
        footer.add(buttons, BorderLayout.CENTER);
        d.setContentPane(RoundedDialog.shell(header, bodyScroll, footer));

        d.getRootPane().setDefaultButton(ok);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        // sizes the window to its content (never taller than the screen); runs again when the time section appears
        // The window is sized ONCE, with room for the largest CLASS TIME section (two rows), and then never
        // changes size: ticking days only fills in the space that is already there.
        timeScroll.setPreferredSize(new Dimension(300, 2 * 38));
        timeSection.setVisible(true);
        d.pack();
        d.setSize(520, Math.min(d.getHeight(), screen.height - 20));
        d.setLocationRelativeTo(owner);
        fitTimes.run();                                     // back to what the ticked days need
        SwingUtilities.invokeLater(subject::requestFocusInWindow);
        d.setVisible(true);                 // blocks until the dialog closes
        return result[0];
    }

    /** Form body that always matches the width of its scroll pane, so there is never a sideways scroll bar. */
    private static final class FormPanel extends JPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int dir) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int dir) { return 96; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    /** The time for a dropdown position (position 1 = 7:00 AM). */
    private static LocalTime slot(int index) {
        return FIRST_SLOT.plusMinutes(30L * (index - 1));
    }

    /** The dropdown position for a time, or 0 if it is not one of the 30-minute slots. */
    private static int indexOf(LocalTime t) {
        int minutes = t.getHour() * 60 + t.getMinute() - FIRST_SLOT.getHour() * 60;
        return (minutes >= 0 && minutes % 30 == 0 && minutes / 30 < SLOT_COUNT) ? minutes / 30 + 1 : 0;
    }

    /** "Not set", then 7:00 AM, 7:30 AM ... 9:00 PM. */
    private static String[] timeItems() {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
        String[] items = new String[SLOT_COUNT + 1];
        items[0] = "Not set";
        for (int i = 1; i <= SLOT_COUNT; i++) items[i] = slot(i).format(f);
        return items;
    }

    // ---------- small helpers ----------

    private static String nz(String s) { return s == null ? "" : s; }

    private static JTextField textField() {
        JTextField f = new ColorPalette.Field(24);
        f.setPreferredSize(new Dimension(f.getPreferredSize().width, 34));
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        return f;
    }

    private static JComboBox<String> combo(String[] items) {
        JComboBox<String> c = new ColorPalette.Combo(items);
        //c.setFont(ColorPalette.font(Font.PLAIN, 13));
        c.setPreferredSize(new Dimension(c.getPreferredSize().width, 34));
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        return c;
    }

    /** A small bold title, the input, and a grey hint underneath. */
    private static JPanel block(String title, JComponent input, String hint) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.add(left(ColorPalette.label(title, Font.BOLD, 11, ColorPalette.BLUE)));
        p.add(Box.createVerticalStrut(4));
        p.add(left(input));
        if (hint != null) {
            p.add(Box.createVerticalStrut(2));
            p.add(left(ColorPalette.label(hint, Font.PLAIN, 10, ColorPalette.TAUPE)));
        }
        return p;
    }

    /** Two blocks side by side. */
    private static JPanel pair(JComponent a, JComponent b) {
        JPanel p = new JPanel(new GridLayout(1, 2, 14, 0));
        p.setOpaque(false);
        p.add(a);
        p.add(b);
        return left(p);
    }

    private static <T extends JComponent> T left(T c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }
}