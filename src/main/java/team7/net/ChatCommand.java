package team7.net;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

import team7.model.Player;

/**
 * CHAT|text
 *
 * Normal text is broadcast to everyone with the sender's name.
 * Text starting with "/" is a chat command (e.g. "/top") and is answered
 * only to the sender (and is not saved). Normal messages are also handed to
 * MatchRecorder, which stores them with the match. The chat commands are injected as a Map, so adding one
 * does not touch this class (OCP) - it reuses the same ServerCommand interface.
 */
final class ChatCommand implements ServerCommand {

    /** Long enough for a sentence, short enough that one player cannot flood the panel. */
    static final int MAX_LENGTH = 300;

    private final Map<String, ServerCommand> slashCommands;

    ChatCommand(Map<String, ServerCommand> slashCommands) {
        this.slashCommands = Map.copyOf(slashCommands);
    }

    @Override
    public void execute(GameRoom room, ClientSession sender, String[] args) {
        Player player = sender.getPlayer();
        if (player == null) {
            sender.send(ServerMessages.error("Join before chatting."));
            return;
        }

        String text = Protocol.sanitize(ServerCommand.arg(args, 0));
        if (text.isEmpty()) {
            return;
        }

        if (text.startsWith("/")) {
            runSlashCommand(room, sender, text);
            return;
        }

        String message = shorten(text);
        room.broadcast(ServerMessages.chat(player.getName(), message));
        room.recorder().chatSent(player.getName(), message);
    }

    private void runSlashCommand(GameRoom room, ClientSession sender, String text) {
        String[] words = text.split("\\s+");
        ServerCommand command = slashCommands.get(words[0].toLowerCase(Locale.ROOT));

        if (command == null) {
            sender.send(ServerMessages.notice(
                    "Unknown command " + words[0] + ". Try: " + String.join(" ", new TreeSet<>(slashCommands.keySet()))));
            return;
        }

        String[] rest = Arrays.copyOfRange(words, 1, words.length);
        command.execute(room, sender, rest);
    }

    /** Cuts by characters (code points), so a Korean syllable or an emoji is never split in half. */
    static String shorten(String text) {
        if (text.codePointCount(0, text.length()) <= MAX_LENGTH) {
            return text;
        }
        return text.substring(0, text.offsetByCodePoints(0, MAX_LENGTH)) + "…";
    }
}
