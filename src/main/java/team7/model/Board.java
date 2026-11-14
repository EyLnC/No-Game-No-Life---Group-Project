package team7.model;

import java.util.ArrayList;
import java.util.List;

//Represents the game board
//It stores snakes and ladders
public class Board {
    public static final int FIRST_SQUARE = 1;
    public static final int LAST_SQUARE = 100;

    public final List<Snake> snakes;
    public final List<Ladder> ladders;

//Let's create the default board (with snake and ladders positions)
public Board() {
    snakes = new ArrayList<>();
    ladders = new ArrayList<>();

    setupDefaultEvents();
}
//Let's add default positions of snake and ladders
private void setupDefaultEvents() {
    ladders.add(new Ladder(2, 22));
    ladders.add(new Ladder(8, 26));
    ladders.add(new Ladder(15, 29));
    ladders.add(new Ladder(50, 75));
    ladders.add(new Ladder(70, 91));

    snakes.add(new Snake(9, 5));
    snakes.add(new Snake(17, 12));
    snakes.add(new Snake(40, 34));
    snakes.add(new Snake(62, 42));
    snakes.add(new Snake(88, 60));
} //This method can be changed later to the random positions

//Returns the final position after checking
// whether the player landed on a snake or ladder

public int applyBoardEvent(int position) {
   //If player landed on ladder
    for (Ladder ladder : ladders) {
        if (ladder.startsAt(position)) {
            return ladder.getTop();
        }
    }
    
    //If player landed on snake
    for (Snake snake : snakes) {
        if (snake.startsAt(position)) {
            return snake.getTail();
        }
    }

    //If it is an empty square
    return position;
}

public List<Snake> getSnakes() {
    return snakes;
}

public List<Ladder> getLadders() {
    return ladders;
}
}