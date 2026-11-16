package team7.net;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Client half of the chat. [Module 5 / 8 - Eya]
 *
 * The GUI never touches a Socket directly: it creates a ChatClient, gives it a
 * Listener, and calls sendChat(). Reading happens on a separate thread, so the
 * Swing event thread is never left waiting on the network - that is the
 * "they block each other" problem the week 10 lab demonstrates.
 */
public class ChatClient {

    /** How the GUI learns what the network is doing. */
    public interface Listener {

        /** One full line arrived from the server. */
        void onMessage(String line);

        /** The connection opened (true) or closed (false). */
        void onConnectionChanged(boolean connected, String info);
    }

    /** Fail fast on a wrong address instead of freezing the window. */
    private static final int CONNECT_TIMEOUT_MS = 3000;

    private final String host;
    private final int port;
    private final String nickname;
    private final Listener listener;

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;

    // Read by the receive thread and written by the GUI thread.
    private volatile boolean running = false;

    public ChatClient(String host, int port, String nickname, Listener listener) {
        this.host = host;
        this.port = port;
        this.nickname = nickname;
        this.listener = listener;
    }

    // ==========================================
    // Connect
    // ==========================================

    /**
     * Opens the socket, announces the nickname and starts the receive thread.
     *
     * @throws IOException if the server cannot be reached; the caller shows the message
     */
    public void connect() throws IOException {
        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);

        in = new BufferedReader(
                new InputStreamReader(
                        socket.getInputStream(),
                        StandardCharsets.UTF_8
                )
        );

        out = new PrintWriter(
                new OutputStreamWriter(
                        socket.getOutputStream(),
                        StandardCharsets.UTF_8
                ),
                true
        );

        running = true;
        out.println("JOIN|" + nickname);

        Thread receiveThread = new Thread(this::receiveLoop, "chat-receive");

        // Daemon: it must not keep the JVM alive after the window is closed.
        receiveThread.setDaemon(true);
        receiveThread.start();

        listener.onConnectionChanged(true, host + ":" + port);
    }

    /**
     * Runs on the receive thread: blocks on readLine() and passes every line
     * to the listener.
     */
    private void receiveLoop() {
        try {
            String line;

            while (running && (line = in.readLine()) != null) {
                listener.onMessage(line);
            }

        } catch (IOException e) {
            if (running) {
                listener.onMessage("SYS|Connection lost: " + e.getMessage());
            }

        } finally {
            if (running) {
                running = false;
                listener.onConnectionChanged(false, "the server closed the connection");
            }
        }
    }

    // ==========================================
    // Send
    // ==========================================

    /**
     * Sends one chat message.
     *
     * @return false if there is no connection, or the write failed
     */
    public boolean sendChat(String text) {
        return sendRaw("CHAT|" + text);
    }

    /**
     * Sends any protocol line as-is.
     *
     * Teammates can use this for game messages without changing this class,
     * for example sendRaw("ROLL|" + playerName + "|" + diceValue).
     */
    public boolean sendRaw(String line) {
        if (!isConnected()) {
            return false;
        }

        out.println(line);
        return !out.checkError();
    }

    // ==========================================
    // Disconnect
    // ==========================================

    /**
     * Says goodbye and releases the socket. Safe to call twice.
     */
    public void disconnect() {
        if (!running) {
            return;
        }

        running = false;

        if (out != null) {
            out.println("QUIT");
            out.close();
        }

        // Closing the socket also unblocks readLine() on the receive thread.
        closeQuietly(in);
        closeQuietly(socket);

        listener.onConnectionChanged(false, "you disconnected");
    }

    public boolean isConnected() {
        return running
                && socket != null
                && socket.isConnected()
                && !socket.isClosed();
    }

    public String getNickname() {
        return nickname;
    }

    private static void closeQuietly(Closeable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (IOException ignored) {
                // Nothing useful to do while shutting down.
            }
        }
    }
}
