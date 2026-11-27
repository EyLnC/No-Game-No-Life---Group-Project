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
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import team7.db.GameDao;
import team7.db.MatchRecord;
import team7.model.Board;
import team7.model.GameState;
import team7.model.Ladder;
import team7.model.Player;
import team7.model.Snake;
import team7.service.GameService;

// Owns the shared game.
// Clients request actions; the server decides the results.
public class GameServer {

    public static final int DEFAULT_PORT = 5050;

    private static final String[] COLORS = {
        "blue",
        "red",
        "green",
        "yellow"
    };

    private final GameService gameService
            = new GameService();

    private final List<ClientHandler> clients
            = new CopyOnWriteArrayList<>();

    private final GameDao gameDao;
    private final String roomCode;

    private LocalDateTime startedAt;
    private int turnCount;

    // Prevent duplicate rankings and database saves.
    private boolean finished;

    public GameServer(
            GameDao gameDao,
            String roomCode) {

        this.gameDao = gameDao;
        this.roomCode = roomCode;
    }

    // Used when starting a separate server from the terminal.
    public void start(int port) throws IOException {
        try (
                ServerSocket serverSocket
                = new ServerSocket(port)) {
            System.out.println(
                    "[server] waiting for players on port "
                    + port
            );

            acceptLoop(serverSocket);
        }
    }

    // Used by Main when the player selects "Host a game".
    public static GameServer startInBackground(
            int port) throws IOException {

        GameServer server = new GameServer(
                GameDao.createOrNull(),
                "ROOM-" + port
        );

        // Open the port before returning so failures are reported immediately.
        ServerSocket serverSocket
                = new ServerSocket(port);

        Thread acceptThread = new Thread(
                () -> server.acceptLoop(serverSocket),
                "server-accept"
        );

        acceptThread.setDaemon(true);
        acceptThread.start();

        System.out.println(
                "[server] hosting on port " + port
        );

        return server;
    }

    private void acceptLoop(
            ServerSocket serverSocket) {

        try {
            while (true) {
                Socket socket
                        = serverSocket.accept();

                ClientHandler handler
                        = new ClientHandler(socket, this);

                clients.add(handler);

                Thread thread = new Thread(
                        handler,
                        "client-" + clients.size()
                );

                thread.setDaemon(true);
                thread.start();
            }

        } catch (IOException exception) {
            System.out.println(
                    "[server] stopped accepting: "
                    + exception.getMessage()
            );
        }
    }

    // Find a local network address to show in the host's lobby.
    public static String lanAddress() {
        try {
            for (NetworkInterface network
                    : Collections.list(
                            NetworkInterface.getNetworkInterfaces()
                    )) {

                if (!network.isUp()
                        || network.isLoopback()
                        || network.isVirtual()) {

                    continue;
                }

                for (InetAddress address
                        : Collections.list(
                                network.getInetAddresses()
                        )) {

                    if (address instanceof Inet4Address
                            && address.isSiteLocalAddress()) {

                        return address.getHostAddress();
                    }
                }
            }

        } catch (SocketException exception) {
            // Fall back to localhost.
        }

        return "localhost";
    }

    // --------------------------------------------------
    // Joining
    // --------------------------------------------------
    // Preserve compatibility with older nickname-only clients.
    synchronized void handleJoin(
            ClientHandler handler,
            String nickname) {

        handleJoin(handler, nickname, "");
    }

