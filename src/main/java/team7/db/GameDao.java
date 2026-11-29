package team7.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * All SQL for the game lives here (SRP: this class only talks to the database).
 * Every statement is a PreparedStatement, so values are bound rather than glued
 * into the query text.
 *
 * DIP: connections come from the ConnectionProvider passed to the constructor
 * (constructor injection), not from a hard-coded static call.
 */
public class GameDao implements MatchRepository {

    private static final String SELECT_PLAYER =
            "SELECT id FROM player WHERE nickname = ?";

    private static final String INSERT_PLAYER =
            "INSERT INTO player (nickname) VALUES (?)";

    private static final String INSERT_GAME =
            "INSERT INTO game (room_code, started_at, ended_at, winner_id, turn_count) "
            + "VALUES (?, ?, ?, ?, ?)";

    private static final String INSERT_STANDING =
            "INSERT INTO game_player (game_id, player_id, final_position, final_rank, color) "
            + "VALUES (?, ?, ?, ?, ?)";

    private static final String INSERT_CHAT =
            "INSERT INTO chat_message (game_id, player_id, message, sent_at) "
            + "VALUES (?, ?, ?, ?)";

    private static final String TOP_PLAYERS =
            "SELECT p.nickname, COUNT(g.id) AS wins "
            + "FROM player p JOIN game g ON g.winner_id = p.id "
            + "GROUP BY p.id, p.nickname "
            + "ORDER BY wins DESC, p.nickname ASC "
            + "LIMIT ?";

    private final ConnectionProvider connections;

    public GameDao(ConnectionProvider connections) {
        if (connections == null) {
            throw new IllegalArgumentException("connections cannot be null");
        }
        this.connections = connections;
    }

    /** Looks the nickname up, inserting it the first time it is seen. */
    int findOrCreatePlayer(Connection conn, String nickname) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SELECT_PLAYER)) {
            ps.setString(1, nickname);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("id");
                }
            }
        }

        try (PreparedStatement ps = conn.prepareStatement(INSERT_PLAYER, Statement.RETURN_GENERATED_KEYS)) {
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
     * Writes one finished match: the game row, one row per player and the chat.
     * All of it in a single transaction, so a half-saved match is impossible.
     */
    @Override
    public void saveMatch(MatchRecord match) throws SQLException {
        // try-with-resources closes the connection even if commit or rollback fails
        try (Connection conn = connections.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // nickname -> player.id, so each name is looked up only once per match
                Map<String, Integer> ids = new HashMap<>();
                int gameId = insertGame(conn, match, ids);
                insertStandings(conn, gameId, match, ids);
                insertChat(conn, gameId, match, ids);
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    private int playerId(Connection conn, String nickname, Map<String, Integer> ids) throws SQLException {
        Integer id = ids.get(nickname);
        if (id == null) {
            id = findOrCreatePlayer(conn, nickname);
            ids.put(nickname, id);
        }
        return id;
    }

    private int insertGame(Connection conn, MatchRecord match, Map<String, Integer> ids) throws SQLException {
        Integer winnerId = (match.winnerName() == null)
                ? null
                : playerId(conn, match.winnerName(), ids);

        try (PreparedStatement ps = conn.prepareStatement(INSERT_GAME, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, match.roomCode());
            ps.setTimestamp(2, match.startedAt() == null ? null : Timestamp.valueOf(match.startedAt()));
            ps.setTimestamp(3, match.endedAt() == null ? null : Timestamp.valueOf(match.endedAt()));
            if (winnerId == null) {
                ps.setNull(4, Types.INTEGER);
            } else {
                ps.setInt(4, winnerId);
            }
            ps.setInt(5, match.turnCount());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The game row was not created");
                }
                return keys.getInt(1);
            }
        }
    }

    private void insertStandings(Connection conn, int gameId, MatchRecord match, Map<String, Integer> ids)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(INSERT_STANDING)) {
            for (MatchRecord.Standing standing : match.standings()) {
                ps.setInt(1, gameId);
                ps.setInt(2, playerId(conn, standing.playerName(), ids));
                ps.setInt(3, standing.finalPosition());
                ps.setInt(4, standing.rank());
                ps.setString(5, standing.color());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void insertChat(Connection conn, int gameId, MatchRecord match, Map<String, Integer> ids)
            throws SQLException {
        if (match.chat().isEmpty()) {
            return;
        }
        try (PreparedStatement ps = conn.prepareStatement(INSERT_CHAT)) {
            for (MatchRecord.ChatLine line : match.chat()) {
                ps.setInt(1, gameId);
                ps.setInt(2, playerId(conn, line.playerName(), ids));
                ps.setString(3, line.message());
                ps.setTimestamp(4, Timestamp.valueOf(line.sentAt()));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /** Leaderboard: who has won the most games. */
    @Override
    public List<LeaderboardRow> findTopPlayers(int limit) throws SQLException {
        List<LeaderboardRow> rows = new ArrayList<>();
        try (Connection conn = connections.getConnection();
             PreparedStatement ps = conn.prepareStatement(TOP_PLAYERS)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new LeaderboardRow(rs.getString("nickname"), rs.getInt("wins")));
                }
            }
        }
        return rows;
    }
}
