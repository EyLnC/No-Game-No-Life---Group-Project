package team7.net;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import team7.model.GameState;
import team7.model.Player;

/**
 * JOIN|nickname|color  (older clients may leave out the color)
 *
 * Validates the request, picks a pawn colour, adds the player to the game and
 * sends them the board.
 */
final class JoinCommand implements ServerCommand {

    static final List<String> PAWN_COLORS = List.of("blue", "red", "green", "yellow");

    @Override
    public void execute(GameRoom room, ClientSession sender, String[] args) {
        String nickname = ServerCommand.arg(args, 0);
        String requestedColor = ServerCommand.arg(args, 1);

        if (sender.getPlayer() != null) {
            sender.send(ServerMessages.error("You have already joined."));
            return;
        }

        if (room.game().getState() != GameState.WAITING) {
            sender.send(ServerMessages.error("The game has already started."));
            return;
        }

        List<Player> players = room.game().getPlayers();
        int index = players.size();

        if (index >= PAWN_COLORS.size()) {
            sender.send(ServerMessages.error("The room is full."));
            return;
        }

        String name = Protocol.sanitizeName(nickname);
        if (name.isEmpty()) {
            name = "Player " + (index + 1);
        }

        // Chat lines from "SERVER" are drawn as system notices,
        // so a player with that name could fake them.
        if (name.equalsIgnoreCase(Protocol.SERVER_NAME)) {
            sender.send(ServerMessages.error("That name is reserved. Choose another one."));
            return;
        }

        String color = chooseColor(requestedColor, players);
        if (color == null) {
            sender.send(ServerMessages.error("That pawn is unavailable. Choose another color."));
            return;
        }

        Player player;
        try {
            player = new Player(name, color);
            room.game().addPlayer(player);   // also refuses duplicate names
        } catch (RuntimeException e) {
            sender.send(ServerMessages.error(e.getMessage()));
            return;
        }

        sender.setPlayer(player);
        sender.send(ServerMessages.welcome(index, player));

        // All clients must draw the same random board.
        sender.send(ServerMessages.board(room.game().getBoard()));

        room.broadcast(ServerMessages.players(room.game().getPlayers()));
        room.broadcast(ServerMessages.notice(player.getName() + " joined."));
    }

    /** The requested colour if it is free, the first free one if none was asked for, else null. */
    static String chooseColor(String requested, List<Player> players) {
        Set<String> used = new HashSet<>();
        for (Player joined : players) {
            used.add(joined.getColor().toLowerCase(Locale.ROOT));
        }

        String color = requested == null ? "" : requested.trim().toLowerCase(Locale.ROOT);

        if (color.isEmpty()) {
            for (String option : PAWN_COLORS) {
                if (!used.contains(option)) {
                    return option;
                }
            }
            return null;
        }

        if (!PAWN_COLORS.contains(color) || used.contains(color)) {
            return null;
        }
        return color;
    }
}
