package team7.net;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import team7.db.GameDao;
import team7.db.MatchRecord;
import team7.model.Board;
import team7.model.GameState;
import team7.model.Ladder;
import team7.model.Player;
import team7.model.Snake;
import team7.service.GameService;

/**
 * Accepts client connections and owns the single GameService
 * that every connected player shares.
 *
 * The server is authoritative: clients never calculate a dice
 * roll or a move, they only send commands and draw what comes back.
 */
public class GameServer {

    // Not 5000: on macOS the AirPlay Receiver already listens on port 5000.
    public static final int DEFAULT_PORT = 5050;

    /** GameService refuses duplicate colors, so hand them out in join order. */
    private static final String[] COLORS = {"blue", "red", "green", "yellow"};

    private final GameService gameService = new GameService();
    private final List<ClientHandler> clients = new CopyOnWriteArrayList<>();
    private final GameDao gameDao;
    private final String roomCode;

    private LocalDateTime startedAt;
    private int turnCount;
    private boolean finished; // RANKING sent and match saved for the current game

    public GameServer(GameDao gameDao, String roomCode) {
        this.gameDao = gameDao;
        this.roomCode = roomCode;
    }

    /** Standalone server (terminal): blocks forever. */
    public void start(int port) throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("[server] waiting for players on port " + port);
            acceptLoop(serverSocket);
        }
    }

    /**
     * Server inside the host's game window. The port is opened right here, so
     * "port already in use" is reported to the caller at once; the accept loop
     * then runs on a background thread and dies with the host's window.
     */
    public static GameServer startInBackground(int port) throws IOException {
        GameServer server = new GameServer(GameDao.createOrNull(), "ROOM-" + port);
        ServerSocket serverSocket = new ServerSocket(port);
        Thread acceptThread = new Thread(() -> server.acceptLoop(serverSocket), "server-accept");
        acceptThread.setDaemon(true);
        acceptThread.start();
        System.out.println("[server] hosting on port " + port);
        return server;
    }

    private void acceptLoop(ServerSocket serverSocket) {
        try {
            while (true) {
                Socket socket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(socket, this);
                clients.add(handler);
                Thread thread = new Thread(handler, "client-" + clients.size());
                thread.setDaemon(true);
                thread.start();
            }
        } catch (IOException e) {
            System.out.println("[server] stopped accepting: " + e.getMessage());
        }
    }

    /**
     * The address other players type to join, e.g. 192.168.0.12.
     * Falls back to "localhost" when no network is found.
     */
    public static String lanAddress() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) {
                    continue;
                }
                for (InetAddress address : Collections.list(ni.getInetAddresses())) {
                    if (address instanceof Inet4Address && address.isSiteLocalAddress()) {
                        return address.getHostAddress();
                    }
                }
            }
        } catch (SocketException e) {
            // fall through
        }
        return "localhost";
    }

    // ------------------------------------------------------------------
    // Commands. Every one is synchronized: all of them touch shared state.
    // ------------------------------------------------------------------

    /** JOIN|nickname */
    synchronized void handleJoin(ClientHandler handler, String nickname) {
        if (handler.getPlayer() != null) {
            handler.send(Protocol.line(Protocol.ERROR, "You have already joined."));
            return;
        }
        if (gameService.getState() != GameState.WAITING) {
            handler.send(Protocol.line(Protocol.ERROR, "The game has already started."));
            return;
        }

        int index = gameService.getPlayers().size();
        if (index >= COLORS.length) {
            handler.send(Protocol.line(Protocol.ERROR, "The room is full."));
            return;
        }

        String name = Protocol.sanitizeName(nickname);
        if (name.isEmpty()) {
            name = "Player " + (index + 1);
        }

        Player player;
        try {
            player = new Player(name, COLORS[index]);
            gameService.addPlayer(player);
        } catch (RuntimeException e) {
            handler.send(Protocol.line(Protocol.ERROR, e.getMessage()));
            return;
        }

        handler.setPlayer(player);
        handler.send(Protocol.line(Protocol.WELCOME, index, player.getName(), player.getColor()));
        handler.send(boardLine());
        broadcast(playersLine());
        broadcast(Protocol.line(Protocol.CHAT, Protocol.SERVER_NAME, player.getName() + " joined."));
    }

    /** START - any joined player may start once there are at least two. */
    synchronized void handleStart(ClientHandler handler) {
        if (handler.getPlayer() == null) {
            handler.send(Protocol.line(Protocol.ERROR, "Join before starting."));
            return;
        }
        try {
            gameService.startGame();
        } catch (RuntimeException e) {
            handler.send(Protocol.line(Protocol.ERROR, e.getMessage()));
            return;
        }
        startedAt = LocalDateTime.now();
        turnCount = 0;
        finished = false; // allows a rematch to be ranked and saved too
        broadcast(playersLine());
        broadcast(Protocol.line(Protocol.BEGIN, gameService.getCurrentPlayer().getName()));
    }

    /** ROLL - only the player whose turn it is may roll. */
    synchronized void handleRoll(ClientHandler handler) {
        Player player = handler.getPlayer();
        if (player == null) {
            handler.send(Protocol.line(Protocol.ERROR, "Join before rolling."));
            return;
        }
        if (gameService.getState() != GameState.PLAYING) {
            handler.send(Protocol.line(Protocol.ERROR, "The game is not running."));
            return;
        }
        if (!player.equals(gameService.getCurrentPlayer())) {
            handler.send(Protocol.line(Protocol.ERROR, "It is not your turn."));
            return;
        }

        GameService.TurnResult result = gameService.playTurn();
        turnCount++;

        broadcast(Protocol.line(Protocol.TURN,
                result.playerName(),
                result.diceValue(),
                result.oldPosition(),
                result.finalPosition(),
                result.eventType(),
                result.nextPlayerName() == null ? "" : result.nextPlayerName(),
                result.gameState()));

        broadcast(playersLine());

        if (result.gameState() == GameState.FINISHED) {
            finishMatch();
        }
    }

    /** CHAT|text */
    synchronized void handleChat(ClientHandler handler, String text) {
        Player player = handler.getPlayer();
        String sender = (player == null) ? "guest" : player.getName();
        String message = Protocol.sanitize(text);
        if (!message.isEmpty()) {
            broadcast(Protocol.line(Protocol.CHAT, sender, message));
        }
    }

    /** Called from the handler's finally block, however the client went away. */
    synchronized void handleDisconnect(ClientHandler handler) {
        clients.remove(handler);
        Player player = handler.getPlayer();
        if (player == null) {
            return;
        }
        try {
            gameService.removePlayer(player);
        } catch (RuntimeException e) {
            System.out.println("[server] remove failed: " + e.getMessage());
        }
        broadcast(Protocol.line(Protocol.LEAVE, player.getName()));
        broadcast(playersLine());
        if (gameService.getState() == GameState.PLAYING && gameService.getCurrentPlayer() != null) {
            // If the leaver had the turn, it has moved on without a roll: say to whom.
            broadcast(Protocol.line(Protocol.CURRENT, gameService.getCurrentPlayer().getName()));
        } else if (gameService.getState() == GameState.FINISHED) {
            finishMatch();
        }
    }

    // ------------------------------------------------------------------

    /** Sends the ranking and writes the match to the database, once per game. */
    private void finishMatch() {
        if (finished) {
            return; // a player leaving after the end must not re-send the ranking
        }
        finished = true;
        broadcast(rankingLine());
        if (gameDao == null) {
            return;
        }
        try {
            List<String> ranking = new ArrayList<>();
            for (Player p : gameService.getRanking()) {
                ranking.add(p.getName());
            }
            List<MatchRecord.Standing> standings = new ArrayList<>();
            for (Player p : gameService.getPlayers()) {
                int rank = ranking.indexOf(p.getName()) + 1;
                standings.add(new MatchRecord.Standing(p.getName(), p.getPosition(), rank));
            }
            String winner = ranking.isEmpty() ? null : ranking.get(0);
            gameDao.saveMatch(new MatchRecord(
                    roomCode, startedAt, LocalDateTime.now(), winner, turnCount, standings));
            System.out.println("[server] match saved to the database");
        } catch (Exception e) {
            // A database problem must never take the game down.
            System.out.println("[server] could not save the match: " + e.getMessage());
        }
    }

    void broadcast(String line) {
        for (ClientHandler client : clients) {
            client.send(line);
        }
    }

    private String boardLine() {
        Board board = gameService.getBoard();
        StringBuilder ladders = new StringBuilder();
        for (Ladder ladder : board.getLadders()) {
            if (ladders.length() > 0) {
                ladders.append(",");
            }
            ladders.append(ladder.getBottom()).append(":").append(ladder.getTop());
        }
        StringBuilder snakes = new StringBuilder();
        for (Snake snake : board.getSnakes()) {
            if (snakes.length() > 0) {
                snakes.append(",");
            }
            snakes.append(snake.getHead()).append(":").append(snake.getTail());
        }
        return Protocol.line(Protocol.BOARD, ladders, snakes);
    }

    private String playersLine() {
        StringBuilder sb = new StringBuilder();
        for (Player p : gameService.getPlayers()) {
            if (sb.length() > 0) {
                sb.append(",");
            }
            sb.append(p.getName()).append(":").append(p.getColor()).append(":").append(p.getPosition());
        }
        return Protocol.line(Protocol.PLAYERS, sb);
    }

    private String rankingLine() {
        StringBuilder sb = new StringBuilder();
        for (Player p : gameService.getRanking()) {
            if (sb.length() > 0) {
                sb.append(",");
            }
            sb.append(p.getName());
        }
        return Protocol.line(Protocol.RANKING, sb);
    }

    public static void main(String[] args) throws IOException {
        int port = (args.length > 0) ? Integer.parseInt(args[0]) : DEFAULT_PORT;
        GameDao dao = GameDao.createOrNull();
        new GameServer(dao, "ROOM-" + port).start(port);
    }
}
