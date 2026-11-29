package team7.db;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Decides which MatchRepository the server gets.
 *
 * Pattern: (simple) Factory. The "is there a database?" decision lives in one
 * place; GameServer just asks for a MatchRepository and never knows which
 * class it received.
 */
public final class MatchRepositoryFactory {

    private MatchRepositoryFactory() {
    }

    /** Real database if reachable, otherwise a repository that stores nothing. */
    public static MatchRepository create() {
        return create(DatabaseConnector.getInstance());
    }

    public static MatchRepository create(ConnectionProvider connections) {
        try (Connection test = connections.getConnection()) {
            if (!test.isValid(2)) {
                throw new SQLException("the connection did not answer");
            }
            System.out.println("[db] connected, matches will be recorded");
            return new AsyncMatchRepository(new GameDao(connections));
        } catch (SQLException e) {
            System.out.println("[db] no database, the game will not be recorded: " + e.getMessage());
            return new NoOpMatchRepository();
        }
    }
}
