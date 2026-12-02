package team7.db;

import java.sql.SQLException;
import java.util.List;

// What the game needs from storage
public interface MatchRepository {

    // Stores one finished match
    void saveMatch(MatchRecord match) throws SQLException;

    // Players with the most wins, best is put first
    List<LeaderboardRow> findTopPlayers(int limit) throws SQLException;

    //False when nothing is really being stored
    default boolean isAvailable() {
        return true;
    }
}
