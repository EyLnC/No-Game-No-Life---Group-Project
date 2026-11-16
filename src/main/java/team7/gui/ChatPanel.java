package team7.gui;

import java.awt.Color;
import java.awt.FlowLayout;
import java.io.IOException;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import team7.net.ChatClient;
import team7.net.ChatServer;

/**
 * Networked chat. [Module 5 and Module 8 - Eya]
 *
 * GameFrame already builds the chat window: the message log (chatTextArea),
 * the input field (chatInputField) and the Send button. This class does not
 * replace any of that. It adds two things on top:
 *
 *   1. a connection bar (Name / Server / Port / Connect) that sits above the
 *      existing message log, and
 *   2. the network behind it: while connected, messages go to the ChatServer
 *      and everyone's messages come back into the same log.
 *
 * While offline, GameFrame's original local chat keeps working exactly as
 * before - this class stays out of the way.
 *
 * Threading note: ChatClient calls onMessage() and onConnectionChanged() from
 * its receive thread, never from the Swing event thread, so every Swing call
 * made from them goes through SwingUtilities.invokeLater().
 */
public class ChatPanel extends JPanel implements ChatClient.Listener {

    // The widgets GameFrame already built. This class only appends to the log.
    private final JTextArea chatTextArea;
    private final JTextField chatInputField;

    // null while offline.
    private ChatClient chatClient;

    // Connection bar.
    private final JTextField nicknameField;
    private final JTextField hostField;
    private final JTextField portField;
    private final JButton connectButton;
    private final JLabel statusLabel;

    /**
     * Builds the connection bar.
     *
     * @param chatTextArea    GameFrame's existing message log
     * @param chatInputField  GameFrame's existing input field
     * @param defaultNickname the name suggested in the box, may be null
     */
    public ChatPanel(
            JTextArea chatTextArea,
            JTextField chatInputField,
            String defaultNickname
    ) {
        super(new FlowLayout(FlowLayout.LEFT, 6, 3));

        this.chatTextArea = chatTextArea;
        this.chatInputField = chatInputField;

        setOpaque(false);

        nicknameField = new JTextField(
                (defaultNickname == null || defaultNickname.isBlank())
                        ? "Player"
                        : defaultNickname,
                8
        );

        /*
         * 127.0.0.1 means "this computer" on whatever machine runs the game.
         * It is only the starting text: players type the server's real
         * address here at runtime. Leaving it lets one person test alone by
         * opening two game windows.
         */
        hostField = new JTextField("127.0.0.1", 10);

        portField = new JTextField(
                String.valueOf(ChatServer.DEFAULT_PORT),
                5
        );

        connectButton = new JButton("Connect");
        connectButton.addActionListener(event -> toggleConnection());

        statusLabel = new JLabel("Offline (local chat)");
        statusLabel.setForeground(Color.GRAY);

        add(new JLabel("Name:"));
        add(nicknameField);
        add(new JLabel("Server:"));
        add(hostField);
        add(new JLabel("Port:"));
        add(portField);
        add(connectButton);
        add(statusLabel);
    }

    // ==========================================
    // [MODULE 5] Connecting and disconnecting
    // ==========================================

    /**
     * One button, both directions: connect when offline, disconnect when online.
     */
    private void toggleConnection() {

        if (isConnected()) {
            chatClient.disconnect();
            return;
        }

        String host = hostField.getText().trim();
        String nickname = nicknameField.getText().trim();

        if (host.isEmpty()) {
            appendLine("[System] Enter the server address first.");
            return;
        }

        if (nickname.isEmpty()) {
            nickname = "Player";
            nicknameField.setText(nickname);
        }

        int port;

        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            appendLine("[System] The port must be a number.");
            return;
        }

        chatClient = new ChatClient(host, port, nickname, this);

        connectButton.setEnabled(false);
        statusLabel.setText("Connecting...");

        /*
         * connect() blocks until the server answers or the timeout expires.
         * On the Swing event thread that would freeze the whole window, so it
         * runs on a thread of its own.
         */
        new Thread(() -> {

            try {
                chatClient.connect();

            } catch (IOException e) {
                chatClient = null;

                SwingUtilities.invokeLater(() -> {
                    appendLine("[System] Could not reach the server: " + e.getMessage());
                    connectButton.setEnabled(true);
                    statusLabel.setText("Offline (local chat)");
                    statusLabel.setForeground(Color.GRAY);
                });
            }

        }, "chat-connect").start();
    }

    public boolean isConnected() {
        return chatClient != null && chatClient.isConnected();
    }

    // ==========================================
    // [MODULE 8] Sending
    // ==========================================

    /**
     * Sends one message to the server. GameFrame.executeSendMessage() calls
     * this while connected.
     *
     * The message is NOT printed locally here. The server stamps the sender
     * and broadcasts it, and it comes back through onMessage() like everybody
     * else's, so every window shows the same conversation in the same order.
     *
     * @return false if the message could not be sent
     */
    public boolean send(String text) {

        if (!isConnected()) {
            return false;
        }

        boolean sent = chatClient.sendChat(text);

        if (!sent) {
            appendLine("[System] The message could not be sent.");
        }

        return sent;
    }

    // ==========================================
    // [MODULE 8] Receiving - ChatClient.Listener
    // ==========================================

    @Override
    public void onMessage(String line) {

        SwingUtilities.invokeLater(() -> {

            if (line.startsWith("CHAT|")) {

                // CHAT|nickname|text
                String body = line.substring(5);
                int separator = body.indexOf('|');

                if (separator < 0) {
                    appendLine(body);
                    return;
                }

                String sender = body.substring(0, separator);
                String text = body.substring(separator + 1);

                boolean mine = chatClient != null
                        && sender.equals(chatClient.getNickname());

                appendLine("[" + sender + (mine ? " (you)" : "") + "]: " + text);

            } else if (line.startsWith("SYS|")) {
                appendLine("[System] " + line.substring(4));

            } else {
                /*
                 * An unknown message type. The server relays these untouched,
                 * so this is where dice and move syncing would be handled once
                 * the game itself goes over the network.
                 */
                appendLine("[Net] " + line);
            }
        });
    }

    @Override
    public void onConnectionChanged(boolean connected, String info) {

        SwingUtilities.invokeLater(() -> {

            // The identity is fixed for the lifetime of a connection.
            nicknameField.setEnabled(!connected);
            hostField.setEnabled(!connected);
            portField.setEnabled(!connected);

            connectButton.setEnabled(true);
            connectButton.setText(connected ? "Disconnect" : "Connect");

            statusLabel.setText(
                    connected ? "Online: " + info : "Offline (local chat)"
            );

            statusLabel.setForeground(
                    connected ? new Color(0, 130, 0) : Color.GRAY
            );

            if (connected) {
                chatInputField.requestFocusInWindow();
            } else {
                appendLine("[System] Disconnected (" + info + ").");
                chatClient = null;
            }
        });
    }

    // ==========================================
    // Helper
    // ==========================================

    /**
     * Adds one line to GameFrame's message log and scrolls to the bottom.
     * Always called on the Swing event thread.
     */
    private void appendLine(String message) {

        chatTextArea.append(message + "\n");

        chatTextArea.setCaretPosition(
                chatTextArea.getDocument().getLength()
        );
    }
}
