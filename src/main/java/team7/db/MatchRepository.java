package team7.db;

import java.sql.SQLException;
import java.util.List;

/**
 * What the game needs from storage, and nothing more.
 *
 * DIP: the server depends on this interface, not on JDBC.
 * ISP: two methods, both used by the server. Callers never see
 *      Connection, PreparedStatement or SQL.
 * OCP: a new kind of storage (a file, a web API, a fake for tests)
 *      is a new class implementing this, with no edit to the server.
 *
 * Implementations:
 *   GameDao               - the real one, plain JDBC to MariaDB
 *   NoOpMatchRepository   - used when there is no database (Null Object)
 *   AsyncMatchRepository  - wraps another one and saves in the background (Decorator)
 */
public interface MatchRepository {

    /** Stores one finished match. */
    void saveMatch(MatchRecord match) throws SQLException;

    /** Players with the most wins, best first. */
    List<LeaderboardRow> findTopPlayers(int limit) throws SQLException;

    /** False when nothing is really being stored, so the UI can say so. */
    default boolean isAvailable() {
        return true;
    }
}
