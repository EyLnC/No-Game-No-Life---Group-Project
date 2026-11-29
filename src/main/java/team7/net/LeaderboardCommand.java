package team7.net;

import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.Executor;

import team7.db.LeaderboardRow;
import team7.db.MatchRepository;

/**
 * "/top" in the chat: shows the players with the most wins, from the database.
 *
 * Added after the refactor to check that it really is open for extension:
 * this class + one line in GameRoom.createDefault(), no other file edited.
 *
 * The query runs on the injected Executor, not inside the room's lock, so a
 * slow database never stops the game. The answer goes only to the player who asked.
 */
final class LeaderboardCommand implements ServerCommand {

    private final MatchRepository repository;
    private final int limit;
    private final Executor executor;

    LeaderboardCommand(MatchRepository repository, int limit, Executor executor) {
        this.repository = repository;
        this.limit = limit;
        this.executor = executor;
    }

    @Override
    public void execute(GameRoom room, ClientSession sender, String[] args) {
        if (!repository.isAvailable()) {
            sender.send(ServerMessages.notice("No database on this server, so there is no leaderboard."));
            return;
        }

        executor.execute(() -> {
            try {
                sender.send(ServerMessages.notice(format(repository.findTopPlayers(limit))));
            } catch (SQLException e) {
                sender.send(ServerMessages.notice("Leaderboard unavailable: " + e.getMessage()));
            }
        });
    }

    static String format(List<LeaderboardRow> rows) {
        if (rows.isEmpty()) {
            return "No finished games yet.";
        }
        StringBuilder text = new StringBuilder("Top players: ");
        for (int i = 0; i < rows.size(); i++) {
            LeaderboardRow row = rows.get(i);
            if (i > 0) {
                text.append(", ");
            }
            text.append(i + 1).append(". ").append(row.nickname())
                .append(" (").append(row.wins()).append(row.wins() == 1 ? " win)" : " wins)");
        }
        return text.toString();
    }
}
