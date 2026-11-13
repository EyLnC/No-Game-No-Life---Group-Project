package team7.service;

import team7.model.Board;
import team7.model.Ladder;
import team7.model.Snake;

//Checks what happens in the game
//when a player lands on a square
public class BoardEventService {
//Let's check if the player landed on a snake or ladder
    public EventResult resolve(Board board, int position) {

        // Board calculates the final destination
        int destination = board.applyBoardEvent(position);

        //If the position did not change ->
        // there is no event(no ladder or snake)
        if(destination == position) {
            return new EventResult(position, "NONE");
        }
    //Check whether the event was a ladder
    for(Ladder ladder : board.getLadders()) {
        if(ladder.startsAt(position)) {
            return new EventResult(destination, "LADDER");
        }
    }
    //Checks whether the event was a snake
    for (Snake snake : board.getSnakes()) {
        if (snake.startsAt(position)) {
            return new EventResult(destination, "SNAKE");
        }
    }
    //For the safety
    return new EventResult(destination, "UNKNOWN");
    }

    //Let's create an object that will be the result of board event check
    public record EventResult(int finalPosition, String eventType){
    }
}