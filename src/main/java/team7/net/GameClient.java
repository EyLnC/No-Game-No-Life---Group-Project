package team7.net;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * The client half of the connection. Knows nothing about Swing, so the same
 * class works for the console client and for a web layer.
 */
public class GameClient {

    private final Socket socket;
    private final PrintWriter out;
    private final ServerMessageListener listener;
    private volatile boolean running = true;

    public GameClient(String host, int port, ServerMessageListener listener) throws IOException {
        // 5-second limit: a wrong IP fails quickly instead of freezing for a minute.
        this.socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), 5000);
        this.listener = listener;
        this.out = new PrintWriter(new OutputStreamWriter(
                socket.getOutputStream(), StandardCharsets.UTF_8), true);

        Thread reader = new Thread(this::readLoop, "server-reader");
        reader.setDaemon(true);
        reader.start();
    }

    private void readLoop() {
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while (running && (line = in.readLine()) != null) {
                listener.onServerMessage(line);
            }
        } catch (IOException e) {
            // falls through to onDisconnected
        } finally {
            running = false;
            listener.onDisconnected();
        }
    }

    public void send(String line) {
        out.println(line);
    }

    public void join(String nickname) {
        send(Protocol.line(Protocol.JOIN, Protocol.sanitizeName(nickname)));
    }
    
    // Join with the nickname and pawn color selected in the GUI.
    public void join(String nickname, String color) {
        send(
                Protocol.line(
                        Protocol.JOIN,
                        Protocol.sanitizeName(nickname),
                        Protocol.sanitize(color)
                )
        );
    }

    // Join with the nickname and pawn color selected in the GUI.
    public void join(String nickname, String color) {
        send(
                Protocol.line(
                        Protocol.JOIN,
                        Protocol.sanitizeName(nickname),
                        Protocol.sanitize(color)
                )
        );
    }

    public void start() {
        send(Protocol.START);
    }

    public void roll() {
        send(Protocol.ROLL);
    }

    public void chat(String text) {
        send(Protocol.line(Protocol.CHAT, Protocol.sanitize(text)));
    }

    public void close() {
        running = false;
        send(Protocol.QUIT);
        try {
            socket.close();
        } catch (IOException ignored) {
            // nothing useful to do
        }
    }
}
