package team7.net;

import team7.model.Player;

/**
 * One connected player, as seen by the game room.
 *
 * DIP + ISP: GameRoom and the commands only need these three methods, so they
 * depend on this small interface instead of on ClientHandler (which also owns a
 * Socket, streams and a thread). That is also what lets the unit tests use a
 * fake session with no network at all.
 */
public interface ClientSession {

    /** Sends one protocol line to this client. Must be thread-safe. */
    void send(String line);

    /** The player this client joined as, or null before JOIN. */
    Player getPlayer();

    void setPlayer(Player player);
}
