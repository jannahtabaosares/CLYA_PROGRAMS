package view;

/**
 *
 * @author _parall_el
 */

import controller.ClassroomController;
import controller.StudentController;
import model.Classroom;
import model.Student;
import util.PhotoUtil;
import util.Validator;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.List;

public final class StudentDialog {
    private StudentDialog() {}

    private static final StudentController STUDENTS = new StudentController();
    private static final ClassroomController CLASSROOMS = new ClassroomController();

    // ---------- names ----------

    /** Asks for first and last name. Returns {first, last}, or null if cancelled / first name empty. */
    public static String[] editName(Component parent, String title, String first, String last) {
        JTextField f = new ColorPalette.Field(18);
        JTextField l = new ColorPalette.Field(18);
        f.setText(first);
        l.setText(last);
        JPanel p = Dialogs.stack();
        p.add(Dialogs.labeled("First name", f));
        p.add(Box.createVerticalStrut(10));
        p.add(Dialogs.labeled("Last name", l));
        if (!Dialogs.form(parent, title, p, "SAVE", f)) return null;
        if (f.getText().isBlank()) return null;
        return new String[]{f.getText().trim(), l.getText().trim()};
    }

    // ---------- student photo ----------

    /** Lets the teacher pick a picture file. Returns the ready-to-save photo, or null if cancelled or unreadable. */
    public static byte[] choosePhoto(Component parent, String studentName) {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Choose a photo for " + studentName);
        fc.setFileFilter(new FileNameExtensionFilter("Pictures (jpg, png, gif, bmp)", "jpg", "jpeg", "png", "gif", "bmp"));
        if (fc.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) return null;
        try {
            return PhotoUtil.load(fc.getSelectedFile());
        } catch (java.io.IOException ex) {
            Dialogs.error(parent, "Photo", ex.getMessage());
            return null;
        }
    }

    // ---------- add students (many at once) ----------

    /** Returns how many students were added (0 = cancelled). */
    public static int addStudents(Component parent, Classroom room) throws SQLException {
        JTextArea box = new JTextArea(9, 28);
        box.setFont(ColorPalette.font(Font.PLAIN, 14));
        box.setForeground(ColorPalette.NAVY);
        box.setCaretColor(ColorPalette.NAVY);
        box.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        JScrollPane scroll = new JScrollPane(box);
        scroll.setBorder(BorderFactory.createLineBorder(ColorPalette.TAUPE, 1));
        JCheckBox seatThem = new JCheckBox("Put them in the next empty seats", true);
        seatThem.setOpaque(false);
        seatThem.setFont(ColorPalette.font(Font.PLAIN, 12));
        seatThem.setForeground(ColorPalette.NAVY);
        seatThem.setFocusPainted(false);
        seatThem.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel p = Dialogs.stack();
        p.add(Dialogs.labeled("One student per line", scroll));
        p.add(Box.createVerticalStrut(4));
        p.add(Dialogs.note("Write First Last, or Last, First."));
        p.add(Box.createVerticalStrut(10));
        p.add(seatThem);
        // Enter must add a new line here, not press the main button
        if (!Dialogs.form(parent, "Add students", p, "ADD", box)) return 0;

        StudentController.AddResult result = STUDENTS.addMany(room, box.getText(), seatThem.isSelected());
        if (result.unseated() > 0)
            Dialogs.message(parent, "Added " + result.added(),
                    result.unseated() + " student(s) have no seat yet.\nClick an empty seat to place them, or use Sort A-Z.");
        return result.added();
    }

    // ---------- student list ----------

