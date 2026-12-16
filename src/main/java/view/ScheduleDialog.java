package view;

/**
 *
 * @author _parall_el
 */

import model.Classroom;
import util.Session;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.List;

public class ScheduleDialog {
    private ScheduleDialog() {}

    public static void show(Window owner, List<Classroom> rooms) {
        JDialog d = new JDialog(owner, "Teacher Schedule", Dialog.ModalityType.APPLICATION_MODAL);
        RoundedDialog.prepare(d);
        d.setContentPane(build(d::dispose, Session.teacher(), rooms));
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        d.setSize(Math.min(1040, screen.width - 20), Math.min(700, screen.height - 20));
        d.setLocationRelativeTo(owner);
        d.setVisible(true);                
    }


    private static JPanel build(Runnable close, String teacherName, List<Classroom> rooms) {
        //  navy header 
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(ColorPalette.label("TEACHER SCHEDULE", Font.BOLD, 16, Color.WHITE));
        titles.add(ColorPalette.label(teacherName + "  ·  " + rooms.size() + (rooms.size() == 1 ? " classroom" : " classrooms"),
                Font.PLAIN, 11, ColorPalette.SAND));

        JButton x = new JButton("✕");
        x.setFocusPainted(false);
        x.setBorderPainted(false);
        x.setContentAreaFilled(false);
        x.setForeground(Color.WHITE);
        x.setFont(ColorPalette.font(Font.BOLD, 14));
        x.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        x.addActionListener(e -> close.run());
        JPanel xWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        xWrap.setOpaque(false);
        xWrap.add(x);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(ColorPalette.NAVY);
        header.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 12));
        header.add(titles, BorderLayout.WEST);
        header.add(xWrap, BorderLayout.EAST);

        //  body: the weekly timetable 
        WeekGrid week = new WeekGrid(rooms);
        JScrollPane center = new JScrollPane(week);
        center.setColumnHeaderView(week.header());
        center.setBorder(BorderFactory.createLineBorder(new Color(0xE2DED2)));
        center.getVerticalScrollBar().setUnitIncrement(20);
        center.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);

        JButton closeBtn = new ColorPalette.Btn("CLOSE", false);
        closeBtn.setPreferredSize(new Dimension(110, 38));
        closeBtn.addActionListener(e -> close.run());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        bottom.setOpaque(false);
        bottom.add(closeBtn);
        JPanel foot = new JPanel(new BorderLayout(12, 0));
        foot.setOpaque(false);
        if (!week.unscheduled.isEmpty()) {
            JLabel missing = ColorPalette.label("No time set: " + String.join(", ", week.unscheduled), Font.PLAIN, 12, ColorPalette.BLUE);
            missing.setToolTipText(missing.getText());
            missing.setPreferredSize(new Dimension(10, 38));
            foot.add(missing, BorderLayout.CENTER);
        }
        foot.add(bottom, BorderLayout.EAST);

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setBackground(ColorPalette.PAPER);
        body.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        body.add(center, BorderLayout.CENTER);
        body.add(foot, BorderLayout.SOUTH);

        body.setOpaque(false);
        JPanel none = new JPanel();
        none.setOpaque(false);
        return RoundedDialog.shell(header, body, none);
    }
}