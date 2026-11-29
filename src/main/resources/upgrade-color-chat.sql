-- Team 7 : run ONCE on a database created with the older schema.sql
-- (before pawn colours and chat were stored). Safe to run twice.
--   DBeaver: open this file in an SQL editor on the connection, Option+X
--   Terminal: sudo mariadb < src/main/resources/upgrade-color-chat.sql

USE snakeladder

ALTER TABLE game_player ADD COLUMN IF NOT EXISTS color VARCHAR(10) NULL;

CREATE TABLE IF NOT EXISTS chat_message (
    id        INT AUTO_INCREMENT PRIMARY KEY,
    game_id   INT NOT NULL,
    player_id INT NOT NULL,
    message   VARCHAR(310) NOT NULL,
    sent_at   DATETIME(3) NOT NULL,
    CONSTRAINT fk_chat_game   FOREIGN KEY (game_id)   REFERENCES game(id),
    CONSTRAINT fk_chat_player FOREIGN KEY (player_id) REFERENCES player(id)
)
