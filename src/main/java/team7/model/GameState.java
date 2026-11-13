package team7.model;

//Represents the current state of the game
public enum GameState {
    //Players are joining the room
    WAITING,

    //The game is currently running
    PLAYING,

    //One player has reached square 100.
    FINISHED
}