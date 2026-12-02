package team7.gui;

import java.util.ArrayList;
import java.util.List;

import team7.model.Ladder;
import team7.model.Player;
import team7.model.Snake;

/**
 * Converts protocol list fields into model objects for rendering.
 */
final class GameMessageParser {

    private GameMessageParser() {
    }

    static List<Ladder> ladders(String field) {
        List<Ladder> result = new ArrayList<>();

        for (String entry : entries(field)) {
            String[] values = entry.split(":");

            result.add(
                    new Ladder(
                            Integer.parseInt(values[0]),
                            Integer.parseInt(values[1])
                    )
            );
        }

        return result;
    }

    static List<Snake> snakes(String field) {
        List<Snake> result = new ArrayList<>();

        for (String entry : entries(field)) {
            String[] values = entry.split(":");

            result.add(
                    new Snake(
                            Integer.parseInt(values[0]),
                            Integer.parseInt(values[1])
                    )
            );
        }

        return result;
    }

    static List<Player> players(String field) {
        List<Player> result = new ArrayList<>();

        for (String entry : entries(field)) {
            String[] values = entry.split(":");

            Player player = new Player(
                    values[0],
                    values[1]
            );

            player.moveTo(Integer.parseInt(values[2]));
            result.add(player);
        }

        return result;
    }

    static List<String> names(String field) {
        return List.of(entries(field));
    }

    private static String[] entries(String field) {
        return field == null || field.isEmpty()
                ? new String[0]
                : field.split(",");
    }
}
