package team7.db;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Everything worth storing about one finished match.
 * Plain data, so the service layer never touches java.sql.
 */
public record MatchRecord(
        String roomCode,
        LocalDateTime startedAt,
        LocalDateTime endedAt,
        String winnerName,
        int turnCount,
        List<Standing> standings) {

    /** Where one player ended up. rank 0 means the player never finished. */
    public record Standing(String playerName, int finalPosition, int rank) {
    }
}
