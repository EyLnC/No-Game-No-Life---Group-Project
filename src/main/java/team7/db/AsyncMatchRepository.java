package team7.db;

import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Saves matches on a background thread.
 *
 * Why: the server handles every message inside one synchronized block. If the
 * INSERTs ran there, a slow or unreachable database would freeze every player
 * until it answered.
 *
 * Pattern: Decorator. It implements MatchRepository AND wraps another
 * MatchRepository, adding one behaviour (run in the background) without
 * changing GameDao. OCP: GameDao stays closed; the new behaviour is a new class.
 */
public final class AsyncMatchRepository implements MatchRepository {

    private final MatchRepository inner;

    // One thread, so matches are written in the order they finished.
    private final ExecutorService writer = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "db-writer");
        thread.setDaemon(true);
        return thread;
    });

    public AsyncMatchRepository(MatchRepository inner) {
        if (inner == null) {
            throw new IllegalArgumentException("inner repository cannot be null");
        }
        this.inner = inner;
    }

    @Override
    public void saveMatch(MatchRecord match) {
        writer.submit(() -> {
            try {
                inner.saveMatch(match);
                System.out.println("[db] match saved (" + match.roomCode() + ")");
            } catch (SQLException e) {
                System.out.println("[db] could not save the match: " + e.getMessage());
            }
        });
    }

    // Reading needs the answer, so it just passes through.
    // Callers that must not block run it on their own thread (see LeaderboardCommand).
    @Override
    public List<LeaderboardRow> findTopPlayers(int limit) throws SQLException {
        return inner.findTopPlayers(limit);
    }

    @Override
    public boolean isAvailable() {
        return inner.isAvailable();
    }
}
