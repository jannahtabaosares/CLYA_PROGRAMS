package view;

/**
 *
 * @author markjimuel
 */

import controller.ClassroomController;
import model.Classroom;
import util.ClyaFile;
import util.Session;
import view.ClassroomSidebar.Mode;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;

/**
 * Everything about moving a classroom out of CLYA and into CLYA:
 *  - a CLYA file (.clya) that another device can import
 *  - a printable PDF / PNG picture of the seating layout
 */
public final class ExportImportDialog {
    private ExportImportDialog() {}

    private static final ClassroomController CLASSROOMS = new ClassroomController();

    // =====================================================================
    //  Export / Print window
    // =====================================================================

    @FunctionalInterface private interface Job { void run() throws Exception; }

    public static void exportDialog(Component parent, Classroom room, String teacher, Mode mode) {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        JDialog d = new JDialog(owner, "Export / Print", Dialog.ModalityType.APPLICATION_MODAL);
        RoundedDialog.prepare(d);

        JPanel list = new JPanel(new GridLayout(0, 1, 0, 10));
        list.setOpaque(false);
        list.add(option(d, parent, "CLYA FILE", true,
                "Send to another device and import it there (keeps layout, students, seats and groups).",
                () -> saveClya(parent, room, teacher)));
        list.add(option(d, parent, "PDF", false,
                "Save the seating layout as a PDF you can print or share.",
                () -> savePdf(parent, room, teacher, mode)));
        list.add(option(d, parent, "PICTURE (PNG)", false,
                "Save the seating layout as an image.",
                () -> savePng(parent, room, teacher, mode)));

        JButton close = new ColorPalette.Btn("CLOSE", false);
        close.addActionListener(e -> d.dispose());
        close.setPreferredSize(new Dimension(110, 38));
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        south.setOpaque(false);
        south.setBorder(BorderFactory.createEmptyBorder(0, 20, 18, 20));
        south.add(close);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        body.add(list);

        d.setContentPane(RoundedDialog.shell(
                Dialogs.header("Export / Print", room.subject() + " " + room.classSection(), d::dispose), body, south));
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.pack();
        d.setLocationRelativeTo(parent);
        d.setVisible(true);
    }

    /** One row of the window: a button and a short explanation. The window closes first, then the job runs. */
    private static JComponent option(JDialog d, Component parent, String text, boolean primary, String help, Job job) {
        JButton b = new ColorPalette.Btn(text, primary);
        b.setPreferredSize(new Dimension(190, 36));
        b.addActionListener(e -> {
            d.dispose();
            try {
                job.run();
            } catch (Exception ex) {
                String msg = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                Dialogs.error(parent, "Export", "Could not complete the export:\n" + msg);
            }
        });
        JLabel l = new JLabel("<html><div style='width:250px'>" + help + "</div></html>");
        l.setFont(ColorPalette.font(Font.PLAIN, 12));
        l.setForeground(ColorPalette.BLUE);
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        row.add(b, BorderLayout.WEST);
        row.add(l, BorderLayout.CENTER);
        return row;
    }

    // ---------- the jobs ----------

    private static void saveClya(Component parent, Classroom room, String teacher) throws SQLException, IOException {
        File f = chooseSave(parent, "Save CLYA file", baseName(room) + "." + ClyaFile.EXTENSION,
                "CLYA classroom file (*.clya)", ClyaFile.EXTENSION);
        if (f == null) return;
        ClyaFile.Snapshot snap = CLASSROOMS.snapshot(room.id());
        if (snap.teacher().isBlank()) snap = snap.withTeacher(teacher);          // same name as shown on the desk
        ClyaFile.write(f.toPath(), snap);
        Dialogs.message(parent, "Export",
                "Saved " + snap.students().size() + " students and the seat layout to\n" + f.getPath()
                        + "\n\nSend this file to the other device, open CLYA there and press IMPORT on the My Classroom screen.");
    }

    private static void savePdf(Component parent, Classroom room, String teacher, Mode mode) throws SQLException, IOException {
        File f = chooseSave(parent, "Save seating chart as PDF", baseName(room) + "_seating.pdf", "PDF document (*.pdf)", "pdf");
        if (f == null) return;
        SeatingPrint.Chart chart = new SeatingPrint.Chart(CLASSROOMS.snapshot(room.id()), teacher, mode);
        SeatingPrint.savePdf(chart, f.toPath(), room.subject() + " " + room.classSection() + " seating chart");
        Dialogs.message(parent, "Export", "Saved the seating chart to\n" + f.getPath());
    }

