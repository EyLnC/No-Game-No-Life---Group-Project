package team7.net;

/**
 * One thing a client can ask the server to do (JOIN, START, ROLL, CHAT, ...).
 *
 * Pattern: Command. Each request type is its own class with one execute()
 * method, and GameRoom keeps them in a Map keyed by the protocol word.
 *
 * OCP: before, ClientHandler had an if / else-if chain over every command,
 * so adding a command meant editing it. Now a new command is a new class
 * plus one register(...) line, and the dispatch code never changes.
 *
 * Commands run inside GameRoom's lock, one at a time, so they do not need
 * their own synchronization.
 */
@FunctionalInterface
public interface ServerCommand {

    void execute(GameRoom room, ClientSession sender, String[] args);

    /** Safe access to an optional field: missing fields read as "". */
    static String arg(String[] args, int index) {
        return index < args.length ? args[index] : "";
    }
}
