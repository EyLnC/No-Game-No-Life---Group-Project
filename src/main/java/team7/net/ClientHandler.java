package team7.net;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import team7.model.Player;

/**
 * One of these runs on its own thread for each connected client.
 * It reads that client's commands and hands them to the server.
 */
public class ClientHandler implements Runnable {

    private final Socket socket;
    private final GameServer server;
    private PrintWriter out;
    private Player player;

    public ClientHandler(Socket socket, GameServer server) {
        this.socket = socket;
        this.server = server;
    }

    Player getPlayer() {
        return player;
    }

    void setPlayer(Player player) {
        this.player = player;
    }

    /** Sends one line. Synchronized so two broadcasts cannot interleave. */
    synchronized void send(String line) {
        if (out != null) {
            out.println(line);
        }
    }

    @Override
    public void run() {
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {

            // UTF-8 on both streams, or Korean text arrives as question marks.
            out = new PrintWriter(new OutputStreamWriter(
                    socket.getOutputStream(), StandardCharsets.UTF_8), true);

            String line;
            while ((line = in.readLine()) != null) {
                String[] parts = Protocol.parse(line);
                String command = parts[0];

                if (Protocol.JOIN.equals(command)) {
                    server.handleJoin(this, parts.length > 1 ? parts[1] : "");
                } else if (Protocol.START.equals(command)) {
                    server.handleStart(this);
                } else if (Protocol.ROLL.equals(command)) {
                    server.handleRoll(this);
                } else if (Protocol.CHAT.equals(command)) {
                    server.handleChat(this, parts.length > 1 ? parts[1] : "");
                } else if (Protocol.QUIT.equals(command)) {
                    break;
                } else {
                    send(Protocol.line(Protocol.ERROR, "Unknown command: " + command));
                }
            }
        } catch (IOException e) {
            // A client that disappears is normal, not a crash.
            System.out.println("[server] connection lost: " + e.getMessage());
        } finally {
            server.handleDisconnect(this);
            try {
                socket.close();
            } catch (IOException ignored) {
                // closing a broken socket cannot be helped
            }
        }
    }
}
