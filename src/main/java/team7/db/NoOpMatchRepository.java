package team7.db;

import java.util.List;

/**
 * Used when no database is reachable, so a teammate without MariaDB can still play.
 *
 * Pattern: Null Object. Before, GameServer held a GameDao that could be null and
 * had to remember "if (gameDao == null) return;" everywhere. Now it always has a
 * real object; this one simply does nothing.
 */
public final class NoOpMatchRepository implements MatchRepository {

    @Override
    public void saveMatch(MatchRecord match) {
        // nothing is stored
    }

    @Override
    public List<LeaderboardRow> findTopPlayers(int limit) {
        return List.of();
    }

    @Override
    public boolean isAvailable() {
        return false;
    }
}
