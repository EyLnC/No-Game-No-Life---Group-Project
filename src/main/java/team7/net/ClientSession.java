package team7.net;

import team7.model.Player;

// One connected player, as seen by the game room
 interface ClientSession {

    // Sends one protocol line to this client. Must be thread-safe
    void send(String line);

    //The player this client joined as, or null before JOIN
    Player getPlayer();

    void setPlayer(Player player);
}
