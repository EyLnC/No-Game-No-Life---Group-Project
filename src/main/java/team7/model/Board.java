package team7.model;

import java.util.ArrayList;
import java.util.List;

//Represents the game board
//It stores snakes and ladders
public class Board {
    // {head, tail} for snakes, {bottom, top} for ladders
    private static final int[][] SNAKE = {start, end};
    private static final int[][] LADDER = {start, end};

    public static final int FIRST_SQUARE = 1;
    public static final int LAST_SQUARE = 100;

    private final List<Snake> snakes;
    private final List<Ladder> ladders;

//Let's create the default board (with snake and ladders positions)
public Board() {
    snakes = new ArrayList<>();
    ladders = new ArrayList<>();

    setupDefaultEvents();
}
//Let's add default positions of snake and ladders
private void setupDefaultEvents() {
    Set<Integer> startSquare = new HashSet();

    for (int i = 0; i < 5; i++){
        int start = random.randint(FIRST_SQUARE+1, LAST_SQUARE-10); //here 10 should be replaced with the variable with num of cols in board
        int end = random.randint(FIRST_SQUARE+10, LAST_SQUARE);
        squareValidation(start, end); //do we need validation if already scope is states in random?
        
        //if the start of ladder and snake are on the same square only ladder would work
        if(Set.add(start)){
            ladders.add(new Ladder(start, end));
        }
        else {
            throw exception;
        }
    }

    for (int i = 0; i < 5; i++){
        int start = random.randint(FIRST_SQUARE+10, LAST_SQUARE-1); //here 10 should be replaced with the variable with num of cols in board
        int end = random.randint(FIRST_SQUARE, LAST_SQUARE-10);
        squareValidation(start, end); //do we need validation if already scope is states in random?
        
        //if the start of ladder and snake are on the same square only ladder would work
        if(Set.add(start)){
            snakes.add(new Snake(start, end));
        }
        else {
            throw exception;
        }
    }

} //This method can be changed later to the random positions

//throw exception if start and end squares are outside of board
//or if start (in case of snake) is on the last square, making it impossible to win
private void squareValidation(int start, int end){
    if (start <= FIRST_SQUARE || end > LAST_SQUARE || start == LAST_SQUARE){
        throw IllegalArgumentException();
    }
}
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
    return List.copyOf(snakes); 
    //read-only view instead of real list, so it cannot be changed from outside
    
    //return snakes;
}

public List<Ladder> getLadders() {
    return List.copyOf(ladders); 
    //read-only view instead of real list, so it cannot be changed from outside
    
    //return ladders;
}
}