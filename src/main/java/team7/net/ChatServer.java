package team7.net;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Chat relay server. [Module 5 / 8 - Eya]
 *
 * Week 10 pattern: ServerSocket waits for connection requests, accept() hands
 * back one Socket per client, each client gets its own thread, and whatever one
 * client sends is broadcast to every other connected client.
 *
 * Run this ONCE, on one machine, before anybody connects:
 *
 *     Eclipse:   right-click ChatServer.java -> Run As -> Java Application
 *     Terminal:  java -cp bin team7.net.ChatServer          (port 5000)
 *                java -cp bin team7.net.ChatServer 6000     (custom port)
 *
 * It keeps running and waiting for players - that is accept() doing its job.
 * Then start the game (team7.Main) as usual and press Connect.
 *
 * Wire protocol - one UTF-8 line per message, fields separated by '|':
 *
 *     JOIN|nickname           client -> server, sent once on connect
 *     CHAT|text               client -> server
 *     CHAT|nickname|text      server -> every client
 *     SYS|text                server -> every client (join / leave notices)
 *     QUIT                    client -> server, polite disconnect
 *
 * Any other line is relayed to the other clients untouched. That is the hook
 * for game messages (ROLL|..., MOVE|...) - this file will not need editing.
 */
public class ChatServer {

    public static final int DEFAULT_PORT = 5757;

    /** The game supports at most four players, so the chat room does too. */
    public static final int MAX_CLIENTS = 4;

    /*
     * Several client threads add to and read from this list at the same time,
     * so the access has to be synchronized.
     */
    private final List<ClientHandler> clients =
            Collections.synchronizedList(new ArrayList<ClientHandler>());

    private final int port;
    private ServerSocket serverSocket;

    public ChatServer(int port) {
        this.port = port;
    }

    // ==========================================
    // Accept loop
    // ==========================================

    /**
     * Opens the port and accepts clients until the process is stopped.
     */
    public void start() {
        try {
            serverSocket = new ServerSocket(port);

            System.out.println("[ChatServer] Listening on port " + port + " ...");
            System.out.println("[ChatServer] Local address: "
                    + InetAddress.getLocalHost().getHostAddress());
            System.out.println("[ChatServer] Players connect with that address and port.");

            while (true) {

                // accept() blocks here until a client knocks on the door.
                Socket socket = serverSocket.accept();

                if (clients.size() >= MAX_CLIENTS) {
                    reject(socket, "SYS|The room is full (" + MAX_CLIENTS + " players).");
                    continue;
                }

                ClientHandler handler = new ClientHandler(socket);
                clients.add(handler);

                // One independent thread per client, so nobody blocks anybody.
                new Thread(handler, "client-" + socket.getPort()).start();

                System.out.println("[ChatServer] Connected: "
                        + socket.getInetAddress().getHostAddress()
                        + "  (total " + clients.size() + ")");
            }

        } catch (IOException e) {
            System.err.println("[ChatServer] Stopped: " + e.getMessage());
        } finally {
            closeQuietly(serverSocket);
        }
    }

    /**
     * Tells a client it cannot join, then closes the socket.
     */
    private void reject(Socket socket, String reason) {
        try {
            PrintWriter out = new PrintWriter(
                    new OutputStreamWriter(
                            socket.getOutputStream(),
                            StandardCharsets.UTF_8
                    ),
                    true
            );

            out.println(reason);
            socket.close();

        } catch (IOException ignored) {
            // The client is going away anyway.
        }
    }

    // ==========================================
    // Broadcast
    // ==========================================

    /**
     * Sends one line to every connected client.
     *
     * @param except the client to skip, or null to send to everybody
     */
    private void broadcast(String line, ClientHandler except) {
        synchronized (clients) {
            for (ClientHandler client : clients) {
                if (client != except) {
                    client.send(line);
                }
            }
        }

        System.out.println("[ChatServer] >> " + line);
    }

    private void removeClient(ClientHandler handler) {
        clients.remove(handler);

        if (handler.nickname != null) {
            broadcast("SYS|" + handler.nickname + " left the chat.", null);
        }

        System.out.println("[ChatServer] Disconnected (total " + clients.size() + ")");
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

    // ==========================================
    // One connected client
    // ==========================================

    private class ClientHandler implements Runnable {

        private final Socket socket;
        private BufferedReader in;
        private PrintWriter out;
        private String nickname;

        ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try {
                /*
                 * UTF-8 on both ends. Without it any non-ASCII character
                 * arrives broken, which is the "when Korean text comes out
                 * broken" problem from the week 10 notes.
                 */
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

                String line;

                // readLine() blocks until this client sends something.
                while ((line = in.readLine()) != null) {
                    handleLine(line);

                    if ("QUIT".equals(line)) {
                        break;
                    }
                }

            } catch (IOException e) {
                // The client vanished - normal when a game window is closed.
            } finally {
                // Clean up resources.
                closeQuietly(in);

                if (out != null) {
                    out.close();
                }

                closeQuietly(socket);
                removeClient(this);
            }
        }

        private void handleLine(String line) {

            if (line.startsWith("JOIN|")) {
                nickname = sanitize(line.substring(5));
                send("SYS|Connected as " + nickname + ".");
                broadcast("SYS|" + nickname + " joined the chat.", this);

            } else if (line.startsWith("CHAT|")) {
                String text = line.substring(5);

                if (!text.trim().isEmpty()) {
                    /*
                     * The sender is stamped here, on the server, using the
                     * nickname from JOIN. A client cannot claim to be someone
                     * else by sending a different name.
                     */
                    String from = (nickname == null) ? "?" : nickname;
                    broadcast("CHAT|" + from + "|" + text, null);
                }

            } else if ("QUIT".equals(line)) {
                // The loop breaks; removeClient() announces the departure.

            } else {
                // Unknown type: relay as-is. Hook for future game messages.
                broadcast(line, this);
            }
        }

        /**
         * Keeps the '|' delimiter out of nicknames so the protocol stays
         * parseable, and caps the length so the chat log stays readable.
         */
        private String sanitize(String raw) {
            String name = raw.replace('|', '/').trim();

            if (name.isEmpty()) {
                name = "Player";
            }

            return name.length() > 16 ? name.substring(0, 16) : name;
        }

        void send(String line) {
            if (out != null) {
                out.println(line);
            }
        }
    }

    // ==========================================
    // Entry point
    // ==========================================

    public static void main(String[] args) {
        int port = DEFAULT_PORT;

        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("The port must be a number. Using " + DEFAULT_PORT + ".");
            }
        }

        new ChatServer(port).start();
    }
}
