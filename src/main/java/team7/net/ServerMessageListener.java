package team7.net;

/**
 * Implemented by whatever displays the game: the Swing window today,
 * a console client while testing, a web layer later.
 *
 * Both methods are called on the client's reader thread. A Swing
 * implementation must wrap its body in SwingUtilities.invokeLater().
 */
public interface ServerMessageListener {

    void onServerMessage(String line);

    void onDisconnected();
}
