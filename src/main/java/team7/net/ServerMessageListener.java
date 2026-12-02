package team7.net;

//Implemented by whatever displays the game: the Swing window today,a console client while testing, a web layer later
public interface ServerMessageListener {

    void onServerMessage(String line);
    void onDisconnected();
}
