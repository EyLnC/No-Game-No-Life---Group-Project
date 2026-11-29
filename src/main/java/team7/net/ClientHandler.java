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
 * The connection to one player: reads their lines and writes lines back.
 *
 * SRP: it only moves text over the socket. What a line *means* is decided by
 * GameRoom and the ServerCommand classes - there is no if / else-if chain of
 * commands here any more.
 */
public class ClientHandler implements Runnable, ClientSession {

    private final Socket socket;
    private final GameRoom room;
    private final PrintWriter out;

    // Written by the room's thread, read by others -> volatile
    private volatile Player player;

    public ClientHandler(Socket socket, GameRoom room) throws IOException {
        this.socket = socket;
        this.room = room;
        // Created here (not in run()) so broadcasts sent before the thread starts are not lost.
        this.out = new PrintWriter(new OutputStreamWriter(
                socket.getOutputStream(), StandardCharsets.UTF_8), true);
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void setPlayer(Player player) {
        this.player = player;
    }

    // synchronized: two threads (e.g. a broadcast and a leaderboard reply)
    // must not mix their characters on the same line.
    @Override
    public synchronized void send(String line) {
        out.println(line);
    }

    @Override
    public void run() {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                socket.getInputStream(), StandardCharsets.UTF_8))) {

            String line;
            while ((line = in.readLine()) != null) {
                if (Protocol.QUIT.equals(Protocol.parse(line)[0])) {
                    break;
                }
                room.handle(this, line);
            }

        } catch (IOException e) {
            System.out.println("[server] connection lost: " + e.getMessage());

        } finally {
            // Remove the player even if their connection just disappeared.
            room.leave(this);
            try {
                socket.close();
            } catch (IOException ignored) {
                // already closed
            }
        }
    }
}