    // New GUI clients send their selected pawn color too.
    synchronized void handleJoin(
            ClientHandler handler,
            String nickname,
            String requestedColor) {

        if (handler.getPlayer() != null) {
            handler.send(
                    Protocol.line(
                            Protocol.ERROR,
                            "You have already joined."
                    )
            );
            return;
        }

        if (gameService.getState()
                != GameState.WAITING) {

            handler.send(
                    Protocol.line(
                            Protocol.ERROR,
                            "The game has already started."
                    )
            );
            return;
        }

        int index
                = gameService.getPlayers().size();

        if (index >= COLORS.length) {
            handler.send(
                    Protocol.line(
                            Protocol.ERROR,
                            "The room is full."
                    )
            );
            return;
        }

        String name
                = Protocol.sanitizeName(nickname);

        if (name.isEmpty()) {
            name = "Player " + (index + 1);
        }

        Set<String> usedColors
                = new HashSet<>();

        for (Player joined
                : gameService.getPlayers()) {

            usedColors.add(
                    joined.getColor().toLowerCase(
                            Locale.ROOT
                    )
            );
        }

        String color
                = requestedColor == null
                        ? ""
                        : requestedColor.trim().toLowerCase(
                                Locale.ROOT
                        );

        // Old clients receive the first unused color.
        if (color.isEmpty()) {
            for (String option : COLORS) {
                if (!usedColors.contains(option)) {
                    color = option;
                    break;
                }
            }
        }

        boolean validColor
                = Arrays.asList(COLORS).contains(color);

        if (!validColor
                || usedColors.contains(color)) {

            handler.send(
                    Protocol.line(
                            Protocol.ERROR,
                            "That pawn is unavailable. Choose another color."
                    )
            );
            return;
        }

        Player player;

        try {
            player = new Player(name, color);

            gameService.addPlayer(player);

        } catch (RuntimeException exception) {
            handler.send(
                    Protocol.line(
                            Protocol.ERROR,
                            exception.getMessage()
                    )
            );
            return;
        }

        handler.setPlayer(player);

        handler.send(
                Protocol.line(
                        Protocol.WELCOME,
                        index,
                        player.getName(),
                        player.getColor()
                )
        );

        // All clients must display the same random board.
        handler.send(boardLine());

        broadcast(playersLine());

        broadcast(
                Protocol.line(
                        Protocol.CHAT,
                        Protocol.SERVER_NAME,
                        player.getName() + " joined."
                )
        );
    }

    // --------------------------------------------------
    // Starting and rolling
    // --------------------------------------------------
    synchronized void handleStart(
            ClientHandler handler) {

        Player player
                = handler.getPlayer();

        if (player == null) {
            handler.send(
                    Protocol.line(
                            Protocol.ERROR,
                            "Join before starting."
                    )
            );
            return;
        }

        // The first remaining player is the room host.
        if (!player.equals(
                gameService.getPlayers().get(0)
        )) {

            handler.send(
                    Protocol.line(
                            Protocol.ERROR,
                            "Only the host can start the match."
                    )
            );
            return;
        }

        try {
            // GameService checks the minimum player count
            // and refuses a start while already playing.
            gameService.startGame();

        } catch (RuntimeException exception) {
            handler.send(
                    Protocol.line(
                            Protocol.ERROR,
                            exception.getMessage()
                    )
            );
            return;
        }

        startedAt = LocalDateTime.now();
        turnCount = 0;

        // Reset this flag so a rematch can be saved too.
        finished = false;

        broadcast(playersLine());

        broadcast(
                Protocol.line(
                        Protocol.BEGIN,
                        gameService.getCurrentPlayer().getName()
                )
        );
    }

    synchronized void handleRoll(
            ClientHandler handler) {

        Player player
                = handler.getPlayer();

        if (player == null) {
            handler.send(
                    Protocol.line(
                            Protocol.ERROR,
                            "Join before rolling."
                    )
            );
            return;
        }

        if (gameService.getState()
                != GameState.PLAYING) {

            handler.send(
                    Protocol.line(
                            Protocol.ERROR,
                            "The game is not running."
                    )
            );
            return;
        }

        if (!player.equals(
                gameService.getCurrentPlayer()
        )) {

            handler.send(
                    Protocol.line(
                            Protocol.ERROR,
                            "It is not your turn."
                    )
            );
            return;
        }

        // The server rolls and calculates the move.
        GameService.TurnResult result
                = gameService.playTurn();

        turnCount++;

        broadcast(
                Protocol.line(
                        Protocol.TURN,
                        result.playerName(),
                        result.diceValue(),
                        result.oldPosition(),
                        result.finalPosition(),
                        result.eventType(),
                        result.nextPlayerName() == null
                        ? ""
                        : result.nextPlayerName(),
                        result.gameState()
                )
        );

        broadcast(playersLine());

        if (result.gameState()
                == GameState.FINISHED) {

            finishMatch();
        }
    }

    // --------------------------------------------------
    // Chat and disconnection
    // --------------------------------------------------
    synchronized void handleChat(
            ClientHandler handler,
            String text) {

        Player player
                = handler.getPlayer();

        String sender
                = player == null
                        ? "guest"
                        : player.getName();

        String message
                = Protocol.sanitize(text);

        if (!message.isEmpty()) {
            broadcast(
                    Protocol.line(
                            Protocol.CHAT,
                            sender,
                            message
                    )
            );
        }
    }

