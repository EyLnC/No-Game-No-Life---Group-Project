package team7.net;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * A keyboard client used to test the server before the GUI is wired up.
 *
 *   java team7.net.ConsoleClient localhost 5050 Eya
 *
 * Type: start, roll, or any other text to chat. Type quit to leave.
 * Chat commands: /top shows the leaderboard (needs the database).
 */
public class ConsoleClient implements ServerMessageListener {

    private GameClient client;

    @Override
    public void onServerMessage(String line) {
        String[] p = Protocol.parse(line);
        switch (p[0]) {
            case Protocol.WELCOME -> System.out.println("You are " + p[2] + " (" + p[3] + ")");
            case Protocol.BOARD   -> System.out.println("Ladders " + p[1] + " | Snakes " + p[2]);
            case Protocol.PLAYERS -> System.out.println("Players: " + p[1]);
            case Protocol.BEGIN   -> System.out.println("Game started. First turn: " + p[1]);
            case Protocol.TURN    -> System.out.println(p[1] + " rolled " + p[2] + " : " + p[3]
                                        + " -> " + p[4] + " (" + p[5] + ")"
                                        + (p[6].isEmpty() ? "" : " | next: " + p[6]));
            case Protocol.CURRENT -> System.out.println("Turn passes to " + p[1]);
            case Protocol.RANKING -> System.out.println("Final ranking: " + p[1]);
            case Protocol.CHAT    -> System.out.println("[" + p[1] + "] " + p[2]);
            case Protocol.LEAVE   -> System.out.println(p[1] + " left.");
            case Protocol.ERROR   -> System.out.println("! " + p[1]);
            default               -> System.out.println(line);
        }
    }

    @Override
    public void onDisconnected() {
        System.out.println("Disconnected from the server.");
        System.exit(0);
    }

    public static void main(String[] args) throws IOException {
        String host = (args.length > 0) ? args[0] : "localhost";
        int port = (args.length > 1) ? Integer.parseInt(args[1]) : GameServer.DEFAULT_PORT;
        String nickname = (args.length > 2) ? args[2] : "Player";

        ConsoleClient console = new ConsoleClient();
        console.client = new GameClient(host, port, console);
        console.client.join(nickname);

        BufferedReader keyboard = new BufferedReader(
                new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String input;
        while ((input = keyboard.readLine()) != null) {
            if (input.equalsIgnoreCase("quit")) {
                console.client.close();
                break;
            } else if (input.equalsIgnoreCase("start")) {
                console.client.start();
            } else if (input.equalsIgnoreCase("roll")) {
                console.client.roll();
            } else if (!input.isBlank()) {
                console.client.chat(input);
            }
        }
    }
}
