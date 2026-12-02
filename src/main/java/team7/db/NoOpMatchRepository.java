package team7.db;

import java.util.List;

//Used when no database is reachable, so a teammate without MariaDB can still play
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