    private static void savePng(Component parent, Classroom room, String teacher, Mode mode) throws SQLException, IOException {
        File f = chooseSave(parent, "Save seating chart as picture", baseName(room) + "_seating.png", "PNG picture (*.png)", "png");
        if (f == null) return;
        SeatingPrint.savePng(new SeatingPrint.Chart(CLASSROOMS.snapshot(room.id()), teacher, mode), f.toPath());
        Dialogs.message(parent, "Export", "Saved the seating chart to\n" + f.getPath());
    }

    // =====================================================================
    //  Import
    // =====================================================================

    /** Lets the teacher pick a .clya file and adds it as a NEW classroom. Returns true if one was added. */
    public static boolean importClassroom(Component parent) {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Import a CLYA classroom file");
        fc.setFileFilter(new FileNameExtensionFilter("CLYA classroom file (*.clya)", ClyaFile.EXTENSION));
        if (fc.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) return false;
        File f = fc.getSelectedFile();

        ClyaFile.Result result;
        try {
            result = ClyaFile.read(f.toPath());
        } catch (ClyaFile.BadFile ex) {
            Dialogs.error(parent, "Import", ex.getMessage());
            return false;
        } catch (IOException ex) {
            Dialogs.error(parent, "Import", "Could not read the file:\n" + ex.getMessage());
            return false;
        }
        ClyaFile.Snapshot s = result.snapshot();

        try {
            if (s.teacher().isBlank()) {                                            // older file: use this device's teacher name
                String mine = Session.teacher();
                if (!mine.isBlank()) s = s.withTeacher(mine);
            }
            StringBuilder ask = new StringBuilder();
            ask.append("Import this classroom?\n\n")
               .append(s.subject()).append(s.section().isBlank() ? "" : "  —  " + s.section()).append('\n')
               .append(s.students().size()).append(" students (").append(s.seated()).append(" seated)  ·  ")
               .append(s.rows()).append(" rows × ").append(s.cols()).append(" seats\n");
            if (CLASSROOMS.exists(s))
                ask.append("\nYou already have a classroom with the same subject, section and school year.\nThe import is added as a separate, new classroom; nothing is overwritten.\n");
            if (!result.warnings().isEmpty()) ask.append('\n').append(String.join("\n", result.warnings())).append('\n');

            if (!Dialogs.confirm(parent, "Import", ask.toString().trim(), "IMPORT", "CANCEL", false)) return false;

            CLASSROOMS.importClassroom(s);
            Dialogs.message(parent, "Import", "Imported \"" + s.subject() + "\" with " + s.students().size() + " students.");
            return true;
        } catch (SQLException | IllegalArgumentException ex) {
            Dialogs.error(parent, "Database error", "Nothing was imported.\n" + ex.getMessage());
            return false;
        }
    }

    // =====================================================================
    //  helpers
    // =====================================================================

    private static String baseName(Classroom room) {
        String base = (room.subject() + "_" + room.classSection()).replaceAll("[^\\p{L}\\p{N}._-]+", "_");
        return base.replaceAll("^_+|_+$", "").isEmpty() ? "classroom" : base.replaceAll("^_+|_+$", "");
    }

    /** Save window with the right extension and an "already exists" check. Returns null if cancelled. */
    private static File chooseSave(Component parent, String title, String suggested, String filterText, String ext) {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle(title);
        fc.setFileFilter(new FileNameExtensionFilter(filterText, ext));
        fc.setSelectedFile(new File(suggested));
        while (true) {
            if (fc.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) return null;
            File f = fc.getSelectedFile();
            if (!f.getName().toLowerCase().endsWith("." + ext)) f = new File(f.getPath() + "." + ext);
            if (!f.exists()) return f;
            int r = Dialogs.choose(parent, "Export", f.getName() + " already exists.\nReplace it, or pick another name?",
                    new String[]{"CANCEL", "NEW NAME", "REPLACE"}, 2);
            if (r == 2) return f;
            if (r != 1) return null;                    // cancelled or closed
            // NEW NAME: show the save window again so another name can be chosen
        }
    }
}
