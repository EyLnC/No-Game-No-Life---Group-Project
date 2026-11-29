package team7.db;

/** One line of the leaderboard: a nickname and how many games it won. */
public record LeaderboardRow(String nickname, int wins) {
}
