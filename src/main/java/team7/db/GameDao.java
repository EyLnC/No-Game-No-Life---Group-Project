package team7.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * All SQL for the game lives here. Every statement is a
 * PreparedStatement, so values are bound rather than glued
 * into the query text.
 */
public class GameDao {

    /**
     * Returns a working DAO, or null when no database is reachable,
     * so that a teammate without MariaDB installed can still play.
     */
    public static GameDao createOrNull() {
        try (Connection ignored = DatabaseConnector.getConnection()) {
            return new GameDao();
        } catch (SQLException e) {
            System.out.println("[db] no database, the game will not be recorded: " + e.getMessage());
            return null;
        }
    }

    /** Looks the nickname up, inserting it the first time it is seen. */
    public int findOrCreatePlayer(Connection conn, String nickname) throws SQLException {
        String select = "SELECT id FROM player WHERE nickname = ?";
        try (PreparedStatement ps = conn.prepareStatement(select)) {
            ps.setString(1, nickname);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("id");
                }
            }
        }

        String insert = "INSERT INTO player (nickname) VALUES (?)";
        try (PreparedStatement ps = conn.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, nickname);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Could not create the player " + nickname);
    }

    /**
     * Writes one finished match: the game row and one row per player.
     * All of it in a single transaction, so a half-saved match is impossible.
     */
    public void saveMatch(MatchRecord match) throws SQLException {
        String insertGame =
                "INSERT INTO game (room_code, started_at, ended_at, winner_id, turn_count) "
                + "VALUES (?, ?, ?, ?, ?)";
        String insertStanding =
                "INSERT INTO game_player (game_id, player_id, final_position, final_rank) "
                + "VALUES (?, ?, ?, ?)";

        Connection conn = null;
        try {
            conn = DatabaseConnector.getConnection();
            conn.setAutoCommit(false);

            Integer winnerId = (match.winnerName() == null)
                    ? null
                    : findOrCreatePlayer(conn, match.winnerName());

            int gameId;
            try (PreparedStatement ps = conn.prepareStatement(insertGame, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, match.roomCode());
                ps.setTimestamp(2, match.startedAt() == null ? null : Timestamp.valueOf(match.startedAt()));
                ps.setTimestamp(3, match.endedAt() == null ? null : Timestamp.valueOf(match.endedAt()));
                if (winnerId == null) {
                    ps.setNull(4, java.sql.Types.INTEGER);
                } else {
                    ps.setInt(4, winnerId);
                }
                ps.setInt(5, match.turnCount());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("The game row was not created");
                    }
                    gameId = keys.getInt(1);
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(insertStanding)) {
                for (MatchRecord.Standing standing : match.standings()) {
                    ps.setInt(1, gameId);
                    ps.setInt(2, findOrCreatePlayer(conn, standing.playerName()));
                    ps.setInt(3, standing.finalPosition());
                    ps.setInt(4, standing.rank());
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            conn.commit();
        } catch (SQLException e) {
            if (conn != null) {
                conn.rollback();
            }
            throw e;
        } finally {
            if (conn != null) {
                conn.setAutoCommit(true);
                conn.close();
            }
        }
    }

    /** Leaderboard: who has won the most games. */
    public List<LeaderboardRow> findTopPlayers(int limit) throws SQLException {
        String sql =
                "SELECT p.nickname, COUNT(g.id) AS wins "
                + "FROM player p JOIN game g ON g.winner_id = p.id "
                + "GROUP BY p.id, p.nickname "
                + "ORDER BY wins DESC, p.nickname ASC "
                + "LIMIT ?";

        List<LeaderboardRow> rows = new ArrayList<>();
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new LeaderboardRow(rs.getString("nickname"), rs.getInt("wins")));
                }
            }
        }
        return rows;
    }

    public record LeaderboardRow(String nickname, int wins) {
    }
}
