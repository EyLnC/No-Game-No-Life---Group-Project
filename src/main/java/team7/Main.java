package team7;

import java.io.IOException;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import team7.gui.GameFrame;
import team7.net.GameClient;
import team7.net.GameServer;

/**
 * Entry point. Asks how to play:
 *
 *   Host a game  - starts the server inside this program, then joins it.
 *   Join a game  - connects to a friend who is hosting (type their IP).
 *   Local        - the original one-screen game, no network.
 */
public class Main {

    private static final String TITLE = "Team 7 · Snakes & Ladders";

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::launch);
    }

    private static void launch() {
        String[] modes = {"Host a game", "Join a game", "Local (one screen)"};
        int choice = JOptionPane.showOptionDialog(null,
                "How do you want to play?", TITLE,
                JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
                null, modes, modes[0]);

        if (choice == 2) {
            new GameFrame();
            return;
        }
        if (choice < 0) {
            return; // dialog closed
        }

        int port = GameServer.DEFAULT_PORT;
        String host;
        String shareAddress = null;

        if (choice == 0) {
            try {
                GameServer.startInBackground(port);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null,
                        "Could not open port " + port + ".\n"
                        + "Is another game already hosting on this computer?\n\n" + e.getMessage(),
                        TITLE, JOptionPane.ERROR_MESSAGE);
                return;
            }
            host = "localhost"; // the host plays too, through its own server
            shareAddress = GameServer.lanAddress();
        } else {
            host = JOptionPane.showInputDialog(null,
                    "Host's IP address (shown in the host's chat panel):", "localhost");
            if (host == null || host.isBlank()) {
                return;
            }
            host = host.trim();
        }

        String nickname = JOptionPane.showInputDialog(null, "Your nickname:", TITLE,
                JOptionPane.QUESTION_MESSAGE);
        if (nickname == null) {
            return;
        }

        GameFrame frame = GameFrame.forNetwork();
        try {
            GameClient client = new GameClient(host, port, frame);
            if (shareAddress != null) {
                frame.appendChatLog("You are hosting. Others join with: " + shareAddress);
            }
            frame.attach(client, nickname);
        } catch (IOException e) {
            frame.dispose();
            JOptionPane.showMessageDialog(null,
                    "Could not reach " + host + ":" + port + ".\n"
                    + "Check the IP, that the host has started, and that you are on the same Wi-Fi.",
                    TITLE, JOptionPane.ERROR_MESSAGE);
        }
    }
}
