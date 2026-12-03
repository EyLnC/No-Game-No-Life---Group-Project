package team7.service;

import team7.model.Board;
import team7.model.TurnEvent;

//Checks what happens in the game
//when a player lands on a square
public class BoardEventService {
    // check if the player landed on a snake or ladder
    public EventResult resolve(Board board, int position) {
        return board.eventAt(position)
                .map(e -> new EventResult(e.destination(), e.type())) //go to destination because of type
                .orElse(new EventResult(position, TurnEvent.NONE)); 
    }

    // create an object that will be the result of board event check: new position,
    // reason
    public record EventResult(int finalPosition, TurnEvent eventType) {
    }
}
