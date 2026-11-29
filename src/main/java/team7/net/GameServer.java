package team7.net;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.Collections;

import team7.db.MatchRepositoryFactory;

/**
 * The network door of the game: opens the port and gives every player
 * their own ClientHandler thread.
 *
 * SRP: this class is only about sockets and threads now. The game itself lives
 * in GameRoom, the commands in ServerCommand classes, the wire format in
 * ServerMessages and the database in MatchRecorder / team7.db.
 * (It used to do all of that in 713 lines.)
 */
public class GameServer {

    public static final int DEFAULT_PORT = 5050;

    private final GameRoom room;
    private volatile ServerSocket serverSocket;
    private int connectionCount;

    /** DIP: the room is passed in, so a test can hand in its own. */
    public GameServer(GameRoom room) {
        if (room == null) {
            throw new IllegalArgumentException("room cannot be null");
        }
        this.room = room;
    }

    /** A server with the normal commands, recording to MariaDB if it is reachable. */
    public static GameServer createDefault(int port) {
        return new GameServer(GameRoom.createDefault(MatchRepositoryFactory.create(), "ROOM-" + port));
    }

    // Used when starting a separate server from the terminal. Blocks.
    public void start(int port) throws IOException {
        serverSocket = new ServerSocket(port);
        System.out.println("[server] waiting for players on port " + port);
        acceptLoop();
    }

    // Used by Main when the player selects "Host a game".
    public static GameServer startInBackground(int port) throws IOException {
        return createDefault(port).listenInBackground(port);
    }

    /** Opens the port now (so errors show immediately) and accepts players on a daemon thread. */
    public GameServer listenInBackground(int port) throws IOException {
        serverSocket = new ServerSocket(port);

        Thread acceptThread = new Thread(this::acceptLoop, "server-accept");
        acceptThread.setDaemon(true);
        acceptThread.start();

        System.out.println("[server] hosting on port " + serverSocket.getLocalPort());
        return this;
    }

    /** The real port (useful when started on port 0 in a test). */
    public int getPort() {
        return serverSocket.getLocalPort();
    }

    public void stop() throws IOException {
        if (serverSocket != null) {
            serverSocket.close();
        }
    }

    private void acceptLoop() {
        try {
            while (true) {
                Socket socket = serverSocket.accept();
                try {
                    ClientHandler handler = new ClientHandler(socket, room);
                    room.connect(handler);

                    Thread thread = new Thread(handler, "client-" + (++connectionCount));
                    thread.setDaemon(true);
                    thread.start();
                } catch (IOException e) {
                    System.out.println("[server] could not open a connection: " + e.getMessage());
                    socket.close();
                }
            }
        } catch (IOException e) {
            System.out.println("[server] stopped accepting: " + e.getMessage());
        }
    }

    // Find a local network address to show in the host's lobby.
    public static String lanAddress() {
        try {
            for (NetworkInterface network : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!network.isUp() || network.isLoopback() || network.isVirtual()) {
                    continue;
                }
                for (InetAddress address : Collections.list(network.getInetAddresses())) {
                    if (address instanceof Inet4Address && address.isSiteLocalAddress()) {
                        return address.getHostAddress();
                    }
                }
            }
        } catch (SocketException e) {
            // fall back to localhost
        }
        return "localhost";
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PORT;
        createDefault(port).start(port);
    }
}