    public static void studentList(Component parent, Classroom room, Runnable onChange) throws SQLException {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        JDialog d = new JDialog(owner, "Student list", Dialog.ModalityType.APPLICATION_MODAL);
        RoundedDialog.prepare(d);

        DefaultTableModel model = new DefaultTableModel(new String[]{"SEAT", "LAST NAME", "FIRST NAME", "GROUP"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
            @Override public Class<?> getColumnClass(int c) { return c == 0 || c == 3 ? Integer.class : String.class; }
        };
        JTable table = new JTable(model);
        table.setRowHeight(34);
        table.setFont(ColorPalette.font(Font.PLAIN, 13));
        table.setForeground(ColorPalette.NAVY);
        table.setSelectionBackground(ColorPalette.SAND);
        table.setSelectionForeground(ColorPalette.NAVY);
        table.setShowGrid(false);                                   // no cell lines: rows are told apart by shading
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);
        table.setFocusable(false);
        for (int c = 0; c < 4; c++) {
            boolean number = c == 0 || c == 3;
            table.getColumnModel().getColumn(c).setCellRenderer(new Cell(number ? SwingConstants.CENTER : SwingConstants.LEFT));
            table.getColumnModel().getColumn(c).setHeaderRenderer(new Head(number ? SwingConstants.CENTER : SwingConstants.LEFT));
            if (number) {
                table.getColumnModel().getColumn(c).setMinWidth(70);
                table.getColumnModel().getColumn(c).setMaxWidth(90);
                table.getColumnModel().getColumn(c).setPreferredWidth(80);
            }
        }
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 34));
        JLabel sub = ColorPalette.label(" ", Font.PLAIN, 11, ColorPalette.SAND);       // "12 students · 10 seated"

        java.util.concurrent.atomic.AtomicReference<List<Student>> rows = new java.util.concurrent.atomic.AtomicReference<>(List.of());   // the list currently shown
        Runnable fill = () -> {
            try {
                rows.set(STUDENTS.list(room.id()));
            } catch (SQLException ex) {
                Dialogs.error(d, "Database error", ex.getMessage());
                return;
            }
            model.setRowCount(0);
            for (Student s : rows.get()) model.addRow(new Object[]{s.seatNo(), s.lastName(), s.firstName(), s.groupNo()});
            long seated = rows.get().stream().filter(Student::seated).count();
            int total = rows.get().size();
            sub.setText(room.subject() + " " + room.classSection() + "  ·  " + total + (total == 1 ? " student" : " students")
                    + "  ·  " + seated + " seated");
        };
        fill.run();

        // the student on the selected row (the table can be sorted, so ask it for the real row)
        java.util.function.Supplier<Student> picked = () -> {
            int r = table.getSelectedRow();
            return r < 0 ? null : rows.get().get(table.convertRowIndexToModel(r));
        };

        Runnable edit = () -> {
            Student s = picked.get();
            if (s == null) return;
            String[] n = editName(d, "Edit student", s.firstName(), s.lastName());
            if (n == null) return;
            try { STUDENTS.rename(s.id(), n[0], n[1]); } catch (SQLException | IllegalArgumentException ex) { fail(d, ex); }
            fill.run();
            onChange.run();
        };

        JButton add = new ColorPalette.Btn("ADD STUDENTS", true);
        add.addActionListener(e -> {
            try { if (addStudents(d, room) > 0) { fill.run(); onChange.run(); } } catch (SQLException | IllegalArgumentException ex) { fail(d, ex); }
        });
        JButton editBtn = new ColorPalette.Btn("EDIT", false);
        editBtn.addActionListener(e -> edit.run());
        JButton del = new ColorPalette.Btn("DELETE", false);
        del.addActionListener(e -> {
            Student s = picked.get();
            if (s == null) return;
            if (!Dialogs.confirm(d, "Delete student", "Delete " + s.fullName() + " from this class?\nThis cannot be undone.", "DELETE", "CANCEL", true)) return;
            try { STUDENTS.delete(s.id()); } catch (SQLException ex) { fail(d, ex); }
            fill.run();
            onChange.run();
        });
        JButton close = new ColorPalette.Btn("CLOSE", false);
        close.addActionListener(e -> d.dispose());

        // EDIT and DELETE only work on a chosen student, so they stay greyed out until one is picked
        Runnable syncButtons = () -> {
            boolean on = table.getSelectedRow() >= 0;
            editBtn.setEnabled(on);
            del.setEnabled(on);
        };
        table.getSelectionModel().addListSelectionListener(e -> syncButtons.run());
        syncButtons.run();

        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (e.getClickCount() == 2) edit.run(); }
        });

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        buttons.add(add); buttons.add(editBtn); buttons.add(del); buttons.add(close);

        // ---------- navy header, same look as the classroom pop-ups ----------
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(ColorPalette.label("STUDENT LIST", Font.BOLD, 16, Color.WHITE));
        titles.add(sub);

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

        // ---------- body: the table, then a small tip ----------
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createLineBorder(ColorPalette.TAUPE, 1));
        sp.getViewport().setBackground(Color.WHITE);
        sp.setPreferredSize(new Dimension(500, 320));
        JLabel tip = ColorPalette.label("Click a heading to sort  ·  double-click a student to edit", Font.PLAIN, 10, ColorPalette.TAUPE);

        JPanel body = new JPanel(new BorderLayout(0, 6));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(14, 20, 6, 20));
        body.add(sp, BorderLayout.CENTER);
        body.add(tip, BorderLayout.SOUTH);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createEmptyBorder(6, 20, 16, 20));
        footer.add(buttons, BorderLayout.CENTER);

        d.setContentPane(RoundedDialog.shell(header, body, footer));
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.pack();
        d.setLocationRelativeTo(parent);
        d.setVisible(true);
    }

    /** Table body cell: padded, shaded in stripes, and "—" where there is no value (no seat / no group yet). */
    private static final class Cell extends javax.swing.table.DefaultTableCellRenderer {
        private final int align;
        Cell(int align) { this.align = align; }

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean selected, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, v, selected, false, row, col);
            setHorizontalAlignment(align);
            setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 14));
            if (v == null) { setText("—"); setForeground(new Color(0x9A9484)); }
            else setForeground(ColorPalette.NAVY);
            setBackground(selected ? ColorPalette.SAND : row % 2 == 0 ? Color.WHITE : new Color(0xFAF9F5));
            return this;
        }
    }

    /** Table heading: sand strip with small blue capitals and a sort arrow on the sorted column. */
    private static final class Head extends javax.swing.table.DefaultTableCellRenderer {
        private final int align;
        Head(int align) { this.align = align; }

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean selected, boolean focus, int row, int col) {
            String text = String.valueOf(v);
            RowSorter<?> rs = t.getRowSorter();
            if (rs != null && !rs.getSortKeys().isEmpty() && rs.getSortKeys().get(0).getColumn() == t.convertColumnIndexToModel(col))
                text += rs.getSortKeys().get(0).getSortOrder() == SortOrder.ASCENDING ? "  ▲" : "  ▼";
            super.getTableCellRendererComponent(t, text, false, false, row, col);
            setHorizontalAlignment(align);
            setOpaque(true);
            setBackground(ColorPalette.SAND);
            setForeground(ColorPalette.BLUE);
            setFont(ColorPalette.font(Font.BOLD, 11));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, ColorPalette.TAUPE),
                    BorderFactory.createEmptyBorder(0, 14, 0, 14)));
            return this;
        }
    }

    // ---------- edit layout ----------

    /** Returns true if the layout was changed. */
    public static boolean layout(Component parent, Classroom room) throws SQLException {
        Stepper rows = new Stepper(room.rows(), 1, Validator.MAX_GRID);
        Stepper cols = new Stepper(room.cols(), 1, Validator.MAX_GRID);
        JPanel p = Dialogs.stack();
        p.add(Dialogs.labeled("Rows (front to back)", rows));
        p.add(Box.createVerticalStrut(12));
        p.add(Dialogs.labeled("Seats per row", cols));
        p.add(Box.createVerticalStrut(8));
        p.add(Dialogs.note("Up to " + Validator.MAX_GRID + " rows and " + Validator.MAX_GRID + " seats per row."));
        if (!Dialogs.form(parent, "Edit layout", p, "OK", null)) return false;

        int r = rows.getValue(), c = cols.getValue();
        if (r == room.rows() && c == room.cols()) return false;

        int losing = STUDENTS.countLosingSeats(room.id(), r, c);
        if (losing > 0 && !Dialogs.confirm(parent, "Edit layout",
                losing + " student(s) sit in seats that will no longer exist.\nThey stay in the class but lose their seat. Continue?",
                "CONTINUE", "CANCEL", true)) return false;

        CLASSROOMS.setLayout(room.id(), r, c);
        return true;
    }

    // ---------- groups ----------

    /** Asks how many groups. Returns null if cancelled or there are too few students. */
    public static Integer askGroupCount(Component parent, int studentCount) {
        if (studentCount < 2) {
            Dialogs.message(parent, "Create groups", "Add at least 2 students first.");
            return null;
        }
        Stepper n = new Stepper(Math.min(4, studentCount), 2, Math.min(studentCount, Validator.MAX_GROUPS));
        JPanel p = Dialogs.stack();
        p.add(Dialogs.line("Split " + studentCount + " students into how many groups?"));
        p.add(Box.createVerticalStrut(12));
        p.add(Dialogs.labeled("Number of groups", n));
        p.add(Box.createVerticalStrut(8));
        p.add(Dialogs.note("Maximum of " + Validator.MAX_GROUPS + " groups."));
        if (!Dialogs.form(parent, "Create groups", p, "CREATE", null)) return null;
        return n.getValue();
    }

    private static void fail(Component parent, Exception ex) {
        Dialogs.error(parent, "Database error", ex.getMessage());
    }
}
