package team7.net;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import team7.db.MatchRepositoryFactory;

//find local ip of host

//opens the port and gives every player their own ClientHandler thread
public class GameServer {

    public static final int DEFAULT_PORT = 5050;

    private final GameRoom room;
    private volatile ServerSocket serverSocket;
    private int connectionCount;

    // the room is passed in, so a test can hand in its own
    public GameServer(GameRoom room) {
        if (room == null) {
            throw new IllegalArgumentException("room cannot be null");
        }
        this.room = room;
    }

    // A server with the normal commands, recording to MariaDB if reachable
    public static GameServer createDefault(int port) {
        return new GameServer(GameRoom.createDefault(MatchRepositoryFactory.create(), "ROOM-" + port));
    }

    // Used when starting a separate server from the terminal and blocks
    public void start(int port) throws IOException {
        serverSocket = openServerSocket(port);
        System.out.println("[server] waiting for players on port " + port);
        acceptLoop();
    }

    // Used by Main when the player selects "Host a game".
    public static GameServer startInBackground(int port) throws IOException {
        return createDefault(port).listenInBackground(port);
    }

    // Opens the port now (so errors show immediately) and accepts players on a daemon thread
    public GameServer listenInBackground(int port) throws IOException {
        serverSocket = openServerSocket(port);

        Thread acceptThread = new Thread(this::acceptLoop, "server-accept");
        acceptThread.setDaemon(true);
        acceptThread.start();

        System.out.println("[server] hosting on port " + serverSocket.getLocalPort());
        return this;
    }

    // Reuse the port after a quick restart, while still binding on all local interfaces.
    private static ServerSocket openServerSocket(int port) throws IOException {
        ServerSocket socket = new ServerSocket();
        socket.setReuseAddress(true);
        socket.bind(new InetSocketAddress(port));
        return socket;
    }

    // The real port (useful when started on port 0 in a test)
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

    // Find all usable local IPv4 addresses to show in the host's lobby.
    public static List<String> lanAddresses() {
        List<String> addresses = new ArrayList<>();

        try {
            for (NetworkInterface network : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!network.isUp() || network.isLoopback() || network.isVirtual()) {
                    continue;
                }
                for (InetAddress address : Collections.list(network.getInetAddresses())) {
                    if (address instanceof Inet4Address && address.isSiteLocalAddress()) {
                        String ip = address.getHostAddress();
                        if (!addresses.contains(ip)) {
                            addresses.add(ip);
                        }
                    }
                }
            }
        } catch (SocketException e) {
            // fall back to localhost
        }
        return List.copyOf(addresses);
    }

    // Backward-compatible helper for callers that need one preferred address.
    public static String lanAddress() {
        List<String> addresses = lanAddresses();
        return addresses.isEmpty() ? "localhost" : addresses.get(0);
    }

    // Address(es) that the host can copy to the other players.
    public static String shareAddress(int port) {
        List<String> addresses = lanAddresses();
        if (addresses.isEmpty()) {
            return "localhost:" + port + " (local computer only)";
        }

        StringBuilder result = new StringBuilder();
        for (String address : addresses) {
            if (result.length() > 0) {
                result.append(" or ");
            }
            result.append(address).append(":").append(port);
        }
        return result.toString();
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PORT;
        createDefault(port).start(port);
    }
}
