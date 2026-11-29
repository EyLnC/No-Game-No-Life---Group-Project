package team7.net;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import team7.db.MatchRecord;
import team7.db.MatchRepository;
import team7.model.Player;
import team7.service.GameService;

/**
 * Keeps the statistics and the chat of the current match and stores them when it ends.
 *
 * SRP: "what happened in this match and saving it" used to be fields and a
 * 70-line method inside GameServer. GameServer no longer knows MatchRecord exists.
 * DIP: it saves through MatchRepository, so it works the same with MariaDB,
 * with no database, or with a fake in a test.
 *
 * Not synchronized: GameRoom only calls it while holding its own lock.
 */
public class MatchRecorder {

    private final MatchRepository repository;
    private final String roomCode;

    private LocalDateTime startedAt;
    private int turnCount;

    // Prevents saving the same match twice (a roll and a disconnect can both end it).
    private boolean finished;

    // Player chat since the last saved match (lobby chat included).
    // Kept in memory and written in the same transaction as the match.
    static final int MAX_CHAT_LINES = 1000;
    private final List<MatchRecord.ChatLine> chatLog = new ArrayList<>();

    public MatchRecorder(MatchRepository repository, String roomCode) {
        if (repository == null) {
            throw new IllegalArgumentException("repository cannot be null");
        }
        this.repository = repository;
        this.roomCode = roomCode;
    }

    /** Called on START, and again on every rematch. */
    public void matchStarted() {
        startedAt = LocalDateTime.now();
        turnCount = 0;
        finished = false;
    }

    public void turnPlayed() {
        turnCount++;
    }

    /** Remembers one player chat message until the match is saved. */
    public void chatSent(String playerName, String message) {
        if (chatLog.size() >= MAX_CHAT_LINES) {
            chatLog.remove(0);   // keep memory bounded if nobody ever finishes a match
        }
        chatLog.add(new MatchRecord.ChatLine(playerName, message, LocalDateTime.now()));
    }

    public List<MatchRecord.ChatLine> getChatLog() {
        return List.copyOf(chatLog);
    }

    /** True the first time only; false if this match was already finished. */
    public boolean markFinished() {
        if (finished) {
            return false;
        }
        finished = true;
        return true;
    }

    public int getTurnCount() {
        return turnCount;
    }

    public MatchRepository getRepository() {
        return repository;
    }

    /** Builds the record from the final game state and hands it to the repository. */
    public void save(GameService game) {
        MatchRecord record = buildRecord(game);
        // The chat now belongs to this match; the next match starts a fresh log.
        chatLog.clear();
        try {
            repository.saveMatch(record);
        } catch (SQLException | RuntimeException e) {
            // A broken database must never break the game.
            System.out.println("[server] could not save the match: " + e.getMessage());
        }
    }

    MatchRecord buildRecord(GameService game) {
        List<String> ranking = new ArrayList<>();
        for (Player player : game.getRanking()) {
            ranking.add(player.getName());
        }

        List<MatchRecord.Standing> standings = new ArrayList<>();
        for (Player player : game.getPlayers()) {
            // rank 0 = never finished (indexOf gives -1)
            int rank = ranking.indexOf(player.getName()) + 1;
            standings.add(new MatchRecord.Standing(
                    player.getName(), player.getColor(), player.getPosition(), rank));
        }

        String winner = ranking.isEmpty() ? null : ranking.get(0);

        return new MatchRecord(roomCode, startedAt, LocalDateTime.now(), winner, turnCount,
                standings, chatLog);
    }
}