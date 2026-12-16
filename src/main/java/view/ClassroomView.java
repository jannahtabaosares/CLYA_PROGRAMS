package view;

/**
 *
 * @author markjimuel
 */

import controller.ClassroomController;
import controller.StudentController;
import model.Classroom;
import model.Seat;
import model.Student;
import util.Session;
import util.Validator;
import view.ClassroomSidebar.Mode;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


public final class ClassroomView extends JPanel {
    private static final int GAP = 12, AISLE = 40;

    private final ClassroomController classrooms = new ClassroomController();
    private final StudentController students = new StudentController();

    private final Runnable onBack;
    private final JLabel title = ColorPalette.label("", Font.BOLD, 16, Color.WHITE);
    private final JLabel info = ColorPalette.label(" ", Font.PLAIN, 12, ColorPalette.BLUE);
    private final JPanel seatGrid = new JPanel(new GridBagLayout());
    private final JLabel instructor = ColorPalette.label("", Font.BOLD, 10, ColorPalette.NAVY);

    private final JPanel scrim = new JPanel() {                 // dark film behind the open menu
        @Override protected void paintComponent(Graphics g) {
            g.setColor(new Color(0, 0, 0, 90));
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    };
    private final ClassroomSidebar sidebar;

    private Classroom room;                                     // the classroom on screen
    private Mode mode = Mode.STUDENTS;
    private List<Seat> seats = List.of();                      // every seat of the room, in order
    private final Map<Integer, Student> bySeat = new HashMap<>();
    private int totalStudents, groupCount;

    public ClassroomView(Runnable onBack) {
        this.onBack = onBack;
        setLayout(new BorderLayout());
        setBackground(ColorPalette.PAPER);

        // ---------- the normal screen ----------
        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(ColorPalette.PAPER);

        MenuButton menu = new MenuButton(this::openMenu);
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(ColorPalette.NAVY);
        header.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        title.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(menu, BorderLayout.WEST);
        header.add(title, BorderLayout.CENTER);
        header.add(Box.createHorizontalStrut(menu.getPreferredSize().width), BorderLayout.EAST);   // keeps the title centred
        content.add(header, BorderLayout.NORTH);

        JLabel front = ColorPalette.label("FRONT", Font.BOLD, 14, Color.WHITE);
        front.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel frontBar = new ColorPalette.Round(ColorPalette.BLUE, 10);
        frontBar.setLayout(new BorderLayout());
        frontBar.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        frontBar.add(front);

        JPanel desk = new ColorPalette.Round(ColorPalette.SAND, 12);
        desk.setLayout(new BorderLayout());
        desk.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
        desk.setPreferredSize(new Dimension(110, 56));
        instructor.setHorizontalAlignment(SwingConstants.CENTER);
        instructor.setVerticalAlignment(SwingConstants.CENTER);
        desk.add(instructor, BorderLayout.CENTER);
        desk.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        desk.setToolTipText("Click to change the teacher's name");
        MouseAdapter editTeacherClick = new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { editTeacher(); }
        };
        desk.addMouseListener(editTeacherClick);
        instructor.addMouseListener(editTeacherClick);
        JPanel deskRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        deskRow.setOpaque(false);
        deskRow.add(desk);

        info.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(frontBar, BorderLayout.NORTH);
        top.add(deskRow, BorderLayout.CENTER);
        top.add(info, BorderLayout.SOUTH);

        seatGrid.setOpaque(false);
        JPanel gridHolder = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        gridHolder.setOpaque(false);
        gridHolder.add(seatGrid);

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));
        body.add(top, BorderLayout.NORTH);
        body.add(gridHolder, BorderLayout.CENTER);

        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        content.add(scroll, BorderLayout.CENTER);

        // ---------- sidebar on top: three layers (screen, dark film, menu) ----------
        sidebar = new ClassroomSidebar(new ClassroomSidebar.Actions() {
            @Override public void close()         { closeMenu(); }
            @Override public void showMode(Mode m) { setMode(m); }
            @Override public void editLayout()    { closeMenu(); run(() -> { if (StudentDialog.layout(ClassroomView.this, room)) reload(); }); }
            @Override public void export()        { closeMenu(); ExportImportDialog.exportDialog(ClassroomView.this, room, deskName(), mode); }
            @Override public void addStudents()   { closeMenu(); run(() -> { if (StudentDialog.addStudents(ClassroomView.this, room) > 0) reload(); }); }
            @Override public void sortAZ()        { closeMenu(); ClassroomView.this.sortAZ(); }
            @Override public void studentList()   { closeMenu(); run(() -> StudentDialog.studentList(ClassroomView.this, room, ClassroomView.this::reload)); }
            @Override public void createGroups()  { closeMenu(); ClassroomView.this.createGroups(); }
            @Override public void resetGroups()   { closeMenu(); ClassroomView.this.resetGroups(); }
            @Override public void clear()         { closeMenu(); clearSeats(); }
            @Override public void home()          { closeMenu(); onBack.run(); }
        });

        scrim.setOpaque(false);
        scrim.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { closeMenu(); }   // click outside the menu = close it
        });
        scrim.setVisible(false);
        sidebar.setVisible(false);

        JLayeredPane layers = new JLayeredPane();
        layers.setLayout(new LayoutManager() {
            @Override public void addLayoutComponent(String n, Component c) { }
            @Override public void removeLayoutComponent(Component c) { }
            @Override public Dimension preferredLayoutSize(Container p) { return content.getPreferredSize(); }
            @Override public Dimension minimumLayoutSize(Container p) { return content.getMinimumSize(); }
            @Override public void layoutContainer(Container p) {
                int w = p.getWidth(), h = p.getHeight();
                content.setBounds(0, 0, w, h);
                scrim.setBounds(0, 0, w, h);
                sidebar.setBounds(0, 0, ClassroomSidebar.PANEL_WIDTH, h);
            }
        });
        layers.add(content, JLayeredPane.DEFAULT_LAYER);
        layers.add(scrim, JLayeredPane.PALETTE_LAYER);
        layers.add(sidebar, JLayeredPane.MODAL_LAYER);
        add(layers, BorderLayout.CENTER);

        // Esc closes the menu
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "closeMenu");
        getActionMap().put("closeMenu", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { closeMenu(); }
        });
    }

    /** Call when a classroom card is clicked. */
    public void open(Classroom c) {
        this.room = c;
        this.mode = Mode.STUDENTS;
        sidebar.select(mode);
        closeMenu();
        title.setText(c.subject().toUpperCase() + "  —  " + c.classSection());
        reload();
    }

    // ---------- menu open / close ----------
    private void openMenu() {
        sidebar.select(mode);
        scrim.setVisible(true);
        sidebar.setVisible(true);
        repaint();
    }

    private void closeMenu() {
        scrim.setVisible(false);
        sidebar.setVisible(false);
        repaint();
    }

    private void setMode(Mode m) {
        mode = m;
        closeMenu();
        updateInfo();
        seatGrid.repaint();
    }

    /** The name on the teacher's desk: this classroom's teacher, or the login name if none was saved. */
    private String deskName() { return room.teacherOr(Session.teacher()); }

    private void editTeacher() {
        JTextField f = new ColorPalette.Field(20);
        f.setText(deskName());
        JPanel p = Dialogs.stack();
        p.add(Dialogs.labeled("Teacher name for this classroom", f));
        p.add(Box.createVerticalStrut(6));
        p.add(Dialogs.note("Shown on the teacher's desk, on the classroom card and when printing."));
        if (!Dialogs.form(this, "Teacher's desk", p, "SAVE", f)) return;
        String name = f.getText().trim();                      // cleared: the controller goes back to the login name
        String problem = name.isEmpty() ? null : Validator.teacherName(name);
        if (problem != null) {
            Dialogs.message(this, "Teacher's desk", problem);
            return;
        }
        run(() -> { classrooms.setTeacherName(room.id(), name); reload(); });
    }

    // ---------- tools ----------
    @FunctionalInterface private interface Task { void run() throws Exception; }

    /** Runs a database task; any error becomes a message box instead of a crash. */
    private void run(Task t) {
        try { t.run(); } catch (Exception ex) { error(ex); }
    }

    private boolean sure(String text, String title) { return sure(text, title, false); }

    /** danger = the YES button is red (it empties or deletes something). */
    private boolean sure(String text, String title, boolean danger) {
        return Dialogs.confirm(this, title, text, "YES", "NO", danger);
    }

    private void sortAZ() {
        if (!sure("Seat everyone in A-Z order by last name?\nThis rearranges all students.", "Sort A-Z")) return;
        run(() -> { students.sortAZ(room.id()); reload(); });
    }

    private void clearSeats() {
        if (!sure("Take everyone off their seat?\nStudents stay in the class.", "Clear seats", true)) return;
        run(() -> { students.clearSeats(room.id()); reload(); });
    }

    private void createGroups() {
        run(() -> {
            Integer n = StudentDialog.askGroupCount(this, students.list(room.id()).size());
            if (n == null) return;
            students.createGroups(room.id(), n);
            mode = Mode.GROUPS;                               // show the result straight away
            reload();
        });
    }

    private void resetGroups() {
        if (!sure("Remove everyone from their group?", "Reset groups", true)) return;
        run(() -> { students.resetGroups(room.id()); reload(); });
    }

    // ---------- reading the database and drawing ----------

    /** Reads the database again and redraws every seat. */
    private void reload() {
        try {
            room = classrooms.get(room.id());                 // rows/cols may have changed
            instructor.setText("<html><div style='text-align:center'>" + escape(deskName().toUpperCase()) + "</div></html>");
            List<Student> all = students.list(room.id());
            seats = students.seats(room, all);
            bySeat.clear();
            Set<Integer> groups = new HashSet<>();
            for (Student s : all) {
                if (s.seated()) bySeat.put(s.seatNo(), s);
                if (s.groupNo() != null) groups.add(s.groupNo());
            }
            totalStudents = all.size();
            groupCount = groups.size();
        } catch (SQLException ex) {
            error(ex);
            return;
        }

        seatGrid.removeAll();
        int aisleAfter = room.cols() / 2;                     // walkway down the middle, like the mockup
        for (int r = 0; r < room.rows(); r++) {
            for (int col = 0; col < room.cols(); col++) {
                int seatNo = r * room.cols() + col + 1;       // 1..rows*cols, left to right, front to back
                GridBagConstraints gc = new GridBagConstraints();
                gc.gridx = col;
                gc.gridy = r;
                int left = (col == aisleAfter && aisleAfter > 0) ? AISLE : GAP / 2;
                gc.insets = new Insets(GAP / 2, left, GAP / 2, GAP / 2);
                seatGrid.add(new SeatButton(seats.get(seatNo - 1), () -> mode, seatGrid,
                        s -> seatClicked(s.number(), s.student()), this::seatDropped), gc);
            }
        }
        updateInfo();
        seatGrid.revalidate();
        seatGrid.repaint();
    }

    private void updateInfo() {
        int seats = room.capacity(), seated = bySeat.size();
        info.setText(switch (mode) {
            case EMPTY_SEATS -> (seats - seated) + " of " + seats + " seats are empty";
            case GROUPS -> groupCount == 0 ? "No groups yet. Open the menu and choose Create Groups."
                                           : groupCount + " groups · colour = group";
            default -> seated + " of " + totalStudents + " students seated · " + seats + " seats";
        });
    }

    // ---------- seat actions ----------
    private void seatClicked(int seatNo, Student s) {
        if (s != null) { profile(s); return; }
        run(() -> {
            List<Student> waiting = students.list(room.id()).stream().filter(x -> !x.seated()).toList();
            if (waiting.isEmpty()) { newStudentAt(seatNo); return; }

            String[] names = new String[waiting.size() + 1];
            names[0] = "+ New student…";
            for (int i = 0; i < waiting.size(); i++) names[i + 1] = waiting.get(i).fullName();
            JComboBox<String> box = new ColorPalette.Combo(names);
            box.setPreferredSize(new Dimension(320, 38));
            JPanel p = Dialogs.stack();
            p.add(Dialogs.labeled("Who sits in seat " + seatNo + "?", box));
            if (!Dialogs.form(this, "Seat a student", p, "OK", box)) return;

            int pick = box.getSelectedIndex();
            if (pick == 0) newStudentAt(seatNo);
            else { students.moveToSeat(waiting.get(pick - 1).id(), seatNo); reload(); }
        });
    }

    private void newStudentAt(int seatNo) throws SQLException {
        String[] n = StudentDialog.editName(this, "New student — seat " + seatNo, "", "");
        if (n == null) return;
        students.add(room.id(), n[0], n[1], seatNo);
        reload();
    }

    private void seatDropped(Student mover, int toSeat) {
        run(() -> { students.moveToSeat(mover.id(), toSeat); reload(); });      // swaps if someone is sitting there
    }

    private void profile(Student s) {
        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(this), "Student profile", Dialog.ModalityType.APPLICATION_MODAL);
        RoundedDialog.prepare(d);

        JLabel head = ColorPalette.label("STUDENT PROFILE", Font.BOLD, 13, Color.WHITE);
        head.setHorizontalAlignment(SwingConstants.CENTER);
        head.setBorder(BorderFactory.createEmptyBorder(12, 0, 12, 0));
        JPanel header = new JPanel(new BorderLayout());
        header.add(head);

        JLabel avatar = new JLabel(new SeatButton.Avatar(s, 110));
        JLabel name = ColorPalette.label(s.fullName().toUpperCase(), Font.BOLD, 14, ColorPalette.NAVY);
        JLabel seat = ColorPalette.label("Seat " + s.seatNo() + (s.groupNo() != null ? "  ·  Group " + s.groupNo() : ""),
                Font.PLAIN, 12, ColorPalette.BLUE);

        JButton edit = new ColorPalette.Btn("EDIT NAME", true);
        edit.addActionListener(e -> {
            String[] n = StudentDialog.editName(d, "Edit student", s.firstName(), s.lastName());
            if (n == null) return;
            run(() -> { students.rename(s.id(), n[0], n[1]); d.dispose(); reload(); });
        });
        JButton photo = new ColorPalette.Btn(s.photo() == null ? "ADD PHOTO" : "CHANGE PHOTO", true);
        photo.addActionListener(e -> {
            byte[] p = StudentDialog.choosePhoto(d, s.fullName());
            if (p == null) return;
            run(() -> { students.setPhoto(s.id(), p); d.dispose(); reload(); reopen(s); });
        });
        JButton noPhoto = new ColorPalette.Btn("REMOVE PHOTO", false);
        noPhoto.setEnabled(s.photo() != null);
        noPhoto.addActionListener(e -> run(() -> { students.setPhoto(s.id(), null); d.dispose(); reload(); reopen(s); }));
        JButton off = new ColorPalette.Btn("REMOVE FROM SEAT", false);
        off.addActionListener(e -> run(() -> { students.unseat(s.id()); d.dispose(); reload(); }));
        JButton del = new ColorPalette.Btn("DELETE STUDENT", false);
        del.addActionListener(e -> {
            if (!Dialogs.confirm(d, "Delete student", "Delete " + s.fullName() + " from this class?\nThis cannot be undone.", "DELETE", "CANCEL", true)) return;
            run(() -> { students.delete(s.id()); d.dispose(); reload(); });
        });
        JButton close = new ColorPalette.Btn("CLOSE", false);
        close.addActionListener(e -> d.dispose());

        JPanel buttons = new JPanel(new GridLayout(3, 2, 8, 8));
        buttons.setOpaque(false);
        buttons.add(edit); buttons.add(photo); buttons.add(off); buttons.add(noPhoto); buttons.add(del); buttons.add(close);

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        center.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        for (JComponent c : new JComponent[]{avatar, name, seat, buttons}) {
            c.setAlignmentX(Component.CENTER_ALIGNMENT);
            center.add(c);
            center.add(Box.createVerticalStrut(10));
        }

        JPanel footer = new JPanel();
        footer.setOpaque(false);
        d.setContentPane(RoundedDialog.shell(header, center, footer));
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.pack();
        d.setLocationRelativeTo(this);
        d.setVisible(true);
    }

    /** After the photo changed: show the student's profile again with the new picture. */
    private void reopen(Student old) {
        Student fresh = old.seatNo() == null ? null : bySeat.get(old.seatNo());
        if (fresh != null && fresh.id() == old.id()) profile(fresh);
    }

    private void error(Exception ex) {
        Dialogs.error(this, "Database error", ex.getMessage());
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ---------- pieces ----------

    /** The three-line menu button in the header. */
    private static final class MenuButton extends JComponent {
        MenuButton(Runnable onClick) {
            setPreferredSize(new Dimension(40, 32));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("Menu");
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
            });
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            ColorPalette.aa(g);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int y : new int[]{9, 16, 23}) g.drawLine(8, y, 30, y);
            g.dispose();
        }
    }
}
