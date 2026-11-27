package team7.net;

/**
 * The wire protocol shared by the server and every client.
 *
 * One message = one line of text, fields separated by '|'.
 * Text is always UTF-8 so Korean nicknames and Korean chat
 * survive the trip between different machines.
 */
public final class Protocol {

    private Protocol() {
    }

    public static final String SEPARATOR = "|";

    /** Sender name the server uses for its own notices in CHAT. */
    public static final String SERVER_NAME = "SERVER";

    // ----- client -> server -----
    public static final String JOIN  = "JOIN";   // JOIN|nickname
    public static final String START = "START";  // START
    public static final String ROLL  = "ROLL";   // ROLL
    public static final String CHAT  = "CHAT";   // CHAT|text
    public static final String QUIT  = "QUIT";   // QUIT

    // ----- server -> client -----
    public static final String WELCOME = "WELCOME"; // WELCOME|index|name|color
    public static final String BOARD   = "BOARD";   // BOARD|L:1:20,...|S:90:5,...
    public static final String PLAYERS = "PLAYERS"; // PLAYERS|name:color:pos,...
    public static final String BEGIN   = "BEGIN";   // BEGIN|currentPlayerName
    public static final String TURN    = "TURN";    // TURN|name|dice|old|final|event|next|state
    public static final String CURRENT = "CURRENT"; // CURRENT|name  (turn moved without a roll, e.g. someone left)
    public static final String RANKING = "RANKING"; // RANKING|1st,2nd,3rd
    public static final String LEAVE   = "LEAVE";   // LEAVE|name
    public static final String ERROR   = "ERROR";   // ERROR|message

    /** Builds one protocol line out of a command and its fields. */
    public static String line(String command, Object... fields) {
        StringBuilder sb = new StringBuilder(command);
        for (Object field : fields) {
            sb.append(SEPARATOR).append(field);
        }
        return sb.toString();
    }

    /** Splits a received line. Index 0 is the command. */
    public static String[] parse(String line) {
        return line.split("\\" + SEPARATOR, -1);
    }

    /**
     * Nicknames travel inside lists like "name:color:pos,name:color:pos",
     * so ':' and ',' must go too, or one player could break everyone's roster.
     */
    public static String sanitizeName(String name) {
        return sanitize(name).replace(":", "-").replace(",", " ").trim();
    }

    /** Removes separators and newlines so user text cannot break the protocol. */
    public static String sanitize(String text) {
        if (text == null) {
            return "";
        }
        return text.replace(SEPARATOR, "/")
                   .replace("\n", " ")
                   .replace("\r", " ")
                   .trim();
    }
}
