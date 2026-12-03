package team7;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import team7.gui.GameFrame;
import team7.gui.JoinPanel;
import team7.net.GameClient;
import team7.net.GameServer;

// Opens the name and pawn-selection screen before joining.
public class Main {

    private static JFrame setup;
    private static JoinPanel form;

    // Remember the server during a failed name/pawn retry.
    private static Integer hostedPort;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::launch);
    }

    private static void launch() {
        setup = new JFrame("Team 7 · Take a seat");

        setup.setDefaultCloseOperation(
                JFrame.EXIT_ON_CLOSE
        );

        form = new JoinPanel(Main::enter);

        setup.setContentPane(form);
        setup.setSize(760, 700);
        setup.setLocationRelativeTo(null);
        setup.setVisible(true);
    }

    private static void enter(
            JoinPanel.Settings settings) {

        if (settings.mode().equals(
                "Local (one screen)"
        )) {

            setup.dispose();
            new GameFrame();
            return;
        }

        form.busy(true, "Connecting…");

        GameFrame frame
                = GameFrame.forNetwork();

        frame.setJoinRetry(() -> {
            setup.setVisible(true);

            form.busy(
                    false,
                    "Choose a different name or pawn, then try again."
            );
        });

        // Connect in the background so the setup window stays responsive.
        new SwingWorker<GameClient, Void>() {

            private String shareAddress;

            @Override
            protected GameClient doInBackground()
                    throws Exception {

                boolean hosting
                        = settings.mode().equals(
                                "Host a game"
                        );

                //server is started once, so when name/color error player tries again in the same window
                if (hosting) {
                    if (hostedPort == null) {
                        GameServer.startInBackground(
                                settings.port()
                        );

                        hostedPort = settings.port();

                    } else if (hostedPort.intValue()
                            != settings.port()) {

                        throw new IllegalStateException(
                                "Already hosting on port "
                                + hostedPort
                                + ". Use that port or restart the app."
                        );
                    }

                    shareAddress
                            = GameServer.lanAddress()
                            + ":"
                            + settings.port();
                }

                String address
                        = hosting
                                ? "localhost"
                                : settings.host();

                return new GameClient(
                        address,
                        settings.port(),
                        frame
                );
            }

            @Override
            protected void done() {
                try {
                    GameClient connection = get();

                    if (shareAddress != null) {
                        frame.showShareAddress(
                                shareAddress
                        );
                    }

                    frame.attach(
                            connection,
                            settings.name(),
                            settings.color()
                    );

                    setup.setVisible(false);

                } catch (Exception exception) {
                    frame.cancelConnection();

                    Throwable cause
                            = exception.getCause();

                    String reason
                            = cause == null
                                    ? exception.getMessage()
                                    : cause.getMessage();

                    form.busy(
                            false,
                            "Connection failed. Check the IP and port."
                    );

                    JOptionPane.showMessageDialog(
                            setup,
                            reason,
                            "Cannot join",
                            JOptionPane.ERROR_MESSAGE
                    );
                }
            }

        }.execute();
    }
}
