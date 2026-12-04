package team7;

import java.net.BindException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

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

                    shareAddress = GameServer.shareAddress(settings.port());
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

                    Throwable cause = exception.getCause() == null
                            ? exception
                            : exception.getCause();
                    String reason = connectionFailureMessage(cause, settings);

                    form.busy(false, reason);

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

    private static String connectionFailureMessage(
            Throwable problem,
            JoinPanel.Settings settings) {

        if (problem instanceof BindException) {
            return "Cannot start the server on port " + settings.port()
                    + ". The port may already be in use; choose another port.";
        }

        if (problem instanceof UnknownHostException) {
            return "The host address is not valid: " + settings.host() + ".";
        }

        if (problem instanceof SocketTimeoutException) {
            return "Connection timed out. Check the IP, same Wi-Fi network, "
                    + "and firewall TCP port " + settings.port() + ".";
        }

        if (problem instanceof ConnectException) {
            return "The server refused the connection. Check that it is running, "
                    + "the IP and port are correct, and TCP port "
                    + settings.port() + " is allowed in the firewall.";
        }

        String details = problem.getMessage();
        return details == null || details.isBlank()
                ? "Connection failed. Check the IP, port and firewall."
                : "Connection failed: " + details;
    }
}
