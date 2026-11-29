package team7.net;

import java.util.List;

import team7.model.Board;
import team7.model.Ladder;
import team7.model.Player;
import team7.model.Snake;
import team7.service.GameService;

/**
 * Turns game objects into protocol lines (server -> client).
 *
 * SRP: before, GameServer built these strings itself, mixed in with sockets,
 * game rules and the database. Now the whole wire format the server sends is in
 * one file, next to Protocol, which documents it.
 */
public final class ServerMessages {

    private ServerMessages() {
    }

    public static String welcome(int index, Player player) {
        return Protocol.line(Protocol.WELCOME, index, player.getName(), player.getColor());
    }

    /** BOARD|bottom:top,...|head:tail,... */
    public static String board(Board board) {
        StringBuilder ladders = new StringBuilder();
        for (Ladder ladder : board.getLadders()) {
            if (ladders.length() > 0) {
                ladders.append(",");
            }
            ladders.append(ladder.getBottom()).append(":").append(ladder.getTop());
        }

        StringBuilder snakes = new StringBuilder();
        for (Snake snake : board.getSnakes()) {
            if (snakes.length() > 0) {
                snakes.append(",");
            }
            snakes.append(snake.getHead()).append(":").append(snake.getTail());
        }

        return Protocol.line(Protocol.BOARD, ladders, snakes);
    }

    /** PLAYERS|name:color:pos,... */
    public static String players(List<Player> players) {
        StringBuilder text = new StringBuilder();
        for (Player player : players) {
            if (text.length() > 0) {
                text.append(",");
            }
            text.append(player.getName())
                .append(":").append(player.getColor())
                .append(":").append(player.getPosition());
        }
        return Protocol.line(Protocol.PLAYERS, text);
    }

    public static String begin(String firstPlayer) {
        return Protocol.line(Protocol.BEGIN, firstPlayer);
    }

    /** TURN|name|dice|old|final|event|next|state */
    public static String turn(GameService.TurnResult result) {
        return Protocol.line(
                Protocol.TURN,
                result.playerName(),
                result.diceValue(),
                result.oldPosition(),
                result.finalPosition(),
                result.eventType(),
                result.nextPlayerName() == null ? "" : result.nextPlayerName(),
                result.gameState());
    }

    public static String current(String playerName) {
        return Protocol.line(Protocol.CURRENT, playerName);
    }

    /** RANKING|1st,2nd,3rd */
    public static String ranking(List<Player> ranking) {
        StringBuilder text = new StringBuilder();
        for (Player player : ranking) {
            if (text.length() > 0) {
                text.append(",");
            }
            text.append(player.getName());
        }
        return Protocol.line(Protocol.RANKING, text);
    }

    public static String chat(String sender, String text) {
        return Protocol.line(Protocol.CHAT, sender, text);
    }

    /** A message from the server itself. The GUI shows it as "· text". */
    public static String notice(String text) {
        return chat(Protocol.SERVER_NAME, text);
    }

    public static String leave(String playerName) {
        return Protocol.line(Protocol.LEAVE, playerName);
    }

    public static String error(String message) {
        return Protocol.line(Protocol.ERROR, Protocol.sanitize(message));
    }
}
