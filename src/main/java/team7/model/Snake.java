package team7.model;

//Represents a snake on the board,
//Snake drops the player from the high position to the lower one
public class Snake implements BoardEvent{
    //head -  higher square
    private final int head;

    //tail - lower square
    private final int tail;

    //create a snake
    public Snake(int head, int tail) {
        if (head <= tail) {
            throw new IllegalArgumentException("Snake head must be higher than its tail!");
        }

        this.head = head;
        this.tail = tail;
    }
    
    //for GUI
    public int getHead() { 
        return head;
    }
    public int getTail() {
        return tail;
    }
    
    //for interface of Board Event
    @Override 
    public int start(){
        return head;
    }
    @Override 
    public int destination(){
        return tail;
    }
    @Override 
    public TurnEvent type(){
        return TurnEvent.SNAKE;
    }
}