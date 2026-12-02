package team7.net;

// One thing a client can ask the server to do (JOIN, START, ROLL, CHAT, ...)
@FunctionalInterface
public interface ServerCommand {
    void execute(GameRoom room, ClientSession sender, String[] args);

    // Safe access to an optional field: missing fields read as ""
    static String arg(String[] args, int index) {
        return index < args.length ? args[index] : "";
    }
}
