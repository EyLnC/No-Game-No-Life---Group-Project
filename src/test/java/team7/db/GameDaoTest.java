package team7.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Talks to the real MariaDB from application-local.properties.
 * Skipped (not failed) on a laptop without a database.
 *
 * Uses nicknames starting with "it_" and deletes them afterwards, so it never
 * touches rows from real games.
 */
class GameDaoTest {

    private final ConnectionProvider db = DatabaseConnector.getInstance();
    private GameDao dao;

    @BeforeEach
    void setUp() throws SQLException {
        assumeTrue(MatchRepositoryFactory.create(db).isAvailable(), "no database configured");
        dao = new GameDao(db);
        cleanUp();
    }

    private void cleanUp() throws SQLException {
        try (Connection c = db.getConnection()) {
            c.createStatement().executeUpdate(
                    "DELETE m FROM chat_message m JOIN player p ON m.player_id = p.id WHERE p.nickname LIKE 'it\\_%'");
            c.createStatement().executeUpdate(
                    "DELETE gp FROM game_player gp JOIN player p ON gp.player_id = p.id WHERE p.nickname LIKE 'it\\_%'");
            c.createStatement().executeUpdate(
                    "DELETE g FROM game g JOIN player p ON g.winner_id = p.id WHERE p.nickname LIKE 'it\\_%'");
            c.createStatement().executeUpdate("DELETE FROM player WHERE nickname LIKE 'it\\_%'");
        }
    }

    private static MatchRecord match(String winner, String loser) {
        LocalDateTime start = LocalDateTime.now().minusMinutes(5);
        return new MatchRecord("IT-ROOM", start, LocalDateTime.now(),
                winner, 42,
                List.of(new MatchRecord.Standing(winner, "green", 100, 1),
                        new MatchRecord.Standing(loser, "blue", 73, 2)),
                List.of(new MatchRecord.ChatLine(loser, "안녕! good luck", start.plusSeconds(1)),
                        new MatchRecord.ChatLine(winner, "gg 잘했어", start.plusSeconds(2))));
    }

    @Test
    void savesGameAndStandingsWithKoreanNames() throws SQLException {
        dao.saveMatch(match("it_지은", "it_Eya"));

        try (Connection c = db.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT p.nickname, gp.final_position, gp.final_rank, gp.color, g.turn_count, w.nickname AS winner "
                     + "FROM game_player gp JOIN player p ON gp.player_id = p.id "
                     + "JOIN game g ON gp.game_id = g.id JOIN player w ON g.winner_id = w.id "
                     + "WHERE p.nickname LIKE 'it\\_%' ORDER BY gp.final_rank")) {
            ResultSet rs = ps.executeQuery();
            assertTrue(rs.next());
            assertEquals("it_지은", rs.getString("nickname"));
            assertEquals(100, rs.getInt("final_position"));
            assertEquals(1, rs.getInt("final_rank"));
            assertEquals("green", rs.getString("color"));
            assertEquals(42, rs.getInt("turn_count"));
            assertEquals("it_지은", rs.getString("winner"));
            assertTrue(rs.next());
            assertEquals("it_Eya", rs.getString("nickname"));
            assertEquals(2, rs.getInt("final_rank"));
            assertEquals("blue", rs.getString("color"));
        }

        // The chat is stored with the same game, in the order it was typed.
        try (Connection c = db.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT p.nickname, m.message FROM chat_message m "
                     + "JOIN player p ON m.player_id = p.id "
                     + "JOIN game_player gp ON gp.game_id = m.game_id AND gp.player_id = m.player_id "
                     + "WHERE p.nickname LIKE 'it\\_%' ORDER BY m.sent_at, m.id")) {
            ResultSet rs = ps.executeQuery();
            assertTrue(rs.next());
            assertEquals("it_Eya", rs.getString("nickname"));
            assertEquals("안녕! good luck", rs.getString("message"));
            assertTrue(rs.next());
            assertEquals("it_지은", rs.getString("nickname"));
            assertEquals("gg 잘했어", rs.getString("message"));
            assertTrue(!rs.next(), "exactly two messages");
        }
        cleanUp();
    }

    @Test
    void leaderboardCountsWins() throws SQLException {
        dao.saveMatch(match("it_A", "it_B"));
        dao.saveMatch(match("it_A", "it_B"));
        dao.saveMatch(match("it_B", "it_A"));

        List<LeaderboardRow> top = dao.findTopPlayers(100).stream()
                .filter(r -> r.nickname().startsWith("it_")).toList();
        assertEquals(List.of(new LeaderboardRow("it_A", 2), new LeaderboardRow("it_B", 1)), top);
        cleanUp();
    }

    @Test
    void failedMatchLeavesNothingBehind() throws SQLException {
        // Same player twice -> duplicate primary key in game_player -> whole match rolled back.
        MatchRecord broken = new MatchRecord("IT-ROOM", null, LocalDateTime.now(), "it_X", 1, List.of(
                new MatchRecord.Standing("it_X", "red", 100, 1),
                new MatchRecord.Standing("it_X", "red", 100, 1)));

        assertThrows(SQLException.class, () -> dao.saveMatch(broken));

        try (Connection c = db.getConnection();
             ResultSet rs = c.createStatement().executeQuery(
                     "SELECT COUNT(*) FROM game WHERE room_code = 'IT-ROOM' AND turn_count = 1")) {
            rs.next();
            assertEquals(0, rs.getInt(1), "the game row must be rolled back too");
        }
        cleanUp();
    }

    @Test
    void factoryFallsBackWhenDatabaseIsDown() {
        MatchRepository repo = MatchRepositoryFactory.create(() -> {
            throw new SQLException("Connection refused");
        });
        assertTrue(repo instanceof NoOpMatchRepository);
    }
}
