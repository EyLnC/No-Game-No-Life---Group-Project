package team7.net;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ForkJoinPool;

import team7.db.MatchRepository;
import team7.model.GameState;
import team7.model.Player;
import team7.service.GameService;

/**
 * The shared game everyone on the server is playing.
 * Clients request actions; the room decides the results (server-authoritative).
 *
 * SRP: this class owns "who is in the room and what the game state is".
 *   - Sockets and threads    -> GameServer / ClientHandler
 *   - Each request type      -> one ServerCommand class
 *   - Wire format            -> ServerMessages
 *   - Statistics + database  -> MatchRecorder
 *
 * Thread safety: every client has its own thread, so handle() and leave() are
 * synchronized. Only one command runs at a time, exactly like the old
 * synchronized handleXxx() methods in GameServer.
 */
public class GameRoom {

    private final GameService game;
    private final MatchRecorder recorder;

    // CopyOnWriteArrayList: broadcast() can loop while another thread connects.
    private final List<ClientSession> sessions = new CopyOnWriteArrayList<>();

    private final Map<String, ServerCommand> commands = new HashMap<>();

    /** DIP: the game and the recorder are passed in (constructor injection). */
    public GameRoom(GameService game, MatchRecorder recorder) {
        if (game == null || recorder == null) {
            throw new IllegalArgumentException("game and recorder are required");
        }
        this.game = game;
        this.recorder = recorder;
    }

    /**
     * Composition root: the one place that decides which commands exist.
     * Adding a command to the game = one more register(...) line here.
     */
    public static GameRoom createDefault(MatchRepository repository, String roomCode) {
        GameRoom room = new GameRoom(new GameService(), new MatchRecorder(repository, roomCode));

        // Chat commands typed as "/name" in the chat box. Works in the GUI with no GUI changes.
        Map<String, ServerCommand> slashCommands = Map.of(
                "/top", new LeaderboardCommand(repository, 5, ForkJoinPool.commonPool()));

        room.register(Protocol.JOIN, new JoinCommand());
        room.register(Protocol.START, new StartCommand());
        room.register(Protocol.ROLL, new RollCommand());
        room.register(Protocol.CHAT, new ChatCommand(slashCommands));
        return room;
    }

    public void register(String protocolWord, ServerCommand command) {
        commands.put(protocolWord, command);
    }

    // --------------------------------------------------
    // Called by the network layer
    // --------------------------------------------------

    public void connect(ClientSession session) {
        sessions.add(session);
    }

    /** One received line: look up its command and run it. */
    public synchronized void handle(ClientSession sender, String line) {
        String[] parts = Protocol.parse(line);
        String word = parts[0];
        String[] args = Arrays.copyOfRange(parts, 1, parts.length);

        ServerCommand command = commands.get(word);
        if (command == null) {
            sender.send(ServerMessages.error("Unknown command: " + word));
            return;
        }

        try {
            command.execute(this, sender, args);
        } catch (RuntimeException e) {
            // A bug in one command must not kill this player's connection thread.
            System.out.println("[server] " + word + " failed: " + e);
            sender.send(ServerMessages.error("Server error: " + e.getMessage()));
        }
    }

    /** The client is gone (QUIT, closed window, lost Wi-Fi). */
    public synchronized void leave(ClientSession session) {
        sessions.remove(session);

        Player player = session.getPlayer();
        if (player == null) {
            return;
        }

        try {
            game.removePlayer(player);
        } catch (RuntimeException e) {
            System.out.println("[server] remove failed: " + e.getMessage());
        }

        broadcast(ServerMessages.leave(player.getName()));
        broadcast(ServerMessages.players(game.getPlayers()));

        if (game.getState() == GameState.PLAYING && game.getCurrentPlayer() != null) {
            // The turn can move without a dice roll when someone leaves.
            broadcast(ServerMessages.current(game.getCurrentPlayer().getName()));
        } else if (game.getState() == GameState.FINISHED) {
            finishMatch();
        }
    }

    // --------------------------------------------------
    // Used by the commands (always inside handle(), so under the lock)
    // --------------------------------------------------

    GameService game() {
        return game;
    }

    MatchRecorder recorder() {
        return recorder;
    }

    void broadcast(String line) {
        for (ClientSession session : sessions) {
            session.send(line);
        }
    }

    /** Announces the ranking and stores the match, once per match. */
    void finishMatch() {
        if (!recorder.markFinished()) {
            return;
        }
        broadcast(ServerMessages.ranking(game.getRanking()));
        recorder.save(game);
    }

    int sessionCount() {
        return sessions.size();
    }
}
