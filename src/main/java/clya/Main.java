package clya;

/**
 *
 * @author markjimuel
 */

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;

import controller.ClassroomController;
import util.AppIcon;
import util.Session;
import view.ClassroomView;
import view.DashboardView;
import view.LoadingView;
import view.LoginView;

public class Main {

    private static final ClassroomController CLASSROOMS = new ClassroomController();

    public static void main(String[] args) {
        UIManager.put("ScrollBarUI", view.ScrollBar.class.getName());   // every scroll bar in the app
        UIManager.put("ScrollBar.width", 10);
        SwingUtilities.invokeLater(Main::launch);
    }

    private static void launch() {
        // ready[0] = animation finished, ready[1] = database ready
        final boolean[] ready = {false, false};
        final String[] teacher = {null};
        final LoadingView[] loading = new LoadingView[1];

        // runs each time one of the two things finishes; acts only when BOTH are done
        Runnable proceed = () -> {
            if (!(ready[0] && ready[1])) return;
            if (teacher[0] == null) showLogin();
            else { Session.setTeacher(teacher[0]); showDashboard(); }
            loading[0].dispose();            // close the loading window after the next one is up
        };

        // 1. the animated loading window
        loading[0] = new LoadingView(() -> { ready[0] = true; proceed.run(); });
        loading[0].startLoading();

        // 2. meanwhile, do the real startup work in the background
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() throws Exception {
                CLASSROOMS.init();                  // step 1: open the data file and make sure the tables exist
                loading[0].stepDone();

                CLASSROOMS.count(false);            // step 2: load classrooms
                loading[0].stepDone();

                String t = CLASSROOMS.savedTeacher();  // step 3: load the saved teacher (null if none yet)
                loading[0].stepDone();
                return t;
            }
            @Override protected void done() {
                try {
                    teacher[0] = get();
                    ready[1] = true;
                    proceed.run();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    view.Dialogs.error(loading[0], "Database error",
                            "Could not open the CLYA data file:\n" + CLASSROOMS.dataFile() + "\n\n" + cause.getMessage());
                    System.exit(1);
                }
            }
        }.execute();
    }

    // ---------- login window: no title bar, no buttons ----------
    private static void showLogin() {
        JFrame f = new JFrame("CLYA");
        AppIcon.apply(f);
        f.setUndecorated(true);                          // must come before the window is shown
        f.setBackground(new Color(0, 0, 0, 0));                          // must come before the window is shown
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.setSize(560, 460);
        f.setResizable(false);
        f.setLocationRelativeTo(null);

        LoginView panel = new LoginView(name -> {
            try {
                CLASSROOMS.login(name);                  // checks the name, saves it and remembers it for this session
                showDashboard();                         // open the dashboard first...
                f.dispose();                             // ...then close the login window
            } catch (java.sql.SQLException | IllegalArgumentException ex) {
                view.Dialogs.error(f, "Database error", ex.getMessage());
            }
        });

        // drag the window by clicking anywhere on the background or card (not on the text box or button)
        final Point[] grab = {null};
        panel.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { grab[0] = e.getPoint(); }
        });
        panel.addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseDragged(MouseEvent e) {
                Point screen = e.getLocationOnScreen();
                f.setLocation(screen.x - grab[0].x, screen.y - grab[0].y);
            }
        });

        // optional: Esc quits the app (delete these 4 lines if you don't want it)
        panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "quit");
        panel.getActionMap().put("quit", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { System.exit(0); }
        });

        f.setContentPane(panel);
        f.setVisible(true);
    }

    // ---------- dashboard window: normal title bar, maximised ----------
    /** Placeholder until we build the real dashboard in Stage 4. */
    // ---------- Main window: dashboard + classroom screen ----------
        private static void showDashboard() {
            JFrame frame = new JFrame("CLYA");
            AppIcon.apply(frame);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setMinimumSize(new Dimension(960, 640));
            frame.setExtendedState(JFrame.MAXIMIZED_BOTH);

            CardLayout cards = new CardLayout();
            JPanel root = new JPanel(cards);

            final DashboardView[] dash = new DashboardView[1];
            ClassroomView room = new ClassroomView(() -> {      // "← Dashboard" button
                dash[0].refresh();
                cards.show(root, "dash");
            });
            dash[0] = new DashboardView(c -> {      // a classroom card was clicked
                room.open(c);
                cards.show(root, "classroom");
            });

            root.add(dash[0], "dash");
            root.add(room, "classroom");
            dash[0].refresh();

            frame.setContentPane(root);
            frame.setVisible(true);
        }

}