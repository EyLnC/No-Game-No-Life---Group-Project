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
        List<Standing> standings,
        List<ChatLine> chat) {

    /** Copies the lists so the record cannot change after it is built. */
    public MatchRecord {
        standings = List.copyOf(standings);
        chat = chat == null ? List.of() : List.copyOf(chat);
    }

    /** A match without chat (used by older code and tests). */
    public MatchRecord(String roomCode, LocalDateTime startedAt, LocalDateTime endedAt,
                       String winnerName, int turnCount, List<Standing> standings) {
        this(roomCode, startedAt, endedAt, winnerName, turnCount, standings, List.of());
    }

    /**
     * Where one player ended up, and which pawn they played with.
     * rank 0 means the player never finished.
     */
    public record Standing(String playerName, String color, int finalPosition, int rank) {
    }

    /** One message a player typed in the chat. */
    public record ChatLine(String playerName, String message, LocalDateTime sentAt) {
    }
}
