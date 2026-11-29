-- Team 7 : Snake and Ladder
-- Run once:  mysql -u root -p < schema.sql

CREATE DATABASE IF NOT EXISTS snakeladder
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE snakeladder;

CREATE TABLE IF NOT EXISTS player (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    nickname   VARCHAR(50) NOT NULL UNIQUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS game (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    room_code  VARCHAR(20),
    started_at TIMESTAMP NULL,
    ended_at   TIMESTAMP NULL,
    winner_id  INT NULL,
    turn_count INT DEFAULT 0,
    CONSTRAINT fk_game_winner FOREIGN KEY (winner_id) REFERENCES player(id)
);

CREATE TABLE IF NOT EXISTS game_player (
    game_id        INT NOT NULL,
    player_id      INT NOT NULL,
    final_position INT NOT NULL,
    final_rank     INT NOT NULL,
    color          VARCHAR(10) NULL,          -- pawn colour in this match
    PRIMARY KEY (game_id, player_id),
    CONSTRAINT fk_gp_game   FOREIGN KEY (game_id)   REFERENCES game(id),
    CONSTRAINT fk_gp_player FOREIGN KEY (player_id) REFERENCES player(id)
);

-- Everything players typed in the chat, saved together with the match.
-- Lobby and between-game chat belongs to the next match that is saved.
CREATE TABLE IF NOT EXISTS chat_message (
    id        INT AUTO_INCREMENT PRIMARY KEY,
    game_id   INT NOT NULL,
    player_id INT NOT NULL,
    message   VARCHAR(310) NOT NULL,
    sent_at   DATETIME(3) NOT NULL,
    CONSTRAINT fk_chat_game   FOREIGN KEY (game_id)   REFERENCES game(id),
    CONSTRAINT fk_chat_player FOREIGN KEY (player_id) REFERENCES player(id)
);