    synchronized void handleDisconnect(
            ClientHandler handler) {

        clients.remove(handler);

        Player player
                = handler.getPlayer();

        if (player == null) {
            return;
        }

        try {
            gameService.removePlayer(player);

        } catch (RuntimeException exception) {
            System.out.println(
                    "[server] remove failed: "
                    + exception.getMessage()
            );
        }

        broadcast(
                Protocol.line(
                        Protocol.LEAVE,
                        player.getName()
                )
        );

        broadcast(playersLine());

        if (gameService.getState()
                == GameState.PLAYING
                && gameService.getCurrentPlayer() != null) {

            // A turn may change without a dice roll when someone leaves.
            broadcast(
                    Protocol.line(
                            Protocol.CURRENT,
                            gameService.getCurrentPlayer().getName()
                    )
            );

        } else if (gameService.getState()
                == GameState.FINISHED) {

            finishMatch();
        }
    }

    // --------------------------------------------------
    // Ranking and database
    // --------------------------------------------------
    private void finishMatch() {
        if (finished) {
            return;
        }

        finished = true;

        broadcast(rankingLine());

        // The game can still run without database settings.
        if (gameDao == null) {
            return;
        }

        try {
            List<String> ranking
                    = new ArrayList<>();

            for (Player player
                    : gameService.getRanking()) {

                ranking.add(player.getName());
            }

            List<MatchRecord.Standing> standings
                    = new ArrayList<>();

            for (Player player
                    : gameService.getPlayers()) {

                int rank
                        = ranking.indexOf(
                                player.getName()
                        ) + 1;

                standings.add(
                        new MatchRecord.Standing(
                                player.getName(),
                                player.getPosition(),
                                rank
                        )
                );
            }

            String winner
                    = ranking.isEmpty()
                    ? null
                    : ranking.get(0);

            gameDao.saveMatch(
                    new MatchRecord(
                            roomCode,
                            startedAt,
                            LocalDateTime.now(),
                            winner,
                            turnCount,
                            standings
                    )
            );

            System.out.println(
                    "[server] match saved to the database"
            );

        } catch (Exception exception) {
            System.out.println(
                    "[server] could not save the match: "
                    + exception.getMessage()
            );
        }
    }

    // --------------------------------------------------
    // Outgoing messages
    // --------------------------------------------------
    void broadcast(String line) {
        for (ClientHandler client : clients) {
            client.send(line);
        }
    }

    private String boardLine() {
        Board board
                = gameService.getBoard();

        StringBuilder ladders
                = new StringBuilder();

        for (Ladder ladder : board.getLadders()) {
            if (ladders.length() > 0) {
                ladders.append(",");
            }

            ladders.append(ladder.getBottom())
                    .append(":")
                    .append(ladder.getTop());
        }

        StringBuilder snakes
                = new StringBuilder();

        for (Snake snake : board.getSnakes()) {
            if (snakes.length() > 0) {
                snakes.append(",");
            }

            snakes.append(snake.getHead())
                    .append(":")
                    .append(snake.getTail());
        }

        return Protocol.line(
                Protocol.BOARD,
                ladders,
                snakes
        );
    }

    private String playersLine() {
        StringBuilder text
                = new StringBuilder();

        for (Player player
                : gameService.getPlayers()) {

            if (text.length() > 0) {
                text.append(",");
            }

            text.append(player.getName())
                    .append(":")
                    .append(player.getColor())
                    .append(":")
                    .append(player.getPosition());
        }

        return Protocol.line(
                Protocol.PLAYERS,
                text
        );
    }

    private String rankingLine() {
        StringBuilder text
                = new StringBuilder();

        for (Player player
                : gameService.getRanking()) {

            if (text.length() > 0) {
                text.append(",");
            }

            text.append(player.getName());
        }

        return Protocol.line(
                Protocol.RANKING,
                text
        );
    }

    public static void main(
            String[] args) throws IOException {

        int port
                = args.length > 0
                        ? Integer.parseInt(args[0])
                        : DEFAULT_PORT;

        GameDao dao
                = GameDao.createOrNull();

        new GameServer(
                dao,
                "ROOM-" + port
        ).start(port);
    }
}
